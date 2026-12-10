# 09 — Concurrency control and structured patterns

File: `src/main/kotlin/catalog/09-concurrency.kt` · Task: `./gradlew run09`.

## What the file denotes

Structured concurrency gives ownership, not mutual exclusion. This lesson adds
the two synchronization primitives (`Mutex`, `Semaphore`) and then builds the
four patterns every program needs on top of `async`: `parMap`, `parZip`, a
race, and a retry.

## 1. `mutexed(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `Mutex()` | `Mutex` | A suspending mutual-exclusion lock; unlike a thread lock, a waiter does not pin a thread. |
| `mutex.withLock { 1 }` | `Int` | Runs the block holding the lock; released in a `finally` even on failure. |
| `(1..100).map { async { … } }.awaitAll().sum()` | `Int` | 100 children, each contributing 1. |

Output: `mutexed -> 100`.

## 2. `bounded(ids): List<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `Semaphore(2)` | `Semaphore` | Two permits: at most two blocks run concurrently. |
| `gate.withPermit { id * 2 }` | `Int` | Takes a permit, runs, releases. |
| `ids.map { async { … } }.awaitAll()` | `List<Int>` | All children exist at once; the semaphore is what bounds them. |

Output: `bounded -> [2, 4, 6]`.

## 3. `parMap(xs): List<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `xs.map { async { it * 2 } }` | `List<Deferred<Int>>` | One child per element: the applicative shape. |
| `.awaitAll()` | `List<Int>` | Waits for all and preserves the input order. |

Output: `parMap -> [2, 4, 6]`.

## 4. `parZip(): Pair<Int, String>`

| Fragment | Type | Meaning |
|---|---|---|
| `val n = async { 1 }` | `Deferred<Int>` | Independent computation A. |
| `val s = async { "a" }` | `Deferred<String>` | Independent computation B, started before A is awaited. |
| `n.await() to s.await()` | `Pair<Int, String>` | Combines the two results after both are available. |

Output: `parZip -> (1, a)`.

## 5. `race(xs): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `xs.map { n -> async { delay(n.toLong()); n } }` | `List<Deferred<Int>>` | Every candidate starts at once. |
| `select { candidates.forEach { it.onAwait { v -> v } } }` | `Int` | The first `onAwait` that completes wins; the rest are cancelled by `select`. |

Output: `race -> 10` — the shortest delay wins, not the first element.

## 6. `retry(times, block): Result<T>`

| Fragment | Type | Meaning |
|---|---|---|
| `(1..times).fold(Result.failure<T>(…)) { acc, _ -> … }` | `Result<T>` | A loop expressed as a fold: no `var`, no `while`. |
| `acc.recoverCatching { block() }` | `Result<T>` | Runs the block only if the accumulator is still a failure; keeps the first success. |

Output: `retry(fail) -> nope` (the last failure after 3 attempts) and
`retry(success) -> 42`.

## `main()`

Every pattern runs in `runBlocking`; nothing outlives the lesson.

## Observed output (`./gradlew run09`)

```text
mutexed -> 100
bounded -> [2, 4, 6]
parMap -> [2, 4, 6]
parZip -> (1, a)
race -> 10
retry(fail) -> nope
retry(success) -> 42
```

## The laws this lesson pins

- Use `Mutex`/`Semaphore`, never `synchronized`, inside coroutines: waiting
  must suspend, not block a thread.
- `awaitAll` preserves input order; completion order is not observable there.
- A race is a `select` on `onAwait`: the losers are cancelled by construction.
- Retry is a fold over a `Result`, not a mutable attempt counter.
