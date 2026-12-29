# How Long Must a Compact Encoder Live?

The [earlier search](../README.md) selected CompactPREFERRED from 20 generated schedules. We fixed that choice before running either JDK here. The comparison uses the unmodified upstream codec with two interchangeable loops, [Packed](../../../PackedCodingLoop.java) and the [guarded](../Guarded.java) generated candidate. All checks use the same 17+3 geometry. Input bytes change on each call. There is no storage I/O.

## What the Generator Found

The source reader and layout search recover disjoint shifts 0, 8 and 16 for three independent output bytes. The emitter also reads the actual coefficient matrix through [Extract](../Extract.java). These are its first four columns.

| Parity row | A | B | C | D |
|---|---:|---:|---:|---:|
| 1 | 148 | 148 | 115 | 115 |
| 2 | 215 | 48 | 215 | 48 |
| 3 | 164 | 67 | 67 | 164 |

For the first two columns of row one, multiplication by 148 preserves XOR. With unsigned byte indices, these expressions agree for all 65,536 pairs.

```java
byte[] t = Galois.MULTIPLICATION_TABLE[148];
int separate = (t[a] ^ t[b]) & 255;
int grouped = t[a ^ b] & 255;
```

[TwoBytes.java](TwoBytes.java) checks the scalar and vector versions. Compact groups equal factors within each row, then splits an index into two four-bit indices. Across the three rows there are 27 terms. Packed instead combines contributions across rows in one 32-bit word per input and value. The search uses explicit rules in [emit.py](../emit.py). It selects a schedule, including loop order and vector width. A ratio between the two encoders measures the whole change.

## Measurement Boundaries

* Single-threaded JMH 1.37, shared AMD EPYC 9V74 Linux VM, 384 MiB fixed heap, two active processors, 64 byte lanes. OpenJDK 27.0.1.1+4-22 and 28 EA+29-2360. Compare within each JDK. We generated identical sources for both. The audit passed 4,352 isolated values, 1,140 triple-loss cases on a seeded input and a matrix-change fallback on each JDK.
* [Earlier independent batches](data/initial.csv) include adapter creation, first use and encoding. One fresh fork per size, seed and implementation, no warm-up. The ready measurements in the same file use five warm-up and six measurement periods of 400 ms. See [the runner](initial.sh) for separate seeds. The older data supply an independent check at four points for 4 KiB.
* [Warm size sweep](data/warm.csv) uses the same warm protocol in three more forks per cell with the JMH GC profiler. Each value below is a median of three fork means. Allocation includes harness activity. Reusable buffers, codec construction and parity verification are outside the timed method.
* [Lifetime](Lifetime.java) uses one single-shot operation per JVM, no warm-up and no profilers. We time from adapter creation to the end of 128 MiB per input shard (2,176 MiB total input). Source generation, javac, JVM launch and codec construction are outside. We timestamp call one and every subsequent whole MiB per shard, keeping all samples in memory. A paired trace compares separate JVMs using the same input seed. Execution order alternates by seed. The last timestamp falls within the JMH operation. Each benchmark checks parity against Backblaze at teardown.

## Warm Calls and Break-Even Checkpoints

The first two numbers per row are microseconds per ready call. The next two are JMH GC profiler bytes allocated per operation. The checkpoint column is the median of five paired outcomes, counting an unfinished run after every observed crossing. No interpolation. See [all five outcomes](data/summary.csv).

| JDK | KiB per shard | Packed µs | Compact µs | Packed B/op | Compact B/op | Median calls | Leads at end | Step in calls |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 27 | 1 | 10.00 | 2.63 | 24.27 | 24.07 | 67,584 | 5/5 | 1,024 |
| 27 | 4 | 36.73 | 8.11 | 25.00 | 24.22 | 14,336 | 5/5 | 256 |
| 27 | 16 | 158.40 | 33.65 | 28.25 | 24.92 | 4,352 | 5/5 | 64 |
| 27 | 64 | 631.66 | 165.56 | 41.24 | 28.49 | 1,632 | 3/5 | 16 |
| 28 EA | 1 | 10.45 | 2.30 | 24.29 | 24.06 | 49,152 | 5/5 | 1,024 |
| 28 EA | 4 | 39.18 | 7.52 | 25.09 | 24.21 | 16,640 | 5/5 | 256 |
| 28 EA | 16 | 154.47 | 31.33 | 28.20 | 24.85 | 3,776 | 5/5 | 64 |
| 28 EA | 64 | 655.59 | 120.66 | 41.91 | 27.20 | 1,744 | 4/5 | 16 |

![Observed crossings by shard size](compact-sizes.png)

A lasting lead begins at the first positive cumulative difference (Packed minus Compact) that stays positive through the last observed checkpoint. It can only be recognized retrospectively. For 4 KiB, the five crossings span 9,984–26,624 calls on 27 and 14,336–20,480 on 28 EA. In the 64 KiB row each run ends at 2,048 calls. Three of the ten pairs across the JDKs still favored Packed. A blank seed cell means no lead by the end.

The first 256 calls matter. On 28 EA at 4 KiB, the five Compact forks took a median 168 ms for call one and 701 ms through call 256. At 512 the median was 705 ms. Packed took 12, 87 and 104 ms respectively. The time deficit grows after the first call. Treating a single cold call as the entire startup cost would miss this behavior.

![Cumulative time saved over five pairs per JDK](compact-balance.png)

The steep final rise for seed 9004 on 28 EA came from Packed. Its last 256 calls took 202.58 ms versus 1.82 ms for Compact. This single interval increased the balance by about 201 ms. It happened well after that pair's lasting lead at 19,456 calls. Neither fork had instrumentation for assigning the delay to a particular system event.

