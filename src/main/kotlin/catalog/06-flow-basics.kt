// 06 — Flow, the cold stream: builders, operators, terminals, errors.
@file:JvmName("FlowBasics")
@file:OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)

package catalog

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

// 1. flow {} — the cold builder: nothing runs until collected.
fun coldFlow(): Flow<Int> = flow { repeat(3) { emit(it) } }

// 2. flowOf and asFlow — the literal and collection builders.
fun literalFlow(): Flow<Int> = flowOf(1, 2, 3)
fun collectionFlow(xs: List<Int>): Flow<Int> = xs.asFlow()

// 3. map / filter / transform — the operator vocabulary.
suspend fun mapped(): List<Int> = coldFlow().map { it * 2 }.filter { it > 2 }.toList()
suspend fun transformed(): List<String> = coldFlow().transform { emit("v=$it") }.toList()

// 4. flowOn — the producer's dispatcher, not the collector's.
suspend fun dispatched(): List<Int> = coldFlow().flowOn(Dispatchers.Default).toList()

// 5. buffer — decouple a fast producer from a slow collector.
suspend fun buffered(): List<Int> = coldFlow().buffer(16).toList()

// 6. conflate — keep only the newest value when the collector lags.
suspend fun conflated(): List<Int> = coldFlow().conflate().toList()

// 7. collectLatest — cancel the previous collector body on every new value.
suspend fun latest(): Unit = coldFlow().collectLatest { delay(1) }

// 8. Terminals: first, toList, single, reduce, fold.
suspend fun terminals(): String {
    val first = literalFlow().first()
    val all = literalFlow().toList()
    val one = flowOf(9).single()
    val reduced = literalFlow().reduce { a, b -> a + b }
    val folded = literalFlow().fold(0) { acc, v -> acc + v }
    return "$first $all $one $reduced $folded"
}

// 9. catch, onCompletion, retry — the error lifecycle of a stream.
fun failingFlow(): Flow<Int> = flow { emit(1); error("boom") }

suspend fun recovered(): List<Int> =
    failingFlow().onCompletion { println("  stream completed with $it") }.catch { e -> emit(-1) }.toList()

suspend fun retried(): List<Int> =
    failingFlow().retry(2).catch { e -> emit(-2) }.toList()

fun main() = runBlocking {
    println("coldFlow -> ${coldFlow().toList()}")
    println("literalFlow -> ${literalFlow().toList()}")
    println("collectionFlow -> ${collectionFlow(listOf(4, 5)).toList()}")
    println("mapped -> ${mapped()}")
    println("transformed -> ${transformed()}")
    println("dispatched -> ${dispatched()}")
    println("buffered -> ${buffered()}")
    println("conflated -> ${conflated()}")
    latest()
    println("collectLatest -> done")
    println("terminals -> ${terminals()}")
    println("recovered -> ${recovered()}")
    println("retried -> ${retried()}")
}
