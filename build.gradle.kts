plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
}

/*
 * The per-merge tier's share of the machine: how many test workers each JVM test task forks, how
 * many processors each worker may use, and how much heap, decided here because they are one budget.
 *
 * With `org.gradle.parallel` the JVM test tasks of the tier run side by side, so what they hold at
 * once is the sum over all of them, not any one task's figure. Every JVM sizes itself to the whole
 * processor — the common `ForkJoinPool` generation parallelises through, the garbage collector's
 * threads, the compiler's — so left alone seven workers would each behave as though they had the
 * machine to themselves. Each worker is told how many processors are its share
 * (`-XX:ActiveProcessorCount`, which sizes all three) and its pool is set to the same width. On a
 * sixteen-thread, 32 GB machine:
 *
 *   :worldgen:jvmTest     4 workers x 2 processors, 3.5 GB heap each    8 threads, 14 GB
 *   :desktop:test         1 worker  x 6 processors, 3 GB heap           6 threads,  3 GB
 *   :desktop:siteTest     1 worker, 0.5 GB heap, only after :desktop:test (one project, one lock)
 *   :cartography:jvmTest  1 worker  x 1 processor, 2 GB heap            1 thread,   2 GB
 *   :ui:jvmTest           1 worker  x 1 processor, 1 GB heap            1 thread,   1 GB
 *   the workers' memory outside their heaps, measured                               1.9 GB
 *   the Gradle daemon and its launcher, and the compiler's daemon idle, measured    1.4 GB
 *                                                                      16 threads, 23.3 GB
 *
 * The workers are counted at their ceilings, because they reach them: a busy JVM's heap grows to
 * its `-Xmx`. The two daemons are counted at what they were measured holding while the tier ran,
 * not at their 4 GB ceilings, because during the tier they schedule and do not compile; a run that
 * compiles first holds the compiler's daemon larger for the minutes it compiles. The tier does not
 * reach that sum at any one moment either: cartography's suite and the interface's finish in the
 * first few minutes, while `:worldgen`'s heaps are still growing; the whole build's
 * measured peak, and what one worker cost against it, are in the ledger's T5 row. 23.3 GB leaves
 * 8.7 of the machine's 32 to whatever else it is doing, and on a machine with a record of memory
 * faults under load no worker is given more than its measured peak with room over it: the 2048
 * worlds two per-merge guards generate need the whole 3.5 GB of the worker that draws them.
 *
 * Generation is mostly serial — a lone worker with a pool as wide as the machine kept it under a
 * quarter busy — so `:worldgen`'s many classes are spread over narrow workers, and `:desktop`'s,
 * which cannot be spread (see its build script), get a wide one: its 2048 worlds are the part of
 * generation that does parallelise. The figures scale down with the machine. Below twelve hardware
 * threads there is too little to share out, so a task's one worker takes the whole processor, as a
 * CI runner that runs one task at a time wants.
 *
 * `-PtestWorkers=1` puts `:worldgen`'s classes back in one worker, for a failure that depends on
 * which classes shared one.
 */
val hardwareThreads = Runtime.getRuntime().availableProcessors()
val machineIsShared = hardwareThreads >= 12
val worldgenTestForks = providers.gradleProperty("testWorkers").map { it.toInt() }
    .getOrElse((hardwareThreads / 4).coerceIn(1, 4))
extra["worldgenTestForks"] = worldgenTestForks
extra["worldgenTestProcessors"] =
    if (machineIsShared) (hardwareThreads / 2 / worldgenTestForks).coerceAtLeast(2) else hardwareThreads
extra["worldgenTestHeap"] = "3584m"
extra["desktopTestProcessors"] = if (machineIsShared) hardwareThreads * 3 / 8 else hardwareThreads
extra["desktopTestHeap"] = "3g"
extra["cartographyTestHeap"] = "2g"
extra["uiTestHeap"] = "1g"

/*
 * The deep tiers' share, set apart from the per-merge tier's since W2e's two-layer climate: a
 * 1,024-row climate holds about 1.7 GB live, and a deep worker that has already run other classes
 * keeps their worlds beside it, so 3.5 GB workers ran out of heap on classes that pass alone. One
 * worker fewer at 5 GB each keeps the deep tier inside the same memory as four at 3.5 GB plus
 * room; `:desktop`'s one deep worker takes 4 GB, where its whole deep tier passes, and so does
 * `:cartography`'s, whose 1,024-row worlds ran out of its per-merge tier's 2 GB.
 */
