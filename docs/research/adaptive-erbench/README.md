# Integrated ERBench evaluation

This experiment compares the existing `joint` and `shared` profiles with three
optional adaptive-search budgets. The [preregistered protocol](protocol.md) fixes
the panels, arms, controls, resource limits and reporting rules. The primary
comparison is `integrated-5` against `shared`; larger budgets are sensitivity checks.

**The new profile does not justify replacing `shared`.** It adds no strict
numerical successes on the constructed controls, retained regression cases or
the final 34 draws. On the final panel, it adds one nonfinite selected outcome
and takes 53.6% more fit/export time. The additional search and stable formula
options remain opt-in. The diagnostic interfaces and reproducible evaluation
make this negative result visible; they are not themselves a score improvement.

The [complete execution report](evidence/evaluation-report.md) records all metrics,
changed selections, runtime conditions and limitations. The [evidence index](evidence/README.md)
links directly to reviewable tables, independent audits and the complete hashed archives.

The primary source is
[`190a0c4188114096bb4aae37783d9d2a66f3b149`](https://github.com/carstenartur/Regelsuche/commit/190a0c4188114096bb4aae37783d9d2a66f3b149),
tree `9c3c94a81e8e0aba7350919572194dd7be1093c5`. Its source/build freeze binds
11,616 files and has SHA-256
`93ff430efc761924136eb4347978ac1c32c90e63d65d183880245ce881004d7e`.
The integrated scientific/SDK suite passed 457 executed tests, with 44 opt-in
studies disabled. Native extraction, artifact validation, eight capability
controls and seventeen hotspot checks passed with the existing quality limits.

The first run at `cb38d23b` is retained as **superseded, unscored evidence**.
Its scorer stopped before a completed score table; independent synthetic checks
also found a scale-calculation overflow. The [correction disclosure](scorer-correction.md)
records both fixes, the strengthened evidence bindings and the replacement run.
Required method extractions preserve the search and native prediction steps.
The primary run repeats the registered panels and budgets on the corrected,
qualified source. The final 34 draws remained unopened during those changes.

The 448 exposed regression matrices can be restored immediately. The final 34
draws from 17 unexposed families require a verified source/build freeze. Every
selected expression, ranked portfolio, typed native predictor and training-only
trace is hashed before external data are opened. Native Java predictions determine
numerical success; the organizer's evaluator separately determines symbolic recovery.

## Final unused public families

These are all 34 registered draws from the remaining 17 families. They were
generated only after the primary source/build freeze and the successful bound
comparison with the unchanged actual-main baselines. All five profiles were
fitted and frozen before their external evaluation. No search parameter, formula
rule or selection rule was changed after opening this panel.

| Arm | Native numerical /34 | Organizer recovery /34 | Strict identity /34 | Passing candidate present /34 | Fit/export total (s) |
| --- | ---: | ---: | ---: | ---: | ---: |
| `joint` | 3 | 0 | 0 | 5 | 15.314451 |
| `shared` | 12 | 7 | 6 | 12 | 36.323796 |
| `integrated-1` | 12 | 7 | 6 | 12 | 41.709573 |
| **`integrated-5` (primary)** | **12** | **7** | **6** | **12** | **55.800274** |
| `integrated-45` | 12 | 7 | 6 | 12 | 57.003172 |

All three integrated profiles have zero paired numerical, recovery, identity or
availability gains and losses against `shared`. They also introduce the same
additional extreme, nonfinite selected case: `syneq_1293`, seed 99173. Extreme
outcomes rise from 4 to 5; nonfinite outcomes from 1 to 2. A newly selected
`multi_coordinate` model contains `sqrt(sin(x_1) - 0.1633171813105434)` and is
nonfinite on 28 of the 128 external points. The former selection is finite with
scaled RMSE 0.0163578. Neither selection passes the strict numerical criterion.
This is a loss in extrapolation reliability, even though the solved-case count
does not change.

For `shared` and each integrated profile, all 12 cases containing a numerically
successful candidate are selected successfully. The other **22 draws lack a
passing candidate**. This points to candidate generation or fitting as the main
remaining limitation on this panel; changing the ranking alone cannot recover
those absent equations. Increasing the registered budget does not increase
coverage. It also does not remove the introduced domain failure.

A read-only input check after scoring also identifies limits in these draws.
Both `oeis_828` draws have constant input columns throughout training and are
unsolved by every profile. One of the twelve numerical hits, `syneq_2274` with
seed 41871, has zero training targets and external magnitudes no larger than
4.45e-79. The registered absolute tolerance accepts a near-zero predictor there,
while recovery and identity remain zero. These cases stay in the original counts;
they do not establish twelve symbolically recovered laws. The full input diagnostic
is retained with the evidence, including the analogous small-response regression
case. No case is excluded and no scoring threshold is changed retrospectively.

Strict identity is confirmed in six cases. Six further identity diagnostics time
out for `shared` and each integrated profile; `joint` has seven such timeouts.
Those outcomes remain unconfirmed, with their full diagnostics retained. All 170
fits completed, and every selected and ranked native predictor was available.
The two draws per family are related, so these fractions are a limited public
confirmation panel and cannot be advertised as an overall ERBench score.

## Previously exposed regression families

All 448 draws from 224 earlier families were regenerated with their original
training hashes. The independently frozen actual-main comparison reproduced all
448 chosen expressions and every ordered family/expression portfolio for both
`joint` and `shared`: 138,103 and 156,057 ranked entries respectively. There were
no changed choices, changed ordered portfolios or incomplete baseline fits.

| Arm | Native numerical /448 | Organizer recovery /448 | Strict identity /448 | Passing candidate present /448 | Extreme / nonfinite selected draws |
| --- | ---: | ---: | ---: | ---: | ---: |
| `joint` | 73 | 21 | 13 | 80 | 23 / 14 |
| `shared` | 179 | 99 | 93 | 189 | 24 / 16 |
| `integrated-1` | 179 | 99 | 93 | 189 | 22 / 14 |
| **`integrated-5` (primary)** | **179** | **99** | **93** | **189** | **22 / 14** |
| `integrated-45` | 179 | 99 | 93 | 189 | 22 / 14 |

There are no paired numerical, recovery, identity or availability gains or losses
against `shared`. The two removed extreme/nonfinite outcomes are the two seeds of
**one previously exposed family**, `syneq_81`. Both new selections come from
`multi_coordinate`. They remain strict numerical failures, with scaled RMSE about
875.1623 and 3.61437. This is a limited stability improvement, not two recovered
equations or evidence for a separate stable-rewrite benefit.

The primary profile changes nine selected expressions: seven have lower external
scaled RMSE and two have higher RMSE. The deteriorations are `oeis_875`, seed
99173 (0.000271769 to 0.000494070), and `syneq_1434`, seed 99173 (40.62545 to
86.16627). `integrated-1` changes eight choices, with six improvements and the
same two deteriorations. `integrated-45` has the same changed choices and outcomes
as the primary profile. Every change remains a strict failure on both sides.
The complete IDs, selections and vectors are retained in the paired audit.

For `shared` and each integrated profile, 259 failed draws have no passing
candidate, and ten have a passing candidate that is not selected. These are
distinct diagnoses; their counts do not increase or decrease here. The identity
diagnostic times out on 64 `joint`, 49 `shared` and 51 draws per integrated profile.
All counts of confirmed identity remain explicit lower bounds on what the timed
symbolic procedure has established. All 2,240 fits completed and every retained
native candidate was reconstructed.

## Observed cost of the optional search

These are paired-profile fit/export totals from the same primary run, excluding
separately recorded worker startup and scoring. They are not hard API deadlines
or repeated measurements of a universal speed ratio.

| Profile | Controls: seconds / change versus shared | Regression: seconds / change | Fresh: seconds / change |
| --- | ---: | ---: | ---: |
| `shared` | 68.046 / baseline | 254.403 / baseline | 36.324 / baseline |
| `integrated-1` | 72.419 / +6.4% | 289.696 / +13.9% | 41.710 / +14.8% |
| **`integrated-5`** | **83.794 / +23.1%** | **399.723 / +57.1%** | **55.800 / +53.6%** |
| `integrated-45` | 90.297 / +32.7% | 437.226 / +71.9% | 57.003 / +56.9% |

The longer allowance does not mean every fit consumes that many seconds. Work
limits and the adaptive stopping heuristic usually finish earlier. The separately
recorded actual-main run verifies baseline choices and portfolios; its timings
must not be substituted into this table, because it used the earlier export
harness. Detailed median, p95, maximum, startup and stage/refit counts are retained
in each panel's `summary.json` and row-level evidence.
Scoring duration was not measured as a separate outcome; it is excluded from the
solver-cost table. Its diagnostics and observed resource conditions are retained.

## Constructed controls

The controls contain twelve constructed families, four seeds and two column orders:
96 draws on 48 underlying family/seed designs. The eight independent-noise draws
have no reference equation, so the symbolic denominator is 88.

| Arm | Native numerical /96 | Organizer recovery /88 | Strict identity /88 | Passing candidate present /96 | Fit/export total (s) |
| --- | ---: | ---: | ---: | ---: | ---: |
| `joint` | 64 | 8 | 4 | 72 | 30.251332 |
| `shared` | 76 | 40 | 40 | 84 | 68.045806 |
| `integrated-1` | 76 | 40 | 40 | 84 | 72.418742 |
| **`integrated-5` (primary)** | **76** | **40** | **40** | **84** | **83.793743** |
| `integrated-45` | 76 | 40 | 40 | 84 | 90.296961 |

All three integrated profiles select the same expression strings and byte-identical
Java prediction vectors as `shared` on all 96 draws. There are no paired gains or
losses in these metrics. The primary profile adds 15.747937 seconds, or 23.1%, to
fit/export time. This is the observed cost in one run, not a statistically estimated
runtime ratio. The improvement from `joint` to `shared` was already present on the
baseline and is not a result of this change.

For `shared` and the integrated profiles, the 20 numerical misses comprise eight
independent-noise draws, four weighted-sine draws without a passing candidate and
eight deliberately nonidentifiable draws with a passing candidate in the portfolio.
In the last group, training enforces `x1=2*x0`, so `x0+x1+x2` and `3*x0+x2` cannot be
distinguished from those observations. External candidate availability therefore
does not establish that the selector could have identified the intended law.

All 480 fits and selected native evaluations completed. There are no nonfinite or
extreme **selected** outcomes, missing native candidates or scorer failures. Eighteen
`integrated-1` fits reached the cooperative `TIME_LIMIT` while retaining a valid
overall result. This is distinct from a process timeout. An independent audit
recomputed the numerical criterion and scaled RMSE from all 92,160 saved selected
predictions, and verified the source, fit, native and external-input hashes. See the
[evidence index](evidence/README.md) for the full tables and audit.

## Runtime and source

Use Java 25, Maven 3.9.9 or later and the existing Maven local repository. Preparation
and scoring require Python with NumPy, SciPy, pandas, scikit-learn, SymPy, tqdm, zss
and zss's `six` dependency. The executed report records exact installed versions.
Keep the public ERBench checkout unmodified at
`95bf15c27de68c3f170ca6140d2e4a811c60344f`.

The Maven entrypoint is the opt-in `AdaptiveErbenchStudyTest`, following the existing
study-test convention. The ordinary Maven lifecycle does not run Python, fetch data
or execute the study. No exec-maven-plugin is used.

From the repository root, set `work`, `src`, `python`, `cache` and `baseline` to absolute paths.
`work` is a new output directory, `src` is the pinned public checkout, `python` is
the prepared Python executable and `cache` is the existing Maven repository.
`baseline` contains the independently frozen actual-main joint/shared run at
`60b093012bc27fbe1589c55eb1501ed5a52a4bd1`, using the original `ErbenchRegressor`.
Set `core` to one allowed logical CPU, shown by `os.sched_getaffinity(0)`, rather
than using the host CPU count. All fitting JVMs have one active processor and
768 MiB heap.

```bash
mkdir -p "$work"
mvn -o -B -ntp -Dmaven.repo.local="$cache" -pl regelsuche-discovery-sdk -am \
  -Dtest=AdaptiveErbenchStudyTest -Dadaptive.erbench.study=true \
  -Dadaptive.erbench.classpath="$work/classpath.txt" test
"$python" docs/research/adaptive-erbench/prepare.py regression "$work/regression" --source "$src"
"$python" docs/research/adaptive-erbench/prepare.py controls "$work/controls"
```

The first Maven invocation also checks that the typed archive preserves a binary64
constant and Java overflow that symbolic simplification could erase. It exports the
resolved test classpath, including external dependencies, without fitting any dataset.
To run an individual anonymous training directory entirely through Maven, also supply
`-Dadaptive.erbench.train=/absolute/train`,
`-Dadaptive.erbench.output=/absolute/new-output`, and
`-Dadaptive.erbench.arm=shared` (or another registered arm). Run Maven under an
appropriate OS CPU-affinity restriction for this direct entrypoint. This writes
predictions, portfolios and traces, without reading any reference or scoring data.

## Freeze and fit

Commit the integrated solver and the harness before freezing. The source manifest
hashes the tracked runtime sources, protocol, compiled classes and classpath JARs.
Changing a frozen source or binary makes verification fail. Restoring regression
matrices also checks all 448 anonymous IDs and training hashes against the archived
parsimonious-selection study.

```bash
"$python" docs/research/adaptive-erbench/run.py freeze-source "$work/source-freeze.json" \
  --classpath-file "$work/classpath.txt"
for panel in controls regression; do
  "$python" docs/research/adaptive-erbench/run.py fit "$work/$panel" \
    --source-freeze "$work/source-freeze.json" --core "$core"
  "$python" docs/research/adaptive-erbench/run.py freeze "$work/$panel" \
    --source-freeze "$work/source-freeze.json"
done
"$python" docs/research/adaptive-erbench/compare_main.py "$baseline" "$work/regression"
"$python" docs/research/adaptive-erbench/prepare.py fresh "$work/fresh" --source "$src" \
  --source-freeze "$work/source-freeze.json" \
  --main-equivalence "$work/regression/main-equivalence.json"
"$python" docs/research/adaptive-erbench/run.py fit "$work/fresh" \
  --source-freeze "$work/source-freeze.json" --core "$core"
"$python" docs/research/adaptive-erbench/run.py freeze "$work/fresh" \
  --source-freeze "$work/source-freeze.json"
```

The preparation command stores reference data separately. Fit workers receive only
anonymous matrices. The runner reverses arm order across segments and restarts a
worker after a timeout, preserving the failed row. The same 45-second process ceiling
applies to all arms. The 1-, 5- and 45-second adaptive allowances govern cooperative
additional search; they do not stop the guaranteed baseline early. Actual runtime
and executed refits are reported, even when they exceed a short optional allowance.

## Native numerical and symbolic evaluation

Only after all five arms in a panel are frozen may the scoring directory be assembled.
Each portable candidate retains its typed operation tree, literal bits and training
prediction fingerprint. Native replay reconstructs that tree without symbolic
algebra. An opaque candidate is recovered only by matching the unchanged fixed
baseline's family, expression, complexity, parameter count and every training
prediction bit. Failure to recover it is explicit. No adaptive timed search is replayed.

```bash
export SYMPY_GROUND_TYPES=python OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1
for panel in controls regression fresh; do
  "$python" docs/research/adaptive-erbench/run.py native "$work/$panel" --core "$core"
  "$python" docs/research/adaptive-erbench/pack.py freeze-inputs "$work/$panel" "$src" \
    --phase after-native-before-scoring
  "$python" docs/research/adaptive-erbench/evaluate.py "$src" "$work/$panel" --workers 4
  "$python" docs/research/adaptive-erbench/run.py verify "$work/$panel"
done
```

The native stage saves the actual selected Java prediction vector and per-candidate
numerical outcomes. `scores.tsv` records both native numerical success and the
older exported-expression check, so a change of execution semantics stays visible.
For all primary panels, external-input hash manifests were captured after native
evaluation and before symbolic scoring; fitting evidence had already been frozen.
Identical submitted expressions share one symbolic scoring result per draw; they
do not automatically share numerical results. Independent identity-diagnostic
timeouts and missing native reconstructions remain visible in the report.

Outputs include `summary.json`, selected `scores.tsv`, candidate `availability.tsv`,
the initial `frozen.json`, native prediction hashes and the full frozen raw portfolios
and traces. The report must separate the constructed controls, exposed regression
panel and final holdout. The five-second integrated preset is primary; selecting the
best observed budget after scoring would change the question.

## Interpretation limits

**Recovery is not strict identity.** The pinned organizer's
[`recovery` implementation](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/blob/95bf15c27de68c3f170ca6140d2e4a811c60344f/src/metrics.py)
also accepts a constant additive difference or a nonzero constant multiplicative
ratio. Four extra `joint` recovery hits on the controls have a tiny constant offset;
they do not pass strict identity. Identity concerns the exported mathematical
expression, while numerical success concerns the saved Java predictions. An identity
diagnostic timeout means unconfirmed identity, not proof of inequality.
The upstream constancy helper also has a two-second timeout that returns false;
the separate identity diagnostic has its own four-second limit. Consequently a
zero recovery result need not establish mathematical inequivalence, and the
explicit identity-timeout counts are not an inventory of every bounded symbolic
operation. Organizer recovery is read from its own result, not inferred from the
separate relation labels.

The main baseline after integration must reproduce actual-main choices and ordered
family/expression portfolios before a diagnostics-only comparison is trusted.
`compare_main.py ACTUAL_MAIN_DIRECTORY REGRESSION_DIRECTORY` verifies that condition
against the separately frozen 448-draw actual-main run and fails on any changed choice,
ordered portfolio or incomplete fit. Run this gate before generating the final holdout.
This verifies the selection and ordered exported portfolio; it does not claim that
the older main's native prediction bits have independently been compared.
The final holdout has only 17 families with two related draws each. It supports a
limited confirmation check, not a precise overall ERBench percentage. Candidate
availability is an oracle diagnosis computed after freezing and never a selection
rule. Missing native predictors, failed fits or scorer problems make the relevant
comparison incomplete; a report must not conceal them as ordinary mathematical misses.

The Java per-candidate `scaled_rmse` field is auxiliary. In the retained source
revision `190a0c4188114096bb4aae37783d9d2a66f3b149`, an extreme finite training spread
can overflow its binary64 scale and incorrectly produce zero error. Subsequent
native replay code uses a half-magnitude representation only when the scale would
overflow; ordinary finite-scale arithmetic is unchanged. Nonfinite training
responses are rejected. This correction applies to newly frozen executions, not to
the retained archives, manifests or results. The canonical selected RMSE and extreme
flag are recomputed from saved vectors with the corrected Python scale calculation.
Candidate availability uses its separate pointwise success and nonfinite checks. A complete
availability row for a failed fit must still be read with its fit status; an empty
portfolio cannot establish successful execution. Work counters for a failed process
can be partial, and its retained logs are the evidence for that limitation.

## Complete compressed evidence

The completed v2 panels and the independent actual-main baseline are retained as
eleven unchanged storage files (**66,268,844 bytes**) in the fixed Git commit
[`2897509b4299c7793bd53884fd9b4b6fd3c400e4`](https://github.com/carstenartur/Regelsuche/commit/2897509b4299c7793bd53884fd9b4b6fd3c400e4).
Current checkouts keep the reviewable tables, audits, original archive index and
frozen study programs. Restore the complete archive bodies only when needed:

```bash
evidence_output=$(mktemp -d)
python3 scripts/maintenance/restore-historical-evidence.py --group erbench --output "$evidence_output/restored"
```

Run this from the repository root. The helper restores the original repository-relative
paths below `$evidence_output/restored`. Follow the [evidence guide](evidence/README.md#restore-reassemble-and-verify-v2-and-main-baseline)
to concatenate the restored parts and run the unchanged SHA-256 and `pack.py verify`
checks. The [immutable history index](evidence/ARCHIVE-HISTORY.md) links all eleven
files and retains the separate v1 anchor and **SUPERSEDED / UNSCORED** classification.
The storage move changes no experiment, source/build freeze or scientific result.

`pack.py create PANEL_DIRECTORY OUTPUT.tar.xz` retains all frozen choices,
portfolios, typed trees, diagnostics, native selected vectors and score tables. It
groups files by draw so identical portfolios compress together without modifying their
original bytes or hashes. Regenerable training/external matrices are represented by
their pinned source, panel specification and hashes. Use `--baseline` to package the
separate actual-main predictions. The command reports raw and compressed sizes before
an artifact is added to the repository.

`pack.py verify OUTPUT.tar.xz` checks the portable `contents.sha256` manifest and the
original fit/native/source-freeze bindings without depending on this execution host's
absolute paths. It does not rerun the model or the scorer. Separate archives keep the
controls, exposed regression data and final holdout visibly distinct.
