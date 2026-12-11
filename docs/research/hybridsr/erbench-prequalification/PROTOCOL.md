# Broad public ERBench prequalification, fixed before outcomes

## Decision and scope

This is the predeclared public prequalification of Regelsuche's optional
bidirectional provider, not an external entry or an estimate of an official
competition score. No organizer bundle, secret task, or submission is requested.
The protocol and initial source manifest are committed before generating any new
observations, fitting any public task, or opening any evaluation outcome. The
complete executable harness, dependency inventory and compiled class hashes are
frozen again before the public run. Only constructed anonymous controls may be
used to check the harness before that final freeze; they cannot change the method,
selection, panel, or budgets.

The earlier targeted 20-signal comparison is capability evidence. Its 16-to-20
numerical improvement is not used as broad benchmark evidence. This study samples
256 distinct syntactic families from the public corpus independently of supported
operators. All public holdout families have been examined in earlier research;
these are **fresh realizations of historically studied families**, not unseen
families. The study has zero added noise. Neither novel-family generalization nor
measurement-noise performance follows from its outcome.

## Sources and five fixed arms

The current algorithm source is product commit
`52fb159bf73cb649e34798516cee9e086c851f1e`. The previous submitted solver is
product commit `b5b450ace959abe4892fc4694d846d8ddae694df`, profile `joint`, as
recorded in [the frozen competition protocol](../../erbench/frozen-competition/protocol.md).
Compile that historical source separately; do not relabel a current `joint` run
as the submitted solver. The old source has no comprehensive operation diagnostics;
retain available counts and explicitly mark unavailable costs.

| Arm | Source | Profile and provider |
| --- | --- | --- |
| `submitted-joint` | frozen prior product | `broadSearch().withJointCoordinatePairs()` |
| `joint` | current product | the same named native profile, with diagnostics |
| `translated` | current product | cumulative native translated profile, with diagnostics |
| `forward` | current product | translated plus canonical configured bidirectional provider with backward depth 0 |
| `bidirectional` | current product | translated plus canonical configured bidirectional provider with backward depth 3 |

The translated profile enables joint pairs, recombination, expanded/projected
coordinates, short decimals, nested coordinates, inner coefficients, shared
subexpressions, and translated responses. No coefficient-recovery, adaptive,
recursive, domain-filter, or CV selection option is added. Every arm chooses
`parsimonious().or(best)`, the regular ERBench adapter rule. The current three
mechanism arms use identical internal fitting/interior/edge partitions.

Both provider arms use the existing configured defaults with FAIR allocation:
768 candidate starts, 63 nodes, depth 12, 12 parameters, 20 iterations,
20,000,000 common-fit formula-node evaluations, population 32, six generations,
seed 4721, and an independent 20,000,000 generation-unit ceiling. Their local
provider limits are 96 rows, 512 forward terms, 512 backward terms, 4,096 matches,
32 proposals, and 5,000,000 generation units. **Only backward depth changes**.
Unused work remains unused and is reported. Native search retains its existing
caps. These are equal optional work ceilings, not equal realized CPU work.

Every fit is pinned to one logical CPU and has a 768 MiB JVM heap and a separate
45-second hard process deadline. Startup and a fixed affine warmup are recorded
separately. Reverse arm order between 32-family blocks. Timeouts and failures are
explicit unsuccessful rows and remain in the denominator. No additional fitting
retry follows an unsuccessful public fit. Record model/fit/validation counts,
provider generation work, common-fit work, limits reached, wall time and expression
size separately; unlike work units are never added into a claimed speedup.

The execution freeze fixes two concurrent workers on two distinct logical CPUs.
Each worker processes its assigned 32-family blocks sequentially with the declared
alternating arm order; each individual fit still receives exactly one CPU and the
same heap/deadline. This scheduling choice changes elapsed study time, not search
budgets, and provides no wall-clock performance comparison. Only one arm JVM is
resident per worker, and replay uses one JVM at a time. Two Python processes run
the bounded symbolic scorer. A successful four-worker constructed smoke did not
establish worst-case memory use; two workers were fixed before public data because
the measured available host memory was about 2.47 GiB.