extra["worldgenDeepTestForks"] = (worldgenTestForks - 1).coerceAtLeast(1)
extra["worldgenDeepTestHeap"] = "5g"
extra["desktopDeepTestHeap"] = "4g"
extra["cartographyDeepTestHeap"] = "4g"
extra["lightTestProcessors"] = if (machineIsShared) (hardwareThreads / 16).coerceAtLeast(1) else hardwareThreads

/*
 * The audit tier's share: one audit task at a time, each with the machine to itself.
 *
 * Its heaps were sized for 2048 and 4096 worlds — `:worldgen` 10 GB, `:cartography` 8 GB, `:desktop`
 * 10 GB — and with `org.gradle.parallel` the three tasks would otherwise run together: 28 GB of
 * heap ceilings with the 4 GB daemon's beside them, on a 32 GB machine, and the 16 GB runner the
 * nightly uses has been taken down twice by two of them together. In this order, one after
 * another, the most held at once is 10 GB (`:worldgen` or `:desktop`) and the daemon's. Each task's pool is set to
 * the machine less the one thread the daemon and the operating system need, which is what a lone
 * JVM would choose for itself, stated here so that it is a decision rather than a default.
 */
val auditTasksInOrder = listOf(":worldgen:audit", ":cartography:audit", ":desktop:audit")
val auditPoolThreads = (hardwareThreads - 1).coerceAtLeast(1)

/**
 * The test tiers' timing report, printed once at the end of any build that ran tests: each test
 * task's wall time, the whole run's, and the slowest classes, so a change that makes the tier slower
 * shows in the log of the run that made it.
 *
 * A task's wall time is read off its root suite, which opens when its first class starts and closes
 * when its last finishes, so parallel workers count once. A class's time is its own suite's, and
 * with workers side by side the classes of a task add up to more than its wall time; both are
 * printed so the difference shows.
 */
abstract class TestTimingReport : BuildService<BuildServiceParameters.None>, AutoCloseable {

    private class ClassTiming(val taskPath: String, val className: String, val millis: Long)

    private class TaskTiming(
        val startMillis: Long,
        val endMillis: Long,
        val tests: Long,
        val failed: Long,
        val skipped: Long
    )

    private val classes = java.util.concurrent.ConcurrentLinkedQueue<ClassTiming>()
    private val tasks = java.util.concurrent.ConcurrentHashMap<String, TaskTiming>()

    fun recordClass(taskPath: String, className: String, millis: Long) {
        classes.add(ClassTiming(taskPath, className, millis))
    }

    fun recordTask(taskPath: String, result: TestResult) {
        tasks[taskPath] = TaskTiming(
            result.startTime, result.endTime,
            result.testCount, result.failedTestCount, result.skippedTestCount
        )
    }

    override fun close() {
        if (tasks.isEmpty()) return
        val firstStart = tasks.values.minOf { it.startMillis }
        val lastEnd = tasks.values.maxOf { it.endMillis }
        val report = StringBuilder()
        report.appendLine()
        report.appendLine(
            "Test timing: ${tasks.size} test tasks, ${clock(lastEnd - firstStart)} from the first " +
                "class starting to the last one finishing"
        )
        for ((path, task) in tasks.entries.sortedBy { it.value.startMillis }) {
            val taskClasses = classes.filter { it.taskPath == path }
            report.appendLine(
                "  %-26s %8s wall, from %7s in; %3d classes, %8s in classes; %d tests, %d failed, %d skipped"
                    .format(
                        path, clock(task.endMillis - task.startMillis),
                        clock(task.startMillis - firstStart), taskClasses.size,
                        clock(taskClasses.sumOf { it.millis }), task.tests, task.failed, task.skipped
                    )
            )
        }
        report.appendLine("  Slowest classes:")
        for (timing in classes.sortedByDescending { it.millis }.take(SLOWEST_CLASSES_SHOWN)) {
            report.appendLine("    %8s  %-24s %s".format(clock(timing.millis), timing.taskPath, timing.className))
        }
        println(report)
    }

