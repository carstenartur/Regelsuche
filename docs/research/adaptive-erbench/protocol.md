# Integrated search: a frozen public ERBench comparison

## Question and interpretation

Does the integrated optional search produce more correct equations than the current
`joint` and `shared` profiles, at a recorded additional cost, without increasing
catastrophic extrapolation? Candidate availability, the submitted selection,
symbolic recovery, exact identity and numerical extrapolation are separate outcomes.
No public default, private competition entry or external submission changes in this
study. Public results do not establish a new official competition score.

This protocol is committed before the new solver is frozen and before any scored
experiment. The baseline source is `60b093012bc27fbe1589c55eb1501ed5a52a4bd1`.
The final freeze records the integrated source commit, harness commit, dependency
versions, Java version, settings and hashes. Implementation defects may be corrected
on constructed controls and the already exposed regression data before this freeze.
No fresh reference, family identity or external observation may inform a correction.

## Arms and budgets

Run the current `joint` and `shared` profiles once each. Retain their existing
deterministic search budgets and selection. Enable training-only diagnostics. The
integrated profile starts with `shared`, adds multicoordinate laws and stable formula
candidates, and enables adaptive search at the following three explicit presets.

| Arm | Optional search allowance (ms) | Maximum refits | Maximum coordinates | Maximum levels |
| --- | ---: | ---: | ---: | ---: |
| `integrated-1` | 1000 | 64 | 128 | 2 |
| `integrated-5` | 5000 | 256 | 256 | 3 |
| `integrated-45` | 45000 | 1024 | 512 | 3 |

The refit limit charges candidate-refinement starts and the fitting-only priority
regressions. A complete conditional quadratic priority pass costs at most `d+1`
fits for `d` input columns per level, using the same fixed set of at most 96 fitting
rows in every level. Internal linear solves during screening and optimization are
not separate refit starts; the coordinate limits and cooperative deadline bound
that work. An insufficient allowance for a complete priority pass is reported as
a refit limit rather than silently changing the grammar prefix.

The primary integrated comparison uses `integrated-5`; the other two presets show
the cost/quality curve. Do not select a winning preset retrospectively and call that
the primary result. The ordinary baseline search is guaranteed and its elapsed time
consumes the optional allowance. The allowance is cooperative: a baseline that
takes longer than a short preset can still finish, with no remaining optional search.
It is not a hard full-fit deadline or an equal-CPU-work claim.

Every fit has the same separate **45-second process ceiling**, one logical CPU and
a 768 MiB JVM heap. A ceiling violation is a failed fit, including for
`integrated-45`. Deterministic work limits may finish the search earlier. Record
actual fit and export time, warmup separately, termination reason and optional work
used. Reverse arm order between the contiguous panel segments. A timeout does not
remove a draw from the denominator.

## Dataset and panels

Use the unmodified public `EquationDiscovery/Equation_Recovery_Benchmark` checkout
at `95bf15c27de68c3f170ca6140d2e4a811c60344f`. Reuse `scripts/erbench/prepare.py`,
the existing syntactic family partition and digest order, seeds 41871 and 99173,
64 training points per dimension, alpha 0.5 and no added noise. The two draws within
a family are related. Family-weighted public panels are not interchangeable with
an organizer task-weighted score.

### Exposed regression panel

Regenerate all 448 draws from 224 previously investigated holdout families:

| Zero-based family ranks | Families | Draws |
| --- | ---: | ---: |
| 532–595 | 64 | 128 |
| 728–791 | 64 | 128 |
| 440–487 | 48 | 96 |
| 792–799, 864–879, 1040–1063 | 48 | 96 |

Verify regenerated training hashes against the archived shared-profile predictions
before running a comparison. This panel is diagnostic evidence, not fresh credit.
Run both current baselines instead of relabeling historical predictions.

### Final unexposed holdout

Only after the solver and harness freeze, generate **all 34 draws from the last
17 unused holdout families**: ranks **488–499**, **596–599**, and **1064**.
The earlier rounded-rational experiment consumed ranks 296–303; they are excluded.
Keep the final panel separate from the regression totals. This small panel can
confirm or contradict a direction, but cannot estimate a precise overall ERBench
success rate. No tuning or additional adaptive retries may follow opening it.

### Constructed controls

Use four fixed independent coordinate seeds, 82041, 82073, 82103 and 82129. For
each of the twelve families below generate 128 uniform training inputs in [-1,1]
and 192 independent external inputs in [-2,2], with four input columns. Round
training responses to twelve decimal places; retain unrounded external responses.
Include the original column order and the paired permutation (2,0,3,1), giving
96 draws on 48 independent family/seed designs. Permutations are sensitivity checks.

