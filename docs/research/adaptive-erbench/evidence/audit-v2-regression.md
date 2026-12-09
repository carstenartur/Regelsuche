# Independent audit of the frozen v2 public regression panel

Audit date: 2026-12-09. Scope: the registered public regression panel, 224 whole
families with seeds 41871 and 99173, giving 448 cases. The constructed controls
and the 17 previously unused families have separate reports and denominators.

**Conclusion:** the native evidence, complete final tables, paired comparisons,
timing aggregation and actual-main comparison binding pass the independent
audit. Relative to `shared`, the integrated configurations add no strict
numerical, organizer recovery, confirmed identity or candidate-availability
successes. They change a small number of approximate selections, with both
improvements and deteriorations, and remove nonfinite predictions on the two
seeds of one family. Additional fitting/export time is observed in every
integrated configuration.

The audit did not fit models, generate new data, rerun symbolic scoring, alter
thresholds or modify study inputs or outputs. Its complete machine-readable
record is [audit-v2-regression.json](audit-v2-regression.json), produced by
[audit_frozen_panel.py](audit_frozen_panel.py) on CPU8.

## Confirmed counts

All 448 cases have symbolic references. Every case remains in every applicable
denominator, including nonfinite outputs and unsuccessful symbolic confirmation.

| Configuration | Numerical | Recovery | Confirmed identity | Any passing candidate | Extreme cases | Nonfinite cases | Fit/export total |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `joint` | 73/448 | 21/448 | 13/448 | 80/448 | 23 | 14 | 108.853681 s |
| `shared` | 179/448 | 99/448 | 93/448 | 189/448 | 24 | 16 | 254.402651 s |
| `integrated-1` | 179/448 | 99/448 | 93/448 | 189/448 | 22 | 14 | 289.696336 s |
| `integrated-5` | 179/448 | 99/448 | 93/448 | 189/448 | 22 | 14 | 399.722713 s |
| `integrated-45` | 179/448 | 99/448 | 93/448 | 189/448 | 22 | 14 | 437.225842 s |

The independent row aggregation agrees with the unchanged review copies of
[scores](regression-scores.tsv), [availability](regression-availability.tsv) and
[summary](regression-summary.json). The difference between `joint` and `shared`
belongs to the existing configurations. It must not be presented as a gain
created by adding the new integrated search to `shared`.

For `shared` and every integrated configuration, numerical success reaches 105
of 224 families at least once and 74 at both seeds. Availability reaches 110
families at least once and 79 at both seeds. Recovery reaches 53 families at
least once and 46 at both seeds; confirmed identity reaches 50 at least once
and 43 at both seeds. These family counts keep the two seeds from being
misrepresented as distinct recovered laws.

## Paired results and approximate-selection changes

For all three integrated configurations, the numerical, recovery, identity and
availability gain and loss sets against `shared` are empty. This is a paired
null result, not a balance of strict gains and losses.

| Integrated configuration versus `shared` | Changed expressions/vectors | Lower selected RMSE | Higher selected RMSE | Removed extreme/nonfinite cases | Fit/export overhead |
| --- | ---: | ---: | ---: | ---: | ---: |
| `integrated-1` | 8 | 6 | 2 | 2 | +35.293685 s / +13.8732% |
| `integrated-5` | 9 | 7 | 2 | 2 | +145.320062 s / +57.1221% |
| `integrated-45` | 9 | 7 | 2 | 2 | +182.823191 s / +71.8637% |

All changed integrated selections are from `multi_coordinate`; none of these
observed changes is a selected stable-formula rewrite. Every changed choice
remains a strict numerical failure. RMSE changes are retained as diagnostics
and do not replace the registered success criterion.

The following table covers all nine changed choices in `integrated-5` and
`integrated-45`. The changes and resulting vectors agree between those two
configurations. `integrated-1` has the same eight changes except `syneq_35`.

