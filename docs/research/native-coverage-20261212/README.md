# Native descriptions for existing scientific source families

## Result and scope — 12 December 2026

The missing mechanisms identified by the historical [native-author follow-up](../erbench/native-author-followup-20261212/RESULTS.md) now have bounded executable descriptions: separable composition, guarded profiled growth, factored responses and ordered direct spectral loops, including their residual refinements and recalibrations.

This is a constructed implementation check against main `64850fc511e3b611bb6ffa081d3682f42d327e08`. Across ten panels, all **43 existing models** retain their family, display, complexity, fitted-parameter count, formula/portable-seed status, tone metadata and **3,314 prediction results**. Native availability changes from 0 to 43. The comparison retains finite and infinite bits and both signs of zero; NaNs are compared after `Double.doubleToLongBits` canonicalization, without claiming payload preservation. The two complete captures are [before](evidence/compatibility-before.tsv) and [after](evidence/compatibility-after.tsv).

No ERBench observations were loaded for these checks. The historical ten opaque fits, 16 timeouts, 298/768 native numerical hits, 297/768 author hits and `NOT_QUALIFIED` remain historical facts. The new implementation has not been used to rescore that panel and establishes no additional competition recovery or ranking.

The retained source audit separately maps the ten historical opaque selections
to the mechanisms addressed here:

| Historical source mechanism | Selected fits | Included residual refinements |
| --- | ---: | ---: |
| Separable product | 5 | 3 |
| Profiled exponential | 2 | 1 |
| Direct joint spectral model | 2 | 0 |
| Factored harmonic/exponential model | 1 | 0 |

The original `diagnostics/opaque-source-audit.json` and independent
`diagnostics/opaque-architecture-review.json` remain inside the
[frozen evidence archive](../erbench/native-author-followup-20261212/completed/evidence.json.gz).
Their SHA-256 values are respectively
`28cbc53d00ada17caa10e867020afab25bd91d5dcef4a7730400dd99a4d458cf`
and `559b4cdb05b5290b65687649f7ab7c2903f23e2af22e958352d8484af0b48413`.
This is a read-only mapping from saved labels, exact retained display matches
and source code; residual ancestry is not a recorded dynamic trace. All ten
source mechanisms are addressed, but transport of those ten historical fits
has not been rerun or newly qualified.

## Implementation and trust boundary

| Source mechanism | Retained execution and description |
| --- | --- |
| Separable models | Preserve `a*l+b*r`, `a*(l*r)` and `l*(a*r+b)` grouping, then intercept and the existing direct/exp/reciprocal link. |
| Profiled exponential/power growth | Retain the finite check on the input or logarithm, then the original `baseline + amplitude*expm1(rate*(value-center))`. `EXPM1` is a native primitive; it is not replaced by `exp(x)-1`. |
| Factored responses | Rebind the inner program's input column using typed nodes, retaining guards and `factor*(scale*inner)` order. Harmonic and exponential profiles keep their original direct arithmetic. |
| Residual spectrum | A typed coefficient factory retains coordinate and phase sharing in the direct loop. Its native expansion uses the same arithmetic grouping. The formula stays ineligible as a portable algebraic search seed. |
| Residual composition/recalibration | Retain the original direct sum/weighted loop. Unwrap only the known prediction-preserving fitted-tone wrapper when extracting a native description. |

A package-private sealed `NativeSourcePredictor` permits only five final family-owned subclasses with private constructors. Each preserves the original evaluator and its family-specific call site. There is no public constructor or callback-plus-program API through which arbitrary code can declare itself portable. The typed spectral factory accepts coordinates or numeric parameters and copied coefficients, not replacement code. `withDirectEvaluator` still clears native authority; an opaque coordinate remains opaque.

Descriptions exceeding the existing 8,192-node or depth-128 bounds remain absent, while the original predictor remains executable. Oversized and opaque-coordinate regressions check this fallback. All source arithmetic remains in the math module; the SDK delegates through the existing codec and prepared predictor.

The native tree can expand repeated pure coordinate/phase expressions that the fast loop computes once. **Trace event counts measure that replay, not optimized source-loop work.** `PreparedEquation` documents this distinction. Its `NATIVE_PROGRAM` label indicates an available description; ordinary prediction may retain the source's fast evaluator. Formula preparation and algebraic seed eligibility are unchanged in the constructed comparison.

