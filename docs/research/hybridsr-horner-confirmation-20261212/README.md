# Isolated Horner portability confirmation

The Horner bridge in `a24460afbedbaa3ac1f9234480ecb73337bf0596` preserves
native polynomial prediction arithmetic while exposing their existing typed
trees as portable formulas. `FormulaTreeOps.withinBounds` excludes opaque
formulas from provider seeds, so the change can alter both the initial seed
inventory and later INTERACTIVE archives. Native arithmetic tests alone do
not resolve that search-level risk.

This confirmation applies exactly two production files from that commit to
HybridSR base `f8997abb8631c48231034d320a5fb2a63ffcdc57`:
`ScientificFormula.java` and `UnivariateEquationSearch.java`. The retained
`horner-bridge.patch.gz`, `source-binding.json` and pre-run `source-sha256.txt`
bind that exact combination. The three existing test harnesses, their data,
budgets, protocols and selectors are unchanged. Concurrent SCoPe/inverse/SDK
changes are outside this isolated confirmation.

The compressed unified patch preserves the exact bytes applied for the replay;
its compressed and uncompressed hashes are recorded in the source binding.
Apply it only to an isolated checkout of the declared base, for example with
`gzip -dc /absolute/path/horner-bridge.patch.gz | git apply`, then check
`source-sha256.txt` from that checkout before reproducing the run.

The original 252/72/192 result files remain unchanged. Current output uses
separate filenames in this directory and is compared against the reference
checksums recorded before execution. This is a replay of development panels,
not fresh independent benchmark evidence.

## Minimal reproducible checks

The two outcome panels are necessary for the new portability boundary:

- `DynamicSparseEquationStudyTest`: 252 searches, covering the broad native
  reference, bidirectional and fixed/growing dictionary providers, FAIR and
  INTERACTIVE in both orders. It freezes `result.best()` before external scoring.
- `DynamicSparseBeamStudyTest`: 192 searches, covering the native reference,
  greedy, marginal-QR and beam options, growth 0/2, noise and the frequency
  negative class. It separates selected outcomes from provider/pool coverage.

`DynamicSparsePipelineDiagnosisTest` adds 72 searches only to attribute changed
proposal, common-fit, retention or selection behavior. Its prior measured
runtime was about 20 seconds, so the isolated confirmation includes it alongside
the two outcome panels. Prior pure test times were 62, 60 and 20 seconds; one
combined reactor invocation avoids repeated compilation/setup. These are
shared-host estimates, not runtime guarantees.

From a checkout with the declared source combination, create a fresh absolute
output directory and run:

```sh
mvn -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=DynamicSparseEquationStudyTest,DynamicSparsePipelineDiagnosisTest,DynamicSparseBeamStudyTest \
  -Dregelsuche.dynamic.study.output=/absolute/output/dictionary-results.tsv \
  -Dregelsuche.dynamic.diagnosis.output=/absolute/output/diagnosis-results.tsv \
  -Dregelsuche.dynamic.beam.output=/absolute/output/beam-results.tsv \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

For the minimal outcome-only run, omit `DynamicSparsePipelineDiagnosisTest`
and its output property. All paths must name a new directory: do not overwrite
the historical tables. The Java 25 workspace run used `-o` to use the cached
Maven dependencies; the command above is otherwise the same portable invocation.

After execution, `python3 compare.py` from this directory verifies original
reference hashes, case identities and row counts, then compares every field
except elapsed seconds. Selected error comparisons use the existing 1e-10
floor and 1% relative improvement rule; formula changes and intermediate work/
coverage differences remain separately visible in `comparison.json`.

## Observed confirmation

The isolated replay completed all 516 searches. All three harness tests passed
under strict Java 25 compilation, with no failures, errors or skips. The
combined Maven invocation took 2 minutes 34 seconds; pure test times were
58.98 seconds for the dictionary panel, 60.30 seconds for the beam panel and
17.06 seconds for the diagnosis.

**Every selected formula and selected external NMSE is exactly unchanged.**
This establishes no selected-model regression within these frozen cases and
ceilings. It is not a claim that the intermediate search is unchanged or that
unseen tasks cannot regress.

| Replay | Rows | Rows changed, excluding time | Selected formula/error changes |
| --- | ---: | ---: | ---: |
| Dictionary and FAIR/INTERACTIVE | 252 | 74 | 0 |
| Actual proposal/common-fit/retention diagnosis | 72 | 0 | 0 |
| Correlated-support QR/beam panel | 192 | 12 | 0 |

The 74 changes in the first panel affect generation-node counts only. No
dictionary sizes, fitting work, proposals, retained models or outcome fields
change there. All 72 diagnostic rows are field-for-field identical. In the
beam panel, twelve rows change work counters; two also change proposal/fit
counts and retained-provider coverage. Native-only rows are unchanged except
elapsed time in both panels.

Two adverse intermediate outcomes remain explicit. For `SHIFTED_FREQUENCY`,
seed 177127, growth 2 and `BEAM`, the best retained-provider maximum external
NMSE changes from 1.8580331793 to 3.9356545629 on clean data and from 1.8452788656
to 4.5927753988 with noise 0.02. The already-better native selections and the
whole-pool oracle scores stay unchanged. These results confirm that portable
seed reuse can alter finite search and retention; they do not justify assuming
that additional reusable structure monotonically improves every sub-pool.

Dictionary-arm selected counts remain 10/36 numeric recoveries and 14/36 cases
at most 1% error; the ten numeric recoveries are all among the 18 clean cases.
Beam-arm counts remain 20/48 and 28/48, respectively, including repeated datasets
under the two growth settings. All selected comparisons therefore have ties
only under the frozen floor/relative-threshold rule, with no formula change.

The separate [dictionary rows](dictionary-results.tsv), [diagnostic rows](diagnosis-results.tsv),
[beam rows](beam-results.tsv), [comparison](comparison.json) and compressed
[Maven log](replay.log.gz) retain the complete observation. Source hashes were
checked after execution against the exact two-file bridge, and original
reference table hashes were checked again before comparison. Temporary Horner
copies are removed from the agent worktree after verification; reproducing
this evidence requires the declared base plus patch, or an integration checkout
whose listed source hashes match. No production change is introduced by this
evidence record.
