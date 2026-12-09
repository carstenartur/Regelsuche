# Integrated ERBench evaluation: final execution report

Date: 9 December 2026. Primary comparison: `integrated-5` versus the strong existing `shared` profile. Status: all fitting, native prediction, symbolic scoring, complete evidence packaging and independent panel audits finished. The original first run is retained separately as superseded and unscored.

## Decision supported by the measurement

The integrated implementation does **not** improve selected strict numerical success, organizer recovery, confirmed symbolic identity or candidate availability over `shared` on any of the three panels. On the final, previously unused public panel, it adds a domain failure while increasing fit/export cost. The evidence supports keeping `shared` as the comparison reference and the new integrated profile optional and experimental. It does not support replacing `shared` with this integrated preset.

For the primary comparison on 34 fresh draws from 17 families, both profiles achieve 12 native numerical successes, 7 organizer recoveries, 6 confirmed identities and 12 draws with an available passing candidate. Extreme-error cases increase from 4 to 5; nonfinite cases increase from 1 to 2. Fit/export time increases from 36.323796 to 55.800274 seconds, or 53.6%. The same categorical null result and added domain failure occur at both the 1-second and 45-second optional budgets.

On the exposed 448-draw regression panel, integrated search removes nonfinite predictions on the two seeds of one already exposed family, but both predictions remain strict numerical failures. These reductions coexist with other approximate-error deteriorations. No equation-recovery gain occurs. The primary profile costs 57.1% more fit/export time. The constructed controls also give a paired null result, with 23.1% more primary fit/export time.

The `joint` to `shared` gains in these tables belong to existing functionality. They are not benefits created by this implementation. The three panels have different purposes and denominators; their percentages are not pooled into an overall ERBench score. No private leaderboard data were accessed or submitted.

## Source, protocol and evidence map

The measured published source is commit `190a0c4188114096bb4aae37783d9d2a66f3b149`, tree `9c3c94a81e8e0aba7350919572194dd7be1093c5`. The immutable working tree is `erbench-publication`; the source/build freeze contains 11,616 file hashes and 26 classpath entries. Its SHA-256 is `93ff430efc761924136eb4347978ac1c32c90e63d65d183880245ce881004d7e`. No solver, selection, budget, criterion or source changes followed this freeze.

The preregistered contract is `docs/research/adaptive-erbench/protocol.md` in that source. Evidence paths in this report are relative to `/workspace/scratch/bd43a34b4152/erbench-runtime`. The canonical rows are `v2/panels/{controls,regression,fresh}/scores.tsv`; their companion `availability.tsv`, `summary.json`, traces, typed portfolios and frozen manifests retain all outcomes. `v2/{controls,regression,fresh}-analysis.json` contains read-only paired and family aggregation. The final execution record is `run-ledger.json`.

Independent audits accompany the evidence as `audit-v2-controls.md`, `audit-v2-regression.md`, `audit-v2-fresh.md` and corresponding JSON files. They independently check all selected vectors, table accounting, family/seed counts, costs, bindings and paired outcomes. They do not refit models or rerun symbolic scoring. Their native selected RMSE calculation uses 80-digit Decimal arithmetic over the exact stored doubles; after conversion to double, its maximum difference from the canonical scored RMSE is 0.0.

## Final previously unused public panel

| Arm | Native numerical | Organizer recovery | Confirmed identity | Any passing candidate | Extreme | Nonfinite | Fit/export seconds |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `joint` | 3/34 | 0/34 | 0/34 | 5/34 | 5 | 2 | 15.314451 |
| `shared` | 12/34 | 7/34 | 6/34 | 12/34 | 4 | 1 | 36.323796 |
| `integrated-1` | 12/34 | 7/34 | 6/34 | 12/34 | 5 | 2 | 41.709573 |
| `integrated-5` (primary) | 12/34 | 7/34 | 6/34 | 12/34 | 5 | 2 | 55.800274 |
| `integrated-45` | 12/34 | 7/34 | 6/34 | 12/34 | 5 | 2 | 57.003172 |

