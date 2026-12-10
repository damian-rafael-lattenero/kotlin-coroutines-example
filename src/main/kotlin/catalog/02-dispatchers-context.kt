// 02 — Dispatchers and the coroutine context.
@file:JvmName("DispatchersDemo")
@file:OptIn(ExperimentalCoroutinesApi::class)

package catalog

import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.*

// 1. Dispatchers.Default — CPU-bound work.
suspend fun onDefault(): Int = withContext(Dispatchers.Default) { 1 + 1 }

// 2. Dispatchers.IO — blocking calls (JVM only).
suspend fun onIoBlocking(): String = withContext(Dispatchers.IO) { "jdbc row" }

// 3. Dispatchers.Unconfined — starts in the caller thread, resumes wherever.
suspend fun unconfined(): Int = withContext(Dispatchers.Unconfined) { 3 }

// 4. limitedParallelism — a view of a dispatcher with a concurrency cap.
suspend fun capped(): List<Int> = coroutineScope {
    val capped = Dispatchers.Default.limitedParallelism(2)
    (1..4).map { n -> async(capped) { n } }.awaitAll()
}

// 5. asCoroutineDispatcher — a dispatcher over a pool you own (and close).
suspend fun ownPool(): Int = Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { pool ->
    withContext(pool) { 5 }
}

// 6. CoroutineName — a context element that shows up in logs and debuggers.
suspend fun named(): String = withContext(CoroutineName("checkout")) {
    coroutineContext[CoroutineName]?.name ?: "unnamed"
}

// 7. CoroutineExceptionHandler — the root handler for uncaught child failures.
fun handledScope(): CoroutineScope {
    val handler = CoroutineExceptionHandler { _, e -> println("  handled at the root: ${e.message}") }
    return CoroutineScope(SupervisorJob() + Dispatchers.Default + handler)
}

// 8. Context composition — a scope is built from elements, never inherited by accident.
fun composedScope(): CoroutineScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default + CoroutineName("app"),
)

// 9. Reading the Job out of the context — who am I, and may I continue?
suspend fun currentJob(): Job? = coroutineContext[Job]

fun main() = runBlocking {
    println("onDefault -> ${onDefault()}")
    println("onIoBlocking -> ${onIoBlocking()}")
    println("unconfined -> ${unconfined()}")
    println("capped -> ${capped()}")
    println("ownPool -> ${ownPool()}")
    println("named -> ${named()}")
    val scope = handledScope()
    scope.launch { error("boom from the root child") }.join()
    scope.cancel()
    val composed = composedScope()
    println("composedScope name -> ${composed.coroutineContext[CoroutineName]?.name}")
    composed.cancel()
    println("currentJob active -> ${currentJob()?.isActive}")
}
