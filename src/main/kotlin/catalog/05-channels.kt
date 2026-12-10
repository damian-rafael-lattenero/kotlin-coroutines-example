// 05 — Channels: the imperative side of communication, with explicit capacities.
@file:JvmName("ChannelsDemo")
@file:OptIn(ExperimentalCoroutinesApi::class)

package catalog

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.*
import kotlinx.coroutines.selects.*

// 1. The four capacities — the backpressure decision, made once at creation.
suspend fun capacities(): List<Channel<Int>> = listOf(
    Channel<Int>(Channel.RENDEZVOUS),
    Channel<Int>(Channel.BUFFERED),
    Channel<Int>(Channel.CONFLATED),
    Channel<Int>(Channel.UNLIMITED),
).onEach { it.close() }

// 2. produce + consumeEach — the producer coroutine that closes its own channel.
suspend fun produced(): List<Int> = coroutineScope {
    val ch = produce { repeat(3) { send(it) } }
    buildList { ch.consumeEach { add(it) } }
}

// 3. send/receive — one value, then close.
suspend fun sentAndReceived(): Int = coroutineScope {
    val ch = Channel<Int>(1)
    launch { ch.send(1); ch.close() }
    ch.receive()
}

// 4. close with a cause — the receiver observes the failure at receive.
suspend fun closedWithCause(): String = coroutineScope {
    val ch = Channel<Int>(1)
    launch { ch.close(IllegalStateException("boom")) }
    try { ch.receive().toString() } catch (e: IllegalStateException) { e.message ?: "" }
}

// 5. select — the first channel to deliver wins, the other clauses are dropped.
suspend fun firstOf(a: ReceiveChannel<Int>, b: ReceiveChannel<Int>): Int = select {
    a.onReceive { it }
    b.onReceive { it }
}

// 6. fan-out — several consumers share one queue.
suspend fun fanOut(): Int = coroutineScope {
    val ch = Channel<Int>(Channel.UNLIMITED)
    repeat(4) { ch.send(it) }
    ch.close()
    val a = async { ch.receive() }
    val b = async { ch.receive() }
    a.await() + b.await()
}

fun main() = runBlocking {
    println("capacities -> ${capacities().map { it::class.simpleName }}")
    println("produced -> ${produced()}")
    println("sentAndReceived -> ${sentAndReceived()}")
    println("closedWithCause -> ${closedWithCause()}")
    val slow = produce { delay(50); send(2) }
    val fast = produce { send(1) }
    println("firstOf -> ${firstOf(fast, slow)}")
    slow.cancel()
    println("fanOut -> ${fanOut()}")
}