The numerical rate is 12/34 (35.29%); organizer recovery is 7/34 (20.59%); confirmed identity is 6/34 (17.65%). These are results on this small public panel, not official overall leaderboard rates. Both seeds of six families pass the native numerical criterion. Recovery reaches four families at least once and three at both seeds; identity reaches three families at both seeds. The two seeds are related observations of one family.

Every integrated-versus-shared gain and loss set for numerical success, recovery, identity and availability is empty. This is a paired null result, rather than equal aggregate totals hiding compensating strict gains and losses. The remaining 22 draws have no passing candidate in their frozen shared/integrated portfolios. There is no available-but-unselected numerical success on this panel. Six numerical successes lack confirmed identity.

### Added domain failure

Case `99f67dad4677daff6a06d352`, task `syneq_1293`, seed 99173, is a material adverse result. Its family hash is `765ddb364e3887e550b0ee3b62b20ae1f32728fed1ff054f7438c51fe9f75eb0`.

The existing shared selection is a finite `coupled_terms` model, with scaled RMSE 0.016357814154318407. Each integrated configuration selects a `multi_coordinate` model containing `sqrt(sin(x1) - 0.1633171813105434)`. It produces 28 nonfinite values among 128 external points, yielding infinite selected RMSE. The complete model is in the frozen typed portfolio; the subexpression shown here identifies the failing domain, not the entire prediction formula.

Independent inspection of literal `binary64_bfc4e793d04d4598` confirms that all training radicands were positive, with minimum approximately 0.4851143. Exactly 28 external radicands are negative, at exactly the 28 nonfinite native prediction positions. This is a mathematical domain/generalization failure of the actual selected Java model. It is not a symbolic-export mismatch. The 5/45-second configurations terminate `SUFFICIENT_FIT`; that label describes a training-only work decision and does not guarantee external safety or recovery.

The only other changed primary selections are:

| Draw ID | Task | Seed | Shared scaled RMSE | Integrated-5/45 scaled RMSE |
| --- | --- | ---: | ---: | ---: |
| `75ad8cb56beae50ffdb04203` | `syneq_1293` | 41871 | 0.009250654822264072 | 0.0004971025419057604 |
| `99f67dad4677daff6a06d352` | `syneq_1293` | 99173 | 0.016357814154318407 | Infinity |
| `f9aa1f22800874bced5cdaa8` | `syneq_941` | 99173 | 0.0035270410010464818 | 0.004377105304853054 |

All remain strict numerical failures. Integrated-1 changes the two `syneq_1293` selections, giving one lower and one higher RMSE. Integrated-5/45 give one lower and two higher RMSEs. The opposite effects on the two seeds of `syneq_1293` are especially relevant to generalization: an aggregate median improvement does not compensate for the newly introduced nonfinite predictions.

The shared median scaled RMSE is 0.010120085937568557, versus 0.007258279026959762 for integrated-1 and 0.007683311178863048 for integrated-5/45. Shared p95 is already extremely large, about 3.72114e22; integrated p95 is infinite. Every arm has infinite maximum error. These tails are retained rather than hidden by the median.

## Exposed regression panel

| Arm | Native numerical | Organizer recovery | Confirmed identity | Any passing candidate | Extreme | Nonfinite | Fit/export seconds |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `joint` | 73/448 | 21/448 | 13/448 | 80/448 | 23 | 14 | 108.853681 |
| `shared` | 179/448 | 99/448 | 93/448 | 189/448 | 24 | 16 | 254.402651 |
| `integrated-1` | 179/448 | 99/448 | 93/448 | 189/448 | 22 | 14 | 289.696336 |
| `integrated-5` (primary) | 179/448 | 99/448 | 93/448 | 189/448 | 22 | 14 | 399.722713 |
| `integrated-45` | 179/448 | 99/448 | 93/448 | 189/448 | 22 | 14 | 437.225842 |

All 224 families were already exposed before this study. The 448 draws are regression evidence and provide no fresh generalization credit. Shared and every integrated preset pass 105 families at least once and 74 at both seeds numerically. Availability reaches 110 families at least once and 79 at both seeds; recovery reaches 53/46; confirmed identity reaches 50/43.

