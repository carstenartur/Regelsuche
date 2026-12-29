# Selecting a Generated Encoder With JMH

The [earlier search](../README.md) recovered the byte layout. This follow-up asks which implementation of the same computation to use. It specializes a **fixed 17+3 matrix**, with one worker and disjoint, stable buffers. The candidate generator uses the [unchanged upstream Java source](https://github.com/Backblaze/JavaReedSolomon/tree/d3c481dc69471e0c47ff6f67f33d53bde941675e) and Regelsuche’s verified shifts. The baseline is the existing [PackedCodingLoop](../../PackedCodingLoop.java), including its validation, product cache and scratch buffer. The original Backblaze default serves as a second reference in the screen.

[Follow-up on JDK 27 and 28 EA](lifetime/README.md) measures first use, allocation, compilation and the time to recover startup costs at four shard sizes.

## What the Generator Can Choose

[Extract.java](Extract.java) reads the original loop using the javac tree API, reruns the layout search and captures the actual coefficient rows via the stock codec. [emit.py](emit.py) then writes 20 Java implementations. The search space is explicit. JMH chooses among the generated programs. It does not invent the transformation rules.

| Family | Variants | Decisions |
|---|---:|---|
| WordRows | 4 | Position first or input first inside blocks of 128, 512 or 2,048 positions |
| WordFlat | 2 | Flat 4,352-word array, position first or blocks of 512 |
| PairRows | 2 | Two adjacent three-byte answers in a long, position first or blocks of 512 |
| Unroll | 4 | Expand all 17 contributions, combining them in groups of 2, 4, 8 or 17 |
| Plain, Shared, Grouped | 6 | Vector API with 128-bit or preferred width, repeated expressions, common subexpressions or also equal-factor grouping |
| Compact | 2 | Same grouping with a small vector loop over consecutive positions, at either width |

For example, the shared generator computes the low and high nibble indices of a given input vector once and reuses them across the three outputs. In the compact variant, grouping the coefficients also changes loop order. The current generator accepts the pinned geometry with at most two equal coefficients per group.

All variants handle tails. The guarded baseline uses its usual SDK code. Generated adapters retain the SDK plan for checking the source and handling vector or pair tails. They also build their own tables. This costs extra memory. The [research adapter](Guarded.java) checks input ranges, aliases and source consistency, and falls back on a different matrix. It is confined to one worker. These results do not authorize replacing a shared production encoder.

## Why the Compact Loop Is Interesting

For a fixed coefficient, multiplication in this field preserves XOR. For example, the first two coefficients in the first parity row are both 148. Instead of multiplying twice we can first XOR the two bytes. Each of the three rows has eight pairs and one single input. Grouping by coefficient gives **27 groups instead of 51 separate contributions**. These are logical terms, not hardware instructions.

Each transformed byte needs just two 16-entry tables. Split a byte into its low four bits and its high four bits. Because these bits do not overlap, XOR of the two partial products gives the full product. The vector loop selects these products in parallel. In simplified form, for a pair of source vectors and the matching tables:

```java
var input = a.lanewise(XOR, b);
var low = input.and((byte) 15).selectFrom(lowProducts);
var high = input.lanewise(LSHR, 4).and((byte) 15).selectFrom(highProducts);
var contribution = low.lanewise(XOR, high);
```

The compact generator loops over the groups and puts consecutive byte positions in the inner loop. The expanded versions emit the whole expression graph. Short screening runs are sensitive to compilation time, especially for large generated methods. The final choice only establishes a comparison with the baseline, not optimality across all candidates.

## Experimental Protocol

1. **Check.** Verify all 17 upstream source blobs. Compile the generated classes, baseline and original. Compare whole buffers, including untouched bytes, for 19 lengths from 0 to 65,536 at offsets 0 and 5. All 22 implementations must pass 38 cases each. The JMH harness rechecks parity after every iteration.
2. **Screen.** For each implementation use one new JVM and a 4 KiB shard, seed 1785. Four 250 ms warmups and four 250 ms measurements per JVM. Freeze the generated candidate with the lowest average time. No holdout data enter the ranking.
3. **Select by reuse.** In three new pairs per workload (seeds 3801–3803, alternating order), compare the challenger with Packed. Use four 220 ms warmups and five 220 ms measurements. Zero denotes **one ready encode**. Positive counts denote **whole batches** with a fresh adapter inside the timer. The codec, JVM and shared product cache are already warm. One input byte changes on each call. Select the challenger for a tested workload only if it wins all three pairs and its median paired time ratio is below 0.95. Otherwise keep Packed. The threshold is a decision rule, not a significance test.
4. **Probe sizes.** Keep the same candidate for 1 and 64 KiB. Two new pairs per size with four 250 ms warmups and four 250 ms measurements. These are exploratory.
5. **Confirm locally.** Keep the candidate frozen and run five additional independent JVM pairs with 5 × 500 ms warmup and 6 × 500 ms measurement, seeds 5801–5805. [Audit.java](Audit.java) tests 17 × 256 isolated input values, all 1,140 triples of missing shards on one seeded data set and fallback after a matrix change.
6. **Test startup locally.** A separate [single-shot benchmark](Cold.java) runs exactly one batch per JVM, no warmup. Codec construction and input generation precede timing. The first adapter construction, first parity call, vector initialization and subsequent JIT activity during the batch count. Three pairs per size, seeds 6801–6803. Source generation and javac are offline in every experiment. This models shipping precompiled classes. It excludes JVM process creation and the cost of running the tuner.

All times are elapsed, one JMH 1.37 worker, 384 MiB fixed heap, two active processors. Each paired speedup is Packed time divided by challenger time. Take the median of those ratios separately from the two time medians. A JVM contributes one mean, irrespective of how many iterations it ran.

## Results

Two separate searches selected **CompactPREFERRED**. Each JVM reported 64 preferred byte lanes. On the [GitHub runner](https://github.com/carstenartur/Regelsuche/actions/runs/51273580425/job/158384331599), the original Java loop took 67.17 µs in the single-fork screen, Packed took 26.67 µs and the winner took 6.18 µs. The next candidate took 6.31 µs. The small gap between vector candidates was not independently tested. The following comparisons against Packed use only new JVMs after selection.

| Ready encode, 4 KiB per shard | Pairs won | Packed median µs | Compact median µs | Median paired speedup |
|---|---:|---:|---:|---:|
| Intel Xeon 6975P-C, Temurin 25.0.5.1, GitHub Actions | 3/3 | 26.68 | 6.25 | 4.27× |
| AMD EPYC 9V74, Debian OpenJDK 21.0.13, shared VM | 3/3 | 59.30 | 10.37 | 5.59× |
| Same AMD VM, extended confirmation | 5/5 | 61.26 | 13.06 | 4.65× |

The extended pairs ranged from 3.55× to 6.98×. Both hardware and runtime differ between machines. The measurements do not isolate a JDK effect. The compact vector loop won both additional pairs at 1 KiB and at 64 KiB on each machine. The AMD VM was particularly variable. Use the paired observations rather than extrapolating one constant multiplier.

### Fresh Adapter in an Already Warm JVM

The table gives median **total batch time** in µs including adapter construction. The number in parentheses is the count of paired wins for Compact. These measurements include a shared, already primed product cache.

| Calls | JDK 25 Packed | JDK 25 Compact | JDK 21 Packed | JDK 21 Compact |
|---:|---:|---:|---:|---:|
| 1 | 45.50 | 26.25 (3/3) | 104.32 | 82.38 (2/3) |
| 4 | 128.11 | 43.82 (3/3) | 419.88 | 183.61 (3/3) |
| 16 | 449.13 | 117.89 (3/3) | 1,105.62 | 228.29 (3/3) |
| 64 | 1,741.04 | 420.14 (3/3) | 3,629.85 | 755.44 (3/3) |
| 256 | 6,824.96 | 1,595.96 (3/3) | 13,185.72 | 2,575.71 (3/3) |

The selector keeps Packed for one call on the AMD host and chooses Compact from four tested calls onward. The Intel host selects Compact even for a single call in this warm setting.

### First Batch in a Fresh JVM

The [startup sweep](data/cold.csv) and [additional checkpoints](data/refine.csv) use the local AMD host only. Each row represents independent VM starts. The table shows medians of total elapsed **milliseconds** and decisions at these sizes only.

| Calls | Packed ms | Compact ms | Compact wins out of 3 | Conservative choice |
|---:|---:|---:|---:|---|
| 1 | 16.832 | 189.756 | 0 | Packed |
| 256 | 80.254 | 962.784 | 0 | Packed |
| 4096 | 418.311 | 953.954 | 0 | Packed |
| 8192 | 616.329 | 1301.215 | 1 | Packed |
| 16384 | 1421.436 | 2168.153 | 1 | Packed |
| 24576 | 2293.062 | 917.453 | 3 | CompactPREFERRED |
| 32768 | 2832.169 | 1552.953 | 2 | Packed |
| 65536 | 4709.007 | 1731.441 | 3 | CompactPREFERRED |

At 24,576 calls the candidate won all pairs. At 32,768 it won only two, then all three at 65,536. In particular, 24,576 is not a reliable switch point. Cold results vary because each checkpoint comes from fresh JVMs. A short job can spend much longer starting the vector code than it saves in the hot loop. For a service, calibrate on the target machine and measure how often a single JVM and plan are reused.

The first exploratory screen considered 14 generated schedules. Its fastest challenger (PairRows512, 64.50 µs) trailed Packed (61.61 µs) there. We added two compact vector schedules and four scalar expansions, then restarted the screen with all 20 generated schedules. Only after that final screen did we run the holdout tests. [Pilot iterations](data/pilot.csv) are kept separately.

## Reproduce

Run from the root of the repository. The workflow pins [Backblaze](https://github.com/Backblaze/JavaReedSolomon/tree/d3c481dc69471e0c47ff6f67f33d53bde941675e) and checks all 17 source blobs. The scripts need Bash, Git, Python 3, curl, sha256sum and a full JDK with the incubating Vector API. Dependency hashes are checked before compilation.

```bash
work=$(mktemp -d)
git clone https://github.com/Backblaze/JavaReedSolomon.git "$work/codec"
git -C "$work/codec" checkout --detach d3c481dc69471e0c47ff6f67f33d53bde941675e
tune=research/benchmarks/backblaze-packed-parity/discovery/tune
bash "$tune/run.sh" "$work/codec" "$work/run"
bash "$tune/confirm.sh" "$work/run/lib" "$work/run"
bash "$tune/cold.sh" "$work/run/lib" "$work/run"
bash "$tune/cold.sh" "$work/run/lib" "$work/run" refine
python3 "$tune/report.py" "$work/run/raw.csv"
python3 "$tune/report.py" --startup "$work/run/cold.csv" "$work/run/refine.csv"
```

The generated Java sources are in `$work/run/generated`. Select `autotune_parity` when manually starting the CI workflow to run the search and upload the generated sources and JMH JSON files. The extra local checks are separate. To inspect the checked-in iteration values without a benchmark run, use these commands.

```bash
cd research/benchmarks/backblaze-packed-parity/discovery/tune
python3 report.py data/jdk21.csv data/jdk25.csv
python3 report.py --startup data/cold.csv data/refine.csv
```

- [Local iterations](data/jdk21.csv) and [decisions](data/selection21.csv)
- [Hosted iterations](data/jdk25.csv) and [decisions](data/selection25.csv)
- [Extended confirmation](data/confirm.csv)
- [Search and generator revision](https://github.com/carstenartur/Regelsuche/commit/26dc436f2087b5fd2f9be628b6a88a18edeb7331)