## Independent Jobs Near the Transition

[36 more fresh forks](data/checks.csv), using [Cold](../Cold.java) without intermediate timestamps. The lengths were chosen after inspecting the early traces. No trajectory seed was reused. These are elapsed medians for three separate pairs per row. A longer job may have a shorter median because it uses different JVMs.

| JDK | Calls | Packed ms | Compact ms | Compact wins |
|---|---:|---:|---:|---:|
| 27 | 12,288 | 673 | 778 | 0/3 |
| 27 | 16,384 | 1,076 | 859 | 2/3 |
| 27 | 20,480 | 1,004 | 808 | 2/3 |
| 28 EA | 12,288 | 739 | 822 | 1/3 |
| 28 EA | 16,384 | 1,036 | 893 | 2/3 |
| 28 EA | 20,480 | 975 | 900 | 2/3 |

At 4,096 calls Packed won every earlier independent pair. At 32,768 Compact won every earlier pair. In between, even 20,480 calls did not guarantee a win. Benchmark the job length that matters to the application. No automatic dispatch or SDK default changes here.

## What Happens on First Use?

In three additional [JMH trials](SetupCost.java) per JDK with warmed classes, rebuilding the low and high tables on an existing adapter (including clearing the low references) took median fork means of **2.92 µs on 27 and 2.30 µs on 28 EA**, with about 8,448 allocated bytes per rebuild on each. [Iterations](data/tables.csv). The 24 distinct factors require 24 × 2 × 64 = 3,072 bytes of vector payload at this width, plus references and object overhead. The adapter also keeps the SDK plan for validation and tails. A warm table rebuild excludes creating that plan and initializing classes.

The separate [worker allocation probe](Allocations.java) measures the current thread only. In each of three fresh processes per encoder and JDK, the cold interval includes adapter creation and the first encode. After 32,768 additional calls we sampled the next 8,192. [Exact byte deltas](data/alloc.csv).

| JDK | First Packed, median bytes | First Compact, median bytes | Warm bytes per call, both |
|---|---:|---:|---:|
| 27 | 294,888 | 8,831,560 | 24 |
| 28 EA | 294,456 | 11,915,536 | 24 |

First use allocates far more than the payload. This measures allocation traffic, not retained heap. The JMH GC profiler also observes framework activity, including iteration teardown, which can add more bytes per operation when the loop executes fewer calls per interval.

### Compiler Events

Three extra JFR runs per JDK repeat the entire 4 KiB trajectory. In all six, HotSpot finished level 4 compilation of CompactPREFERRED.run during calls 2–256. The remaining warm-up of the wrapper and library methods may continue much longer. A second set of diagnostic forks emits an event for each of the first 512 calls. We use completion time, not compilation start, to assign a compiler event to an interval. An OSR compilation allows entry into compiled code inside an active loop. A normal compilation produces an entry point for future invocations. Both can occur for the same method.

| JDK | Seed | Level 4 OSR, call | Level 4 normal entry, call | Median µs, calls 2–33 | Median µs, calls 481–512 |
|---|---:|---:|---:|---:|---:|
| 27 | 9201 | 82 | 128 | 7,957.78 | 8.67 |
| 27 | 9202 | 99 | 106 | 1,648.94 | 13.38 |
| 27 | 9203 | 93 | 100 | 1,199.01 | 12.66 |
| 28 EA | 9201 | 72 | 78 | 2,283.60 | 12.64 |
| 28 EA | 9202 | 94 | 101 | 8,056.50 | 8.66 |
| 28 EA | 9203 | 93 | 212 | 5,632.35 | 12.47 |

![First 512 calls and level 4 compilation events](compact-jit.png)

No JFR deoptimizations of the three tracked classes appeared in these twelve diagnostic recordings. Event timing shows compilation alongside a large change in per-call time. It cannot assign the whole startup cost to compilation. Diagnostic runs include additional work and never enter the speed or crossing estimates.

## Run It Again

Use Linux, Bash, Python 3, Matplotlib, NumPy, Git and both JDKs. Follow the [parent instructions](../README.md#reproduce) to obtain the pinned codec and four JMH jars. Use an empty working location outside the checkout. The runner verifies the input hashes before building the encoder sources.

```bash
here=research/benchmarks/backblaze-packed-parity/discovery/tune/lifetime
bash "$here/reproduce.sh" "$CODEC" "$LIB" "$JDK27" "$JDK28" "$work/lifetimes"
# Optional earlier, separate comparison with Backblaze and fixed batch lengths
bash "$here/initial.sh" "$CODEC" "$LIB" "$work/original" "$JDK27" "$JDK28"
for v in 27 28; do
    "$work/lifetimes/j$v/bin/java" --add-modules jdk.incubator.vector \
        -cp "$work/lifetimes/v78/$v/classes" "$here/TwoBytes.java"
done
```

To audit the published numbers without rerunning Java, change into this directory. Use Python without -O so validation assertions run.

```bash
python3 analyze.py
python3 diagnostics.py
python3 check.py
python3 charts.py
python3 zoom.py
```

The [JDK 27](data/traces27.csv) and [JDK 28 EA](data/traces28.csv) files hold the outer JMH score in microseconds followed by cumulative nanoseconds. The [event export](data/events.csv) and [zoom compiler events](data/compiler.csv) include only CompactPREFERRED, Guarded and ReedSolomon. Times are relative to the first recorded interval. A through_call of -1 indicates an event ending outside the measured intervals. Extraction verifies JFR compilation IDs against installed methods in HotSpot XML. The [individual call data](data/zoom.csv) retain starts and ends. The runner leaves raw logs, recordings and JSON in the output directory. We exclude JVM metadata, host paths and full recordings from the review diff.