The integrated-versus-shared numerical, recovery, identity and availability gain/loss sets are all empty. The 269 selected numerical failures split into 259 draws with no passing candidate and ten with at least one passing candidate that was not selected. Those ten cases span nine families. They are a retrospective oracle gap; the comparison does not establish that the training evidence identifies the externally passing candidate.

### Two catastrophic-error reductions, with retained approximation failures

Both nonfinite reductions occur on `syneq_81`, family `bb481cd9d502d68094f08c8433688ec0feeb33f72d3064b69579710782c2577a`:

| Draw ID | Seed | Shared outcome | Integrated outcome |
| --- | ---: | --- | --- |
| `293067f52197f2258798fb46` | 41871 | `expanded_coordinate`; 14/64 nonfinite; RMSE Infinity | `multi_coordinate`; finite; scaled RMSE 875.1623275150348 |
| `dd9c786b8d6d0bb1d5ea316f` | 99173 | `sparse_rational`; 9/64 nonfinite; RMSE Infinity | `multi_coordinate`; finite; scaled RMSE 3.6143728901499497 |

These are two improved draws of one family, not two recovered laws. Both remain numerical failures, and the first still has a large finite error. Their primary selected model complexities increase from 11 to 34 and from 33 to 38, respectively. Their fitted parameter counts increase from 3 to 11 and from 7 to 8. Both terminate `SUFFICIENT_FIT`, which again is only a fitting decision.

The complete set of other primary approximation changes is retained below. Integrated-5 and integrated-45 select the same changed models; integrated-1 has all these changes except `syneq_35`.

| Draw ID | Task | Seed | Shared scaled RMSE | Integrated-5/45 scaled RMSE |
| --- | --- | ---: | ---: | ---: |
| `39c5dfd50601ce4f0ae97b5d` | `syneq_35` | 99173 | 3.03101984139769 | 0.000660597990632413 |
| `723449f6fb668e37d8dec54a` | `syneq_4143` | 41871 | 0.00681881875459213 | 0.005300108530627478 |
| `7596657e5749e50868c8f7bf` | `keijzer_1` | 99173 | 1689.686265337991 | 0.5298263566062891 |
| `a1b6b6ce3f0e2f650995b73e` | `syneq_1478` | 99173 | 0.20662312220194337 | 0.008667877937354998 |
| `bf31be6c8195f33a6eb09ad3` | `oeis_875` | 99173 | 0.00027176915950616917 | 0.0004940699215181333 |
| `dd3f2c5ced30a34788c84a1e` | `syneq_1434` | 99173 | 40.62545366340096 | 86.1662707382094 |
| `fb3f7858811b14ebd707add2` | `syneq_2250` | 41871 | 1.1662026270563117 | 1.0627123930133762 |

Across all nine changed primary choices, seven RMSEs decrease and two increase; none crosses the strict numerical-success threshold. All changed choices are `multi_coordinate`, including the two removed nonfinite cases. None is a selected stable-formula rewrite. This combined experiment therefore provides no isolated evidence of a stable-only benefit.

There remain eight finite-but-extreme cases in shared and every integrated preset. Removing two nonfinite cases changes extreme count 24 to 22 and nonfinite count 16 to 14. The other extreme cases are unchanged. Shared's p95 scaled RMSE decreases from about 6.44776e8 to 332697.47147954244; p99 and maximum remain infinite. Eighty-six numerical successes have no confirmed identity.

## Constructed controls

| Arm | Native numerical | Organizer recovery | Confirmed identity | Any passing candidate | Extreme | Nonfinite | Fit/export seconds |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `joint` | 64/96 | 8/88 | 4/88 | 72/96 | 0 | 0 | 30.251332 |
| `shared` | 76/96 | 40/88 | 40/88 | 84/96 | 0 | 0 | 68.045806 |
| `integrated-1` | 76/96 | 40/88 | 40/88 | 84/96 | 0 | 0 | 72.418742 |
| `integrated-5` (primary) | 76/96 | 40/88 | 40/88 | 84/96 | 0 | 0 | 83.793743 |
| `integrated-45` | 76/96 | 40/88 | 40/88 | 84/96 | 0 | 0 | 90.296961 |

