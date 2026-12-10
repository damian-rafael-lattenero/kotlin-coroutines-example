# 08 — Hot flows: StateFlow and SharedFlow

File: `src/main/kotlin/catalog/08-hot-flows.kt` · Task: `./gradlew run08`.

## What the file denotes

A cold `Flow` starts on collection and ends when it completes. A **hot** flow
exists independently: subscribers attach to a running source. `StateFlow` is
the hot flow with a current value and conflation; `SharedFlow` is the hot flow
of events with a replay policy. `stateIn` and `shareIn` are the two adapters
from cold to hot.

## 1. `stateFlowValue(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `MutableStateFlow(0)` | `MutableStateFlow<Int>` | A state holder with an initial value; `value` is always readable. |
| `launch { state.collect { } }` | `Job` | A collector; state flows never complete while the scope lives. |
| `state.value = 1` | `Unit` | Writes the current value. |
| `state.update { it + 1 }` | `Unit` | Atomic read-modify-write. |
| `worker.cancel()` | `Unit` | A `StateFlow` never completes, so the collector must be cancelled. |

Output: `stateFlowValue -> 2`.

## 2. `sharedFlowEvent(): String`

| Fragment | Type | Meaning |
|---|---|---|
| `MutableSharedFlow<String>(extraBufferCapacity = 8)` | `MutableSharedFlow<String>` | No snapshot: an event emitted with no subscriber is dropped, `emit` suspends when the buffer is full. |
| `async { events.first() }` | `Deferred<String>` | A subscriber that takes the first event. |
| `events.subscriptionCount.first { it > 0 }` | `Unit` | Waits until a subscriber exists — otherwise the emit would be lost. |
| `events.emit("tick")` | `Unit` | Delivers the event. |

Output: `sharedFlowEvent -> tick`.

## 3. `hotState(scope, source): StateFlow<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `source.stateIn(scope, SharingStarted.WhileSubscribed(5_000), 0)` | `StateFlow<Int>` | Turns the cold source hot inside `scope`; upstream runs only while subscribed and stops 5 s after the last subscriber. |
| initial `0` | `Int` | The value visible before the upstream emits. |

Output: `hotState -> [0, 1, 2]` — the initial value plus the first two elements
that arrived before `take(3)` completed.

## 4. `hotShared(scope, source): SharedFlow<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `source.shareIn(scope, SharingStarted.Eagerly, replay = 1)` | `SharedFlow<Int>` | Starts collecting immediately; replay keeps the last value for new subscribers. |

Output: `hotShared -> [1, 2, 3]` — with `Eagerly` the source may already be
ahead, and the replay covers the difference.

## 5. `distinct(): List<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `.distinctUntilChanged()` | `Flow<Int>` | Suppresses consecutive equal values before they travel. |

Output: `distinct -> [1, 2, 3]`.

## `main()`

The two hot demos need an external scope (`CoroutineScope(SupervisorJob() +
Dispatchers.Default)`); `main` cancels each after the collection. Both
collections are bounded by `withTimeoutOrNull(500)` so a hot flow that never
completes cannot hang the lesson; `take(3)` is what ends them normally.

## Observed output (`./gradlew run08`)

```text
stateFlowValue -> 2
sharedFlowEvent -> tick
hotState -> [0, 1, 2]
hotShared -> [1, 2, 3]
distinct -> [1, 2, 3]
```

## The laws this lesson pins

- `StateFlow` always has a value and conflates; it is for state, not events.
- `SharedFlow` has no snapshot; an event without a subscriber is dropped, and
  `subscriptionCount` is how you wait for one.
- `stateIn`/`shareIn` need an owner scope; `WhileSubscribed` is the lifecycle
  policy, and `Eagerly` starts before anyone listens.
- A hot flow never completes by itself: every collector owns its cancellation.
