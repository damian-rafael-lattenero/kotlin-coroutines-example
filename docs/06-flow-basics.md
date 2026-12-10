# 06 — Flow: the cold stream, its operators and its error lifecycle

File: `src/main/kotlin/catalog/06-flow-basics.kt` · Task: `./gradlew run06`.

## What the file denotes

A `Flow<T>` is a **description** of a suspending sequence: nothing runs until a
terminal operator collects it. Operators (`map`, `filter`, `transform`) build a
new description; `flowOn` decides where the producer runs; `buffer`,
`conflate` and `collectLatest` decide what happens when the collector is
slower than the producer; `catch`, `retry` and `onCompletion` are the error
lifecycle.

## 1. `coldFlow(): Flow<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `flow { … }` | `Flow<Int>` | The cold builder; the lambda runs on every collection. |
| `repeat(3) { emit(it) }` | `Unit` | Emits 0, 1, 2. |

Output: `coldFlow -> [0, 1, 2]`.

## 2. `literalFlow()` / `collectionFlow(xs)`

| Fragment | Type | Meaning |
|---|---|---|
| `flowOf(1, 2, 3)` | `Flow<Int>` | The literal builder. |
| `xs.asFlow()` | `Flow<Int>` | Adapts an `Iterable` into a flow. |

Output: `[1, 2, 3]` and `[4, 5]`.

## 3. `mapped(): List<Int>` / `transformed(): List<String>`

| Fragment | Type | Meaning |
|---|---|---|
| `.map { it * 2 }` | `Flow<Int>` | Transforms each element. |
| `.filter { it > 2 }` | `Flow<Int>` | Drops elements that fail the predicate. |
| `.transform { emit("v=$it") }` | `Flow<String>` | The general operator: any number of emissions per input. |
| `.toList()` | `suspend () -> List<…>` | A terminal that collects everything. |

Output: `mapped -> [4]` (0,2,4 kept only 4); `transformed -> [v=0, v=1, v=2]`.

## 4. `dispatched(): List<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `.flowOn(Dispatchers.Default)` | `Flow<Int>` | Moves the **producer** to Default; the collector keeps its own context. |

Output: `dispatched -> [0, 1, 2]`.

## 5. `buffered(): List<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `.buffer(16)` | `Flow<Int>` | Runs the producer ahead by up to 16 elements instead of rendezvous. |

Output: `buffered -> [0, 1, 2]` (values unchanged; the timing changed).

## 6. `conflated(): List<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `.conflate()` | `Flow<Int>` | Keeps only the newest element when the collector lags. |

Output: `conflated -> [0, 2]` — the middle value was dropped, and that is the
point.

## 7. `latest()`

| Fragment | Type | Meaning |
|---|---|---|
| `.collectLatest { delay(1) }` | `Unit` | On each new element, the previous collector body is cancelled and restarted. |

Output: `collectLatest -> done`.

## 8. `terminals(): String`

| Fragment | Type | Meaning |
|---|---|---|
| `.first()` | `Int` | 1 — stops after the first element. |
| `.toList()` | `List<Int>` | 1, 2, 3. |
| `flowOf(9).single()` | `Int` | 9 — requires exactly one element. |
| `.reduce { a, b -> a + b }` | `Int` | 6 — no seed. |
| `.fold(0) { acc, v -> acc + v }` | `Int` | 6 — with a seed. |

Output: `terminals -> 1 [1, 2, 3] 9 6 6`.

## 9. `failingFlow()`, `recovered()`, `retried()`

| Fragment | Type | Meaning |
|---|---|---|
| `flow { emit(1); error("boom") }` | `Flow<Int>` | Emits once, then fails. |
| `.onCompletion { println(…) }` | `Flow<Int>` | Runs on success, failure or cancellation; the cause is `Throwable?`. |
| `.catch { e -> emit(-1) }` | `Flow<Int>` | Handles upstream failures and may emit a replacement. |
| `.retry(2)` | `Flow<Int>` | Restarts the whole upstream on failure; 2 retries. |

Output: the completion line with the cause, then `recovered -> [1, -1]` and
`retried -> [1, 1, 1, -2]` — each attempt re-emits the `1` before failing.

## `main()`

Every terminal operator is called inside `runBlocking`; nothing runs before it.

## Observed output (`./gradlew run06`)

```text
coldFlow -> [0, 1, 2]
literalFlow -> [1, 2, 3]
collectionFlow -> [4, 5]
mapped -> [4]
transformed -> [v=0, v=1, v=2]
dispatched -> [0, 1, 2]
buffered -> [0, 1, 2]
conflated -> [0, 2]
collectLatest -> done
terminals -> 1 [1, 2, 3] 9 6 6
  stream completed with java.lang.IllegalStateException: boom
recovered -> [1, -1]
retried -> [1, 1, 1, -2]
```

## The laws this lesson pins

- A flow is cold: without a terminal operator it is only a description.
- `flowOn` changes the producer's context, never the collector's.
- Backpressure is explicit: `buffer` decouples, `conflate` drops, `collectLatest`
  cancels the slow body.
- `catch` handles upstream failures; `onCompletion` observes every outcome;
  `retry` restarts from the source.
