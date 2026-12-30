package com.cartogenesis.worldgen

import com.cartogenesis.worldgen.model.WorldGenConfig
import com.sun.management.GarbageCollectionNotificationInfo
import java.lang.management.ManagementFactory
import java.lang.management.MemoryType
import java.util.concurrent.atomic.AtomicLong
import javax.management.NotificationEmitter
import javax.management.NotificationListener
import javax.management.openmbean.CompositeData
import org.junit.Test

/**
 * Where the time actually goes, per stage and per resolution, and the heap each resolution peaks at.
 *
 * This exists to answer a specific question: which stages would a GPU help? Broadly, the ones
 * that touch every cell independently (noise, blur, the FFT) parallelise well, and the ones built
 * on a priority queue walking a graph in order (depression filling, flow accumulation, realm
 * expansion) do not. Knowing the split is what decides whether GPU work is worth doing at all.
 *
 * Timed through the engine itself, by the progress callback it calls before each stage: a stage's
 * time runs from its own call to the next one's, and the last stage's to the world coming back. So
 * what is timed is the pipeline the app runs — the tectonic uplift under the hydraulic rounds, the
 * provisional climate and the ice inside the sea-level step, the peoples — and the total is a whole
 * generation. It used to call the stages one by one beside the engine, without the uplift, without
 * the ice and its provisional climate and without the peoples, so its total omitted whole stages
 * and the shares `docs/PERFORMANCE.md` quotes from it were divided by too little.
 *
 * Also records each size's peak heap (the sum of the heap pools' peak usage) and post-GC live peak
 * (the most heap still in use after any garbage collection during the run), so 2,048-row heap
 * sizing can be read directly from local or nightly runs.
 */
class StageProfileTest {

    @Test
    fun `report per-stage timings`() {
        // Warm the JIT so the first size measured is not paying for compilation.
        WorldGenerationEngine.generateBlocking(WorldGenConfig.forRows(1L, 256))

        val heapPools = ManagementFactory.getMemoryPoolMXBeans().filter { it.type == MemoryType.HEAP }
        val heapPoolNames = heapPools.map { it.name }.toSet()
        val emitters = ManagementFactory.getGarbageCollectorMXBeans().map { it as NotificationEmitter }

        listOf(512, 1024, 2048).forEach { size ->
            val config = WorldGenConfig.forRows(42L, 128)
                .atResolution(2 * size, size)

            System.gc()
            heapPools.forEach { it.resetPeakUsage() }
            val livePeakBytes = AtomicLong(0L)
            val gcListener = NotificationListener { notification, _ ->
                if (notification.type == GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION) {
                    val info = GarbageCollectionNotificationInfo.from(notification.userData as CompositeData)
                    val afterGc = info.gcInfo.memoryUsageAfterGc.filterKeys { it in heapPoolNames }.values.sumOf { it.used }
                    livePeakBytes.accumulateAndGet(afterGc, ::maxOf)
                }
            }
            emitters.forEach { it.addNotificationListener(gcListener, null, null) }

            val started = LinkedHashMap<GenerationStage, Long>()
            val begun = System.nanoTime()
            val ended = try {
                WorldGenerationEngine.generateBlocking(config) { stage, _, _ ->
                    started[stage] = System.nanoTime()
                }
                System.nanoTime()
            } finally {
                emitters.forEach { it.removeNotificationListener(gcListener) }
            }

            val stages = started.keys.toList()
            val timings = LinkedHashMap<String, Long>()
            stages.forEachIndexed { index, stage ->
                val until = if (index + 1 < stages.size) started.getValue(stages[index + 1]) else ended
                timings[stage.shortLabel] = (until - started.getValue(stage)) / 1_000_000
            }
            val total = ((ended - begun) / 1_000_000).coerceAtLeast(1)
            println("PROFILE size=$size total=${total}ms, the whole generation")
            timings.forEach { (name, ms) ->
                println("PROFILE   %-24s %6d ms  %4.1f%%".format(name, ms, ms * 100.0 / total))
            }

            val heap = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
            val poolPeakMb = heapPools.sumOf { it.peakUsage.used } / MEBIBYTE
            val livePeakMb = livePeakBytes.get() / MEBIBYTE
            println(
                "PROFILE   heap in use: ${heap / MEBIBYTE} MB; " +
                    "post-GC live peak: $livePeakMb MB; pool peak sum: $poolPeakMb MB"
            )
        }
    }

    private companion object {
        const val MEBIBYTE = 1024L * 1024L
    }
}