| Task | Seed | `shared` scaled RMSE | Integrated scaled RMSE | Diagnostic outcome |
| --- | ---: | ---: | ---: | --- |
| `syneq_81` | 41871 | Infinity; 14 nonfinite points | 875.1623275150348 | Finite, still a large error and strict failure |
| `syneq_81` | 99173 | Infinity; 9 nonfinite points | 3.6143728901499497 | Finite, still a strict failure |
| `syneq_35` | 99173 | 3.03101984139769 | 0.000660597990632413 | Lower error; only the 5/45 configurations change this selection |
| `syneq_4143` | 41871 | 0.00681881875459213 | 0.005300108530627478 | Lower error |
| `keijzer_1` | 99173 | 1689.686265337991 | 0.5298263566062891 | Lower error |
| `syneq_1478` | 99173 | 0.20662312220194337 | 0.008667877937354998 | Lower error |
| `oeis_875` | 99173 | 0.00027176915950616917 | 0.0004940699215181333 | Higher error |
| `syneq_1434` | 99173 | 40.62545366340096 | 86.1662707382094 | Higher error |
| `syneq_2250` | 41871 | 1.1662026270563117 | 1.0627123930133762 | Lower error |

The two removed extreme/nonfinite cases are therefore the two seeds of **one
family**, not two independently improved families. They are cases
`293067f52197f2258798fb46` and `dd9c786b8d6d0bb1d5ea316f`. Their changed vectors
were checked directly. The new predictions avoid the prior nonfinite outputs
but do not become accurate recoveries. The two finite-error deteriorations
remain explicitly reported alongside the improvements.

## Failure decomposition and symbolic limits

For `shared` and each integrated configuration, the 269 selected numerical
failures consist of 259 cases with no passing candidate in the frozen portfolio
and ten cases with at least one passing candidate that was not selected. Both
sets are unchanged by the integrated configuration. The ten available-but-not-
selected cases span nine task/family groups; both seeds of `phybench_36` occur.
They are retrospective oracle gaps. Their presence alone does not establish
that the training evidence permits a reliable choice of the externally passing
candidate. Conversely, 259 cases without a successful generated candidate do
not mean that 259 formula structures are absent from the grammar.

The native extreme counts include all nonfinite selected cases plus eight
finite-but-extreme cases for `shared` and every integrated configuration.
Those eight finite-extreme cases are unchanged. `joint` has nine finite-extreme
cases. There are no fitting-process or missing-native-evidence failures.

All 93 confirmed identity cases in `shared` and the integrated configurations
also pass the native numerical criterion. The remaining 86 numerical successes
do not have confirmed identity; they already occur in `shared`.

Organizer recovery and the separate relation diagnostic use different pinned
symbolic procedures. In this panel, recovery 99 comprises 93 identity rows,
four scale rows and two organizer-recovered rows with an unconfirmed separate
relation (`eponymous_170`, both seeds). Five other scale/offset diagnostic rows
have organizer recovery zero. Therefore recovery should be read from its own
frozen metric column, not reconstructed by adding relation-label counts.

Explicit identity-timeout diagnostics occur on 64 `joint` rows, 49 `shared`
rows and 51 rows in each integrated configuration. They remain unconfirmed;
no such row is silently omitted or counted as an identity. The pinned upstream
constancy helper also uses its own two-second wall-time limit and returns false
when that check times out. The separate identity diagnostic has a four-second
limit. Thus these are time-limited symbolic outcomes, not proofs that all
unconfirmed or unrecovered expressions are mathematically different.

The original short overlap between earlier independent audits and symbolic
workers is disclosed in [audit-execution-provenance.json](audit-execution-provenance.json).
The final independent audit ran on CPU8. That audit rerun did not rerun or alter
symbolic scoring, fitting or native predictions. The resource limitation concerns
interpretation of time-limited symbolic results; the frozen native numerical
findings were independently reproduced in full.

## Timing and termination accounting

Fit/export totals were independently summed from the stored decimal row values.
Medians, 95th percentiles and maxima agree with the summary. Startup/warmup time
is retained separately; subsequent external prediction, symbolic scoring and
independent audit work are not included in the fitting totals. These values
describe one measured execution, not a universal or statistically estimated
speed ratio.