All three integrated presets select exactly the same raw expressions as shared on all 96 control draws. Every individual numerical, recovery, identity, availability and extreme gain/loss set is empty. There are no nonfinite cases, extreme errors, symbolic diagnostic timeouts or native/export numerical disagreements.

The twelve controls use four coordinate seeds and two paired column orders, giving 48 independent family/seed designs rather than 96 independent laws. The eight noise draws have no symbolic reference, so the symbolic denominator is 88. The eight available-but-missed cases all belong to the deliberately nonidentifiable control `x0+x1+x2`, where training forces `x1=2*x0` and external inputs are independent. This is evidence about identification limits, not permission to select using external targets.

The twelve cases with no passing candidate are the eight noise draws and four weighted-sine draws: seeds 82041 and 82129 in both column orders for `sin(0.7*x0-0.4*x1+0.3*x2)`. The other two sine seeds pass both orders. Added multicoordinate stages accept zero candidates on the four failed sine draws. There is no observed column-permutation asymmetry in this pattern.

Thirty-six shared/integrated numerical successes lack confirmed identity. Joint's recovery count 8 exceeds its identity count 4 because four `1+2*x0` draws have a tiny constant offset, approximately 3e-14, accepted by organizer recovery but not by exact identity. This illustrates why the two symbolic metrics remain separate.

## Registered study design

All arms select `result.parsimonious().or(result::best)`. Empty selection is an explicit abstention; no extra extrapolation selector or median fallback is introduced. Joint/shared preserve their original deterministic generator budgets. Integrated means the existing shared generator profile plus adaptive multicoordinate search and validated stable mathematical representation alternatives. Diagnostics are observational and receive training information only.

| Integrated preset | Optional allowance ms | Maximum refits | Maximum coordinates | Maximum levels |
| --- | ---: | ---: | ---: | ---: |
| 1 second | 1,000 | 64 | 128 | 2 |
| 5 seconds, primary | 5,000 | 256 | 256 | 3 |
| 45 seconds | 45,000 | 1,024 | 512 | 3 |

The ordinary baseline is guaranteed. Its elapsed time consumes the optional allowance, but the allowance is cooperative and may already be exhausted after baseline completion. It is not a hard full-fit deadline or an equal-CPU-work promise. Every fit separately has a 45-second process ceiling, one logical CPU and 768 MiB heap. The larger preset is not forced to run for 45 seconds after deterministic completion.

The pinned public upstream revision is `95bf15c27de68c3f170ca6140d2e4a811c60344f`. Both public panels use seeds 41871 and 99173, 64 training points per dimension, alpha 0.5 and no added noise. The 448 exposed regression draws cover family ranks 532–595, 728–791, 440–487, 792–799, 864–879 and 1040–1063. Their anonymous IDs and training matrices exactly match previous retained evidence. The final 34 draws cover all remaining 17 families at ranks 488–499, 596–599 and 1064.

Fresh data were generated only after the final source freeze and the complete actual-main choice/ordered-portfolio equivalence gate passed. All five arms' choices, complete ranked portfolios and training-only traces were frozen before their external scoring information was used. No private data were used. This is a local public holdout, not the organizer's hidden test or an external leaderboard submission.

The controls use 128 training and 192 external points, four input columns, training uniform on [-1,1], external uniform on [-2,2], training responses rounded to 12 decimals, seeds 82041/82073/82103/82129 and the paired column permutation (2,0,3,1). The laws cover affine, product, exponential and sine coordinates, rational/shared-coordinate compositions, near-constant interaction, deliberate nonidentifiability and independent noise. Their exact registered formulas and generation hashes are in the protocol and manifest.

## Metric definitions and symbolic limits

Native numerical success requires every selected Java prediction to be finite and satisfy `abs(prediction-target) <= 1e-8 + 1e-6*abs(target)` on every external point. No external failures are dropped. Scaled RMSE uses `max(1e-12, max(abs(train_y - median(train_y))))` as denominator; arithmetic is widened before the median. An extreme outcome has nonfinite predictions or scaled RMSE above 1e6. Actual saved Java vectors determine the canonical numerical and extreme metrics.

