// 08 — Hot flows: StateFlow and SharedFlow.
@file:JvmName("HotFlows")
@file:OptIn(ExperimentalCoroutinesApi::class)

package catalog

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

// 1. MutableStateFlow — a value plus its current snapshot (always has one).
suspend fun stateFlowValue(): Int = coroutineScope {
    val state = MutableStateFlow(0)
    val worker = launch { state.collect { } }
    state.value = 1
    state.update { it + 1 }
    worker.cancel()
    state.value
}

// 2. MutableSharedFlow — events with no snapshot; late subscribers miss them.
//    The emit waits for a real subscriber: an event with none is dropped.
suspend fun sharedFlowEvent(): String = coroutineScope {
    val events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val first = async { events.first() }
    events.subscriptionCount.first { it > 0 }
    events.emit("tick")
    first.await()
}

// 3. stateIn — a cold flow shared as a hot StateFlow while subscribed.
fun hotState(scope: CoroutineScope, source: Flow<Int>): StateFlow<Int> =
    source.stateIn(scope, SharingStarted.WhileSubscribed(5_000), 0)

// 4. shareIn — a hot SharedFlow with a replay window.
fun hotShared(scope: CoroutineScope, source: Flow<Int>): SharedFlow<Int> =
    source.shareIn(scope, SharingStarted.Eagerly, replay = 1)

// 5. distinctUntilChanged — collapse equal neighbours before they travel.
suspend fun distinct(): List<Int> = flowOf(1, 1, 2, 2, 3).distinctUntilChanged().toList()

fun main() = runBlocking {
    println("stateFlowValue -> ${stateFlowValue()}")
    println("sharedFlowEvent -> ${sharedFlowEvent()}")
    val stateScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val state = hotState(stateScope, flowOf(1, 2, 3).onEach { delay(10) })
    println("hotState -> ${withTimeoutOrNull(500) { state.take(3).toList() }}")
    stateScope.cancel()
    val sharedScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val shared = hotShared(sharedScope, flowOf(1, 2, 3).onEach { delay(10) })
    println("hotShared -> ${withTimeoutOrNull(500) { shared.take(3).toList() }}")
    sharedScope.cancel()
    println("distinct -> ${distinct()}")
}