    private fun clock(millis: Long): String {
        val seconds = millis / 1000
        return if (seconds >= 60) "%dm %02ds".format(seconds / 60, seconds % 60)
        else "%d.%ds".format(seconds, millis % 1000 / 100)
    }

    private companion object {
        /** Enough to show every class that costs a noticeable share of a tier, and no more. */
        const val SLOWEST_CLASSES_SHOWN = 15
    }
}

val testTimingReport =
    gradle.sharedServices.registerIfAbsent("testTimingReport", TestTimingReport::class.java) {}

/**
 * Resolves every entry of a module's test filters against its compiled tests, and fails on any that
 * names nothing.
 *
 * The tiers are lists of names in the build scripts, and Gradle fails a filtered task only when its
 * whole filter matches nothing, so one entry left naming a deleted class or a renamed method is
 * ignored without a word, and the test it was written to move runs in the tier it was moved out of,
 * or in none. Here an entry that is a class name must name a class with at least one test method, and
 * a class name and a method name must name a test method of that class, the way Gradle's filter reads
 * them. Names only: an entry with a wildcard is not a name and is passed over.
 *
 * [filterEntries] holds one line per entry and task, "task path, include or exclude, entry",
 * separated by tabs. [testRuntimeClasspath] is the compiled tests and everything they run on. The
 * classes are loaded without being initialized, so no test code runs.
 */
abstract class TestTierFilterCheck : DefaultTask() {

    @get:Input
    abstract val filterEntries: ListProperty<String>

    @get:Classpath
    abstract val testRuntimeClasspath: ConfigurableFileCollection

    /** A line saying how many entries resolved: the output that lets the check be up to date. */
    @get:OutputFile
    abstract val verdict: RegularFileProperty

    @TaskAction
    fun resolveEveryEntry() {
        val tasksByEntry = filterEntries.get().map { it.split('\t') }
            .groupBy({ it[2] }, { "${it[0]} (${it[1]})" })
        val urls = testRuntimeClasspath.files.map { it.toURI().toURL() }.toTypedArray()
        val unresolved = java.net.URLClassLoader(urls, ClassLoader.getPlatformClassLoader()).use { loader ->
            tasksByEntry.keys.filter { '*' !in it }.mapNotNull { entry ->
                whyUnresolved(entry, loader)?.let { reason ->
                    "  $entry\n    $reason; listed by ${tasksByEntry.getValue(entry).joinToString()}"
                }
            }
        }
        if (unresolved.isNotEmpty()) {
            throw GradleException(
                "Test filter entries that name no test, and so move nothing between the tiers " +
                    "(${unresolved.size}):\n${unresolved.joinToString("\n")}"
            )
        }
        verdict.get().asFile.writeText("${tasksByEntry.size} filter entries, every one naming a test\n")
    }

    /** Null when [entry] names a test class or a test method of one; otherwise what it names instead. */
    private fun whyUnresolved(entry: String, loader: ClassLoader): String? {
        loadOrNull(entry, loader)?.let { wholeClass ->
            return if (testMethodNames(wholeClass).isEmpty()) "the class has no test method" else null
        }
        // A method's name may hold dots, so the class is the longest prefix that loads.
        var dot = entry.lastIndexOf('.')
        while (dot > 0) {
            val owner = loadOrNull(entry.substring(0, dot), loader)
            if (owner != null) {
                val method = entry.substring(dot + 1)
                return if (method in testMethodNames(owner)) null
                else "${owner.name} has no test method of that name"
            }
            dot = entry.lastIndexOf('.', dot - 1)
        }
        return "no class of that name"
    }

    private fun loadOrNull(className: String, loader: ClassLoader): Class<*>? =
        try {
            Class.forName(className, false, loader)
        } catch (notFound: ClassNotFoundException) {
            null
        }

    private fun testMethodNames(testClass: Class<*>): Set<String> =
        (testClass.methods.asList() + testClass.declaredMethods)
            .filter { method -> method.annotations.any { it.annotationClass.java.name in TEST_ANNOTATIONS } }
            .map { it.name }
            .toSet()

