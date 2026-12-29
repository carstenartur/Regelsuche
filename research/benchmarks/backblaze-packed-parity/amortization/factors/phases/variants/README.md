# Which Costs Can a Packed Parity Plan Avoid?

The baseline is [629e0041](https://github.com/carstenartur/Regelsuche/commit/629e0041f6f17f7be327ba4fcf9815b2fe5b3cc1).
This study reuses the [long-run benchmark](../longrun/README.md) and
[Series](../Series.java). Geometry is 17 data plus 3 parity shards at
4 KiB per shard, JDK 25.0.5.1, JMH 1.37, Linux x86-64 on a shared VM.
The question is calls per fresh plan. A warm map cache can outlive a plan.

## Interventions

| ID | Code path |
|---|---|
| default | Backblaze default, no packed plan |
| old | Both original classes from the baseline commit |
| counts | Only reuse a flat pair counter workspace during preparation |
| scratch | Only reuse one 512-int scratch buffer per plan |
| cache | Only memoize verified XOR products, repeated coefficients |
| all | All changes with repeated coefficients after warmup |
| cold | All changes, clear memoized products before every series |

The counter matrix is a flat byte array. A pair occurs at most once per
output equation and there are at most 32 equations. Clear the active
prefix for the next search and grow only when necessary. The workspace
is local to a preparation and created on the first miss.

The scratch slot is an atomic reference. Taking the slot clears it so
concurrent calls can fall back to their own storage. Each block overwrites
the active range before reading it. A completed call can publish its
buffer even if another call already returned a different one. This
retains at most one idle buffer per plan, including the last block's
intermediate data. No thread-local pool or shared mutable working array.

The cache is a bounded, process-local table per loaded class. A key uses
the output count and all eight packed basis words. Coefficient IDs alone
would be insufficient when a mutable multiplication table changes. Up to
four consecutive slots are probed, with replacement at the home slot.
All 256 source values per input are checked on both hits and misses.
Only verified arrays are published. Cache entries can remain until eviction
or class unloading, while live plans continue to hold their product arrays.
This is on-demand reuse. There is no permanent list of Backblaze coefficients.
The cold control resets only the product cache, not CPU caches or the JVM.

## Reproduction

The ablation generator pins the search-based plan and workspace from
fb34e97a, including for the sizes study. The current production SDK
builds directly. Use a checkout containing those historical objects.

Use a checkout containing the baseline Git blobs, J25 and the same pinned
Backblaze checkout and jars as [before](../README.md). A shallow clone
may need the baseline fetched. Set CPUS to an available pair and run
the commands in sequence from this directory. Use a new output directory.

```bash
export J25=/path/to/jdk25 CPUS=7,8
lib=/path/to/jars
out=$(mktemp -d)/experiment
bash ../longrun/prepare.sh /path/to/JavaReedSolomon "$lib" "$out"
bash build.sh "$out" "$lib"
bash verify.sh "$out"
bash grid.sh "$out" "$lib"
bash fixed.sh "$out" "$lib" fixed
bash fixed.sh "$out" "$lib" gc
bash changing.sh "$out" "$lib"
bash footprint.sh "$out" "$lib"
python3 collect.py "$out" "$out/data"
script=$(realpath analyse.py)
(cd "$out/data" && python3 "$script")
```

For archived analysis use a writable copy of data/ and run analyse.py
from that copy with NumPy and pandas. variants.py reconstructs the isolated
changes from Git blobs and current source. Each JVM loads one pair of
classes ahead of the common benchmark classpath. No runtime feature
flags in the core. The first compilation of the study used separate
annotation processor output directories for Grid and Fixed. The build
script compiles the three independent harnesses together. Matching class
files and the combined build were checked separately.

## Estimators and Controls

* One JMH worker per fork, 768 MiB fixed heap, G1, ActiveProcessorCount=2,
  vCPUs 7 and 8. This does not isolate physical cores. The order of treatments
  rotates and reverses across ten matched launch blocks. One block pairs
  separate JVMs using identical input and series-length schedules. Some
  compilation, test and analysis jobs ran on other vCPUs. No conversion to
  CPU cycles, no outlier removal and no hardware generalization.
* Grid uses SingleShotTime, one complete series per invocation. Ten warmup
  sweeps, twelve measured sweeps. Every sweep contains all fourteen lengths
  exactly once. For index i counting from zero including warmup, the grid
  position is (5 × (i mod 14) + floor(i/14) + block) mod 14. The trial
  verifies exactly 308 invocations. The raw JMH mean mixes lengths and
  must not be used as time per length. Use ordered JSON rawData.
* Within each block and length, compare the medians of twelve series for
  each variant against the default. The reported cutoff is the first
  sampled length winning a strict majority of blocks and retaining that
  majority at every larger sampled length. No interpolation. Resample ten
  whole blocks with replacement 20,000 times (seed 411) for descriptive
  percentile intervals, reporting no qualifying point as infinity. This
  is not a continuous crossing, a guarantee or a test of all integers.
* Changing uses the same schedule with 32 rotating triples of real parity
  rows from Backblaze's 17+96 systematic generator. Every timed call still
  uses 17+3. Before each series, both the encoder and the reference checker
  get the same three rows. Only the encoding and checking paths are used.
  The active working set can exceed 256 cached maps. This experiment covers
  one rotation pattern and cannot determine the hit rate of other workloads.
* Fixed uses AverageTime for exactly 28 calls. Five 500 ms warmups and six
  500 ms measured iterations per fork. The average of each fork's six
  iteration scores is the unit of analysis. Resample matched block
  differences 50,000 times with seed 412. Percentage changes are relative
  to the mean of the named comparator. The confidence intervals describe
  this sample, with no adjustment for multiple comparisons.
* Each series resets the adapter outside the timer. The first packed call
  builds a plan inside the timer. Backblaze checks parity and the input is
  restored in teardown. Cached preparation still copies source data and
  verifies the entire selected byte map. A warm hit excludes the earlier
  calculation that filled the cache. Use cold for that initial workload.
* Separate GC profiler runs use three forks per treatment, five warmup and
  six measured iterations of 300 ms. gc.alloc.rate.norm is bytes allocated
  per complete 28-call series and can include measurement overhead. It is
  not live memory. The footprint agent traverses objects reachable from
  the SDK plan and map cache after one 28-call series, counting shared
  objects once by identity. This excludes the codec, input buffers, JVM
  metadata and temporary objects. A separate fill with random coefficient
  matrices measures the full bounded cache alone. It is not process RSS.
* The compressed JSON files retain the iteration scores with launch block
  added and the executable path removed. grid.csv and changing-grid.csv
  contain per-block median milliseconds, curves files the number of wins
  and median paired savings. times.csv records mean gains in milliseconds
  against default and old. Positive gains indicate shorter elapsed time.

## Timing and Break-Even Results

Times below are the independent AverageTime run at 28 calls. Cutoffs are
from the SingleShotTime grid. They are different estimators. For example,
the empty-cache variant beat Backblaze at 28 calls in six grid blocks but
in all ten longer AverageTime blocks. The grid is more sensitive to individual
executions. Do not select a single best fork or combine these two samples.

| Variant | Mean ms | Saved vs old | Saved vs Backblaze | First persistent majority | 95% grid interval |
|---|---:|---:|---:|---:|---:|
| Backblaze | 2.415 | 22.3% | — | — | — |
| Old | 3.107 | — | −28.7% | 40 | 32–64 |
| Counters | 1.981 | 36.3% | 18.0% | 32 | 24–64 |
| Scratch | 2.585 | 16.8% | −7.1% | 32 | 28–64 |
| Cache only, warm | 1.110 | 64.3% | 54.0% | 1 | 1–2 |
| Combined, empty | 1.951 | 37.2% | 19.2% | 28 | 24–32 |
| Combined, warm | 0.998 | 67.9% | 58.7% | 1 | 1–1 |

Baseline-to-empty cutoff shift −12 calls. The paired 95% interval was
−40 to 0 among the 19,961 resamples with finite thresholds on both sides.
The other 39 had no qualifying old threshold. Warm start at 1 is the
measurement floor. Nine of ten blocks favoured combined at one call, which
does not mean all first calls win. With empty maps no block won at one call.

At 28 calls the combined warm case saved 0.953 ms compared with combined
empty [0.775, 1.127]. Counter reuse alone vs combined empty differed by
only 0.030 ms [−0.194, 0.255] in favour of combined. These post-hoc contrasts
use the same matched block bootstrap. Effects cannot simply be added.

## Memory and Checks

The SDK plan alone increased from 25,528 to 27,616 B with scratch reuse.
For the 17 maps of this configuration the cache alone occupied 19,960 B.
The combined union measured 29,896 B. The plan and cache share arrays.
A full 256-entry cache measured 285,728 B by itself. These are JVM-specific
object sizes. The default has no packed objects, not a zero-size codec.

The Maven test selection SharedByteXorTest, PackedParityPlanTest and
TableXorReductionSdkTest passed all 13 tests, including adversarial table
changes, parallel plan use with concurrent eviction, partial blocks, alias
protection and repeated workspace growth and clearing. AdapterChecks passed
on all five class combinations. The generated benchmark stubs for Grid
and Fixed matched the separate builds byte for byte.

| Treatment at 28 calls | Median JMH B/op | Allocated bytes saved vs old |
|---|---:|---:|
| Backblaze | 986 | 99.7% |
| Old | 371,659 | — |
| Counters | 132,056 | 64.5% |
| Scratch | 315,958 | 15.0% |
| Cache only, warm | 67,445 | 81.9% |
| Combined, empty | 76,757 | 79.3% |
| Combined, warm | 11,736 | 96.8% |

Backblaze still allocated less than any packed path. The improved allocation
rate per operation does not imply a smaller live plan. There is no measured
speedup here for arbitrary block sizes, different JVMs or other hosts.

## Changing Coefficients

In the separate 32-set rotation, combined won two blocks at 16 calls and
all ten at 24 and every longer length. Old first maintained a majority at
64 calls, with no qualifying length in 3.4% of bootstrap draws. The point
estimates for this workload are 24 vs 64, not the 1 vs 40 of the repeated
workload. The interval between 16 and 24 was not sampled. The separate
campaigns differ in input, scheduling and JVM history. A threshold of 24
rather than 28 for the cleared condition does not measure a cache hit rate.
