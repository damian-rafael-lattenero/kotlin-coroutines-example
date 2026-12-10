# 02 — Dispatchers and the coroutine context

File: `src/main/kotlin/catalog/02-dispatchers-context.kt` · Task:
`./gradlew run02`.

## What the file denotes

Every coroutine carries a `CoroutineContext`: a set of elements — `Job`,
`CoroutineDispatcher`, `CoroutineName`, `CoroutineExceptionHandler`, and
anything else implementing `CoroutineContext.Element`. A dispatcher decides
*where* the coroutine resumes; the other elements decide *who owns it* and
*how it is named/reported*. This lesson shows each element alone, then
composed into a scope.

## 1. `onDefault(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `withContext(Dispatchers.Default)` | `suspend CoroutineScope.() -> T` | Switches to the CPU-bound pool (one thread per core), then restores the caller's context. |
| `1 + 1` | `Int` | The block's value. |

Output: `onDefault -> 2`.

## 2. `onIoBlocking(): String`

| Fragment | Type | Meaning |
|---|---|---|
| `Dispatchers.IO` | `CoroutineDispatcher` | The elastic blocking pool; use it for JDBC, file I/O, legacy clients. |
| `"jdbc row"` | `String` | A placeholder for a blocking call. |

Output: `onIoBlocking -> jdbc row`.

## 3. `unconfined(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `Dispatchers.Unconfined` | `CoroutineDispatcher` | Starts in the caller's thread and resumes wherever the suspension resumes. No thread pinning, no guarantee. |
| `3` | `Int` | The value. |

Output: `unconfined -> 3`.

## 4. `capped(): List<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `Dispatchers.Default.limitedParallelism(2)` | `CoroutineDispatcher` | A **view** of Default that runs at most 2 tasks concurrently; the parent pool is untouched. |
| `(1..4).map { async(capped) { n } }` | `List<Deferred<Int>>` | Four children, all dispatched through the capped view. |
| `awaitAll()` | `suspend () -> List<Int>` | Waits for every child and collects the values. |

Output: `capped -> [1, 2, 3, 4]`. The list is ordered by the map, not by
completion.

## 5. `ownPool(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `Executors.newSingleThreadExecutor()` | `ExecutorService` | A pool you own and must close. |
| `.asCoroutineDispatcher()` | `ExecutorCoroutineDispatcher` (a `Closeable`) | Adapts the executor into a dispatcher. |
| `.use { pool -> … }` | `Int` | Closes the dispatcher (and its executor) even on failure. |
| `withContext(pool) { 5 }` | `Int` | Runs on that pool. |

Output: `ownPool -> 5`.

## 6. `named(): String`

| Fragment | Type | Meaning |
|---|---|---|
| `withContext(CoroutineName("checkout"))` | `suspend CoroutineScope.() -> T` | Adds a name element to the context for the block. |
| `coroutineContext[CoroutineName]` | `CoroutineName?` | Context lookup by key; absent → `null`. |
| `?.name ?: "unnamed"` | `String` | The name or the fallback. |

Output: `named -> checkout`. The JVM property
`kotlinx.coroutines.debug` prints this name in thread dumps.

## 7. `handledScope(): CoroutineScope`

| Fragment | Type | Meaning |
|---|---|---|
| `CoroutineExceptionHandler { _, e -> … }` | `CoroutineExceptionHandler` | The last resort for uncaught **root** coroutine failures. |
| `SupervisorJob() + Dispatchers.Default + handler` | `CoroutineContext` | Elements combined into one context; later elements override same-key ones. |
| `CoroutineScope(context)` | `CoroutineScope` | The scope owns the Job; the handler only acts for root children. |

Output: `handled at the root: boom from the root child`. The `launch` is a root
coroutine of that scope, so the handler is honoured.

## 8. `composedScope(): CoroutineScope`

| Fragment | Type | Meaning |
|---|---|---|
| `CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineName("app"))` | `CoroutineScope` | The same composition without a handler: a named, supervised, CPU-default scope. |
| `.coroutineContext[CoroutineName]?.name` | `String?` | Reads the element back. |

Output: `composedScope name -> app`.

## 9. `currentJob(): Job?`

| Fragment | Type | Meaning |
|---|---|---|
| `kotlin.coroutines.coroutineContext` | `CoroutineContext` | Available inside any `suspend` function; the import is explicit because `kotlin.coroutines.*` is not a default import. |
| `coroutineContext[Job]` | `Job?` | The current coroutine's Job; `null` only outside a coroutine. |
| `.isActive` | `Boolean` | Whether it has not completed or been cancelled. |

Output: `currentJob active -> true`.

## `main()`

`runBlocking` hosts the demo. The two scopes created by `handledScope()` and
`composedScope()` are cancelled at the end (`scope.cancel()`), because a scope
built with `CoroutineScope(...)` is not owned by the surrounding coroutine.

## Observed output (`./gradlew run02`)

```text
onDefault -> 2
onIoBlocking -> jdbc row
unconfined -> 3
capped -> [1, 2, 3, 4]
ownPool -> 5
named -> checkout
  handled at the root: boom from the root child
composedScope name -> app
currentJob active -> true
```

## The laws this lesson pins

- `Default` for CPU, `IO` for blocking; `Unconfined` is a specialist tool, not
  a default.
- `limitedParallelism` caps a view, not the pool: two coroutines share the cap,
  everything else keeps running.
- A scope is **built** from elements; `GlobalScope` is never one of them.
- A `CoroutineExceptionHandler` only sees root failures; a child of a parent
  job forwards its failure upward instead.
