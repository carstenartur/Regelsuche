# Integrated ERBench evaluation

This experiment compares the existing `joint` and `shared` profiles with three
optional adaptive-search budgets. The [preregistered protocol](protocol.md) fixes
the panels, arms, controls, resource limits and reporting rules. **No result is
claimed until the frozen experiment has completed.**

The 448 exposed regression matrices can be restored immediately. The final 34
draws from 17 unexposed families require a verified source/build freeze. Every
selected expression, ranked portfolio, typed native predictor and training-only
trace is hashed before external data are opened. Native Java predictions determine
numerical success; the organizer's evaluator separately determines symbolic recovery.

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
Choose
an allowed logical CPU, shown by `os.sched_getaffinity(0)`, rather than the host CPU
count. All fitting JVMs have one active processor and 768 MiB heap.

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
  "$python" docs/research/adaptive-erbench/evaluate.py "$src" "$work/$panel" --workers 4
  "$python" docs/research/adaptive-erbench/run.py verify "$work/$panel"
done
```

The native stage saves the actual selected Java prediction vector and per-candidate
numerical outcomes. `scores.tsv` records both native numerical success and the
older exported-expression check, so a change of execution semantics stays visible.
Identical submitted expressions share one symbolic scoring result per draw; they
do not automatically share numerical results. Independent identity-diagnostic
timeouts and missing native reconstructions remain visible in the report.

Outputs include `summary.json`, selected `scores.tsv`, candidate `availability.tsv`,
the initial `frozen.json`, native prediction hashes and the full frozen raw portfolios
and traces. The report must separate the constructed controls, exposed regression
panel and final holdout. The five-second integrated preset is primary; selecting the
best observed budget after scoring would change the question.

## Interpretation limits

The main baseline after integration must reproduce actual-main choices and ordered
family/expression portfolios before a diagnostics-only comparison is trusted.
`compare_main.py ACTUAL_MAIN_DIRECTORY REGRESSION_DIRECTORY` verifies that condition
against the separately frozen 448-draw actual-main run and fails on any changed choice,
ordered portfolio or incomplete fit. Run this gate before generating the final holdout.
The final holdout has only 17 families with two related draws each. It supports a
limited confirmation check, not a precise overall ERBench percentage. Candidate
availability is an oracle diagnosis computed after freezing and never a selection
rule. Missing native predictors, failed fits or scorer problems make the relevant
comparison incomplete; a report must not conceal them as ordinary mathematical misses.

## Complete compressed evidence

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
