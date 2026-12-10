// 11 — Interop: callbacks, futures, and the "wait forever" primitive.
@file:JvmName("InteropDemo")
@file:OptIn(ExperimentalCoroutinesApi::class)

package catalog

import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.future.await

// A callback API to wrap (the shape every SDK ships).
fun interface Listener {
    fun onDone(value: Int)
}

// Starts immediately (as a real SDK does) and returns a cancellation handle.
fun startAsync(listener: Listener): () -> Unit {
    listener.onDone(42)
    return { }
}

// 1. suspendCancellableCoroutine — callback into a suspend function.
suspend fun awaitCallback(): Int = suspendCancellableCoroutine { cont ->
    startAsync { value -> cont.resume(value) { _ -> } }
    cont.invokeOnCancellation { /* unregister the listener here */ }
}

// 2. callbackFlow — callback into a cold Flow; awaitClose owns the teardown.
fun events(): Flow<Int> = callbackFlow {
    val cancel = startAsync { value -> trySend(value) }
    awaitClose { cancel() }
}

// 3. CompletableFuture.await — the JVM future bridge.
suspend fun future(): Int = CompletableFuture.completedFuture(7).await()

// 4. awaitCancellation — suspend forever; only the scope's cancel ends it.
suspend fun forever(): Nothing = awaitCancellation()

fun main() = runBlocking {
    println("awaitCallback -> ${awaitCallback()}")
    println("events -> ${events().first()}")
    println("future -> ${future()}")
    val forever = withTimeoutOrNull(50) { forever() }
    println(
        "forever -> " +
            if (forever == null) "still suspended, ended by the 50ms deadline" else "returned $forever",
    )
}
