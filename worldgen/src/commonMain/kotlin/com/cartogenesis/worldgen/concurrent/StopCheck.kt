package com.cartogenesis.worldgen.concurrent

import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Whether the generation running this is still wanted, for a stage that cannot suspend to ask.
 *
 * The climate's moisture march, the tectonic history and the river passes are blocking arithmetic
 * with no suspension point, so they cannot ask their coroutine themselves, and a Stop pressed while
 * one of them ran was heard only at the next stage boundary: a climate run at 1,024 rows went on
 * for its whole march, holding its working set beside the next generation's. The engine takes this
 * from its own coroutine and hands it down, and those stages call it between whole passes. It
 * throws the coroutine's cancellation once the generation has been stopped and otherwise does
 * nothing, so a run that is not stopped computes exactly what it computed before.
 *
 * On a host with threads that is the whole of it. In a browser the page's one thread belongs to the
 * generator until a stage suspends, so a press of Stop is not delivered while one of these stages
 * runs and the check never sees it; there it changes nothing.
 */
internal suspend fun stopCheck(): () -> Unit {
    val job = currentCoroutineContext()[Job] ?: return {}
    return { job.ensureActive() }
}
