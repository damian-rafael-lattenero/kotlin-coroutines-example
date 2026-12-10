// 04 — Exception handling and supervision.
@file:JvmName("ExceptionsDemo")
@file:OptIn(ExperimentalCoroutinesApi::class)

package catalog

import kotlinx.coroutines.*

// 1. coroutineScope fails together: a child's death cancels its siblings.
suspend fun failsTogether(): String = try {
    coroutineScope {
        launch { error("child A") }
        launch { delay(100) }
        "never" // the scope never returns this: child A kills it first
    }
} catch (e: IllegalStateException) {
    "caught: ${e.message}"
}

// 2. async surfaces at await — under supervision, where the child's death
//    does not cancel the scope first (in a plain coroutineScope it would).
suspend fun asyncSurfacesAtAwait(): String = supervisorScope {
    val d = async { error("boom") }
    try { d.await().toString() } catch (e: IllegalStateException) { "caught at await" }
}

// 3. SupervisorJob — the scope's other children survive a crash.
fun resilientScope(): CoroutineScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default +
        CoroutineExceptionHandler { _, e -> println("  isolated failure reported: ${e.message}") },
)

// 4. supervisorScope — per-block supervision, the narrowest form.
suspend fun supervisedBlock(): Int = supervisorScope {
    val failing = async { error("isolated") }
    val survivor = async { 7 }
    try {
        failing.await()
    } catch (e: IllegalStateException) {
        println("  caught the isolated child: ${e.message}")
    }
    survivor.await()
}

// 5. CoroutineExceptionHandler — honoured only for ROOT coroutines: a launch
//    with a parent job forwards the failure to the parent instead.
suspend fun handledLaunch(): Unit {
    val root = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, e -> println("  handled at launch: ${e.message}") },
    )
    root.launch { error("boom") }.join()
    root.cancel()
}

// 6. Cancellation is control flow: a catch-all must rethrow it.
suspend fun <T> orKeepCancellation(block: suspend () -> T): Result<T> =
    runCatching { block() }.onFailure { if (it is CancellationException) throw it }

// 7. The classic bug, shown so it is recognisable: runCatching swallows CE.
suspend fun disguisesCancellation(block: suspend () -> Int): Result<Int> =
    runCatching { block() } // wrong: CE becomes a "failure" value

fun main() = runBlocking {
    println("failsTogether -> ${failsTogether()}")
    println("asyncSurfacesAtAwait -> ${asyncSurfacesAtAwait()}")
    val resilient = resilientScope()
    val survivor = resilient.async { 1 }
    resilient.launch { error("dies alone") }
    delay(50)
    println("resilientScope survivor -> ${survivor.await()}")
    resilient.cancel()
    println("supervisedBlock -> ${supervisedBlock()}")
    handledLaunch()
    val kept = try {
        withTimeout(10) { orKeepCancellation { delay(100); 1 } }
    } catch (e: TimeoutCancellationException) {
        "CE reached the boundary"
    }
    println("orKeepCancellation -> $kept")
    try {
        withTimeout(10) { disguisesCancellation { delay(100); 1 } }
        println("disguisesCancellation -> returned normally (the disguise worked)")
    } catch (e: TimeoutCancellationException) {
        println("disguisesCancellation -> the swallowed CE resurfaced at the timeout boundary")
    }
}
