# Replication Plan

Keep the original Java 28 EA binary, matrix, direct packed comparator, harness,
grid and six horizons. Use new seeds 10 through 15, one fresh JMH fork
per seed and size. Alternate starting arms. Four workers run as separate
processes on disjoint logical CPU pairs, one benchmark thread per JVM.
**Protocol amendment before the main campaign.** After a failed fork and long
pauses the entire preliminary 768 MiB campaign was set aside. All main forks
use 256 MiB. The predictors and horizons remain unchanged.
There is no shared generated class directory across repetitions.

Measure both setup costs in separate processes before each fork. Charge each
once against the **same** paired encode trajectory, including first use.
These are two cost scenarios in six independent JVM starts per size, never
twelve starts per size. Reuse means a verified class file in a new JVM.
The common trajectory controls JIT variation when comparing the charges.

Report all individual first checkpoints with an uninterrupted lead until
the horizon. Report the median and range, and keep unresolved runs explicitly
right-censored. Use the full range as a pointwise nonparametric interval
for the population median under independent, identically distributed runs.
Do not count JMH shots as independent replicates.

Compare these fixed predictions for a new process.

1. Old baseline. Median of the original three short-run forecasts.
2. Prior long runs. Replay both archived extended trajectories for each size
   with the same archived cost for the specified state, then take the median.
3. Local calibration. Median of seeds 10–12, tested only on 13–15. Compare
   all three on the identical held-out starts.

Separately, update the forecast **within** a running JVM after 1 GiB per
shard, using only the prefix. Compare the original endpoint slope and the
median of all pairwise slopes (Theil–Sen) over its last half, both anchored
at the current balance. Repeat with 2 GiB and the last 1 GiB. If already
ahead, record the current positive suffix separately. Do not treat this as
a prediction of a future crossover. Compare methods on common eligible
starts, including a common subset when changing the prefix length.

Primary loss is absolute percentage error in the first sustained checkpoint
capped at the follow-up horizon for both prediction and outcome. No finite
prediction means the horizon for scoring. Report censoring, failures to
predict, early predictions and untruncated predictions as well. Limit
conclusions to this machine and experiment. Do not tune the SDK from the
validation set.