    private companion object {
        /**
         * What `kotlin.test.Test` compiles to on each runner the modules use (JUnit 4 under
         * `kotlin("test-junit")`, JUnit 5 under `useJUnitPlatform`), which are also the only two the
         * test sources import directly.
         */
        val TEST_ANNOTATIONS = setOf("org.junit.Test", "org.junit.jupiter.api.Test")
    }
}

/**
 * The modules whose tests are split into tiers by filter, and the test task that holds each one's
 * compiled tests: the per-merge task, whose classes the deep, audit and site tasks run too.
 */
val tieredTestTasks = mapOf(":worldgen" to "jvmTest", ":cartography" to "jvmTest", ":desktop" to "test")

/*
 * Record mode for the suites' pinned figures (`PinRecords` in the shared test support): with
 * `-Precord`, a known failure's signature, a geometry census entry or a render record that no
 * longer holds is written to `build/pin-records/<task>` as its replacement instead of failing, and
 * `:worldgen:applyPinRecords` writes the replacements into the source for review as a diff. The
 * records are cleared before each task runs, so they are always one run's.
 */
val recordingPins = providers.gradleProperty("record").map { it != "false" }.getOrElse(false)

/*
 * Whether the same pins are held exactly or may move (`recordedFigures` in `gradle.properties`,
 * `PinRecords.Mode` in the shared test support). A release is held to its record, so the version
 * without its `-dev` suffix is refused while they may move.
 */
val recordedFigures: String = providers.gradleProperty("recordedFigures").getOrElse("exact")
require(recordedFigures == "exact" || recordedFigures == "moving") {
    "recordedFigures is '$recordedFigures'; it is 'exact' or 'moving'"
}
providers.gradleProperty("cartogenesisVersion").orNull?.let { version ->
    require(recordedFigures == "exact" || version.endsWith("-dev")) {
        "Version $version is a release and gradle.properties lets the recorded figures move. Record them with " +
            "-Precord, arm what no longer fails, and set recordedFigures=exact (docs/PIPELINE.md)."
    }
}

/*
 * The test tiers' world cache (`WorldDiskCache` in the shared test support): every world a test
 * borrows from `SharedWorlds` is kept there once made, keyed by its settings and a hash of the
 * generator's compiled classes, and read back by any later worker, run or checkout instead of being
 * generated again. One directory for every checkout and worktree on the machine and the three
 * modules that generate worlds: `.cartogenesis/world-cache` under the user's home, unless
 * `-PworldCacheDirectory` or else the environment variable `CARTOGENESIS_WORLD_CACHE` names another
 * (`WorldDiskCache.sharedDirectory`, which the test JVMs resolve). Outside every checkout, so it is
 * never committed; each checkout keeping its own filled each to the cap.
 *
 * Kept small two ways, both shared by every checkout. At a cache's first use in a test JVM, every
 * generator's directory nothing has used for `-PworldCacheStaleDays` goes: code since changed, whose
 * worlds no checkout will ask for again. And past `-PworldCacheGigabytes` the least recently used
 * worlds go, of any generator, but the running generator's standard worlds last, so a deep run
 * never costs the next everyday run of its code its worlds. `-PworldCache=off` generates every world
 * as before, for a run that should not trust the cache; `clearWorldCache` empties it, and
 * `clearWorldCacheStale` removes only what a first use would.
 */
val worldCacheOn = providers.gradleProperty("worldCache").map { it != "off" }.getOrElse(true)

/**
 * One generator's both tiers with room for the standard worlds of four more checkouts' code.
 * Measured on the tiers at T1: the everyday tier's 13 standard worlds take 0.75 GB, and the deep
 * tier's 194 more 16.2 GB, 6.8 GB of that its 21 worlds of 1,024 rows; 16.95 + 4 x 0.75 = 19.95.
 */
val defaultWorldCacheGigabytes = 20L

/**
 * Long enough that a checkout left over a weekend finds its worlds on its next run; short enough that
 * a day of commits, each a new generator with its own 0.75 GB of standard worlds, is gone in three.
 */
val defaultWorldCacheStaleDays = 3L

val worldCacheGigabytes =
    providers.gradleProperty("worldCacheGigabytes").map { it.toLong() }.getOrElse(defaultWorldCacheGigabytes)
val worldCacheStaleDays =
    providers.gradleProperty("worldCacheStaleDays").map { it.toLong() }.getOrElse(defaultWorldCacheStaleDays)

