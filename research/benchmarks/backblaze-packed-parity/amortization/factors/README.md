# What Moves the Break-Even Point?

Follow-up to the [frozen 28-call rule](../plan.md) and [mechanism checks](../economics/README.md).
4 KiB per shard, 17+3 geometry, one reused buffer set, JDK 25.0.5.1 on one Linux VM.
This concerns **calls per fresh packed plan**, not the number of series needed
to recover the cost of calibration. No change to production defaults.

## Findings

56 fresh JVMs, 7,488 timed pairs, 14,976 successful final parity checks.
Each entry below is the median paired change in estimated crossing in calls,
with a descriptive 95% percentile bootstrap interval. Each series has eight
matched launch blocks. Negative means earlier payback.

| Intervention and control | First series | Second series |
|---|---:|---:|
| Synchronous compilation vs tiered defaults | −5.74 [−16.04, 1.88] | +1.53 [−1.04, 3.80] |
| C1 only vs tiered defaults | −12.46 [−18.66, −6.31] | −6.33 [−8.43, −4.71] |
| Product table vs sham eviction | −8.08 [−15.93, 5.76] | +2.30 [0.97, 5.61] |
| Four busy vCPUs vs no added load | +10.40 [−8.49, 13.92] | −0.80 [−15.17, 11.83] |

* The normal-mode median crossing moved from 29.31 to 23.39 across designs.
  C1 crossed at 17.45 and 17.19. In series two at 28 calls, default/packed
  timings were 2.14/1.97 ms with normal tiering and 8.61/6.41 ms with C1.
  An earlier crossing can coexist with slower absolute execution. Restricting
  compilation changes generated code as well as compiler activity. Neither
  this contrast nor -Xbatch measures the causal cost of a specific JIT event.
* The adjacent cache comparison in series two suggests a modest delay.
  Series one did not reproduce its direction. This tests a single deliberate
  eviction after plan construction and first use. It does not measure miss
  rates or establish that real workloads encounter this state.
* In series two the late idle control reached 59.51 calls vs 57.02 under
  load. Comparing load with the initial baseline of 23.39 would confound
  load with phase, intervening work and pauses. A third experiment comparing
  25 ms sleep before a block with continuous work gave +2.55 [−1.91, 5.77].
  The large phase difference remains unexplained. No cache or frequency attribution.
* The median paired shift of a fixed arithmetic probe under load was +5.75 ns
  and +2.50 ns on about 112,525 ns. The VM exposes neither cycles, reference
  cycles nor cache misses (host.txt). No readable cpufreq interface here.
  Four threads busy on vCPUs 3–6 perturb load, scheduling and possibly power.
  The JVM can use vCPUs 1–2. Physical topology and other tenants are unknown.
  These data cannot quantify GHz or rule out transient frequency changes.
* The fixed 28-call rule made 13/80 and 6/64 wrong decisions in the normal
  baselines. Fitting the first two trials locally gave 17/80 and 12/64.
  For C1 the counts improved from 10/80 to 2/80 and 10/64 to 3/64.
  No general benefit from this short calibration. These counts give each
  sampled length equal weight and do not account for calibration cost.

## Design and Reproduction

Linux x86-64 with CLFLUSH, logical CPUs 1–6 available, gcc, taskset,
J25 pointing at a JDK 25 installation and the pinned clean Backblaze
checkout from the [parent study](../README.md). Use fresh output directories.
The load helper runs only for load blocks and has a 10 s safety timeout.

```sh
bash run.sh /path/to/JavaReedSolomon /tmp/first
bash run.sh /path/to/JavaReedSolomon /tmp/second repeat
bash pauses.sh /tmp/second
mkdir /tmp/control
cp /tmp/second/pauses.csv.gz /tmp/control/raw.csv.gz
script=$(realpath analyse.py)
for dir in /tmp/first /tmp/second /tmp/control; do
    (cd "$dir" && python3 "$script")
done
```

For archived analysis use writable copies of this directory, repeat/ and
pauses/ as the three input directories. Requires NumPy, pandas and SciPy.
The first run preceded addition of the repeat method and the visibility
change for the in-memory log. Neither changes its measurement loop.

* Rotate three JVM modes per block. JIT comparisons match separate JVMs by
  launch block and data seed. Cache and load comparisons are within JVM.
  Warm up 80 pairs, alternating real and sham eviction, after an initial
  packed call (series one also does 240 one-call reuses). Reset the adapter
  before every pair. Alternate encoder order by trial, restore inputs after
  each arm, check final parity outside the timer. No filtering of slow runs.
* Series one shuffles condition blocks each trial with 25 ms sleep before
  each block, six trials, ten lengths. Tiered JVMs do more work. Series two
  starts each mode with the same eight uninterrupted trials of eight lengths.
  Tiered JVMs then interleave real and sham evictions in random order at each
  length, then compare load and idle blocks with identical shuffled lengths
  and 25 ms sleep in both. Load order alternates with trial and thus also
  tracks encoder order. The pause control balances both orders separately.
* Cache blocks time the first call and remaining calls separately. Touch
  actual and cloned product rows, flush one set via JNI between timers.
  Compare only against sham. CPU deltas include the intervention. Other
  blocks time one uninterrupted series, including lazy setup for arm 1.
* raw.csv.gz contains fork, compiler mode, condition, trial, calls, position,
  arm (0 default, 1 packed), elapsed ns, thread CPU ns, process compilation
  delta in ms and two probe times in ns (best of three chains of 131,072
  dependent multiplies each). These samples bracket the timer. JIT time is
  summed over compiler threads. Probes include scheduling noise.
* Reserve trials 0 and 1 for a Theil–Sen line on median paired savings vs
  length, joint intercept. Predict the first strictly positive integer win.
  All other trials form the test set. At each length use the median paired
  elapsed difference in µs (default minus packed). Interpolate the zero of
  its nondecreasing isotonic fit. This is an estimate between measured lengths.
  Also report the first sampled win followed by wins at all larger sampled
  lengths (stable). One missing stable point in series one is excluded only
  from that comparison. All interpolated crossings are bracketed.
* forks.csv contains per-process summaries, curves.csv the measured test
  medians and fitted values, effects.csv the paired contrasts. Bootstrap
  20,000 times over matched blocks with seed 5917, no multiplicity correction.
  Median paired shifts need not equal differences of marginal medians.
  Small samples, a single host and changed protocols limit generalization.
