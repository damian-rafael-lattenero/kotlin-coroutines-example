# 03 — Job lifecycle: joining, cancelling, checkpoints

File: `src/main/kotlin/catalog/03-jobs-cancellation.kt` · Task:
`./gradlew run03`.

## What the file denotes

A `Job` is a state machine: *new → active → completing → completed*, with
*cancelling → cancelled* as the other exit. Cancellation is **cooperative**:
`cancel()` flips the state, and the coroutine stops at the next suspension
point that checks it. This lesson shows the waits (`join`, `cancelAndJoin`),
the checks (`isActive`, `ensureActive`), the cleanup escape (`NonCancellable`),
and the fact that a timeout *is* cancellation.

## 1. `awaitChild(scope)`

| Fragment | Type | Meaning |
|---|---|---|
| `scope.launch { delay(10) }` | `Job` | A child. |
| `job.join()` | `suspend () -> Unit` | Waits for completion; the child keeps running to its end. |

Output: `awaitChild -> joined`.

## 2. `stopChild(scope)`

| Fragment | Type | Meaning |
|---|---|---|
| `scope.launch { delay(1_000) }` | `Job` | A long child. |
| `job.cancelAndJoin()` | `suspend () -> Unit` | Requests cancellation **and** waits for the finalizers to finish. |

Output: `stopChild -> cancelled and joined`. Without the join, the parent could
return while the child is still unwinding.

## 3. `pollWhileActive()`

| Fragment | Type | Meaning |
|---|---|---|
| `repeat(1_000_000)` | `Unit` | A long CPU loop. |
| `if (!isActive) return@launch` | `Boolean` | The cooperative check: `isActive` is the current Job's state as a value. |
| `yield()` | `suspend () -> Unit` | Gives other coroutines a chance to run and re-checks cancellation. |
| `worker.cancelAndJoin()` | `suspend () -> Unit` | The parent stops the worker after `delay(10)`. |

Output: `pollWhileActive -> cancelled after 10ms`. The loop exits on its own
through the `isActive` check; nobody kills the thread.

## 4. `checkpoint()`

| Fragment | Type | Meaning |
|---|---|---|
| `coroutineScope { ensureActive() }` | `Unit` | `ensureActive()` is an extension on `CoroutineScope`; it throws `CancellationException` if the job is already cancelled. |

Output: `checkpoint -> still active`. In a cancelled coroutine this line throws
instead of continuing — the difference between `isActive` (a question) and
`ensureActive` (a demand).

## 5. `cleanup()`

| Fragment | Type | Meaning |
|---|---|---|
| `try { delay(1_000) } finally { … }` | `Unit` | The `finally` runs on cancellation too. |
| `withContext(NonCancellable) { delay(5) }` | `Unit` | A context whose Job is never cancelled: the cleanup may suspend and finish. |

Output: `cleanup -> cleanup ran inside NonCancellable`: the outer
`withTimeout(50)` cancelled the body, the `finally` still completed its
`suspend` work because it ran under `NonCancellable`.

## 6. `timeoutIsCancellation()`

| Fragment | Type | Meaning |
|---|---|---|
| `withTimeout(10) { delay(100); "done" }` | `String` | The deadline cancels the block and throws `TimeoutCancellationException`. |
| `catch (e: TimeoutCancellationException)` | `String` | The precise type, not `CancellationException`, so an external cancel is not mistaken for a timeout. |

Output: `timeoutIsCancellation -> timed out`.

## 7. `childCount()`

| Fragment | Type | Meaning |
|---|---|---|
| `coroutineScope { launch { … }; launch { … } }` | `Int` | Two children of the scope's Job. |
| `coroutineContext[Job]?.children` | `Sequence<Job>?` | The live children, in creation order. |
| `.count()` | `Int` | The number of children at that instant. |

Output: `childCount -> 2`.

## `main()`

`runBlocking` passes itself as the parent scope for `awaitChild` and
`stopChild`; `cleanup` is wrapped in `withTimeout(50)` so the cancellation
path is the one that runs, and the `catch` prints what survived.

## Observed output (`./gradlew run03`)

```text
awaitChild -> joined
stopChild -> cancelled and joined
pollWhileActive -> cancelled after 10ms
checkpoint -> still active
cleanup -> cleanup ran inside NonCancellable
timeoutIsCancellation -> timed out
childCount -> 2
```

## The laws this lesson pins

- `cancel()` is a request, not a kill: correctness depends on the coroutine
  reaching a suspension point that observes it.
- `finally` + `NonCancellable` is the only way a `suspend` cleanup finishes
  during cancellation.
- Timeouts are cancellation with a precise type; catch exactly that type.
- `isActive` asks, `ensureActive` demands; both are cooperative.