/** What the test JVMs and the cache's maintenance are told; the directory only when the build names one. */
val worldCacheSystemProperties: Map<String, String> = buildMap {
    put("cartogenesis.worldCache.capacityBytes", (worldCacheGigabytes * 1_000_000_000L).toString())
    put("cartogenesis.worldCache.staleAfterDays", worldCacheStaleDays.toString())
    providers.gradleProperty("worldCacheDirectory").orNull?.let { put("cartogenesis.worldCache.directory", file(it).absolutePath) }
}

/*
 * The deep tier's stages, and what each one reaches downstream (docs/PIPELINE.md). The everyday tier
 * (`jvmTest`, and `:desktop:test`) reads only standard worlds: default settings, at 512 rows or
 * fewer, one grid per seed. The deep tier (`deepTest` in `:worldgen`, `:cartography` and
 * `:desktop`) holds the classes, and the methods of classes that mix the two, that build their own
 * variants for an on/off control, compare grids, or build worlds of 1,024 rows or more; each
 * module's build script lists them by the stage they guard.
 *
 * `-Pstages=climate,ocean` runs the deep classes of those stages and of every stage they reach, so
 * a change is followed as far as it can move a world. The reach includes the pipeline's loops: the
 * climate runs inside erosion (the climate feed, over a still ocean) and inside the sea level (the
 * ice's snow balance), so a change to the climate or the ocean reaches back to erosion and on down.
 * `engine` (reuse, stopping, the whole pipeline at several grids) and `drawing` read every stage's
 * results, so every selection reaches them. Without `-Pstages`, every deep class runs.
 *
 * `-PstagesAlone` runs the stages `-Pstages` names and none that they reach, `engine` and `drawing`
 * only when named. It is for splitting the whole tier between machines, as the nightly workflow
 * does: shards that together name every stage run each deep class exactly once.
 */
val pipelineReach: Map<String, List<String>> = mapOf(
    "terrain" to listOf("plates"),
    "plates" to listOf("erosion"),
    "erosion" to listOf("sea"),
    "sea" to listOf("ocean", "climate", "rivers"),
    "ocean" to listOf("climate", "erosion"),
    "climate" to listOf("rivers", "realms", "peoples", "landmarks", "erosion", "sea"),
    "rivers" to listOf("realms", "peoples", "landmarks"),
    "realms" to listOf("landmarks"),
    "peoples" to emptyList(),
    "landmarks" to emptyList(),
    "engine" to emptyList(),
    "drawing" to emptyList()
)

val deepStagesAlone = providers.gradleProperty("stagesAlone").map { it != "false" }.getOrElse(false)

val deepStagesAsked: Set<String>? = providers.gradleProperty("stages").orNull?.let { asked ->
    val named = asked.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    val unknown = named.filter { it !in pipelineReach }
    require(unknown.isEmpty()) {
        "-Pstages names ${unknown.joinToString()}, which is no stage; the stages are ${pipelineReach.keys.joinToString()}"
    }
    if (deepStagesAlone) return@let named.toSet()
    val reached = LinkedHashSet<String>()
    val waiting = ArrayDeque(named)
    while (waiting.isNotEmpty()) {
        val stage = waiting.removeFirst()
        if (reached.add(stage)) waiting.addAll(pipelineReach.getValue(stage))
    }
    reached + setOf("engine", "drawing")
}

require(deepStagesAsked != null || !deepStagesAlone) { "-PstagesAlone needs -Pstages to name the stages" }

/** The stages whose deep classes this build runs: those `-Pstages` names and what they reach, or all. */
extra["deepStages"] = deepStagesAsked ?: pipelineReach.keys
extra["deepStagesLimited"] = deepStagesAsked != null

/**
 * What a module's `deepTest` includes when the stages asked hold none of its classes: a name that
 * matches nothing, because an empty include list would include everything. The one filter entry
 * that names no test on purpose, so `checkTestTiers` passes over it.
 */
val noDeepClass = "com.cartogenesis.NoDeepClassInTheStagesAsked"
extra["noDeepClass"] = noDeepClass

