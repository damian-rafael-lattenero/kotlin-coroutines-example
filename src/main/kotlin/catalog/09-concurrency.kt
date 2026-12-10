// 09 — Concurrency control and the structured patterns built on it.
@file:JvmName("ConcurrencyDemo")
@file:OptIn(ExperimentalCoroutinesApi::class)

package catalog

import kotlinx.coroutines.*
import kotlinx.coroutines.selects.*
import kotlinx.coroutines.sync.*

// 1. Mutex — suspending mutual exclusion (never synchronized, never a lock).
suspend fun mutexed(): Int = coroutineScope {
    val mutex = Mutex()
    (1..100).map { async { mutex.withLock { 1 } } }.awaitAll().sum()
}

// 2. Semaphore — bounded parallelism: n permits shared by every worker.
suspend fun bounded(ids: List<Int>): List<Int> = coroutineScope {
    val gate = Semaphore(2)
    ids.map { id -> async { gate.withPermit { id * 2 } } }.awaitAll()
}

// 3. parMap — the applicative: one child per element, collected by awaitAll.
suspend fun parMap(xs: List<Int>): List<Int> = coroutineScope {
    xs.map { async { it * 2 } }.awaitAll()
}

// 4. parZip — two independent computations, combined once.
suspend fun parZip(): Pair<Int, String> = coroutineScope {
    val n = async { 1 }
    val s = async { "a" }
    n.await() to s.await()
}

// 5. race — the first child to finish wins; select cancels the others.
suspend fun race(xs: List<Int>): Int = coroutineScope {
    val candidates = xs.map { n -> async { delay(n.toLong()); n } }
    select { candidates.forEach { it.onAwait { v -> v } } }
}

// 6. retry as a fold — no loops, the block runs until success or budget end.
suspend fun <T> retry(times: Int, block: suspend () -> T): Result<T> = (1..times)
    .fold(Result.failure<T>(IllegalStateException("no attempt ran"))) { acc, _ ->
        acc.recoverCatching { block() }
    }

fun main() = runBlocking {
    println("mutexed -> ${mutexed()}")
    println("bounded -> ${bounded(listOf(1, 2, 3))}")
    println("parMap -> ${parMap(listOf(1, 2, 3))}")
    println("parZip -> ${parZip()}")
    println("race -> ${race(listOf(30, 10, 20))}")
    println("retry(fail) -> ${retry(3) { error("nope") }.exceptionOrNull()?.message}")
    println("retry(success) -> ${retry(3) { 42 }.getOrNull()}")
}
