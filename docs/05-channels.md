# 05 — Channels: communication with an explicit capacity

File: `src/main/kotlin/catalog/05-channels.kt` · Task: `./gradlew run05`.

## What the file denotes

A `Channel<T>` is a queue with suspension on both ends: `send` suspends when the
buffer is full, `receive` when it is empty. The **capacity chosen at creation**
is the backpressure policy. Unlike `Flow`, a channel is a hot, imperative
rendezvous — it exists whether or not anybody collects.

## 1. `capacities(): List<Channel<Int>>`

| Fragment | Type | Meaning |
|---|---|---|
| `Channel(Channel.RENDEZVOUS)` | `Channel<Int>` | Capacity 0: every `send` waits for a matching `receive`. |
| `Channel(Channel.BUFFERED)` | `Channel<Int>` | A small default buffer (64 here); decouples both ends. |
| `Channel(Channel.CONFLATED)` | `Channel<Int>` | Capacity 1 that keeps only the newest value. |
| `Channel(Channel.UNLIMITED)` | `Channel<Int>` | Unbounded buffer; memory is the only limit. |
| `.onEach { it.close() }` | `List<Channel<Int>>` | Closes each channel so the demo leaves nothing open. |

Output: `capacities -> [BufferedChannel, BufferedChannel,
ConflatedBufferedChannel, BufferedChannel]` — the runtime classes of the four
channels (the rendezvous one is a zero-capacity buffered channel).

## 2. `produced(): List<Int>`

| Fragment | Type | Meaning |
|---|---|---|
| `produce { repeat(3) { send(it) } }` | `ReceiveChannel<Int>` | Starts a producer coroutine that closes the channel when the block ends. |
| `ch.consumeEach { add(it) }` | `Unit` | Consumes until the channel is closed. |
| `buildList { … }` | `List<Int>` | Collects the received values. |

Output: `produced -> [0, 1, 2]`.

## 3. `sentAndReceived(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `Channel<Int>(1)` | `Channel<Int>` | Capacity 1. |
| `launch { ch.send(1); ch.close() }` | `Job` | Sends one value, then closes. |
| `ch.receive()` | `Int` | Takes the value; the close ends the channel. |

Output: `sentAndReceived -> 1`.

## 4. `closedWithCause(): String`

| Fragment | Type | Meaning |
|---|---|---|
| `ch.close(IllegalStateException("boom"))` | `Boolean` | Closing with a cause fails the channel. |
| `ch.receive()` | `Int` | Throws the close cause. |
| `catch (e: IllegalStateException)` | `String` | The receiver observes the failure. |

Output: `closedWithCause -> boom`.

## 5. `firstOf(a, b): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `select { … }` | `Int` | Waits for the first clause that can complete; the other clauses are dropped. |
| `a.onReceive { it }` | `SelectClause1<Int>` | The clause: "if `a` has an element, this is the result". |
| `b.onReceive { it }` | `SelectClause1<Int>` | The competing clause. |

Output: `firstOf -> 1` (the fast producer's value; the slow one is cancelled by
`main`).

## 6. `fanOut(): Int`

| Fragment | Type | Meaning |
|---|---|---|
| `Channel<Int>(Channel.UNLIMITED)` | `Channel<Int>` | Room for all four sends without suspending. |
| `repeat(4) { ch.send(it) }` + `ch.close()` | `Unit` | Fill and close. |
| `val a = async { ch.receive() }` | `Deferred<Int>` | One consumer. |
| `val b = async { ch.receive() }` | `Deferred<Int>` | A second consumer: the elements are split, not broadcast. |
| `a.await() + b.await()` | `Int` | The two values the consumers happened to get (0 and 1). |

Output: `fanOut -> 1`. Fan-out splits work; fan-in would be many producers, one
consumer.

## `main()`

`runBlocking` hosts the examples. `firstOf` gets two live producers; the slow
one is cancelled after the select so the scope can end.

## Observed output (`./gradlew run05`)

```text
capacities -> [BufferedChannel, BufferedChannel, ConflatedBufferedChannel, BufferedChannel]
produced -> [0, 1, 2]
sentAndReceived -> 1
closedWithCause -> boom
firstOf -> 1
fanOut -> 1
```

## The laws this lesson pins

- The capacity is the backpressure decision; `UNLIMITED` is a memory risk, not
  a convenience.
- A closed channel is a signal, and a close cause is a failure the receiver
  sees at `receive`.
- `select` consumes from exactly one clause; unused producers must be
  cancelled by the owner.
- A channel is hot and imperative; when the shape is a stream, use `Flow`.
