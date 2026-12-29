# Optimizing Reed–Solomon Encoding in Java

**One lookup can supply three parity bytes.** Regelsuche’s packed table cut the median time per encode from 69.33 to 29.19 µs in a 4 KiB-per-shard test on JDK 25. We then asked a different question. Does searching for shorter XOR expressions help? For building this table, direct construction won. For generated Java code, the answer depends on what the processor actually executes.

[Review the six parity files](https://github.com/carstenartur/Regelsuche/commit/a3f135318ee3ee12f83201ff1956c9d55f68f5db) · [Inspect the JMH experiment](amortization/factors/phases/variants/direct/README.md) · [Check the numbers](amortization/factors/phases/variants/direct/data/summary.csv)

## What One Call Does

Imagine splitting a file into 17 equal pieces, or *shards*. Reed–Solomon encoding adds three more shards so that any 17 of the 20 suffice to reconstruct the data. At 4 KiB per shard, one call reads 68 KiB of input and produces 12 KiB of parity. We measure encoding in memory. Storage, network traffic and recovery are outside the timer.

Our reference is the default Java coding loop in [Backblaze’s open-source library](https://github.com/Backblaze/JavaReedSolomon/tree/d3c481dc69471e0c47ff6f67f33d53bde941675e). We use its coefficients and multiplication table. These experiments run in Regelsuche and describe this particular workload, independently of any deployed storage service.

## How Three Lookups Become One

At a given byte position, each input contributes one byte to each parity shard. The multiplication table tells us the contribution for a coefficient and an input byte. Java’s `^` combines contributions bit by bit. Here is a simplified reference calculation for one position, with separate input and output arrays.

```java
for (int p = 0; p < 3; p++) {
    int sum = 0;
    for (int i = 0; i < 17; i++) {
        int x = data[i][pos] & 255;
        int coefficient = matrix[p][i] & 255;
        sum ^= table[coefficient][x] & 255;
    }
    parity[p][pos] = (byte) sum;
}
```

The coefficients stay fixed while the input changes. For each input shard and each possible byte, pack the three contributions into bits 0–7, 8–15 and 16–23 of one Java `int`. XOR never carries between bits, so those three bytes stay independent.

```java
int sums = 0;
for (int i = 0; i < 17; i++) {
    sums ^= products[i][data[i][pos] & 255];
}
for (int p = 0; p < 3; p++) {
    parity[p][pos] = (byte) (sums >>> (8 * p));
}
```

This reduces the contribution lookups per position from 51 to 17. The [actual loop](../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/PackedParityPlan.java) works on blocks of 512 positions. The 17 × 256 integer entries take 17 KiB of payload before sharing. Each active call uses a 2 KiB scratch array. Array headers, source snapshots and the shared cache add to that footprint.

## Where the Packing Idea Came From

In November, Regelsuche [represented the loop as a table lookup followed by XOR](https://github.com/carstenartur/Regelsuche/commit/eec1196d9cb7b84346254b04bab3de164308bc3f). That makes a useful pattern visible. For a fixed input shard, all three outputs use the same byte as their index. Only the table rows differ. Why fetch the answers separately if we can store them side by side?

On December 7, [the first parity implementation](https://github.com/carstenartur/Regelsuche/blob/0d21dcece20cf79b7c27fe6f8feb57d4423aba77/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/PackedParityPlan.java#L42-L62) already placed each contribution at `8 * out` bits. It packed the results for the eight single-bit inputs **before** calling `SharedByteXor.compile`. The layout was a design choice in [PR #1530](https://github.com/carstenartur/Regelsuche/pull/1530). The [general layout checker](https://github.com/carstenartur/Regelsuche/commit/ffcbf6fb01375bd98c8d815a9ffe8790628d824d) followed on December 10. It checks that extracting each byte after a word XOR gives the same answer as XORing the bytes separately.

**Can we rediscover that layout from source?** A [later experiment](discovery/README.md) reads the unchanged Java loops and searches a restricted family of shifts and operators. It recovers offsets 0, 8 and 16 for three outputs across all six table loop orders. This is a new experiment, separate from the original encoder and from the timings below.

## What the Search Actually Finds

[SharedByteXor.discover](../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/SharedByteXor.java) is the search step inside the optional Regelsuche builder today. For each input shard it expresses the 24 output bits as XORs of input bits. It repeatedly selects a pair that appears together most often and replaces it with a shared result. For example, `a ^ b ^ c` and `a ^ b ^ d` can both use `t = a ^ b`. That saves one XOR across the two expressions.

Across all 17 shards the [modelled count](amortization/factors/phases/variants/direct/data/circuit.csv) fell from 1,184 to 569 two-input XORs. But the builder then evaluates the expressions for every possible byte and stores only the answers. **The encoding loop never sees the shorter expressions.** Direct packing reads the same answers straight from the source table. That is why the [SDK](../../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/iteration/TableXorReductionSdk.java) defaults to direct packing and keeps search optional.

## Where the Time Goes

![Ready plans took 29.19 µs for direct packing and 29.37 µs for search, versus 69.33 µs for the default loop.](ready.svg)

With a plan ready, either builder saves about 40 µs per call here. To decide whether to prepare a plan, time a whole batch including setup. In the mixed JMH study with an empty product cache, direct setup took **37.6 µs** and search took **1,038.5 µs**. Median worker-thread allocations during setup were 26,776 and 73,280 bytes respectively. These count allocated bytes, including temporary objects.

![Direct packing first won a majority at two calls. Search first won a majority at 24 calls.](batches.svg)

Read down a column to compare the same batch size. At 16 calls direct packing won all seven comparisons against the default. Search lost all seven. At 24 calls search won five. We report the first tested size with a majority there and at every larger tested size. The [bootstrap ranges](amortization/factors/phases/variants/direct/data/crossings.csv) were 1–4 and 24–32 calls respectively. For your own service, count how often you can reuse a plan before its coefficients change.

Both figures use the same [JMH 1.37 study](amortization/factors/phases/variants/direct/README.md) on Temurin 25.0.5.1, one worker on a shared Intel Xeon Platinum 8573C VM. Each launch block pairs separate JVMs using matching inputs. The builders are isolated research variants. The chart compares table builders only. Generated Vector API code executes the operations directly and has [a separate cost model](amortization/factors/phases/variants/execution/payback/README.md).

## When Does Sharing Help?

A generated encoder can execute the XOR expressions on every call. Now a shared intermediate can save work every time. To isolate that effect, compare the last two columns within a row of this [separate JMH experiment](amortization/factors/phases/variants/execution/README.md#results). Each value is the median elapsed time in µs for one encode at 4 KiB per shard, after setup. Lower is faster.

| JDK | Backblaze default | Directly built packed table | Vector API, independent expressions | Vector API, shared expressions |
|---|---:|---:|---:|---:|
| 25 | 74.4 | **51.9** | 92.1 | 90.8 |
| 27 | 72.6 | **46.6** | 89.4 | 85.8 |
| 28 EA | 71.7 | 50.5 | 31.3 | **27.6** |

On JDK 25 and 27, the packed table led this comparison. On JDK 28 EA, even the independent vector code beat the table. Sharing then reduced the vector time from 31.3 to 27.6 µs. Only that last difference compares the two expression choices. The generated classes assume a fixed matrix and disjoint buffers, while the packed adapter checks its inputs. To decide whether to generate a class, [include compilation and warmup](amortization/factors/phases/variants/execution/payback/README.md).

## Can the Search Beat the Packed Encoder?

A [follow-up JMH search](discovery/tune/README.md) generated 20 implementations. On a Xeon 6975P-C running JDK 25, three new JVM pairs confirmed a median paired speedup of **4.27×** over the existing packed adapter at 4 KiB per shard. The winner combines inputs with equal coefficients and uses two small vector lookups per group. It came from a different generator than the bit equations above. A fresh JVM on the separate JDK 21 host favored Packed for short jobs. The linked report separates startup and steady-state results.

In a [follow-up on JDK 27 and 28 EA](discovery/tune/lifetime/field/README.md), each JDK contributed five matched sets of three fresh JVMs at 4 KiB per shard. The original loop led eight of ten comparisons after 256 calls. Packed led all ten after 4,096 calls. Compact led all ten after 32,768 calls. These checkpoints came from the same runs. The [complete traces](discovery/tune/lifetime/field/fresh.csv) include adapter creation and first use. Measure the expected batch length on the target hardware before choosing an encoder.

## Check the Result

The study checks all 4,352 packed words against a separate implementation and compares parity with Backblaze after timing. The [tests](../../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/iteration/PackedParityPlanTest.java) also cover altered tables, partial blocks, overlapping buffers and concurrent calls. To try the current implementation from the Regelsuche root with JDK 25 and Git, use a fresh temporary directory.

```sh
work=$(mktemp -d)
git clone https://github.com/Backblaze/JavaReedSolomon.git "$work/codec"
git -C "$work/codec" checkout --detach d3c481dc69471e0c47ff6f67f33d53bde941675e
java research/benchmarks/backblaze-packed-parity/RunQualification.java \
  . "$work/codec" "$work/results"
```

This runs the [full parity, recovery and throughput checks](README.md). To repeat the historical builder comparison, follow the [JMH recipe](amortization/factors/phases/variants/direct/README.md#reproduce) with a full Git checkout. Run `python3 research/benchmarks/backblaze-packed-parity/figures.py` to redraw both charts from the recorded CSV.