Organizer recovery uses the unchanged pinned public scoring implementation, including its constant-offset/scale recovery rules. Confirmed identity is a separate time-limited symbolic diagnostic. The local wrapper and organizer code are bound to the source/input manifests. A nonidentity relation label must not be used to reconstruct organizer recovery totals: those procedures differ. For example, regression recovery 99 comprises 93 identity rows, four scale rows and two organizer-recovered rows with an unconfirmed separate relation; five other scale/offset diagnostic rows have organizer recovery zero.

Independent identity has a four-second limit. Explicit identity-timeout counts are 64/49/51/51/51 in regression and 7/6/6/6/6 in fresh, in joint/shared/integrated-1/5/45 order; controls have zero. The pinned upstream constancy check has its own two-second wall-time limit and returns false on timeout. These are unconfirmed time-limited outcomes, not proofs that every unrecovered or unconfirmed expression is mathematically different. All such rows remain in their denominators. No selective retries occurred.

Candidate availability asks, after freezing, whether any archived candidate passes the same native numerical condition. It is an oracle diagnostic and never informs fitting, ranking or selection. Availability reconstruction is complete for every retained candidate in this study. Completeness is distinct from fit success; an empty failed portfolio would not become a successful fit merely because it contains no unknown candidates.

Symbolic export can mask native failure. Joint case `33f1710a9d5e2eac3f3a8a97` in regression has 64 nonfinite native predictions but a passing simplified-export numerical result; joint case `f472c55cac947098af7e4511` in fresh has 92 nonfinite native predictions but likewise passes exported-expression evaluation. The canonical native metric counts both as failures. No such disagreement occurs on the controls or shared/integrated selections.

## Costs, completeness and termination

All 2,890 fits completed successfully: 480 controls, 2,240 regression and 170 fresh. There were no process timeout, missing-method-output or native-reconstruction failures, and no invalid symbolic conversions. All 2,890 selected native vectors and 503,040 external predictions were independently checked: 92,160 control, 379,840 regression and 31,040 fresh prediction values. Nonfinite forecast values are retained errors, not missing outputs.

The table below gives measured fit/export seconds. Full portfolio export and training fingerprints are included. Startup/warmup is separate; external native prediction, symbolic scoring, compression and independent audits are not included. These are single-run observations, not statistically estimated universal speed ratios.

| Panel | Arm | Total | Median | p95 | Maximum | Startup/warmup total |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| controls | `joint` | 30.251332 | 0.288463 | 0.530605 | 0.986924 | 4.378121 |
| controls | `shared` | 68.045806 | 0.644701 | 1.239304 | 2.359072 | 5.182762 |
| controls | `integrated-1` | 72.418742 | 0.700438 | 1.242466 | 2.347443 | 4.668757 |
| controls | `integrated-5` | 83.793743 | 0.738035 | 2.250689 | 4.638921 | 4.991639 |
| controls | `integrated-45` | 90.296961 | 0.780660 | 2.194670 | 4.204894 | 4.713100 |
| regression | `joint` | 108.853681 | 0.201306 | 0.585193 | 1.551633 | 12.521241 |
| regression | `shared` | 254.402651 | 0.445213 | 1.386956 | 2.788670 | 15.704564 |
| regression | `integrated-1` | 289.696336 | 0.565219 | 1.402361 | 2.667258 | 13.923074 |
| regression | `integrated-5` | 399.722713 | 0.599420 | 2.614348 | 5.186000 | 14.834138 |
| regression | `integrated-45` | 437.225842 | 0.610151 | 3.018603 | 6.109644 | 14.195785 |
| fresh | `joint` | 15.314451 | 0.368824 | 1.125750 | 1.136838 | 7.795938 |
| fresh | `shared` | 36.323796 | 1.114170 | 2.894604 | 3.876040 | 9.482466 |
| fresh | `integrated-1` | 41.709573 | 1.112540 | 3.050862 | 3.859081 | 9.419840 |
| fresh | `integrated-5` | 55.800274 | 1.398630 | 5.154747 | 5.252330 | 10.456092 |
| fresh | `integrated-45` | 57.003172 | 1.303505 | 7.185855 | 7.850595 | 10.219476 |

