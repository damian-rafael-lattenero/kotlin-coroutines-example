# 04 — Exception handling and supervision

File: `src/main/kotlin/catalog/04-exceptions.kt` · Task: `./gradlew run04`.

## What the file denotes

A failed coroutine carries its exception to its **parent Job** unless the
parent is a supervisor. That single rule produces every behavior here: scopes
that fail together, `async` failures surfacing at `await`, `SupervisorJob`
isolating children, handlers acting only at roots, and the special status of
`CancellationException` (control flow, never an error value).

## 1. `failsTogether(): String`

| Fragment | Type | Meaning |
|---|---|---|
| `coroutineScope { … }` | returns `String` | The scope's Job is the parent of both `launch`es. |
| `launch { error("child A") }` | `Job` | Fails immediately; the failure propagates to the scope. |
| `launch { delay(100) }` | `Job` | Gets cancelled by the scope because its sibling died. |
| `"never"` | `String` | Unreachable: the scope throws before returning a value. |
| `catch (e: IllegalStateException)` | `String` | The boundary observes the original exception. |

Output: `failsTogether -> caught: child A`.

## 2. `asyncSurfacesAtAwait(): String`

| Fragment | Type | Meaning |
|---|---|---|
| `supervisorScope { … }` | returns `String` | Supervision is required here: without it the child's failure would cancel the scope before `await`. |
| `val d = async { error("boom") }` | `Deferred<String>` | The failure is stored in the `Deferred`. |
| `try { d.await() } catch (e: IllegalStateException)` | `String` | `await` rethrows the stored failure; the catch sees it. |

Output: `asyncSurfacesAtAwait -> caught at await`.

## 3. `resilientScope(): CoroutineScope`

| Fragment | Type | Meaning |
|---|---|---|
| `SupervisorJob()` | `CompletableJob` | A parent whose children's failures do not cancel it. |
| `CoroutineExceptionHandler { _, e -> … }` | element | The root handler: the failing launch is a root of this scope, so the handler runs. |
| `CoroutineScope(SupervisorJob() + Dispatchers.Default + handler)` | `CoroutineScope` | The scope built for the demo. |

Output: `isolated failure reported: dies alone`; the sibling `async { 1 }`
still completes: `resilientScope survivor -> 1`.

## 4. `supervisedBlock(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `supervisorScope { … }` | returns `Int` | Per-block supervision, no external scope object needed. |
| `val failing = async { error("isolated") }` | `Deferred<Int>` | Failure stored, scope untouched. |
| `try { failing.await() } catch (e: IllegalStateException)` | `Unit` | The failure is observed exactly once. |
| `survivor.await()` | `Int` | The sibling's value is the function's value. |

Output: `caught the isolated child: isolated`, then `supervisedBlock -> 7`.

## 5. `handledLaunch()`

| Fragment | Type | Meaning |
|---|---|---|
| `CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { … })` | `CoroutineScope` | A **root** scope: the handler is only honoured for root coroutines. |
| `root.launch { error("boom") }` | `Job` | A root child; its failure goes to the handler. |
| `.join()` | `Unit` | Waits for the child and its handler. |
| `root.cancel()` | `Unit` | Releases the scope. |

Output: `handled at launch: boom`. The same `launch` inside `runBlocking`
would have forwarded the failure to `runBlocking` and crashed instead — the
handler element is not a global catch.

## 6. `orKeepCancellation(block): Result<T>`

| Fragment | Type | Meaning |
|---|---|---|
| `runCatching { block() }` | `Result<T>` | Catches everything, including `CancellationException`. |
| `.onFailure { if (it is CancellationException) throw it }` | `Result<T>` | The law: rethrow control-flow cancellation, keep domain failures as values. |

Output: `orKeepCancellation -> CE reached the boundary` — the timeout's
cancellation passed through the helper and was caught only at the deadline
boundary, as it must be.

## 7. `disguisesCancellation(block): Result<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `runCatching { block() }` | `Result<Int>` | The wrong version: the `CancellationException` becomes a failure value, so the caller can no longer tell cancellation from a domain error. |

Output: `disguisesCancellation -> the swallowed CE resurfaced at the timeout
boundary`. The block "returned" a failure value, but `withTimeout` had already
fired: the cancellation surfaced anyway and the value was discarded. That is
why the rethrow in example 6 exists.

## `main()`

Each example runs in order. The two supervised scopes are cancelled after use;
the two cancellation examples are wrapped in `withTimeout` at the outer
boundary, which is the only place a `CancellationException` may be translated.

## Observed output (`./gradlew run04`)

```text
failsTogether -> caught: child A
asyncSurfacesAtAwait -> caught at await
  isolated failure reported: dies alone
resilientScope survivor -> 1
  caught the isolated child: isolated
supervisedBlock -> 7
  handled at launch: boom
orKeepCancellation -> CE reached the boundary
disguisesCancellation -> the swallowed CE resurfaced at the timeout boundary
```

## The laws this lesson pins

- A plain `coroutineScope` fails together; supervision is opt-in.
- `async` exceptions are observed at `await` — but only under a supervisor.
- `CoroutineExceptionHandler` is a **root** mechanism, not a universal catch.
- `CancellationException` is control flow: rethrow it from every catch-all,
  and translate it only at the boundary that owns the cancellation.
