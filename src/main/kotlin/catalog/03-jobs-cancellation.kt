// 03 — Job lifecycle: joining, cancelling, and the cancellation checkpoints.
@file:JvmName("JobsCancellation")
@file:OptIn(ExperimentalCoroutinesApi::class)

package catalog

import kotlinx.coroutines.*

// 1. join — wait for a child without cancelling it.
suspend fun awaitChild(scope: CoroutineScope): Unit = scope.launch { delay(10) }.join()

// 2. cancelAndJoin — stop it and wait for its finalizers.
suspend fun stopChild(scope: CoroutineScope): Unit {
    val job = scope.launch { delay(1_000) }
    job.cancelAndJoin()
}

// 3. isActive — the cooperative poll inside long work (no counter: the
//    checkpoint is the lesson; shared accumulation would need a real primitive).
suspend fun pollWhileActive(): Unit = coroutineScope {
    val worker = launch {
        repeat(1_000_000) {
            if (!isActive) return@launch
            yield()
        }
    }
    delay(10)
    worker.cancelAndJoin()
}

// 4. ensureActive — throws CancellationException if the job was cancelled.
suspend fun checkpoint(): Unit = coroutineScope { ensureActive() }

// 5. NonCancellable — cleanup that must finish even during cancellation.
suspend fun cleanup(): Unit = try {
    delay(1_000)
} finally {
    withContext(NonCancellable) { delay(5) }
}

// 6. A timeout is cancellation — catch TimeoutCancellationException, never all CEs.
suspend fun timeoutIsCancellation(): String = try {
    withTimeout(10) { delay(100); "done" }
} catch (e: TimeoutCancellationException) {
    "timed out"
}

// 7. The job tree — a parent owns its children.
suspend fun childCount(): Int = coroutineScope {
    launch { delay(10) }
    launch { delay(10) }
    coroutineContext[Job]?.children?.count() ?: 0
}

fun main() = runBlocking {
    awaitChild(this)
    println("awaitChild -> joined")
    stopChild(this)
    println("stopChild -> cancelled and joined")
    pollWhileActive()
    println("pollWhileActive -> cancelled after 10ms")
    checkpoint()
    println("checkpoint -> still active")
    val cleaned = try {
        withTimeout(50) { cleanup() }
    } catch (e: TimeoutCancellationException) {
        "cleanup ran inside NonCancellable"
    }
    println("cleanup -> $cleaned")
    println("timeoutIsCancellation -> ${timeoutIsCancellation()}")
    println("childCount -> ${childCount()}")
}