`EXPM1` and column remapping are additive lower-level native APIs. Stable facade signatures and revision numbers are unchanged. RNP1 canonical validation remains in force: current readers retain old operations; an older reader lacking `native_expm1` rejects that new operation explicitly. The ordinary formula projection reports `EXPM1`/guards as limitations, and the Python adapter accepts the explicit limitation without inventing `exp(x)-1` as an ordered equivalent. This is native transport, not proof of equivalence under external symbolic simplification.

## Validation and observed failures

The final focused Java reactor passes **56 tests**: 45 math, three codec and eight SDK tests, with no failures, errors or skips. Controls cover signed zero, subnormal and extreme finite inputs, infinity/NaN, finite and denominator guards, exact coefficient/column binding, copied arrays, bounded metadata, opacity, residual composition, codec round trips and the actual CLI replay. [summary.json](evidence/summary.json) binds the final source/test files, baseline family sources, evidence and local validation logs by SHA-256.

The initial four source-family controls all failed against the old implementation because the native descriptions were absent. An expanded residual check later found one remaining spectral `residual_recalibration` gap: raw additive columns still carried the private fitted-tone wrapper. The extraction fix closes that gap without turning the source into an algebraic seed. Both failures are retained in the summary rather than presented as clean first attempts.

All **eight Python native-export checks** pass against the freshly built candidate SDK and its full dependency classpath, including real fit/clone/pickle/replay and cross-validation controls. The final run took 4.34 seconds.

A separate [combined-source integration check](evidence/integration.json) joins this change with the cooperative deadline and optional conditioning diagnostic. All 47 focused Java tests and 18 Python deadline/native checks pass against the freshly compiled SDK. The CAVA adapter inventory also includes and executes the new deadline test file; all 12 existing inventory-contract tests pass after correcting the two missing list entries. These are scoped integration controls, not the complete product CI or a new competition qualification.

The subsequent full CI found two new method-complexity hotspots in the deadline
and conditioning additions. Private-method extraction preserves sampling,
validation folds, deadline checkpoints, trace checks and arithmetic order.
The [follow-up integration receipt](evidence/complexity-integration.json) binds
16 deadline/grouped/CLI tests and ten conditioning tests to those corrections.
The unchanged full complexity verifier then passes on the combined source:
37,279 measured methods, 17 retained hotspots and no violations. The earlier
integration receipt remains unchanged for its original source. A first local
test compilation ended with exit 137 before any tests; its separate retry with
smaller heaps passed. No policy, threshold, baseline or public API was changed.

The baseline comparison reused the deadline worktree's compiled classes. The twelve changed mathematical source files present in the baseline are byte-identical to `64850fc5`; the sibling's separate deadline/orchestration changes are not invoked by these direct-family probes. The same candidate-compiled replay/timing helpers use only the old family API on both classpaths. This is a source-family compatibility check, not an orchestration equivalence claim.

## Bounded performance diagnosis

The first implementation installed expanded native trees as active evaluators. The small pilot showed roughly **1.5–2.6×** higher prediction time in its separable/factored panels. It was rejected. Its four pilot files remain under `evidence/rejected-tree-*.tsv`; they concern an uncommitted prototype and are not bound to the final implementation's source digest.

The final implementation retains direct evaluators and the spectral normalized-coordinate calculation. Short background-compilation pilots were noisy, so the final paired diagnostic uses Java 25.0.5.1+2, one active processor, a 512 MiB heap and blocking JIT (`-Xbatch`). The order is before, after, after, before, one JVM at a time. Each case takes the median of seven construction/fit samples after four warmups, and seven batches of 100 prediction passes after 20 warmup batches. The table shows the range of the two fork medians; it is not a confidence interval. Every batch checksum matches across all four forks.