All 448 rows per configuration have fit status `ok`. `joint` and `shared` each
record 448 `COMPLETED` terminations. The integrated optional searches record:

| Configuration | `COMPLETED` | `SUFFICIENT_FIT` | `TIME_LIMIT` |
| --- | ---: | ---: | ---: |
| `integrated-1` | 106 | 229 | 113 |
| `integrated-5` | 201 | 245 | 2 |
| `integrated-45` | 203 | 245 | 0 |

These cooperative optional-search time limits are not omitted or failed overall
fits. All resulting choices and traces remain in the comparison. A
`SUFFICIENT_FIT` termination is a fitting-only work decision, not a proof of
external accuracy or identity.

## Complete native and actual-main verification

The independent reader decoded every selected vector: 2,240 vectors and 379,840
external predictions. It reproduced the pointwise condition
`finite(prediction) and abs(prediction-target) <= 1e-8 + 1e-6*abs(target)` and
checked selected nonfinite counts, extreme flags, chosen ranks, candidate counts
and the exact availability rank lists. Selected scaled RMSE was independently
computed from exact stored doubles with 80-digit Decimal arithmetic. The maximum
absolute difference from canonical scored RMSE after conversion to double is
0.0.

The audit checked 448 training matrices, 4,485 fitting evidence files, 4,481
native files, 449 external inputs including their manifest, 31 supplemental
logs, seven scoring/helper sources and 11,616 original source/build files.
Exact file sets and all hashes match. There are no unavailable selected or
ranked native predictors and no incomplete availability rows. All 448 unique
case IDs have exactly one fit and one result for each of the five configurations.
Each of the 224 families has both registered seeds.

The actual-main comparison was independently checked against all 899 retained
baseline files. Its baseline revision is
`60b093012bc27fbe1589c55eb1501ed5a52a4bd1`. For both `joint` and `shared`, every
selected expression and every ordered `(family, expression)` portfolio agrees
on all 448 cases. The comparison record binds the actual-main freeze, the
current fit freeze and the final source freeze. This is the preregistered
comparison scope; it does not claim a native bit-for-bit baseline comparison.

| Bound item | SHA-256 or revision |
| --- | --- |
| Frozen source revision | `190a0c4188114096bb4aae37783d9d2a66f3b149` |
| `source-freeze.json` | `93ff430efc761924136eb4347978ac1c32c90e63d65d183880245ce881004d7e` |
| `frozen.json` | `e817c1752b3be69263d1a8d983600befed2528d8b355276b3a9c6604f0388cef` |
| `native-frozen.json` | `9c6030990ebe82aed530da5f51a6040bc86c90a1012100d8e3ed7795c7bdc29a` |
| `scoring-inputs.json` | `237a101d490f30b7abf610475e89eb1b04e26a7d8ab8377e1f6279cab6a81504` |
| `scores.tsv` | `9c0201c75f749818d2917b8624989d35a5cb9636e15dd9121277f16272a6ce15` |
| Original regression archive | `79cf28f9170c9f4597f152debb287154d213c4fff06f90b4bdba5922264e88ba` |

The original regression archive is 44,028,052 bytes. All 9,007 evidence members
match its `contents.sha256`; with that manifest it contains 9,008 regular files.
Seven ordered binary parts reproduce its exact original bytes. Parts, whole
hashes, review-table bindings and retained originals are recorded in
[archive-index.json](archive-index.json). Regenerable matrices retain their
pinned generation information and hashes rather than duplicate Git copies.

Every selected vector was independently checked against its complete external
target vector. Non-selected candidate availability is audited against complete
hash-bound native summaries, without independently rerunning every candidate.
Symbolic results are audited as complete frozen result accounting, not by
running another computer-algebra evaluation. The report therefore preserves
the distinction between numerical accuracy, organizer recovery, confirmed
identity, candidate availability and diagnostic approximation quality.
