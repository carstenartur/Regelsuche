# Does Calibrating the Cutoff Pay for Itself?

The [earlier study](../prediction/README.md) froze host-specific cutoffs of
128, 28 and 6 calls at 1, 4 and 16 KiB per shard. This study charges the
cost of replacing those three choices with a fresh Theil–Sen fit. No
production policy changes. Baseline commit 822b8b80408c6a09ffe255c134ae76b1f4989e2b,
Intel Xeon Platinum 8573C VM, same pinned Backblaze default, 17+3 geometry.
All studies together use 94 fresh JVMs (25 + 15 + 9 + 18 + 18 + 9).

## Reproduction on Linux x86-64

Use the [parent study](../README.md) for JDK and checkout paths. Requires
a C compiler, JNI headers, CLFLUSH and Python with pandas, NumPy and SciPy.
Run from this directory. The first script creates a new directory. Each
subsequent script reuses the compiled codec classes. The timing scripts run
sequentially. To reanalyse existing data, run only the last command on a
writable copy of [results](results).

```sh
bash run.sh /path/to/JavaReedSolomon /tmp/economics
bash locality.sh /tmp/economics
bash threads.sh /tmp/economics
bash pages.sh /tmp/economics
bash parallel.sh /tmp/economics
bash clocks.sh /tmp/economics
python3 summary.py /tmp/economics
```

## Decision Cost

Payback.java runs five JVMs per JDK with normal tiering plus five each
with synchronous compilation and C1 only on JDK 25. Each fresh JVM starts
at 4 KiB. Only normal mode continues to 1 and 16 KiB, in that order. Sizes
therefore confound time in process. All thresholds are per size.
Records in raw.csv.gz use ns except for compilation ms. Arm 0 is stock, arm
1 lazily constructs a new packed plan per series. Each series mutates input
before every call and checks the final parity outside the codec timer.

After four starting pairs, 180 plan builds and 16 mixed warm-up windows,
charge the entire calibration from grid creation to integer cutoff. This
includes 28 pairs, cache-reference resets, probes, parity checks, in-memory
logging, and fitting. It excludes JVM startup, common warmup, buffers and
disk output. This is the cost of this instrumented procedure. A smaller
production calibration would need new measurements.

Use six new pairs at each of 14 lengths (2, 4, 5, 6, 7, 8, 9, 10, 12, 14,
16, 20, 24 and 32 times 16384 / shard bytes). For each length use the
median paired stock minus packed time. Multiply that difference by the
calibrated packed indicator minus the fixed packed indicator. Average
uniformly over lengths. A decision is for a whole new series, with fresh
plan cost, and its length must be known. For positive mean gain, the first
strictly profitable number of series is floor(calibration time / gain) + 1.
For zero or negative gain there is no finite threshold under this model.
This projects repeated use of the same distribution. It does not measure
tens of thousands of future series or guarantee the fit remains valid.

With one reused buffer set and normal tiering, the mean charge was
205.75 ms and mean benefit 7.56 µs per series across 45 size/process
combinations. These pooled means give 27,210 series per calibration, but
only 16 combinations improved, 18 tied and 11 regressed. The 95% bootstrap
range for benefit was −4.81 to +22.06 µs (10,000 resamples of whole JVMs
within JDK). Thus no reliable positive payback was demonstrated. Pooling
three separate calibrations requires three charges. Results are workload
specific. Use the fixed rule as a comparator only on comparable machines.

## Mechanism Checks

* **JIT.** Compare normal, -Xbatch and -XX:TieredStopAtLevel=1 at 4 KiB.
  On JDK 25 median initial packed time for 28 calls was 28.42, 168.97 and
  27.35 ms respectively, versus 2.43, 2.17 and 7.16 ms warm. The compilation
  MXBean is process-wide and sums compiler time. Its delta is neither a
  blocking delay nor evidence identifying one method. Startup also includes
  loading and initialization. C1 changes both arms' machine code.
* **Clock.** Hardware cycles, reference cycles and misses were unavailable
  ([event probe](results/events.txt)). No cpufreq or MSR access. Use minimum
  wall time of three dependent 131,072-multiply native chains before and
  after each timed arm. Average both probes. Within each normal JVM, size,
  pool, length and arm normalize both times by their own medians. Pooled
  Spearman correlation was 0.17. This proxy includes scheduling noise.
  It cannot identify clock frequency or a causal frequency effect.
* **Data locality.** At 4 KiB compare the same 80 KiB of shard payload with
  cycling through up to 128 distinct sets (10 MiB). Order alternates, arm
  order is matched, the number actually touched is min(n,128). Across 210
  matched JVM/length points median time rose 3.6% for stock and 3.1% for
  packed. Winner changed at 16 points. This includes TLB and access-order
  effects and run noise.
* **Plan locality.** Locality.java warms actual and equal-sized dummy
  product rows. Evict one set with CLFLUSH and a fence outside the timed
  call. Refuse JNI copies. After 100 warm-up pairs use 401 randomized pairs
  per JVM and check both outputs. A single prepared 4 KiB call took a
  median paired 4.26 µs longer (+14.7% median ratio) with target eviction.
  All 15 JVM median differences were positive. This measures forced eviction,
  not naturally occurring miss rates. Never multiply this penalty by the
  batch length without evidence of repeated eviction.
* **Thread clocks.** ThreadTimes.java compares wall, total thread CPU,
  user time and Linux getrusage(RUSAGE_THREAD) system time. Short series
  are 24, 28, 32 or 64 calls, long windows are 256 series of 28. Do not
  clamp signed total minus user. There were 983 negative values in
  2,160 short windows, none in 18 long windows. Long-window median absolute
  discrepancy from the Linux reading was still 67.45 ms. These are separate
  clock reads with different accounting and uncertain accuracy on a VM.
* **Parallel control.** Parallel.java uses a stock encoder per platform
  thread and 150 windows of 28 calls per thread. Median process CPU / wall
  rose from 1.03 to 1.94 with two workers, but negative thread differences
  occurred in 692/1350 and 1383/2700 windows. Worker parallelism alone
  does not explain the inconsistency. The JVM may have background workers.
* **Heap pages.** Pages.java alternates matched JVMs with and without
  AlwaysPreTouch at 768 MiB. Two warm-up pairs then four windows per arm
  of 80 series of 28 calls. Linux per-thread values are in microseconds
  for user_us and sys_us, page counts for minor and major, otherwise ns.
  Median minor faults per packed series fell from 39.9 to 0. Packed won
  21/36 windows without and 30/36 with pre-touch. Pre-touch shifts work
  to startup, which was excluded. The effect on whole-process time is
  unknown. No causal attribution to the historical individual outliers.

## Clock Resolution Control

Clocks.java adds three JVMs per JDK. After each of 100,000 consecutive reads
per clock, also take a nanoTime timestamp. The largest elapsed interval
between observations of an unchanged user-time counter was 15.435 ms.
Thread user time repeated in 899,966 of 900,000 comparisons. Total thread
CPU time and nanoTime had no repeats or reversals. These runs differ in
duration. Repeats do not identify a JVM cache or its implementation.
Positive gaps in a polling loop can include descheduling.

For 100 new pairs per JVM at 28 calls of 4 KiB, surround each Java nanoTime
read with Linux CLOCK_MONOTONIC_RAW reads. The inner and outer elapsed
times bracket all 1,800 Java durations. Of 900 comparisons, 899 have
non-overlapping intervals. Using interval midpoints leaves all 900 winners
unchanged. Both clocks can share underlying VM time sources. No claim is
made about other hosts or time discontinuities common to both clocks.
No logging clock enters any benchmark timer.
