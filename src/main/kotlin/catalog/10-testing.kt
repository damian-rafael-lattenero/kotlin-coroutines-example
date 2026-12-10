// 10 — Testing: virtual time instead of sleeps.
@file:JvmName("TestingDemo")
@file:OptIn(ExperimentalCoroutinesApi::class)

package catalog

import kotlinx.coroutines.*
import kotlinx.coroutines.test.*

// 1. runTest — delay is virtual: the clock moves, the test does not wait.
fun virtualTime(): Unit = runTest {
    val start = currentTime
    delay(10_000)
    check(currentTime - start == 10_000L)
}

// 2. StandardTestDispatcher — the test drives the clock explicitly.
fun manualTime(): Unit = runTest {
    val job = launch { delay(1_000) }
    advanceTimeBy(1_001)
    runCurrent()
    job.join()
}

// 3. UnconfinedTestDispatcher — eager execution, no scheduler hops.
fun eager(): Unit = runTest(UnconfinedTestDispatcher()) {
    launch { check(true) }
}

// 4. backgroundScope — work cancelled when the test body ends (no leaks).
fun background(): Unit = runTest {
    backgroundScope.launch { repeat(1_000) { delay(1_000) } }
    delay(10)
}

// 5. setMain/resetMain — a Main dispatcher for code that hardcodes it.
fun mainOverride(): Unit = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
        withContext(Dispatchers.Main) { check(coroutineContext[Job] != null) }
    } finally {
        Dispatchers.resetMain()
    }
}

fun main() {
    virtualTime()
    println("virtualTime -> passed (10s of virtual delay, zero real wait)")
    manualTime()
    println("manualTime -> passed (the test advanced the clock)")
    eager()
    println("eager -> passed")
    background()
    println("background -> passed (background work cancelled at the end)")
    mainOverride()
    println("mainOverride -> passed (Main overridden and restored)")
}
