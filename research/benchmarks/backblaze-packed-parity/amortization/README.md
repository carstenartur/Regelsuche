# When Does Building a Packed Plan Pay Off?

This companion experiment fixes the public Backblaze default
(`InputOutputByteTableCodingLoop`) and varies only the shard size within a given
runtime and reuse regime. It answers a different question from the
[best-of-twelve qualification](../README.md). Neither codec constructor is charged.
A call encodes 17 data shards into three parity shards at offset zero. For
4 KiB per shard, the payload is 68 KiB. At 16 MiB per shard, the 20 buffers
alone occupy 320 MiB of array payload.

## Reproduction

Use a clean checkout of [Backblaze JavaReedSolomon](https://github.com/Backblaze/JavaReedSolomon/tree/d3c481dc69471e0c47ff6f67f33d53bde941675e)
and set J25, J27 and J28 to absolute JDK home paths. On Linux, run from
this directory with Python 3 and pandas. The output directory must be new.

```sh
export J25=/path/to/jdk25 J27=/path/to/jdk27 J28=/path/to/jdk28
bash run.sh /path/to/JavaReedSolomon /tmp/parity-study
python3 analyse.py /tmp/parity-study
```

The runner compiles the checked-in adapter and SDK once with JDK 25. Three
rounds rotate runtime order. Each JVM measures all nine sizes in a seeded
shuffle shared across builds for that round. Each comparison alternates which
arm goes first. Heap is 768 MiB with G1 and two active processors as seen by
the JVM. The encoding loop is single-threaded. This is a shared VM without
CPU pinning. Fork ranges describe observed variation, not confidence intervals.
Differences include build, distribution, JIT, GC and host noise. EA is provisional.

## Measurement Boundaries

* **Setup.** Read the original matrix outside the clock. Time only
  `TableXorReductionSdk.preparePackedParity(...).orElseThrow()`. Record
  first use separately, then the median of 31 samples after 600 builds in
  total. First use may load classes and excludes JVM startup.
* **Reuse.** Warm both codecs with 10,240 mixed calls, then warm each size.
  Measure five windows per arm with max(1, 1 MiB / shard size) calls per
  window. Each call changes an input byte and invokes public `encodeParity`.
  Source validation and scratch allocation stay inside the measurement.
  After each recorded window or batch, check the last output using the
  original codec outside the timer. A failed check aborts the run.
* **Prediction.** For positive per-call savings D = stock − packed, the first
  strictly cheaper integer count is floor(build / D) + 1. Otherwise there
  is no finite prediction. Compute this per fork before taking medians.
* **Observation.** Clear only the adapter's cached plan before timing each
  packed batch. The first call builds it lazily. Measure both complete series
  directly, seven times each (three for 4 and 16 MiB). Probe the prediction
  capped at 4,096, half and twice that count, plus fixed counts for small
  sizes. For the two largest sizes omit the doubled probe when predicting one.
  Probe one even if the steady-state model gives no finite threshold.
* **Allocation.** The current thread's allocated bytes include temporary
  objects. A Java agent sums shallow sizes once per unique object reachable
  from the SDK plan via instance fields and arrays. This estimates the plan
  graph only. It excludes the codec, input buffers, static tables, native
  memory and GC overhead. A graph row has no timed interval.
* **Locality.** At 4 KiB, alternate a single reused packed encoder with a
  round-robin pool of 1, 16 or 256 independently built equivalent encoders.
  Keep data buffers fixed. Warm the pool for 256 calls, then use seven
  512-call pairs. The pool also changes codec and matrix locality. This
  sensitivity test cannot attribute a difference to a specific cache level.

## What Regelsuche Contributes

For each data shard the kernel evaluates the eight basis bytes for the three
coefficients. It looks for common XOR pairs among the 24 output bits,
evaluates the circuit for all 256 input values and checks every result against
the source table. One int now contains the three byte contributions. The hot
loop looks up one word per data byte, XORs the contributions and unpacks the
three bytes in tiles of up to 512 positions. The 17 × 256 int entries occupy
17 KiB of payload. Source snapshots and object headers add space. The
adapter checks live inputs and falls back when required. The experiment
compares that entire path with the default codec. XOR sharing during
construction does not by itself change the final table or prove an extra
runtime speedup.

## Reading the Data

[Raw rows](results/raw.csv) use nanoseconds and bytes. Suffix 0 is the
default, 1 the packed plan. For pools, 0 is the single packed control and
1 the rotating arm. The [runtime log](results/host.txt) records the source
baseline and JVM builds. Run the analysis against a writable copy of the
results directory to regenerate all summaries.

[Overview](results/overview.csv) gives the median and range of within-fork
speed ratios. Timing columns are separately aggregated. The last loss is the
largest shared batch count where all forks lost or tied. The first consistent
win requires all three fork medians to win at that and every larger **shared
tested** count. Empty means unavailable. Sparse probes do not locate the
exact first winning integer. See the generated batches and at_prediction files
for individual comparisons, including probes unique to one fork.

## Observations on 21 December 2026

All 81 steady-state comparisons favored reuse. Among the 44 predictions
above one call, only 18 won at that exact count in a fresh batch
([paired medians](results/at_prediction.csv)). At 4 KiB, median predictions
were 25, 22 and 28 calls on JDK 25, 27 and 28 EA respectively. All three
forks agreed on a win from the shared tested counts of 128, 128 and 64
respectively. At 256 KiB and larger every tested size won on the first
call with a warm JVM. These results do not describe cold application startup.

[Setup](results/setup.csv) took a median 1.06–1.21 ms per warm build
across JDKs. The plan graph measured 25,488–25,528 bytes. Rotating 256
encoders increased median time by 21%, 13% and 30% respectively versus a
single prepared encoder ([pool comparisons](results/pool.csv)). The
one-encoder controls also varied. Recheck under representative reuse and
memory pressure before choosing a cutoff.

## Follow-Up on Prediction Error

[Paired prediction and confirmation](prediction/README.md) distinguishes
typical decisions from unanimous wins and tests frozen thresholds on a
second set of 18 JVMs.

## Cost of Calibration and Runtime Effects

[Calibration, JIT, memory and thread clocks](economics/README.md) compares
actual calibration cost with the frozen rule and documents five controls.

## Linux Thread Clock Resolution

[Source analysis, native cross-check and JFR reproduction](thread-clocks/README.md)
cover JDK 21, 25, 27 and 28 EA. The 21 build uses the older proc path.