Optional `TIME_LIMIT` counts for integrated-1/5/45 are 18/0/0 on controls, 113/2/0 on regression and 18/3/0 on fresh. These remain successful overall fits because baseline prediction is guaranteed. `SUFFICIENT_FIT` counts are 61/68/68, 229/245/245 and 7/18/18, respectively. No overall fit exceeded the external 45-second process ceiling; the largest measured fit/export duration is 7.850595 seconds.

Shared and integrated median Java complexity is 7 on controls and 10 on both public panels. Median chosen rank is 1. The unchanged categorical counts are not caused by an absence of added portfolio entries: regression shared has 156,057 ranked entries versus 156,523 for integrated-5/45; fresh shared has 10,511 versus 10,569. Those additions do not increase native passing-candidate coverage.

## Exact-main equivalence and native replay

The actual-main baseline is source `60b093012bc27fbe1589c55eb1501ed5a52a4bd1`. Joint and shared each completed 448/448 baseline fits. The V2 gate found zero changed selected expressions, zero changes in complete ordered `(family, expression)` portfolios and zero incomplete cases. Joint portfolios contain 138,103 entries; shared contains 156,057. The report binds original baseline freeze SHA-256 `605928a9d28352bc87ace501bcf783fd0ba0e3812d1cb28abe341fbdb82890a9`, V2 regression fit freeze `e817c1752b3be69263d1a8d983600befed2528d8b355276b3a9c6604f0388cef` and final source freeze. It is retained as `v2/panels/regression/main-equivalence.json`.

This gate verifies choices and ordered portfolios, not native-bit equality between independently run baseline versions. Original-main timing used lighter historical archival instrumentation and must not be compared to V2 timing as a performance regression. Within V2, every arm uses the same fitting/export harness.

Portable native typed trees retain literal bits and training-prediction fingerprints. Opaque baseline models are replayed only through the unchanged deterministic baseline and matched to exact family/expression. Timed adaptive fits are not replayed for scoring. Every selected predictor and candidate was available for native evaluation. Independent audits directly recompute every selected vector's metrics; candidate availability is audited against complete hash-bound native summaries, without independently rerunning every non-selected candidate.

## Post-score sampling and numerical-reference caveats

A separate read-only diagnostic, `v2/input-constant-diagnostic.json`, inspects the already frozen matrices after scoring. It makes no input, selection or scoring changes. No regression/control draw has a constant input column. Both fresh `oeis_828` draws have both input columns constant in training; both fail all methods externally. They are IDs `d4e32df684bbf681d929ef6a` (seed 41871) and `a2cb8e999badafe64905bef9` (99173). Their external targets take three distinct values. The observed sample cannot identify the intended varied relation from those constant columns.

Three regression and three fresh draws have a constant training response. Their implications differ:

| Panel/task | Draw ID | Observation |
| --- | --- | --- |
| Regression `syneq_3301`, 41871 | `623316c0efa1445664b730cc` | Train responses all zero; external maximum 0.03125; all arms fail numerically. |
| Regression `syneq_3301`, 99173 | `96ce531ac962dabcbd18391d` | Train responses all zero; external maximum 0.15540409088134766; all arms fail numerically. |
| Regression `syneq_2817`, 99173 | `c03961de63a07b42f0c063c1` | Train responses all zero; external maximum about 3.16683e-9; every arm passes the absolute numerical tolerance without organizer recovery. |
| Fresh `oeis_828`, 41871/99173 | IDs above | Constant training inputs and outputs, externally varied targets; all arms fail. |
| Fresh `syneq_2274`, 41871 | `3c13ad6bba14992bed5d8bc1` | Train responses all signed zero; external magnitude at most about 4.45435e-79; every arm passes numerical tolerance without organizer recovery. |

The `syneq_3301` reference contains cancellation between exponential terms, suggesting numerical-reference cancellation in these particular samples; this observation does not replace the pinned targets with a different high-precision reference. The near-zero successes illustrate why passing a pointwise absolute tolerance is distinct from identifying a formula. Observed constant columns/responses, fitted model constants and symbolic coefficients are different concepts. No constant input columns explain the shared/integrated numerical-without-identity cases. We do not infer that all such cases are coefficient errors, nor do we repair or exclude the inconvenient draws after viewing results.

