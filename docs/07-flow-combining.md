# 07 — Combining flows

File: `src/main/kotlin/catalog/07-flow-combining.kt` · Task: `./gradlew run07`.

## What the file denotes

Two independent streams can be combined three ways — `combine` (latest of each,
recomputed), `zip` (pairwise, lockstep), `merge` (interleaved, one stream) — and
an element can be expanded into a stream either concurrently (`flatMapMerge`)
or sequentially (`flatMapConcat`). `debounce` and `sample` are the two time
windows (`FlowPreview`).

## 1. `combined(): List<String>`

| Fragment | Type | Meaning |
|---|---|---|
| `combine(flowA, flowB) { n, s -> … }` | `Flow<String>` | On every emission from either source, combines the **latest** of both. |
| `.toList()` | `List<String>` | Collects until both sources complete. |

Output: `combined -> [1a, 2b]` — the recomposition happens when each source
advances; the exact sequence is a scheduling detail, the shape is not.

## 2. `zipped(): List<String>`

| Fragment | Type | Meaning |
|---|---|---|
| `flowOf(1,2,3).zip(flowOf("a","b")) { … }` | `Flow<String>` | Pairs elements by index; stops at the shorter source. |

Output: `zipped -> [1a, 2b]` — the third number is dropped.

## 3. `merged(): List<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `merge(flowOf(1,2), flowOf(3,4))` | `Flow<Int>` | Interleaves two flows into one; values are the concatenation in arrival order. |

Output: `merged -> [1, 2, 3, 4]` (sorted in `main` because arrival order is a
scheduling detail).

## 4. `expandMerge(xs)`

| Fragment | Type | Meaning |
|---|---|---|
| `.flatMapMerge { n -> flow { emit(n); emit(n * 10) } }` | `Flow<Int>` | All inner flows run **concurrently**; emissions interleave. |

Output: `expandMerge -> [1, 2, 10, 20]` (sorted; concurrent).

## 5. `expandConcat(xs)`

| Fragment | Type | Meaning |
|---|---|---|
| `.flatMapConcat { n -> flowOf(n, n * 10) }` | `Flow<Int>` | Inner flows run **one after another**, in source order. |

Output: `expandConcat -> [1, 10, 2, 20]` — order preserved.

## 6. `debounced(xs)`

| Fragment | Type | Meaning |
|---|---|---|
| `.debounce(50)` | `Flow<Int>` | Emits a value only if 50 ms pass without a newer one; on completion the pending value flushes. |

Output: `debounced -> [3]`.

## 7. `sampled(xs)`

| Fragment | Type | Meaning |
|---|---|---|
| `.sample(50)` | `Flow<Int>` | Emits at most one value per 50 ms window; if no window ticks before completion, nothing is emitted. |

Output: `sampled -> []` — the finite source finished inside one window.

## `main()`

Each function is collected in `runBlocking`; `merged` and `expandMerge` are
sorted before printing because their emission order is not part of the
contract.

## Observed output (`./gradlew run07`)

```text
combined -> [1a, 2b]
zipped -> [1a, 2b]
merged -> [1, 2, 3, 4]
expandMerge -> [1, 2, 10, 20]
expandConcat -> [1, 10, 2, 20]
debounced -> [3]
sampled -> []
```

## The laws this lesson pins

- `combine` is for independent state (values of both matter); `zip` is for
  lockstep pairs; `merge` is for one stream of events.
- `flatMapMerge` trades order for concurrency; `flatMapConcat` trades
  concurrency for order.
- `debounce` and `sample` are `FlowPreview`: their timing semantics are the
  point, and a finite source may emit nothing.