/*
 * The cache's two clearing tasks run `WorldCacheMaintenance` on `:worldgen`'s test classpath, as
 * `applyPinRecords` runs its rewriter, so that where the cache is and what is stale are decided by
 * the one code the tests guard (`WorldDiskCacheTest`). They belong to `:worldgen`, whose classpath
 * only its own tasks may resolve; `./gradlew clearWorldCache` finds them by name.
 */
fun JavaExec.maintainWorldCache(action: String) {
    group = "verification"
    classpath = project.tasks.named<Test>("jvmTest").get().classpath
    mainClass.set("com.cartogenesis.worldgen.WorldCacheMaintenance")
    args(action)
    systemProperties(worldCacheSystemProperties)
}

// Where this checkout kept its own cache before it was shared; `clean` does not reach the root
// project's build directory.
val perCheckoutWorldCache = layout.buildDirectory.dir("world-cache")

project(":worldgen") {
    tasks.register<JavaExec>("clearWorldCache") {
        description = "Deletes every world the test tiers have cached on disk, for every checkout on the machine."
        maintainWorldCache("clear")
        doLast { perCheckoutWorldCache.get().asFile.deleteRecursively() }
    }

    tasks.register<JavaExec>("clearWorldCacheStale") {
        description = "Deletes the cached worlds of every generator unused for -PworldCacheStaleDays (3 unless given)."
        maintainWorldCache("stale")
    }
}

subprojects {
    if (worldCacheOn) {
        tasks.withType<Test>().configureEach {
            systemProperties(worldCacheSystemProperties)
        }
    }

    tasks.withType<Test>().configureEach { systemProperty("cartogenesis.recordedFigures", recordedFigures) }

    // One locale for every test JVM, whatever the machine's. The recorded figures are formatted text,
    // and "0.588" is "0,588" where the decimal mark is a comma (`TestLocaleTest`).
    tasks.withType<Test>().configureEach {
        systemProperty("user.language", "en")
        systemProperty("user.country", "US")
    }

    if (recordingPins) {
        tasks.withType<Test>().configureEach {
            val records = layout.buildDirectory.dir("pin-records/$name").get().asFile
            systemProperty("cartogenesis.record", "true")
            systemProperty("cartogenesis.recordDirectory", records.absolutePath)
            doFirst { records.deleteRecursively() }
        }
    }

    // Every test task of a tiered module waits on the check, the per-merge one included, so an entry
    // that names nothing fails the merge's build in seconds instead of moving nothing unseen. The
    // entries are read off the tasks' own filters once every build script has set them.
    tieredTestTasks[path]?.let { perMergeTaskName ->
        val tierCheck = tasks.register<TestTierFilterCheck>("checkTestTiers") {
            group = "verification"
            description = "Checks that every entry of this module's test tier filters names a test class or method."
            testRuntimeClasspath.from(tasks.named<Test>(perMergeTaskName).get().classpath)
            filterEntries.set(
                tasks.withType<Test>().flatMap { testTask ->
                    testTask.filter.includePatterns.filter { it != noDeepClass }.map { "${testTask.path}\tinclude\t$it" } +
                        testTask.filter.excludePatterns.map { "${testTask.path}\texclude\t$it" }
                }
            )
            verdict.set(layout.buildDirectory.file("test-tiers/check.txt"))
        }
        tasks.withType<Test>().configureEach { dependsOn(tierCheck) }
    }

    tasks.withType<Test>().matching { it.path in auditTasksInOrder }.configureEach {
        mustRunAfter(auditTasksInOrder.takeWhile { it != path })
        jvmArgs("-Djava.util.concurrent.ForkJoinPool.common.parallelism=$auditPoolThreads")
    }

    tasks.withType<AbstractTestTask>().configureEach {
        usesService(testTimingReport)
        val taskPath = path
        val report = testTimingReport
        addTestListener(object : TestListener {
            override fun beforeSuite(suite: TestDescriptor) {}
            override fun beforeTest(testDescriptor: TestDescriptor) {}
            override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {}
            override fun afterSuite(suite: TestDescriptor, result: TestResult) {
                val className = suite.className
                when {
                    suite.parent == null -> report.get().recordTask(taskPath, result)
                    className != null && suite.parent?.className != className ->
                        report.get().recordClass(taskPath, className, result.endTime - result.startTime)
                }
            }
        })
    }
}
