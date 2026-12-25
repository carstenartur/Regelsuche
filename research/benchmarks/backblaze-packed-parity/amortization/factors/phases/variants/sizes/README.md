# Shard Size and Reuse Across Three JDKs

Does a larger shard amortize the cost of a new packed parity plan in fewer
calls? Does a populated product cache change that answer? This is a separate
mixed-size replication of the [4 KiB study](../README.md). No production
switches or changes to the codec are needed.

## Design

- Backblaze [JavaReedSolomon](https://github.com/Backblaze/JavaReedSolomon/tree/d3c481dc69471e0c47ff6f67f33d53bde941675e),
  17 data and 3 parity shards. The default is its standard Java coding loop.
  One call reads 17 × K KiB and writes 3 × K KiB of parity for K KiB per shard.
  The input is already split. There is no network, disk or recovery in the timing.
- The [same ablations](../README.md#interventions) run in separate class paths.
  `old` is the original packed plan, `counts` reuses counters, `scratch` reuses
  one buffer and `cache` memoizes products. The last three isolate one change
  each. Both `cold` and `all` use all three changes. Only `cold` empties the
  product cache outside the timer before every series. The CPU and JVM remain
  warm. The coefficients repeat. A hit may reuse products from earlier series.
- All packed variants start **each** series without a plan. The first call
  constructs one. Codec objects and buffers already exist. Each call changes
  one byte in the first input shard. After timing, check the last result with
  Backblaze and undo the changes. All shots including warmup are checked.
  The separate [recovery check](RecoveryCheck.java) tests all 1,140 triples
  of known missing shards on one seeded 4 KiB example per JDK.
- JMH 1.37 single shot, one worker. Seven independent launches per JDK and
  variant, 147 forked JVMs in sequence. Rotate variant and JDK order in
  [run.sh](run.sh). Within each launch, rotate 40 size and length combinations
  using [SizeGrid.java](SizeGrid.java). Six complete warmup sweeps and eight
  measured sweeps. Same schedule and input seed for the matched launch block.
  A sweep visits every combination once. No shots discarded.
- Linux x86-64 shared VM reporting Xeon Platinum 8573C, affinity 7,8, G1,
  fixed 768 MiB heap and two active processors. JDK 25.0.5.1+2-LTS (Temurin),
  27.0.1.1+4-22 and 28-ea+29-2360. All benchmark bytecode targets Java 25.
  This compares these builds on this host. JDK 28 is early access.

## Reading the Data

[25](data/25.csv.gz), [27](data/27.csv.gz) and [28 EA](data/28.csv.gz)
retain all 47,040 individual measured series, including zero-based iteration
numbers after 240 warmups. The JMH aggregate across different workloads has
no useful interpretation. The collector checks the timing vector against
its mean and the allocation ledger against the expected schedule.
Worker-thread allocated bytes bracket the timer, excluding resets and
verification. They may include harness overhead. They are cumulative
allocations, not retained heap, RSS or cache size.

[Cells](data/cells.csv) reports the median and quartiles of seven JVM
medians in microseconds per series. Each JVM median covers eight shots.
Bytes use the same two-stage median. Ratios are medians of paired
time ratios, with values below one favoring the variant. A win is strictly
faster within a launch block. There are no independent replicates within
a single JVM for inference.

[Crossings](data/crossings.csv) reports the first **tested** length with
at least four wins against default there and at all larger tested lengths
for that size. The last tested length alone can qualify. No interpolation
or extrapolation. At 1 KiB the grid jumps from 1 to 4, so a first win at
4 leaves 2 and 3 open. The 95% percentile ranges use 20,000 paired
bootstrap resamples of seven complete launch blocks with replacement
(seed 411). Unresolved draws stay at positive infinity. With only seven
blocks these ranges describe sensitivity, not a guarantee or a test of
differences between Java versions.

## Reproduction

Use a full Git checkout containing the baseline objects referenced in
[variants.py](../variants.py), the pinned clean Backblaze checkout and
the JARs in [the manifest](../../jars.sha256). Export J25, J27, J28, BB
and LIB as absolute paths and set CPUS to an available CPU pair.
Run from this directory. Python 3 with NumPy 2.3.5 and pandas 2.2.3 was used.

```bash
work=$(mktemp -d)
bash ../../longrun/prepare.sh "$BB" "$LIB" "$work/build"
bash ../build.sh "$work/build" "$LIB"
for home in "$J25" "$J27" "$J28"; do
  "$home/bin/java" -cp "$work/build/classes" RecoveryCheck.java
done
bash run.sh "$work/build" "$LIB" "$work/raw"
python3 collect.py "$work/raw" "$work/data"
python3 analyse.py "$work/data"
```

For analysis alone, run `python3 analyse.py data` on the checked-in records.

## Results

First qualifying call counts in the order **original / combined empty /
combined warm**. Each column gives KiB per shard.

| JDK | 1 | 4 | 16 | 64 |
|---|---|---|---|---|
| 25 | 192 / 80 / 8 | 32 / 24 / 2 | 7 / 5 / 1 | 2 / 2 / 1 |
| 27 | 192 / 80 / 4 | 28 / 24 / 1 | 8 / 6 / 1 | 2 / 2 / 1 |
| 28 EA | 256 / 96 / 4 | 48 / 24 / 1 | 12 / 6 / 1 | 3 / 2 / 1 |

At 4 KiB, the previous dedicated JDK 25 run found 40 / 28 / 1.
Here the mixed workload gives 32 / 24 / 2. At one call the warm combined
plan wins only 2/7 pairs and at two calls it wins 6/7. Its bootstrap range
is 1–2. The two setups differ in workload mix, run order and replication.
This comparison does not isolate a cause. On 28 EA the original plan at
1 and 4 KiB has no qualifying length in about 35% of bootstrap draws.

Hold cumulative input at 1,088 KiB (17 data shards × 64 KiB, reusing
buffers). At 64 × 1, 16 × 4, 4 × 16 and 1 × 64 KiB across the three JDKs,
the warm combination takes 39.6–49.8% of default time, winning 7/7 in all
12 cells. The empty combination takes 106.6–136.5%. Product caching alone
also gives 37.4–48.5% with repeated coefficients. The combination is not
always fastest. At 16 × 4 KiB on JDK 25 the cache alone allocates more
than the warm combination. The latter allocates 11,296 bytes against
76,296 empty, 346,416 original and 512 default. Lower allocation relative
to the original packed plan does not imply less allocation than Backblaze.
