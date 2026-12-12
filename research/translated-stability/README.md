# Isolated stability improvements: a frozen 2×2 diagnostic

The existing stable-candidate option provides a measurable, narrowly identified benefit.
On a deliberately enriched **96-draw development panel**, enabling it adds three strict
numerical successes and removes three nonfinite/extreme failures. A separate forward-exp
underflow repair adds two successes and removes six nonfinite failures, five of which also
cease to be extreme. Combining the interventions adds five successes, removes nine nonfinite
failures and removes eight extreme failures. No previously successful case in this panel is lost.

These are new fits and new measurements, not edits to the historical confirmation. The
768 original draws had already been investigated, and this subset deliberately contains
their problematic cases. **No new 768-draw score, unseen-family qualification, symbolic
recovery rate, or official competition result is claimed.**

## The comparison

The [protocol](PROTOCOL.md) was fixed before any new fit. All four arms use the same
translated search settings, training matrices, internal validation and
`parsimonious().or(result::best)` selection. The two independent switches are:

- The existing `withStableFormulaCandidates()` proposal generator, without a new formula rule.
- The forward `EXP`/`NEGATIVE_EXP` underflow correction in `OuterFunctionSearch`.

The original implementation is `d6187057d41058ffcc3994156e245424524ca775`. Its mathematical
and discovery production sources match main `dad307a37ccc36ccc7e904ea98b4241779931c9e`.
For the underflow arms, **only the math-algorithms classpath entry** is replaced. Its only
production source change is `OuterFunctionSearch`; the compiled changes are that class and
its nested `Link` enum. All other classpath entries remain the same original files. The
correction was subsequently committed as
`fafce0d4d6c54702cfbb5d8b55a6c304e2102a8d` in [PR #1670](https://github.com/carstenartur/Regelsuche/pull/1670).

A first runtime-binding preflight detected three unrelated search-memory source changes
in the complete main checkout. It was rejected **before any fit**. Its original freeze,
sources and explicit zero-fit abandonment record are retained in the archive. The final
freeze, SHA-256 `6d1af786b7e2f106dd4c6f1647ee1100e58ff5368b41d0fdf1e76c8f7d541fd0`, binds
the isolated classpaths, driver, protocol and exact observations.

## Development-panel results

Membership includes all 41 original translated extreme cases, the three previously lost
hits (two overlap), and 27 deterministic success controls plus 27 ordinary failure controls.
The resulting 96 cases include all 24 original nonfinite cases. The controls are sampled
from an already examined result, not an untouched holdout.

| Arm | Strict numerical successes | Cases with nonfinite predictions | Nonfinite prediction points | Extreme cases |
|---|---:|---:|---:|---:|
| translated | 27 / 96 | 24 | 1,675 | 41 |
| translated + stable candidates | 30 / 96 | 21 | 1,369 | 38 |
| translated + underflow repair | 29 / 96 | 18 | 1,424 | 36 |
| translated + both | 32 / 96 | 15 | 1,118 | 33 |

Every fit completed; there were no timeouts, missing predictions, retries or fallback models.
The stable option changes exactly three selected expressions. The underflow repair changes
none of the selected expressions: the measured differences are in the native evaluator.
The two effects are additive on this panel. Every single-intervention and combined comparison
has zero lost strict successes and zero newly introduced nonfinite or extreme cases.

Strict success requires every external point to satisfy
`abs(prediction-target) <= 1e-8 + 1e-6*abs(target)`. Extreme means a nonfinite scaled RMSE or
scaled RMSE greater than `1e6`; scaling uses only the training responses, including the
original overflow-safe median/deviation rule. A finite result is not automatically accurate.

### Where the improvements occur

The stable option selects the domain-preserving alternative to
`log(exp(v)*sin(u))/v` on the three seeds of **one known family**, `syneq_3565`.
All three obtain scaled RMSE zero on these recorded external observations. The new
candidate retains `sin(u)>0` and `v!=0` and uses the existing positive-zero normalization.
This is the previously motivated mechanism, now isolated from the unrelated adaptive search.

The underflow repair removes all invalid predictions in six cases:

| Case / seed | Previously nonfinite points | New scaled RMSE | Strict success after repair |
|---|---:|---:|---|
| `oeis_2809` / 2026121203 | 32 | 0.572700 | No |
| `syneq_888` / 2026121202 | 1 | 11.5132 | No |
| `syneq_2779` / 2026121202 | 4 | 0.511134 | No |
| `syneq_4759` / 2026121202 | 95 | 1.95931e-8 | Yes |
| `syneq_3278` / 2026121202 | 55 | 3.04166e41 | No; still extreme |
| `syneq_157` / 2026121201 | 64 | 2.34088e-73 | Yes |

Thus only two of these six repaired failures become accurate discoveries. In particular,
making `syneq_3278` finite does not repair its very large extrapolation error. The remaining
33 extreme cases consist of **15 nonfinite cases and 18 finite extreme cases**. Their
case-level values, model families and expressions are retained in [scores.tsv](evidence/scores.tsv).
The subsequent read-only diagnosis below distinguishes what those remaining failures mean.

### The remaining 33 extreme cases

The [complete residual analysis](evidence/residual-causes/residual-causes.md) accounts for
all 33 cases without a new fit or reselection. Fourteen retained portable trees reproduce
their native outputs at all 1,984 recorded external inputs. Nineteen models have opaque
evaluators; their expression strings are not substituted for their executable implementations.

| Observed category | Cases | What the retained evidence establishes |
|---|---:|---|
| Nonfinite, portable tree | 1 | Six inputs have `x0=0`; the actual `log(x0)` subtree and complete predictor return negative infinity. |
| Nonfinite, opaque evaluator | 14 | 1,112 recorded NaNs; their first failing internal operation is not recoverable from this archive. |
| Finite, constant predictor | 5 | Three zero models and two minus-one models miss the external targets. |
| Finite, affine portable predictor | 1 | A training-compatible straight line misses the external growth. |
| Finite, nonlinear portable predictor | 7 | The native output remains finite but disagrees with the external targets. |
| Finite, opaque predictor | 5 | Measured finite errors; no archived executable decomposition. |

There is no observed zero denominator among the portable trees at these recorded points;
this is not a proof of pole freedom elsewhere. One model contains an overflowing exponential
at 64 points but still returns finite outputs after division. Its largest external error is
at a different point. An overflowing intermediate therefore does not, by itself, explain
the whole prediction failure.

For **11 of the 18 finite extreme cases**, including all five constant models, the training
scale reaches the fixed `1e-12` floor. Then an absolute RMSE above `1e-6` already exceeds
the scaled extreme threshold. The category contains both an almost-correct finite predictor
with absolute RMSE `1.25852e-4` and the `syneq_3278` predictor with absolute RMSE `3.04166e29`.
The analysis reports absolute errors and target/prediction ranges alongside the original
unchanged score. No threshold or normalization is revised after seeing the results.

Four of the seven cases that had newly become extreme in the historical translated
comparison are now repaired: the three `syneq_3565` draws and `syneq_4759`/2026121202.
The remaining three are `syneq_4422`/2026121203 (finite, scaled RMSE about `1.001e6`),
`oeis_2809`/2026121201 (the verified `log(0)` boundary) and `syneq_3278`/2026121202
(now finite, still about `3.042e41`).

The historical translated portfolio records supply a further limitation: among the 33
remaining extreme cases, only `syneq_3278`/2026121202 had strictly successful alternatives
in its old portfolio (333 of 351 candidates). The other 32 had zero recorded successful
candidates. This uses the original native candidate evaluation; the present study does not
rescore every nonstable alternative under the repaired runtime. It therefore is not a new
oracle-availability measurement and cannot by itself specify a better selection rule.

The next hypotheses are consequently separate: apply the existing domain checks to a
declared deployment range; expose ambiguity when training targets contain little variation;
and preserve executable native diagnostic information for opaque models. None is already a
validated improvement. A new experiment must set its data, domains and decision rules before
fitting. This diagnosis does not justify clipping outputs or cancelling poles.

## New constructed discovery observations

Four predefined families at three fresh seeds produced 12 new training/test pairs. The data
were generated only after the protocol had fixed their formulas, distributions, seeds and
metrics. The motifs were selected to examine the proposed mechanisms, so these are designed
controls rather than unrelated unseen symbolic families.

| Constructed family | translated | translated + stable | Effect of underflow repair |
|---|---:|---:|---|
| `log-product` | 3 / 3 | 3 / 3 | No change |
| `root-ratio` | 0 / 3 | 3 / 3 | No change |
| Affine control | 3 / 3 | 3 / 3 | No change |
| Independent-noise control | 0 / 3 | 0 / 3 | No change |
| **Total strict successes** | **6 / 12** | **9 / 12** | **Same with or without repair** |

All three new gains occur for `sqrt(log(u)/(v*v))` at large and small nonzero magnitudes of
`v`. Stable candidates use `sqrt(log(u))/abs(v)`, retaining the sign of the nonnegative root
and the pole at zero. Nonfinite cases decrease from three to zero, invalid prediction points
from 282 to zero, and extreme cases from three to zero. On these new `log-product` draws,
the baseline already selects a suitable `inner_factor` model; they add no further gain.

## Supplied-formula mechanism checks

The separate component experiment supplies a source formula to the existing proposal
generator. **It does not discover a law.** Six formula patterns crossed with eight fixed
coefficient pairs yield 48 cases, each with 64 newly generated fitting observations and
128 external stress points. Twenty-four rejection evaluations cover eight excluded structural
templates, repeated across three coefficient settings; some of those templates are unchanged
by the coefficient setting. They are not 24 independent symbolic structures.

Both classpaths produce the same result:

- All 48 eligible proposals are admitted by the unchanged fitting-row compatibility gate.
- All 6,144 revised stress predictions meet the predefined relative tolerance; none is nonfinite.
- The original supplied formulas have 5,120 nonfinite predictions and 1,024 rounded zeros at
  nonzero targets. All 6,144 fail the stricter component tolerance before transformation.
- All 104 tested genuine domain violations remain nonfinite, including signed-zero poles,
  nonpositive logarithm factors and negative radicands.
- All 24 ineligible-template evaluations are rejected.

The underflow correction also retains the pre-existing rejection of nonfinite **inner**
predictions before applying the outer exponential. It therefore does not convert an inner
pole represented by negative infinity into zero. The inverse training transform for an
outer logarithm still requires a positive finite exponential. Positive exponential overflow
remains an invalid prediction.

## Evidence and integrity

Each of the 432 SDK attempts ran in a fresh JVM with one active processor and 768 MiB heap,
with at most two cases in parallel. The 45-second bound covers fitting and selection freeze.
Median fit times on the development panel were 1.110, 1.130, 1.087 and 1.118 seconds in the
table's arm order; maximum fit time was 2.250 seconds. These cold-process measurements are
descriptive, not a speed benchmark.

The worker receives only training observations for discovery. It writes the selection,
ranked metadata and training prediction hashes before acknowledging `FIT_FROZEN`. It then
receives external **inputs without targets** and evaluates the actual retained model objects.
The scorer opens targets only after every prespecified SDK attempt has ended. Opaque native
models are not replaced with parsed expressions or refitted for prediction.

The [final audit](evidence/audit-reviewed.json) checks 324 input hashes, 108 target-free probe matrices,
432 selection hashes, all ranked selections and all 432 scored endpoint rows. An independent
norm calculation agrees within `6.49e-16` relative error. All 96 baseline expressions and
training fingerprints match the original confirmation, and all 96 external prediction
vectors reproduce their finite bits and nonfinite positions. NaN payload bits are not treated
as separate numerical results. The historical files remain unchanged.

A second [independent review](evidence/independent-review.md) checked all 2,737 recorded
artifact hashes and 25 distinct classpath entries containing 7,027 files, reconstructed the
endpoints from raw native vectors and confirmed the paired tables. The reviewer also identified
that the initial auditor recorded baseline mismatches without making them fatal. The auditor
now rejects any nonempty mismatch list; the original audit is retained. A fresh read-only audit
still passes 96/96. A [negative control](evidence/auditor-controls.json) changes one finite value
by one ulp in a copy of the historical vectors: the hardened auditor rejects it and creates no
success report. The [review addendum](evidence/independent-review-addendum.md) checks this fix.
No fit or scoring result was repeated or changed.

Key machine-readable records are [freeze.json](evidence/freeze.json), the compact
[case table](evidence/panel.tsv), [scores.tsv](evidence/scores.tsv) and
[summary.json](evidence/summary.json). The exact full panel and original inventory are retained
as [panel.json.gz](evidence/panel.json.gz) and [inventory.tsv.gz](evidence/inventory.tsv.gz).
The readable TSV copies use quoted fields and LF line endings for repository review. Every
parsed cell equals the original, as recorded in
[presentation-transforms.json](evidence/presentation-transforms.json). The exact scored
bytes are preserved in [scores-original.tsv.gz](evidence/scores-original.tsv.gz); those
original bytes carry the hash used by the frozen summary and audits. The saved ZIP retains
the original presentation formats. No numerical field or recorded result is changed.
The complete `Regelsuche-Stabilitaetsstudie-2026-12-12.zip` is retained separately from Git
with the task's saved evidence. It includes the raw attempts, all native vectors, original
development inputs/portfolios, newly generated matrices, component outputs, source snapshots
and abandoned preflight. Its checksum, byte size and file inventory are recorded in
[archive-index.json](evidence/archive-index.json). It is a new evidence artifact; it does not
replace a historical benchmark archive. The private raw archive is not publicly downloadable
from this repository; all aggregate tables and reproduction sources are included here.

## Optional SDK composition and next qualification

The measured composition is available through the existing SDK option. No additional
production option or profile default is introduced:

```java
var translated = EquationSearchOptions.broadSearch()
    .withJointCoordinatePairs().withSearchDiagnostics()
    .withRecombinedResponses().withExpandedCoordinateLaws()
    .withProjectedCoordinateLaws().withShortDecimalCoefficients()
    .withNestedCoordinateLaws().withInnerCoordinateCoefficients()
    .withSharedSubexpressions().withTranslatedResponses();
var options = translated.withStableFormulaCandidates();
var result = RegelsucheDiscovery.discoverEquationsWithOptions(inputs, targets, options);
var selected = result.parsimonious().or(result::best);
```

The evidence supports this optional composition for the tested mechanisms. It does not show
how it changes all 768 draws, unrelated families or a competition leaderboard. A broader
evaluation must freeze new membership and observations before fitting, preserve ordinary
success controls and report finite-but-wrong predictions separately from numerical failures.
Any further response to the remaining tail should distinguish incorrect domain selection
from representational overflow; the present option deliberately keeps genuine poles.

## Reproduction

The source used for the published component measurements is retained unchanged in
the raw archive and as
[StableMechanismStudy.original.java.gz](evidence/component-driver-refactor/StableMechanismStudy.original.java.gz).
After the study, the first integration CI rejected one method in this driver for
exceeding the existing complexity limit. The current reproduction source extracts
only source-formula and stress-point construction into separate methods. The
[separate maintenance record](evidence/component-driver-refactor/README.md) binds
the original failure, both source versions and the complete component-output comparison.
It does not replace the original study freeze or any measured discovery result.

Use the retained original runtime and the underflow-patched math-algorithms classes. The
archive contains the necessary 96 original development matrices and portfolio records under
`original/`; the original runtime freeze is included. Java 25 and the recorded Maven
dependencies/classpaths must be available. The prepare step compiles the small drivers with
`-Xlint:all -Werror`, binds the files and refuses to reuse an existing output directory.

```bash
python3 study.py prepare \
  --original /path/to/retained-or-extracted/original \
  --runtime-freeze /path/to/original-runtime-freeze.json \
  --java-home /path/to/jdk25 \
  --underflow /path/to/underflow-checkout \
  --out /path/to/new-study-run
python3 study.py run --out /path/to/new-study-run --workers 2
python3 study.py mechanisms --out /path/to/new-study-run
python3 study.py score --out /path/to/new-study-run
python3 audit.py --out /path/to/new-study-run
```

The original compiled classpath paths are read from the runtime freeze. A relocated rebuilt
runtime needs its own accurate binding file and a new freeze; it must not impersonate the
recorded execution. `run --arms` can partition the four arms between coordinators, but the
combined concurrency must remain at most two cases. Targets are scored only after all four
arms have completed. Existing attempts and scoring files are never silently overwritten.
