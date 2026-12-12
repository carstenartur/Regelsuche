# Current-source native and author regression: completed technical follow-up

All **768 previously saved draws from 256 families** are accounted for on the
explicitly authorized product source `68012a87ed12bad781a6e95797434ddb3590461f`.
The original local harness commit is `f46231a5f2b9339005623949a8015a362140777f`;
the actual runtime receipt SHA-256 is
`1341afe00c9b0a3ba36e9f67cfc9207793b221bba5e346506383dcda42215723`.
This completes the missing full-panel execution after the general export
corrections. It does **not** make every implementation gate pass, create a new
independent confirmation, qualify a later product head, or authorize entry.
The historical **NOT_QUALIFIED** decision is unchanged.

## Complete results

The fit phase contains **752 successful fits and 16 fixed-cap timeouts**.
All 742 available native programs reproduce their original training predictions
bitwise (canonical NaNs), with **zero observed training transport mismatches**.
Native replay completes for all 742; ten successful fits have OPAQUE predictors,
and sixteen have no completed fit. The full panel has 135,552 evaluation rows;
the 742 native vectors cover 130,880 rows.

All **752 successful fits retain all three numerical formula vectors**,
including the case whose later symbolic stage exits abnormally. Author process
statuses are 751 regular completions, one exit 1, and sixteen `fit_unavailable`
entries. This is a complete status inventory, not 768 successful models.

The full denominator remains 768 for each numerical consumer:

| Consumer | Strict successes / 768 | Missing vectors | Complex vectors | Observed nonfinite cases / points | Observed real extremes | Conservative total |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Native RNP1 | 298 | 26 | 0 | 18 / 1,424 | 36 | 62 |
| Displayed AST | 298 | 16 | 0 | 16 / 1,167 | 36 | 52 |
| Submission AST | 298 | 16 | 0 | 16 / 1,167 | 36 | 52 |
| Actual author | 297 | 16 | 0 | 21 / 1,999 | 41 | 57 |

“Observed real extremes” counts available real vectors whose historical scaled
RMSE is nonfinite or exceeds `1e6`. The conservative total additionally counts
missing and complex vectors. Missing data are not reported as observed NaNs.
The strict criterion is unchanged: every external point must satisfy
`abs(pred-y) <= 1e-8 + 1e-6*abs(y)` with finite real predictions.

| Consumer | Median scaled RMSE | p95 | p99 | Maximum |
| --- | ---: | ---: | ---: | ---: |
| Native RNP1 | 0.000280069 | ∞ | ∞ | ∞ |
| Displayed AST | 0.000245632 | 7.63072e+11 | ∞ | ∞ |
| Submission AST | 0.000245632 | 7.63072e+11 | ∞ | ∞ |
| Actual author | 0.000267148 | 7.16694e+15 | ∞ | ∞ |

Missing and complex predictions receive infinite scaled error in these full-
denominator summaries. All raw failures and nonfinite points remain present;
no clipping, replacement or favorable subset changes a primary result.

The original translated native result remains **304/768**. The current native
result is **298/768**: one gained strict success and seven lost strict successes.
**All seven losses are current fit timeouts**, rather than observed failed
predictions from a completed current model. All 26 missing native cases remain
in the denominator. The 36 observed native extremes cannot be compared to the
old 41 as though availability were identical.

This is not an isolated log1p ablation. The authorized product contains other
published core/API changes, cold JVM startup is included in the new fixed fit
cap, and display spelling can affect lexical ties. The current adapter also
retains floating-point literals such as `1.0`, whereas the older research
symbolic worker removed some integral `.0` suffixes. Neither a numerical nor a
symbolic difference can be attributed solely to the stable log1p identity.

## Native and actual author consumers

The full run includes 38 selected displays using the corrected `log1p` spelling.

Among the **742 comparable native/author cases**, 297 pass the strict numerical
criterion in both consumers, 444 fail in both, and one passes only natively.
There are no author-only strict successes in this comparable set. Finite masks
differ in **8 cases / 1,089 points**; Nonfinite classes separately differ in two cases.
The displayed and submission ASTs agree with all 742 native strict decisions,
but their finite masks still differ in two cases / 257 points. The all-finite
pointwise-tolerance agreements are 724/742 for each AST and 719/742 for the author.

The remaining strict discrepancy is case `c88451c9590bf23abd0dcca6`.
Its stored native and AST vectors are finite at all 128 rows. The stored author
parse extracts `5.160783867481734e+1381897` as a multiplier from an outer
exponential sum; the actual author vector then contains 128 nonfinite values.
This observation comes from retained outputs, without another fit or prediction
run. It demonstrates why transport equality does not qualify an external
symbolic consumer.

Agreement of strict decisions includes shared failure and is not a quality
score. Pointwise tolerance agreement requires finite vectors; matching NaNs do
not satisfy it. The comparison also records nonfinite classes, signed zeros,
unequal finite values and portable maximum absolute/relative differences.

Author recovery has **159 positive, 592 negative and 17 UNKNOWN** outcomes.
Strict identity reports **154 identities, 15 scale relations, 523 unconfirmed
relations and 76 UNKNOWN** outcomes. There are 59 completed partial reports:
50 identity timeouts and nine identity MemoryErrors. The 76 identity UNKNOWNs
also include the sixteen missing fits and one missing final symbolic report.

The actual pinned `utils.predict` and `metrics.recovery` are used unchanged.
Recovery accepts the author's constant-difference/constant-ratio notion;
strict identity is a separate diagnosis. Outer exceptions and limits stay
UNKNOWN. The author's own internal fallback behavior remains its behavior.
All three numerical components follow common `sympify` preparation in one
30-second process, in order: displayed AST, submission AST, actual author.
A missing later receipt can reflect earlier preparation or interruption and
does not prove that `utils.predict` was invoked and failed.