## Public data and deterministic sampling

Use the unmodified author checkout of
`EquationDiscovery/Equation_Recovery_Benchmark` at
`95bf15c27de68c3f170ca6140d2e4a811c60344f`, including its `train.csv`,
`src/benchmark.py`, and `src/metrics.py`:
<https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f>.

Reuse the exact syntactic grouping function and holdout condition from
`scripts/erbench/prepare.py`: coefficient/column-blind syntactic families, digest
`SHA256("erbench-family-v1:" + shape(expression))`, with digest modulo 5 equal
to zero. Among all 1,065 holdout families, choose the 256 with smallest
`SHA256("erbench-prequalification-20261211:" + family_digest)`, ties broken by
family digest. Choose each family's representative by smallest existing
`SHA256(task_ID)` as in the original harness. Operator, dimensionality, previous
success, capability, and candidate availability do not affect inclusion.

For every chosen family use all three fresh seeds **2026121101, 2026121102,
2026121103**. Seed the upstream NumPy generator by
`(int(family_digest[:8], 16) + seed) % 2**32`, and call its unchanged
`generate_problems` with 64 samples per dimension, noise zero, alpha 0.5. This
gives 768 paired draws. Keep generator failures explicit; never substitute a
different family or seed. Hash every training and external matrix. The anonymous
ID uses `SHA256("erbench-prequalification-20261211:" + task_ID + "/" + seed)[:24]`.
Family identities, source expressions and external observations are physically
separate from the training directory and never passed to a fitting process.

The upstream generator (`src/benchmark.py:158–165`) replaces nonfinite responses
with sampled finite responses at the unchanged input coordinates. Thus zero
**added** noise is a generator setting, not a guarantee that every returned target
equals a finite value of the source formula. Keep this upstream behavior unchanged.
After the fit freeze, audit original nonfinite response counts in both training
and external data. Numerical recovery means matching the benchmark-returned
targets; symbolic recovery still refers to the source expression. Do not remove
affected draws from either denominator.

## Freeze and native/export audit

Each arm writes its chosen expression, every ranked expression, selected rank,
complexity, fitted parameter count, training-prediction fingerprint, and all
available diagnostics. Current models also archive their typed portable AST,
preserving binary64 literals. Freeze the complete five-arm/768-ID Cartesian
product, including explicit failures, all portfolios/traces, source and classpath
hashes, train hashes, runtime/dependency versions and exact commands **before any
external scoring**. Validate this freeze before and after every scoring phase.

Reconstruct current predictors from frozen trees. An opaque model may be
reconstructed only by deterministic training-only replay and exact matching of
family, expression, complexity, parameter count and every training-prediction
bit. Historical replay reconstructs the frozen prior solver on training alone and
must match the entire ordered portfolio and chosen predictor fingerprints before
opening the external matrix. A mismatch or unavailable predictor is a method
failure, never a silently substituted export. Preserve the selected raw Java
prediction vector and per-candidate native outcomes. External formula evaluation
is audited separately because symbolic simplification may change numerical
overflow, domains, or cancellation.

Each arm/draw has an independent 120-second native reconstruction/evaluation
deadline. One resident replay JVM handles one arm at a time; a malformed or timed
out arm cannot invalidate another arm's completed native evidence. Check the exact
file sets and hashes of the consumed external aliases and native vectors before
and after evaluation, as well as before the final summary. Failed generation still
produces all five explicit scored/availability rows.

## Outcomes and inference

The primary practical metric is **strict numerical all-point recovery** using the
executing Java predictor: every external prediction is finite and satisfies
`abs(prediction - target) <= 1e-8 + 1e-6 * abs(target)`. This is not official
symbolic recovery. Also report candidate availability, all failure/timeout/
abstention/native-replay cases, expression size, generator, and all paired gains
and losses. Public inputs and denominators are identical across arms.