1. `0.3 + 0.7*x0 - 1.1*x1 + 0.4*x2`.
2. `0.2 + 0.6*x0*x1*x2`.
3. `exp(0.35*x0 - 0.2*x1 + 0.1*x2)`.
4. `sin(0.7*x0 - 0.4*x1 + 0.3*x2)`.
5. `(x0+x1)/(2+(x2+x3)**2)`.
6. `(x0+x1)*(sin(x0+x1)+x2)`.
7. `(1+x0*x1)/(3+x0*x0+x1*x1+x2*x2)`.
8. `1+2*x0`, an early-completion control.
9. `2+0.0001*x0*x1`, a weak-effect control.
10. `exp(2*x0)`, a legitimate steep finite response.
11. `x0+x1+x2`, with x1=2*x0 in training but independent external coordinates,
    an identifiability control without a unique training explanation.
12. Independent uniform responses in [-1,1] in both training and evaluation,
    a noise control with no reference equation. Report numerical outcomes; symbolic
    recovery and identity are not applicable for this family.

These are functional controls, not evidence of external competition performance.
Their purpose is to detect missing search capability, overaggressive simplification,
nonidentifiability and false confidence. Do not count transformations as independent
discoveries or require every arbitrary law to be solved.

## Freezing and separation

Training processes receive only anonymous numeric matrices. Trace files may contain
the anonymous ID, training hash, stage and generator, level, proposals, refits,
accepted candidates, rejection counts, elapsed time, validation losses, selections
and termination. They must not contain source task names, family labels, references
or external observations.

For each panel freeze the complete prediction tables, all ranked portfolios and all
training-only trace files for every arm before opening its scoring directory. The
freeze manifest includes every training hash, the expected arm/ID Cartesian product,
the fixed budget configuration and the source identity. Verify it immediately before
and after scoring. Missing, duplicate, modified or extra evidence is an error, not a
case to skip silently. A failed fit remains an explicit row.

Evaluate identical converted selected formulas only once per draw and share that
symbolic result across arms. Preserve the organizer's evaluator and report its diagnostics.
The independent strict-identity diagnostic can time out; do not turn such a timeout
into evidence of mathematical inequality. Score the frozen ranked portfolio for
numerical candidate availability only after freezing. This oracle diagnostic never
enters fitting, ranking, selection or adaptive allocation.

Numerical metrics use the executing Java predictor, not a symbolically simplified
export. Freeze each portable typed tree, including literal binary64 bits, with its
rank and a fingerprint of all training predictions. After freezing, reconstruct it
through the existing AST codec and Java formula evaluator. For an opaque predictor,
replay only the corresponding unchanged fixed baseline and require an exact match
of family, expression, complexity, parameter count and training-prediction fingerprint.
An unavailable or mismatched native predictor is a reported method failure; it is
never replaced silently by an approximate or simplified expression. Retain the
selected Java prediction vector and per-candidate numerical outcomes. Identical
symbolic exports can have distinct native outcomes, so numerical results are not
shared merely because their strings agree.

## Outcomes and reporting

For each arm and panel report all of the following with its denominator:

- Organizer recovery, strict symbolic identity and diagnostic timeouts.
- Strict numerical extrapolation: all predictions finite and real, with pointwise
  error at most `1e-8 + 1e-6 * abs(reference)`.
- Training-scaled external RMSE, using
  `max(1e-12, max(abs(train_y - median(train_y))))` as the scale. Any nonfinite
  prediction makes RMSE infinite. An extreme outcome is nonfinite RMSE or RMSE >1e6.
- Nonfinite draws and points, and numeric median/p95/p99/max, preserving infinities.
- Full ranked and distinct converted candidate counts, passing-candidate availability,
  selected rank and generator, and selected expression size/operation count.
- Fit failures, abstentions, timeouts, conversion failures and missing diagnostics.
- Actual fit/export and warmup time; median/p95/max/total and optional work consumed.
- Paired gains and losses against `shared` by draw and by family. Report lost earlier
  successes and introduced extreme outcomes with the same prominence as gains.

After freezing, classify failures into absent passing candidate, available but missed
candidate, numerical-only coefficient approximation, domain/extreme extrapolation,
and execution/scoring failure. These diagnostic classes may overlap. The primary
comparison asks whether `integrated-5` improves strict numerical success while
preserving recovery and avoiding additional extreme outcomes. Report a null or mixed
result explicitly. No private leaderboard estimate or significance claim is inferred
from this small final panel.

## Reproduction contract

Preparation and scoring are explicit Python commands outside the Maven lifecycle.
Fitting has a pure Java, opt-in Surefire study entrypoint, following the existing
study-test convention. Do not introduce the banned exec-maven-plugin or require a
host Python runtime for the ordinary Maven build. Reuse the existing Maven local
repository for builds. A report records commands, environment and source identities,
including any method failure that prevented a planned stage from running.
