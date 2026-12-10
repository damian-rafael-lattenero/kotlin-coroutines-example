# 01 — Builders and entry points

File: `src/main/kotlin/catalog/01-builders.kt` · Task: `./gradlew run01` ·
Observed output is the block at the end.

## What the file denotes

A coroutine is a suspendable computation with a **Job** in its context. Builders
create that computation; scopes decide who owns it. This lesson covers the two
builders (`launch`, `async`), the three scope builders (`coroutineScope`,
`supervisorScope`, `withContext`), the two deadline builders (`withTimeout`,
`withTimeoutOrNull`), the process-edge bridge (`runBlocking`), and the two
suspension points that keep a loop cooperative (`yield`, `runInterruptible`).

## 1. `suspend fun suspendFun(): Int = 1`

| Fragment | Type | Meaning |
|---|---|---|
| `suspend fun` | `suspend () -> Int` | The function may suspend; the compiler adds a `Continuation` parameter to its JVM signature. |
| `: Int` | `Int` | The value produced when it resumes; no coroutine is created by calling it. |
| `= 1` | `Int` | A body that never actually suspends — suspension is a capability, not an obligation. |

Output: `suspendFun -> 1`.

## 2. `suspendMain()`

| Fragment | Type | Meaning |
|---|---|---|
| `coroutineScope { … }` | `suspend CoroutineScope.() -> Unit` block, returns `Unit` | Creates a child scope; waits for every child before returning. |
| `launch { delay(10); … }` | `Job` | A child of that scope, running concurrently. |
| `delay(10)` | `suspend (Long) -> Unit` | Suspends without blocking the thread; the parent line runs first. |

Output: `parent keeps running before the child finishes`, then
`child done after delay(10)`. This is the whole point of `launch`: the parent
does not wait unless it joins or leaves the scope.

## 3. `launchJob(scope): String`

| Fragment | Type | Meaning |
|---|---|---|
| `scope.launch { delay(10) }` | `Job` | Starts a child in the given scope. |
| `job.join()` | `suspend () -> Unit` | Waits for completion; does not cancel anything. |
| `return "job ${job.isCompleted}"` | `String` | `isCompleted` is a `Boolean` snapshot. |

Output: `launchJob -> job true`.

## 4. `asyncValue(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `async { delay(10); 42 }` | `Deferred<Int>` | A child that carries a result; `Deferred` is a `Job` plus a value. |
| `deferred.await()` | `suspend () -> Int` | Suspends until the value exists, or rethrows the child's failure. |

Output: `asyncValue -> 42`.

## 5. `blockingEdge(): Int = runBlocking { asyncValue() }`

| Fragment | Type | Meaning |
|---|---|---|
| `runBlocking` | `(suspend CoroutineScope.() -> T) -> T` | Starts an event loop on the current thread and **blocks** until the block ends. |
| placement in `main` | `Int` | The only place it belongs: the process edge, before the coroutine world starts. |

Output: `runBlocking edge -> 42`.

## 6. `scopeFailsTogether(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `coroutineScope { … }` | returns `Int` | Fails as a unit: the first child failure cancels the rest. |
| `async { 1 }`, `async { 2 }` | `Deferred<Int>` | Independent values, same scope. |
| `a.await() + b.await()` | `Int` | Both values are required, so both children are awaited. |

Output: `scopeFailsTogether -> 3`.

## 7. `scopeSupervised(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `supervisorScope { … }` | returns `Int` | Children fail independently; the scope survives a child's death. |
| `val failing = async { error(…) }` | `Deferred<Int>` | The failure is stored in the `Deferred`, not propagated to the scope. |
| `try { failing.await() } catch (e: IllegalStateException)` | `String`/`Unit` | The failure surfaces **at await**; the catch observes it. |
| `survivor.await()` | `Int` | The sibling keeps its result. |

Output: `caught the failing child: this death stays local`, then
`scopeSupervised -> 7`.

## 8. `onIo(): String = withContext(Dispatchers.IO) { "io result" }`

| Fragment | Type | Meaning |
|---|---|---|
| `withContext(Dispatchers.IO)` | `suspend CoroutineScope.() -> T` | Runs the block on the IO dispatcher and returns; the calling context is restored. |
| `"io result"` | `String` | The block's value becomes the function's value. |

Output: `onIo -> io result`.

## 9. `bounded(): Int = withTimeout(50) { delay(1_000); 1 }`

| Fragment | Type | Meaning |
|---|---|---|
| `withTimeout(50)` | `suspend CoroutineScope.() -> T` | Cancels the block after 50 ms and throws `TimeoutCancellationException` (a `CancellationException`). |
| `delay(1_000)` | `suspend (Long) -> Unit` | Never completes: the deadline wins. |

Output: `bounded -> stopped by TimeoutCancellationException`. In `main` the
catch names the exact type: a timeout is cancellation, not a domain error.

## 10. `boundedOrNull(): Int? = withTimeoutOrNull(50) { … }`

| Fragment | Type | Meaning |
|---|---|---|
| `withTimeoutOrNull` | `T?` | Same deadline, but `null` instead of an exception. |
| return type `Int?` | `Int?` | The `null` is the visible "deadline hit" value. |

Output: `boundedOrNull -> null`.

## 11. `interruptible(queue): String`

| Fragment | Type | Meaning |
|---|---|---|
| `runInterruptible(Dispatchers.IO) { … }` | `suspend () -> T` | Runs a blocking call and makes cancellation **interrupt the thread**. |
| `queue.take()` | `String` | A blocking, interruptible call: on cancellation it throws `InterruptedException`. |

Output: `interruptible -> interrupted by TimeoutCancellationException` — the
outer `withTimeout(50)` ended the wait; the blocked thread was interrupted
instead of leaking.

## 12. `cooperative(iterations): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `repeat(iterations)` | `Unit` | A CPU loop. |
| `yield()` | `suspend () -> Unit` | A cooperative suspension point: gives other coroutines a chance to run. |
| `return iterations` | `Int` | The loop's only result. |

Output: `cooperative -> 1000`.

## `main()` — the driver

1. `println("runBlocking edge -> ${blockingEdge()}")` runs before any coroutine
   world exists: the bridge is used where it belongs, at the edge.
2. `runBlocking { … }` hosts every suspend example, printing each result.
3. The two deadline examples are wrapped in `try/catch` that names
   `TimeoutCancellationException`, so the lesson shows the type rather than
   crashing the process.

## Observed output (real run, `./gradlew run01`)

```text
runBlocking edge -> 42
suspendFun -> 1
suspendMain ->
  parent keeps running before the child finishes
  child done after delay(10)
launchJob -> job true
asyncValue -> 42
scopeFailsTogether -> 3
  caught the failing child: this death stays local
scopeSupervised -> 7
onIo -> io result
bounded -> stopped by TimeoutCancellationException
boundedOrNull -> null
interruptible -> interrupted by TimeoutCancellationException
cooperative -> 1000
```

## The laws this lesson pins

- `runBlocking` is a process-edge bridge; inside a coroutine it blocks a
  dispatcher thread and is a bug.
- `coroutineScope` fails together; `supervisorScope` isolates. Choose by the
  question "should one child's death kill the siblings?".
- A deadline is cancellation: catch `TimeoutCancellationException` at the
  boundary, never a blanket `CancellationException` swallow.
- `yield` is how a CPU loop stays cooperative; `delay` is how a thread stays
  free.