Separately run the unchanged pinned author recovery evaluator and the existing
strict identity diagnostic on frozen exports, using the existing 10-second
recovery and 4-second identity limits. Share an identical converted symbolic
assessment across arms for the same draw only; do not share native results by
expression text. Preserve symbolic timeouts and diagnostics. The author recovery
metric permits constant offsets and nonzero constant ratios, so distinguish it
from strict identity on the common domain and from numerical recovery. A timeout
does not prove inequality. Use the existing Python-ground-types process isolation.

Scale external RMSE by
`max(1e-12, max(abs(train_y - median(train_y))))`, computed without external
information. A nonfinite output gives infinite RMSE. Report nonfinite draws and
points, extreme draws (RMSE nonfinite or above 1e6), median/p95/p99/max, and raw
selected vectors. Preserve infinities in quantiles; do not calculate tails after
discarding the hardest cases.

Every fit error, timeout, abstention, unavailable/mismatched native predictor or
input-generation failure has numerical recovery zero and scaled RMSE positive
infinity. Its extreme indicator is one. Missing-predictor cases are conservatively
counted with nonfinite-output failures while a separate reason distinguishes
missing predictions from observed NaN/infinity values. All 768 planned draws
remain in these denominators and tails. A generation failure affects all arms
and is separately counted as an input failure, never replaced. Quantiles use
the nearest-rank rule: sorted value at `ceil(p*n)-1`, retaining infinities.

For paired recovery differences, use equal family weights and keep all three
draws together. Report a percentile 95% confidence interval from 20,000 paired
family-cluster bootstrap replicates, RNG seed 2026121199. Report a two-sided
family sign-permutation diagnostic with 100,000 sign draws, RNG seed 2026121198,
and the plus-one Monte Carlo correction. Draws within a family are not independent
families. This inference describes the sampled familiar public family population,
not an unseen competition distribution.

## Practical go/no-go rule fixed before outcomes

A useful bidirectional addition requires **both** of the following against **both
`submitted-joint` and `translated`**, on the declared primary numerical metric:

1. At least **+5 percentage points absolute** and **+20% relative** recovery.
2. The family-cluster 95% confidence interval for the paired improvement excludes
   zero on its positive side.

For each comparator it must also have no material safety/quality regression,
defined here as at most +0.5 percentage points each in process failures,
nonfinite-output draws, and extreme-error draws. For p95 and p99 scaled RMSE,
the new value must be at most `max(1.1 * baseline, baseline + 1e-8)` when the
baseline is finite. A new infinite quantile fails that gate; an already infinite
baseline followed by a finite quantile passes that individual tail comparison.
An infinite-to-infinite transition is uninformative and **cannot pass the overall
qualification**: report a risk-inconclusive no-go rather than treating it as
equality. Thus the four finite/infinite transition cases are fixed before results.
All introduced extreme cases and the maximum error are disclosed even if the
aggregate gate passes. No p-value substitutes for the practical thresholds.

Report translated versus submitted-joint and current-joint versus submitted-joint
separately to distinguish historical platform changes from the new provider.
Do not retrospectively switch the candidate to a different arm. A promising
translated-only finding would require a separately frozen confirmation.

Passing these numerical gates is necessary but **not sufficient** for a paper or
entry go-ahead: corroborating symbolic/native export audit and the limitations
must support the claim. A null, negative or mixed result is retained and ends
optional expansion. No method/budget tuning, panel replacement, favorable-case
selection, new entry, or new organizer task request follows these outcomes.

## Reproduction and retained evidence

Use Java 25, Maven 3.9.16, the existing offline Maven cache, and the repository's
strict warnings. Python preparation/analysis remains outside the Maven lifecycle;
no exec-maven-plugin or new product dependency is introduced. The unchanged
upstream evaluator requires tqdm, zss and six; isolated pinned analysis-only
packages may supply these if absent. Record versions and hashes. All final
commands, commits, controls, errors, manifests, compressed raw evidence and a
concise decision report accompany this protocol.