## Concrete transport coverage limits

Ten successful fits have no RNP1 program. They remain unavailable in native
replay while their exported expressions follow the independent author path.
Read-only inspection of their immutable portfolios and source identifies:

| Source mechanism | Selected cases | Current boundary |
| --- | ---: | --- |
| Separable composition | 5, including 3 residual refinements | `SeparableEquationSearch.model` structurally composes only `ScientificFormula` factors. Already-native log/exp/shifted-square factors enter its callback branch. |
| Profiled growth | 2, including 1 residual refinement | `GrowthProfileSearch` executes guarded `Math.expm1`; its display uses `exp(z)-1`. The native scalar vocabulary has no EXPM1 operation. |
| Direct spectral loop | 2 | `ResidualSpectrumSearch.Fit.model` retains ordered direct evaluation, its formula and `FittedTones`; the direct callback lacks native authority. |
| Factored response | 1 | `FactoredResponseSearch.Profile.model` returns an unwrapped normalized-coordinate callback. |

`ResidualEquationSearch.combine` already transports a native sum when both
inputs provide native programs; these cases inherit an opaque source.
The nested source identifications match exact saved candidate displays and
composition code, not a retained dynamic call trace. Both the source audit
and its independent architecture review are preserved in the evidence.

`ScientificNativeProgram.describe` installs the supplied program as the active
evaluator. Extending coverage therefore requires an explicit evaluation and
transport contract, ordering/guard regressions and preserved formula/search-
seed availability. No new EXPM1, spectral, composition or selection behavior
was introduced into this completed experiment. These are documented limits
of optional native export, not retroactively repaired observations.

## Execution and independent checks

The [unchanged pre-fit protocol](PROTOCOL.md) fixes all bytes, options, provider
`none`, `parsimonious().or(best)`, resource caps and phase order. Neither a new
method nor a test target selected or refitted a model. Training-only fits
completed globally before any evaluation bytes were opened. The complete fit
inventory received an independent second review and a durable private
checkpoint before evaluation began.

Fit execution took 30 min 11 s, serial native replay 8 min 44 s, and the two
fixed author workers 24 min 55 s. All phase coordinators and the final frozen
summarizer exited zero. Every begun case was attempted once; no resource cap
was increased and no partial fit was salvaged as a success.

All sixteen fit timeouts exited −9 after 45.006–45.127 seconds. Some occurred
in temporal clusters; recorded host load/memory observations do not establish
a cause. No case was rerun to investigate a cause. In case `d44136ff22ebfbe2e6266536`,
all three numeric receipts were durable before identity simplification raised
MemoryError; an alarm then raised TimeoutError during exception reporting.
The process exits 1 and has no final `symbolic.json`. Both symbolic decisions
therefore remain UNKNOWN, while the verified numeric vectors are retained.
This overlapping resource/error-handling boundary is not relabeled as a
successful symbolic evaluation.

The original pre-fit filename collision between a numeric component and its
symbolic report remains documented, with the superseded freeze and failing
constructed control. It was corrected before the first public fit. The unchanged original runner log (`build/contracts-v2.log` in the evidence)
records `Ran 12 tests in 6.237s` and `OK`. One of those twelve test methods
contains three real pinned-author subtests; they are not three additional
test methods. None was skipped. The original source/build and tests are hash-bound;
this statement is not a claim about a later main/release CI run.

Independent pre-fit, fit-freeze, native-phase and final reviews are retained.
The final reviewer rechecked all 11,322 bound runtime files, 6,046 fit files,
3,020 native files and 8,303 author files; all 768 start/completion identities
and all 2,256 numerical component receipts matched. It independently recomputed
the declared numerical accounting from stored vectors and original target
bytes, without another prediction or fit, and confirmed every table and
UNKNOWN count. The public review contains no matrices or reference formulas;
its original SHA-256 is
`d2d107b86f21bfddb9bdf708d4f03eefb3f7f71b31633b9918652865dc3e9e63`.
The full-denominator implementation checks remain false where a missing fit,
missing native program or unresolved symbolic result prevents a universal
claim. This does not turn the 742 observed transport agreements into failures.

## Evidence and reproduction boundary

- [summary.json](completed/summary.json) is the unchanged frozen summarizer output.
- [cases.json.gz](completed/cases.json.gz) contains all 768 case records and all
  missing/unknown/component statuses; no reference target matrix is published.
- [evidence.json.gz](completed/evidence.json.gz) preserves source/runtime,
  pre-fit, fit-freeze, native, author and final receipt inventories, independent
  reviews, contract-test evidence and separately labeled reporting counts.
  Each embedded file retains its exact UTF-8 bytes and original SHA-256.

The private archive retains the complete matrices, reference manifest,
programs, vectors, portfolios, logs, original runtime implementations and Git
bundle. The same persistent follow-up item is updated from its initial fit
checkpoint, version 0, to the completed version; the earlier version 0 remains
available. The separate old confirmation archive remains unchanged. The original absolute paths in receipts are not rewritten to make a
relocated execution look like the historical one. A new execution location
requires a newly declared runtime and protocol.

The local harness sequence is `6c88a8a0d61b92334407217945ef87fdb01c1046`
then `f46231a5f2b9339005623949a8015a362140777f`. The evidence includes
`diagnostics/git-provenance.json` with the original Git blob and SHA-256 of
each of the five executable/test/protocol files. A public replay onto newer
main can have different commit metadata; its publication mapping must retain
these original byte identities and must not rewrite the frozen receipts.
