// 01 — Builders and entry points: how a coroutine is born.
// Run: java -cp <out>:<stdlib>:<coroutines> catalog.Builders
@file:JvmName("Builders")
@file:OptIn(ExperimentalCoroutinesApi::class)

package catalog

import java.util.concurrent.LinkedBlockingQueue
import kotlinx.coroutines.*

// 1. suspend fun — the unit of suspension; callable only from a coroutine.
suspend fun suspendFun(): Int = 1

// 2. A suspend function that starts a child and keeps working.
suspend fun suspendMain(): Unit = coroutineScope {
    launch { delay(10); println("  child done after delay(10)") }
    println("  parent keeps running before the child finishes")
}

// 3. launch — fire-and-forget child returning a Job.
suspend fun launchJob(scope: CoroutineScope): String {
    val job: Job = scope.launch { delay(10) }
    job.join()
    return "job ${job.isCompleted}"
}

// 4. async/await — a child returning a value (Deferred<T>).
suspend fun asyncValue(): Int = coroutineScope {
    val deferred: Deferred<Int> = async { delay(10); 42 }
    deferred.await()
}

// 5. runBlocking — the bridge at the process edge; never inside a coroutine.
fun blockingEdge(): Int = runBlocking { asyncValue() }

// 6. coroutineScope — a scope that fails together with its children.
suspend fun scopeFailsTogether(): Int = coroutineScope {
    val a = async { 1 }
    val b = async { 2 }
    a.await() + b.await()
}

// 7. supervisorScope — one child's death does not kill its siblings.
suspend fun scopeSupervised(): Int = supervisorScope {
    val failing = async { error("this death stays local") }
    val survivor = async { 7 }
    try {
        failing.await()
    } catch (e: IllegalStateException) {
        println("  caught the failing child: ${e.message}")
    }
    survivor.await()
}

// 8. withContext — switch dispatcher/context for a block and come back.
suspend fun onIo(): String = withContext(Dispatchers.IO) { "io result" }

// 9. withTimeout — a deadline that arrives as CancellationException.
suspend fun bounded(): Int = withTimeout(50) { delay(1_000); 1 }

// 10. withTimeoutOrNull — the non-throwing deadline.
suspend fun boundedOrNull(): Int? = withTimeoutOrNull(50) { delay(1_000); 1 }

// 11. runInterruptible — a blocking, interruptible call made cancellable:
//     cancellation interrupts the thread, and `take` throws InterruptedException.
suspend fun interruptible(queue: LinkedBlockingQueue<String>): String =
    runInterruptible(Dispatchers.IO) { queue.take() }

// 12. yield — cooperative suspension point for CPU loops.
suspend fun cooperative(iterations: Int): Int {
    repeat(iterations) { yield() }
    return iterations
}

fun main() {
    println("runBlocking edge -> ${blockingEdge()}") // runs before the coroutine world
    runBlocking {
        println("suspendFun -> ${suspendFun()}")
        println("suspendMain ->")
        suspendMain()
        println("launchJob -> ${launchJob(this)}")
        println("asyncValue -> ${asyncValue()}")
        println("scopeFailsTogether -> ${scopeFailsTogether()}")
        println("scopeSupervised -> ${scopeSupervised()}")
        println("onIo -> ${onIo()}")
        val bounded = try {
            bounded().toString()
        } catch (e: TimeoutCancellationException) {
            "stopped by ${e::class.simpleName}"
        }
        println("bounded -> $bounded")
        println("boundedOrNull -> ${boundedOrNull()}")
        val interrupted = try {
            withTimeout(50) { interruptible(LinkedBlockingQueue()) }
        } catch (e: TimeoutCancellationException) {
            "interrupted by ${e::class.simpleName}"
        }
        println("interruptible -> $interrupted")
        println("cooperative -> ${cooperative(1_000)}")
    }
}