## Resource and chronology disclosure

Solver fits use CPU6 for controls and CPU7 for regression/fresh, one logical CPU per JVM and 768 MiB heap. Native prediction uses CPU6 for controls/regression and CPU7 for fresh. Control symbolic scoring uses CPUs0–5; concurrent regression/fresh symbolic scoring uses four workers on CPUs0–3 and two workers on CPUs4–5, at most six total.

Already-started independent numerical-audit commands initially requested CPUs0–5 and briefly overlapped symbolic workers before the coordinator reassigned later audit/compression work to CPU8. Their exit codes were zero. Observed stdout-file creation/final-modification windows are regression 2026-12-09T17:37:56.179903833Z to 17:38:43.987654169Z and controls 17:38:15.278673745Z to 17:38:28.071737394Z. These are filesystem-delimited observations, not measured process CPU-start/end timestamps. No fits or symbolic rows were selectively repeated. The time-limited symbolic results retain this resource limitation; frozen native predictions are unaffected. The final regression/fresh audits and later compression use CPU8; earlier control compression used otherwise unused CPU6.

V2 external scoring-input manifests were honestly captured after native evaluation and before symbolic scoring, at 17:07:06.883360Z (controls), 17:31:56.484779Z (regression) and 17:33:44.322543Z (fresh). Each binds the complete external manifest/matrix hashes, original fit/native freezes, exact supplemental files and seven actual executing scoring/helper sources. Inputs were checked immediately before and after scoring. No pre-native capture is claimed.

Java is 25 at `/tmp/rs18tools/jdk25`; Maven 3.9.9 builds use the existing `/workspace/scratch/bd43a34b4152/m2` cache offline. No second Maven cache was created for these builds. Python is 3.12.16 with NumPy 2.3.5, SciPy 1.17.0, pandas 2.2.3, sklearn 1.8.0, SymPy 1.14.0, tqdm 4.67.1, zss 1.2.0 and six 1.17.0. Only missing pinned Python dependencies were installed once. An initial missing-six setup failure preceded dataset generation and is distinct from solver outcomes.

## Superseded V1 and reviewed scorer correction

V1 source `cb38d23b3a47fbbc7046c22624b262dd8cbd164b`, tree `dcca985e5be17bbdb410f84005f27b37dbcbef54`, remains frozen with 11,510 source/build hashes. It completed all 480 control and 2,240 regression fits. Control native evaluation completed without missing method output. Regression native evaluation had not started. No fresh panel was generated. There are **zero completed real score tables** from V1.

The first control scorer aborted because both its noise branch and the imported historical helper added an explicit `diagnostic` key to a copied fit row that already contained that key. The resulting `TypeError` was disclosed; the original failed log SHA-256 is `ac1749113cb2a4f67a908f3347e3ee515d63334bdcce7e438ff53ab3f2853b17`. Independent synthetic review also found that computing a binary64 median before widening could overflow for two finite responses of 1e308, spuriously suppressing scaled error.

Reviewed correction `a195930f35115f43e3fdcdccbe541ea96fe314f9` preserves the fit diagnostic as `fit_diagnostic`, avoids the key collision, and widens responses before the median while keeping the registered scale and thresholds unchanged. It also retains explicit source/input/native bindings and supplemental failure/log evidence. The organizer helper is unchanged. Original evaluator SHA-256 is `4cf3b65deaf4fb066bae9b8aac5f32c8eb5d897b119be2aec6da050a75420f39`; corrected evaluator SHA-256 is `de35127c92d9e0433e95fd5c611f34f4e35e121d077af50deb45f76e2479c174`. Separate correction provenance SHA-256 is `dc8e9271d148557212b7ceea68fd1aeedaa081cfacd30761929cbd0b5a65712a`.

The frozen Java auxiliary per-candidate RMSE field has a possible scale-overflow edge. It is not used for authoritative selected RMSE/extreme outcomes or strict candidate availability. No frozen Java code was changed after fitting. Canonical selected metrics use the corrected vector-based arithmetic, independently reproduced by the audit.

