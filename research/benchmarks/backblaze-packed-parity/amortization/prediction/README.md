# Predicting the Faster Encoder

Read the [frozen rule](../plan.md) and the [original experiment](../README.md).
The machine, upstream revision, SDK, geometry, runtime builds, heap and GC
are unchanged. The new runner omits the object sizing agent. The original
4 KiB JDK 25 estimates were 19, 64 and 25. At 24 calls two of three forks
already won. At 64 one still lost. The next shared measurement was 128.
Comparing 25 (median prediction) with 128 (unanimous grid result) conflates
different decision criteria with a gap in sampling.

## Reproduce

From the parent directory, set the three JDK paths and provide the pinned
clean Backblaze checkout as in the original protocol. Use Python 3, pandas,
NumPy and SciPy with scipy.optimize.isotonic_regression. To score the archived
runs directly, skip the first two commands and point the two arguments at
writable copies of prediction/development and prediction/confirmation.

```sh
bash predict.sh /path/to/JavaReedSolomon /tmp/dev 93177
bash predict.sh /path/to/JavaReedSolomon /tmp/confirm 748291
python3 score.py /tmp/dev
python3 score.py /tmp/confirm
python3 diagnose.py /tmp/dev
python3 diagnose.py /tmp/confirm
python3 confirm.py /tmp/dev /tmp/confirm
```

Each series has six fresh JVMs per JDK with a rotated launch order. Within
each process shuffle the three sizes and shuffle batch lengths anew per
round. Reverse which arm starts between rounds. Both arms mutate an input
byte per call. Check final parity after every timed encoding series. A pair
uses the same buffers with successive mutations. Measure wall time in ns.
The cpu field gives current thread ns (−1 for isolated builds), gc is the
change in JVM collection counts, position is zero for the first arm.
Clock and GC observations are approximate. There is no CPU isolation.

* Arm 0 is the public Backblaze default, 1 the reused packed plan, 2 the
  same adapter cleared before starting the timer, 3 an isolated SDK build.
* After 600 setup warmups, take 31 early build measurements. Warm both
  encoding paths, measure five windows per arm per size, then time 15
  local builds. The original decision uses the early median divided by
  the difference of the two warm medians per call. Local changes only
  the build estimate.
* For fit and test, take seven pairs per length. Response is the median of
  paired differences (default minus packed), distinct from the difference
  of marginal medians used by the earlier study. Fit lengths are 1 and
  4, 8, 16 times the step. The step is 16, 4 and 1 call for 1, 4 and
  16 KiB respectively. Test multiples are 2 through 20, 24 and 32.
  All test observations are new, including repetitions of fit lengths.
* For the batch model use the median of the six pairwise slopes between
  fit points. Estimate the fixed cost as median(slope × n − response).
  This effective intercept includes any systematic short-batch effects.
  It is not a direct measurement of plan construction. Hybrid combines
  this cost with the warm rate. For positive rate choose the packed plan
  when n > cost / rate. A nonpositive rate means no switch.
* The fixed rule only uses the first 18 processes. Confirm on 18 additional
  processes. Equal weight per size, fork and length. A positive test median
  means packed wins. Wrong choices, false packed wins and sum of absolute
  median differences for wrong choices use raw test medians. The sum is
  a hypothetical workload of one batch per point. For visualization only,
  monotone least squares brackets the first positive fitted difference.
  No extrapolation for a missing crossing.
* The paired bootstrap samples whole forks within each JDK, preserving all
  sizes and lengths, with 10,000 resamples. Intervals describe sensitivity
  to observed process noise on this machine. They do not cover variation
  across CPUs or other workloads. Lengths within one process are dependent.

## Results on 21 December 2026

[Development records](development/raw.csv.gz) and [confirmation records](confirmation/raw.csv.gz)
each contain 20,808 observations. All final parity checks passed. In development,
the isolated and batch models missed 162 and 161 of 1,134 decisions. In the
[separate confirmation](confirmation/comparison.csv) these counts were 148
and 116. The fixed rule missed 117, hybrid 134. Mean absolute error in net
time fell from 0.677 to 0.476 ms with the batch model in confirmation. At
4 KiB, 11/18 confirmation processes won at 24 calls, 17/18 at 64 and
18/18 at 80 and all larger tested lengths. Do not equate unanimity with
the expected crossover. The fixed rule is a host-specific benchmark
baseline, not a production recommendation.

The confirmation gain in decision accuracy was 2.82 percentage points for
batch calibration (95% cluster bootstrap 0.62 to 5.11). JDK 25 accounts
for 31 of the 32 net corrections. JDK 27 regressed by five, JDK 28 EA
improved by six. Fitting the batch model cost a median 128 ms in timed
sections per process and size. Reuse an offline calibration. Recalibration
for every short series would dominate the expected saving.

A sensitivity check dropped pairs with observed collection activity. Baseline
and batch errors changed to 147 and 115. Replacing elapsed test times with
thread CPU times gave 146 and 114. Neither check isolates JIT activity,
frequency or cache effects. The new runs do not identify the physical cause
of slowdowns in the historical processes.
