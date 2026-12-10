# 10 — Testing: virtual time instead of sleeps

File: `src/main/kotlin/catalog/10-testing.kt` · Task: `./gradlew run10`.

## What the file denotes

`runTest` runs the coroutine on a `TestCoroutineScheduler`: `delay` advances
**virtual** time instantly, so a test of a 10-second timeout finishes in
milliseconds and never depends on the machine's speed. The lesson is written
as plain functions so `main()` can run all five, but each one is exactly the
body a `@Test` would have.

## 1. `virtualTime()`

| Fragment | Type | Meaning |
|---|---|---|
| `runTest { … }` | `TestResult` (Unit on JVM) | Creates a test scope with a virtual clock. |
| `currentTime` | `Long` | The scheduler's virtual time in milliseconds. |
| `delay(10_000)` | `Unit` | Suspends virtually: the clock jumps, no thread waits. |
| `check(currentTime - start == 10_000L)` | `Unit` | The law: 10 s passed in virtual time, zero real time. |

Output: `virtualTime -> passed (10s of virtual delay, zero real wait)`.

## 2. `manualTime()`

| Fragment | Type | Meaning |
|---|---|---|
| `launch { delay(1_000) }` | `Job` | A child suspended on the clock. |
| `advanceTimeBy(1_001)` | `Unit` | Moves the virtual clock; scheduled tasks resume. |
| `runCurrent()` | `Unit` | Executes everything due at the new time. |
| `job.join()` | `Unit` | The child completes without real waiting. |

Output: `manualTime -> passed (the test advanced the clock)`.

## 3. `eager()`

| Fragment | Type | Meaning |
|---|---|---|
| `runTest(UnconfinedTestDispatcher()) { … }` | `TestResult` | The test dispatcher runs coroutines eagerly, without scheduler hops. |
| `launch { check(true) }` | `Job` | Runs immediately. |

Output: `eager -> passed`.

## 4. `background()`

| Fragment | Type | Meaning |
|---|---|---|
| `backgroundScope.launch { … }` | `Job` | Work owned by the test: cancelled automatically when the test body ends. |
| `repeat(1_000) { delay(1_000) }` | `Unit` | A long virtual loop. |
| `delay(10)` | `Unit` | The test body finishes after 10 ms of virtual time; the background loop is cancelled. |

Output: `background -> passed (background work cancelled at the end)`.

## 5. `mainOverride()`

| Fragment | Type | Meaning |
|---|---|---|
| `Dispatchers.setMain(StandardTestDispatcher(testScheduler))` | `Unit` | Replaces `Dispatchers.Main` for code that hardcodes it. |
| `withContext(Dispatchers.Main) { … }` | `Unit` | Runs on the test Main. |
| `Dispatchers.resetMain()` | `Unit` | Restores the real Main in `finally`. |

Output: `mainOverride -> passed (Main overridden and restored)`.

## `main()`

Runs the five test bodies in order; each one prints its own verdict line.

## Observed output (`./gradlew run10`)

```text
virtualTime -> passed (10s of virtual delay, zero real wait)
manualTime -> passed (the test advanced the clock)
eager -> passed
background -> passed (background work cancelled at the end)
mainOverride -> passed (Main overridden and restored)
```

## The laws this lesson pins

- A test that needs a real `sleep` is a design bug: the clock is injected.
- `advanceTimeBy` + `runCurrent` make the test deterministic: it decides when
  time passes.
- `backgroundScope` is the only place for endless work in a test; everything
  else must complete.
- `setMain`/`resetMain` is the seam for code that cannot take a dispatcher.