The first V1 control external hashes were captured after native evaluation and the scoring abort; that delayed chronology is preserved, rather than described as a prior freeze. Follow-up `62807b065e5082c286e8dbd71b2c41e1aa491859` binds all actual scoring-runtime helpers directly to a corrected-from-start freeze, requiring a reviewed correction for any executable source difference. Twelve synthetic/integrity tests and independent reruns passed.

Required CI method-structure refactors then made a replacement source necessary before primary measurement. V1 was superseded before any completed real score table or fresh-data generation. Its fits, native outputs, failure logs and correction provenance remain intact. V2 incorporates those behavior-preserving refactors and the reviewed scorer correction from the start, then repeats the complete registered experiment. This is disclosed supersession, not result-based tuning or a selective rerun of unsuccessful cases.

## Complete verified archives

All retained member bytes, file sets, source/fitting/native bindings and external input hashes were verified. The archives preserve complete selections, ranked typed portfolios, diagnostics, native vectors/summaries, worker logs and scoring tables where applicable. Regenerable matrices are omitted from Git copies while their exact hashes and pinned generation information remain. The V1 archives explicitly say superseded and unscored. Listed file counts exclude the archive's own `contents.sha256` manifest.

| Runtime artifact | Retained files | Bytes | SHA-256 |
| --- | ---: | ---: | --- |
| `v2/evidence/controls.tar.xz` | 1,946 | 11,630,844 | `bda64e1875d37cf7cca083484582e4005c133607b624faf4037021c592f82e04` |
| `v2/evidence/regression.tar.xz` | 9,007 | 44,028,052 | `79cf28f9170c9f4597f152debb287154d213c4fff06f90b4bdba5922264e88ba` |
| `v2/evidence/fresh.tar.xz` | 711 | 3,589,596 | `dee68a3e8e2a3e35076ff773281b3c7cde38db0bf62d2efcba89c26f1d7d074e` |
| `evidence/main-baseline.tar.xz` | 900 | 7,020,352 | `546cb5f7333e7133181f50ea59799dfe303c1873627bf6464146520e882b8af3` |
| `evidence/superseded-v1-controls.tar.xz` | 1,958 | 11,635,768 | `9e665af0fed3c7c73328140778d842b4892f30507217d7c78d3275f3c05765c0` |
| `evidence/superseded-v1-regression.tar.xz` | 4,527 | 41,283,256 | `0fa5a99785aa31646affb5830fb09bcd9b9bbd2ba330f985114480753f8177f1` |

The independent publication process splits large archives into ordered 7,000,000-byte parts; reassembly reproduces the exact whole hash. The archive index binds both parts and review-table copies. Splitting changes no original evidence bytes. Global execution/provenance and post-score diagnostic files accompany those archives as separate report evidence.

## Implications for further work

The completed study gives no measured reason to spend more search time on these integrated presets in production. Keep the existing shared profile as the reference. Domain validity and selection under extrapolation deserve the first targeted follow-up: training-only sufficiency admitted a newly unsafe square-root subexpression on the fresh panel. Such a follow-up needs a new preregistered public holdout or independent synthetic design; the now-open 17 families cannot be called fresh again.

Candidate generation and fitting coverage remain the larger observed numerical bottleneck: 259 regression draws and 22 fresh draws have no passing candidate, versus ten exposed-regression and zero fresh draws with a passing candidate missed by selection. This is a candidate-availability statement, not proof that all necessary structures are absent from the grammar. The failed weighted-sine controls give a compact reproducible fitting/coverage target; their paired column-order consistency helps separate that issue from a permutation artifact.

Numerical success, symbolic recovery, observational identifiability and stable native execution must continue to be reported separately. The near-zero sampled targets and two native/export discrepancies show why a single exported-expression or approximate-fit metric would overstate what has been established. Any future claim for stable-formula candidates should use a separate ablation: this combined experiment does not identify a selected stable-only benefit. No new solver changes, coefficient tuning, selective rescoring or official leaderboard claims are part of this final report.
