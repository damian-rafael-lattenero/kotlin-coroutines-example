# 11 — Interop: callbacks, futures, and waiting forever

File: `src/main/kotlin/catalog/11-interop.kt` · Task: `./gradlew run11`.

## What the file denotes

Most SDKs do not speak `suspend`. This lesson is the three bridges into
coroutine land — `suspendCancellableCoroutine` (one callback → one suspension),
`callbackFlow` (many callbacks → a stream), `CompletableFuture.await` (a JVM
future → a suspension) — plus `awaitCancellation`, the primitive that suspends
forever *by design* so a scope's cancel is the only exit.

## `Listener`, `startAsync`

| Fragment | Type | Meaning |
|---|---|---|
| `fun interface Listener { fun onDone(value: Int) }` | `Listener` | The callback shape every SDK ships. |
| `startAsync(listener): () -> Unit` | `() -> Unit` | Starts the operation immediately, calls the listener synchronously, and returns a cancellation handle. |

## 1. `awaitCallback(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `suspendCancellableCoroutine { cont -> … }` | `suspend () -> Int` | Turns a callback into a suspension; `cont` is a `CancellableContinuation<Int>`. |
| `startAsync { value -> cont.resume(value) { _ -> } }` | `Unit` | The callback resumes the continuation; the lambda is `onCancellation`, for cleaning up after a late resume. |
| `cont.invokeOnCancellation { … }` | `Unit` | The cancellation hook: unregister the listener here. |

Output: `awaitCallback -> 42`.

## 2. `events(): Flow<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `callbackFlow { … }` | `Flow<Int>` | A cold stream fed by a callback API. |
| `trySend(value)` | `ChannelResult<Unit>` | Non-suspending send; the flow's buffer receives it. |
| `awaitClose { cancel() }` | `Unit` | Suspends until the collector cancels, then runs the teardown. Without it `callbackFlow` throws. |

Output: `events -> 42` — `first()` takes the single event.

## 3. `future(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `CompletableFuture.completedFuture(7)` | `CompletableFuture<Int>` | A JVM future, already done. |
| `.await()` | `suspend () -> Int` | The core-JVM bridge: suspends until the future completes and propagates its failure. |

Output: `future -> 7`.

## 4. `forever(): Nothing`

| Fragment | Type | Meaning |
|---|---|---|
| `awaitCancellation()` | `suspend () -> Nothing` | Suspends forever; the only way out is cancellation. `Nothing` tells the compiler no normal return exists. |

Output: `forever -> still suspended, ended by the 50ms deadline` — the example
is bounded by `withTimeoutOrNull(50)` so the lesson terminates; in production
the scope's lifecycle is the bound.

## `main()`

`runBlocking` hosts the three suspend bridges; `forever` is always wrapped in
`withTimeoutOrNull`, the external deadline that owns the cancellation.

## Observed output (`./gradlew run11`)

```text
awaitCallback -> 42
events -> 42
future -> 7
forever -> still suspended, ended by the 50ms deadline
```

## The laws this lesson pins

- A callback bridge must own a cancellation hook; `suspendCancellableCoroutine`
  and `awaitClose` are where it lives.
- `callbackFlow` requires `awaitClose`, and `trySend` is the non-blocking send.
- `Nothing` + `awaitCancellation` is the honest type for "runs until cancelled".
- The deadline that ends an endless wait belongs to the caller's scope, never
  to a global timer.
