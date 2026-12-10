// 07 — Combining flows: the applicative and merge vocabulary.
@file:JvmName("FlowCombining")
@file:OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)

package catalog

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

// 1. combine — the latest value of each stream, recomputed on every emission.
suspend fun combined(): List<String> =
    combine(flowOf(1, 2), flowOf("a", "b")) { n, s -> "$n$s" }.toList()

// 2. zip — pairwise, stops at the shorter stream.
suspend fun zipped(): List<String> =
    flowOf(1, 2, 3).zip(flowOf("a", "b")) { n, s -> "$n$s" }.toList()

// 3. merge — interleave several streams into one.
suspend fun merged(): List<Int> = merge(flowOf(1, 2), flowOf(3, 4)).toList()

// 4. flatMapMerge — inner flows run concurrently.
fun expandMerge(xs: Flow<Int>): Flow<Int> =
    xs.flatMapMerge { n -> flow { emit(n); emit(n * 10) } }

// 5. flatMapConcat — inner flows run one after another.
fun expandConcat(xs: Flow<Int>): Flow<Int> =
    xs.flatMapConcat { n -> flowOf(n, n * 10) }

// 6. debounce — emit only after a quiet window (FlowPreview).
fun debounced(xs: Flow<Int>): Flow<Int> = xs.debounce(50)

// 7. sample — at most one value per window (FlowPreview).
fun sampled(xs: Flow<Int>): Flow<Int> = xs.sample(50)

fun main() = runBlocking {
    println("combined -> ${combined()}")
    println("zipped -> ${zipped()}")
    println("merged -> ${merged().sorted()}")
    println("expandMerge -> ${expandMerge(flowOf(1, 2)).toList().sorted()}")
    println("expandConcat -> ${expandConcat(flowOf(1, 2)).toList()}")
    println("debounced -> ${debounced(flowOf(1, 2, 3)).toList()}")
    println("sampled -> ${sampled(flowOf(1, 2, 3)).toList()}")
}