| Constructed case | Baseline prediction ns/row | Candidate prediction ns/row | Baseline construction/fit ms | Candidate construction/fit ms |
| --- | ---: | ---: | ---: | ---: |
| Separable source | 34.20–34.69 | 33.59–34.26 | 16.39–19.62 | 18.76–20.81 |
| Exponential growth | 15.58–16.54 | 15.73–20.45 | 1.03–1.33 | 0.92–1.65 |
| Power growth | 16.03–17.00 | 17.46–21.58 | 0.47–0.47 | 0.47–0.57 |
| Factored response | 31.04–59.27 | 35.63–39.42 | 2.96–3.96 | 1.90–2.46 |
| Spectral model rendering | 44.66–46.39 | 45.11–48.74 | 0.24–0.25 | 1.33–2.79 |
| Separable residuals | 46.22–46.66 | 51.04–52.22 | 40.76–57.15 | 16.79–21.51 |
| Exponential residuals | 34.80–35.09 | 36.08–36.51 | 0.72–1.01 | 0.83–1.06 |
| Power residuals | 34.06–34.12 | 34.94–35.53 | 1.89–2.34 | 1.68–2.16 |
| Factored residuals | 47.41–51.21 | 50.03–50.05 | 3.29–3.67 | 4.24–9.28 |
| Spectral residuals | 51.79–53.11 | 53.74–58.61 | 0.67–0.67 | 1.12–1.15 |

All four final TSVs are retained: [before 1](evidence/timing-before-1.tsv), [after 1](evidence/timing-after-1.tsv), [after 2](evidence/timing-after-2.tsv), [before 2](evidence/timing-before-2.tsv). There is no systematic multi-fold prediction penalty from tree traversal in this panel, but there are smaller prediction regressions and construction costs. In particular, rendering an already-fitted spectral model rises from approximately 0.24–0.25 ms to 1.33–2.79 ms; spectral residual construction rises from about 0.67 ms to 1.12–1.15 ms. Factored residual fitting varies from 4.24 to 9.28 ms versus 3.29–3.67 ms. These costs are not removed from the report.

The spectral rendering case constructs a fixed fit; it does not time the frequency search. Other cases include their direct family fitting, and residual cases include source fitting plus residual work. These short runs include allocation, metadata construction and possible compilation effects. They do not establish an end-to-end speedup, timeout reduction, JVM startup cost for exported replay or universal absence of regressions. Deadline/result-retention work and any real timeout-panel diagnosis have their own evidence.

## Reproduction

Use Java 25 and Maven 3.10.2. The focused validation was run with a 768 MiB Maven heap and two active processors; test JVMs use 512 MiB and one active processor:

```bash
mvn -o -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=NativeCoverageCompletionTest,ScientificNativeProgramTest,ScientificExpressionExportTest,NativeFamilyProgramTest,GrowthProfileSearchTest,SeparableEquationSearchTest,ResidualSpectrumSearchTest,StructuredHornerFormulaTest,ScientificFormulaFitTest,ScientificNativeProgramCodecTest,EquationNativeExportTest,NativePredictorDiscoveryTest \
  '-DargLine=-Xmx512m -XX:ActiveProcessorCount=1'
```

The committed helpers are `NativeCoverageReplay` and `NativeCoverageTiming` in the math test package. Set `SOURCE_ROOT` to a compiled baseline or candidate checkout, keeping `TEST_CLASSES` bound to the candidate's math test classes, then run:

```bash
CP="$TEST_CLASSES"
for module in regelsuche-core regelsuche-egraph regelsuche-search regelsuche-validation regelsuche-measurement-core regelsuche-math-algorithms; do
  CP="$CP:$SOURCE_ROOT/$module/target/classes"
done
java -Xmx512m -XX:ActiveProcessorCount=1 -cp "$CP" \
  de.regelsuche.math.algorithms.scientific.NativeCoverageReplay compatibility.tsv
java -Xmx512m -XX:ActiveProcessorCount=1 -Xbatch -cp "$CP" \
  de.regelsuche.math.algorithms.scientific.NativeCoverageTiming timing.tsv
```

Panels 0–4 are the five constructed source fixtures; panels 5–9 apply residual fitting to each with an added training-only linear term. Seeds, 96-row construction and boundary probes are fixed in the helper. No external target selects a fixture, changes a threshold or chooses an output. The compatibility digest deliberately excludes native availability and includes the pre-existing model identity and all probe results.

For Python, put the candidate reactor classes in `REGELSUCHE_CLASSPATH`, Java 25 on `PATH`, the SRBench experiment directory on `PYTHONPATH`, and install `scripts/erbench/equations.py` as `regelsuche_srbench_equations.py` as the existing adapter installer does. Then run `pytest -q research/srbench/test_native_export.py`. The initial collection attempt omitted that installed helper and failed; the subsequent invocation supplies the repository's exact helper.
