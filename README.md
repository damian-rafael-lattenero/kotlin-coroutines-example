# kotlin-coroutines-example

Every Kotlin coroutine primitive, one runnable lesson per file: builders,
dispatchers and context, job lifecycle and cancellation, exception handling,
channels, Flow (cold, combining, hot), concurrency control, virtual-time
testing, and interop with callbacks and futures.

Each lesson is a file in `src/main/kotlin/catalog/` with its own `main()`. The
Gradle build exposes one task per lesson (`run01` … `run11`) and `runAll`, which
runs them in order. The matching `docs/NN-*.md` explains the lesson line by
line: each expression, its type, and what it denotes.

## Requirements

- JDK 25 (Amazon Corretto; the build pins `jvmToolchain(25)`)
- The Gradle wrapper (9.9.3) — nothing else to install

## Run

```bash
./gradlew run01        # one lesson
./gradlew runAll       # every lesson, in order
./gradlew build        # compile + checks
```

## Lessons

| Task | File | Docs | What it shows |
|---|---|---|---|
| `run01` | `01-builders.kt` | [docs](docs/01-builders.md) | `suspend fun`, `launch`, `async`, `runBlocking`, `coroutineScope`, `supervisorScope`, `withContext`, `withTimeout`, `withTimeoutOrNull`, `runInterruptible`, `yield` |
| `run02` | `02-dispatchers-context.kt` | [docs](docs/02-dispatchers-context.md) | `Default`, `IO`, `Unconfined`, `limitedParallelism`, `asCoroutineDispatcher`, `CoroutineName`, `CoroutineExceptionHandler`, context composition, reading the `Job` |
| `run03` | `03-jobs-cancellation.kt` | [docs](docs/03-jobs-cancellation.md) | `join`, `cancelAndJoin`, `isActive`, `ensureActive`, `NonCancellable`, a timeout as cancellation, the job tree |
| `run04` | `04-exceptions.kt` | [docs](docs/04-exceptions.md) | fail-together scopes, exceptions surfacing at `await`, `SupervisorJob`, `supervisorScope`, handlers, rethrowing `CancellationException`, the disguised catch-all |
| `run05` | `05-channels.kt` | [docs](docs/05-channels.md) | the four channel capacities, `produce`/`consumeEach`, `send`/`receive`/`close`, close with a cause, `select`, fan-out |
| `run06` | `06-flow-basics.kt` | [docs](docs/06-flow-basics.md) | `flow {}`, `flowOf`/`asFlow`, `map`/`filter`/`transform`, `flowOn`, `buffer`, `conflate`, `collectLatest`, terminals, `catch`/`retry`/`onCompletion` |
| `run07` | `07-flow-combining.kt` | [docs](docs/07-flow-combining.md) | `combine`, `zip`, `merge`, `flatMapMerge`, `flatMapConcat`, `debounce`, `sample` |
| `run08` | `08-hot-flows.kt` | [docs](docs/08-hot-flows.md) | `MutableStateFlow`, `MutableSharedFlow`, `stateIn`, `shareIn`, `distinctUntilChanged` |
| `run09` | `09-concurrency.kt` | [docs](docs/09-concurrency.md) | `Mutex`, `Semaphore`, `parMap`, `parZip`, race by `select`, retry as a fold |
| `run10` | `10-testing.kt` | [docs](docs/10-testing.md) | `runTest` virtual time, `StandardTestDispatcher`, `UnconfinedTestDispatcher`, `backgroundScope`, `setMain`/`resetMain` |
| `run11` | `11-interop.kt` | [docs](docs/11-interop.md) | `suspendCancellableCoroutine`, `callbackFlow`, `CompletableFuture.await`, `awaitCancellation` |

## Version

Kotlin 2.5.0, `kotlinx-coroutines-core` and `-test` 1.11.0, Gradle 9.9.3.
