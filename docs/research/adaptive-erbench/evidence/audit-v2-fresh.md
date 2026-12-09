# Independent audit of the frozen v2 previously unused families

Audit date: 2026-12-09. This report covers the registered fresh panel: 17 whole
families, each evaluated with seeds 41871 and 99173, for 34 cases. It is separate
from both the constructed controls and the public regression panel. The fresh
panel was opened after the frozen actual-main comparison gate; the exact
chronology and bindings are retained in the study evidence.

**Conclusion:** the final tables and native vectors agree. The integrated
configurations add no numerical, recovery, identity or candidate-availability
successes over `shared`. They introduce one additional selected nonfinite/extreme
case. The adverse result is retained; no solver, fitting, reference, selection
rule or scoring criterion was changed after observing it.

The machine-readable independent audit is [audit-v2-fresh.json](audit-v2-fresh.json).
It was produced with the standard-library-only
[independent reader](audit_frozen_panel.py), pinned to CPU8. That reader does not
import the study's scorer, invoke the solver or rerun symbolic recovery. It
recomputes native numerical outcomes from the frozen vectors and matrices, and
checks the final symbolic accounting against the retained scored rows.

## Confirmed results and paired comparisons

All result denominators are 34; every case has a symbolic reference. No noise
controls, missing fits or failed native predictions are removed from the panel.

| Configuration | Numerical | Recovery | Confirmed identity | Any passing candidate | Extreme cases | Nonfinite cases | Fit/export total |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `joint` | 3/34 | 0/34 | 0/34 | 5/34 | 5 | 2 | 15.314451 s |
| `shared` | 12/34 | 7/34 | 6/34 | 12/34 | 4 | 1 | 36.323796 s |
| `integrated-1` | 12/34 | 7/34 | 6/34 | 12/34 | 5 | 2 | 41.709573 s |
| `integrated-5` | 12/34 | 7/34 | 6/34 | 12/34 | 5 | 2 | 55.800274 s |
| `integrated-45` | 12/34 | 7/34 | 6/34 | 12/34 | 5 | 2 | 57.003172 s |

For every integrated configuration, the paired numerical, recovery, identity
and availability gain/loss sets against `shared` are all empty. The equal
headline counts do not hide offsetting strict successes and failures.

| Integrated configuration versus `shared` | Changed selected expressions/vectors | Lower selected RMSE | Higher selected RMSE | Additional extreme/nonfinite case | Fit/export overhead |
| --- | ---: | ---: | ---: | ---: | ---: |
| `integrated-1` | 2 | 1 | 1 | 1 | +5.385777 s / +14.8271% |
| `integrated-5` | 3 | 1 | 2 | 1 | +19.476478 s / +53.6191% |
| `integrated-45` | 3 | 1 | 2 | 1 | +20.679376 s / +56.9307% |

Lower/higher RMSE are diagnostic comparisons, not alternative success criteria.
All changed choices remain strict numerical failures. All changed integrated
choices come from `multi_coordinate`; these changes are not selected stable
formula rewrites. The numerical 12/34 corresponds to six of the 17 families
passing at both seeds. Confirmed identity covers three families at both seeds.
Organizer recovery covers four families at least once, three at both seeds.
Seeds are repeated draws within a family, not additional law families.

## Independently verified adverse domain case

Case `99f67dad4677daff6a06d352`, task `syneq_1293`, seed 99173, changes from a
finite `coupled_terms` selection to a `multi_coordinate` selection in all three
integrated configurations. The former selected scaled RMSE is
`0.016357814154318407`, independently calculated from the stored vector. The new
selection has 28 nonfinite predictions out of 128 external points and infinite
scaled RMSE. Neither selection satisfies the strict numerical criterion.

The new candidate is a portable typed expression, selected at rank one. Its
repeated intermediate expression is:

```text
sqrt(sin(x1) - 0.1633171813105434)
```

The constant was read from the typed AST's exact binary64 bit pattern
`bfc4e793d04d4598`, not inferred by rounding a displayed formula. All five
occurrences of the square-root argument are structurally identical. The direct
matrix check gives:

| Inputs | Rows | Negative square-root arguments | Minimum argument | Maximum argument |
| --- | ---: | ---: | ---: | ---: |
| Training | 128 | 0 | 0.48511426789173717 | 0.8363979985982809 |
| External | 128 | 28 | -0.125280573452521 | 0.8036947216652441 |

The 28 negative external arguments occur at **exactly the same row indices**
as the 28 nonfinite native predictions. Thus the failure is an actual domain
failure of the selected model on external inputs, rather than a missing native
predictor or an expression-export mismatch. The corresponding hashes and row
indices are retained in [audit-v2-fresh-domain.json](audit-v2-fresh-domain.json).

The frozen `integrated-5` trace records interior NMSE approximately `1.1374e-21`,
edge NMSE approximately `1.2006e-17`, and termination `SUFFICIENT_FIT`. The multi
coordinate stages accepted three candidates at level zero and eight at level
one; the stable-formula stage accepted none. These facts show why a decision
to stop further computation on fitting evidence is not a proof of formula
identity or of safety throughout an external domain. They do not authorize
changing the frozen model after seeing the external result.

The other seed of the same family, case `75ad8cb56beae50ffdb04203`, improves
scaled RMSE from `0.009250654822264072` to `0.0004971025419057604`, while still
failing the strict criterion. This family therefore has both a diagnostic
improvement and a serious deterioration across its two seeds.

The additional changed choice in `integrated-5` and `integrated-45` is
`syneq_941`, seed 99173, case `f9aa1f22800874bced5cdaa8`: scaled RMSE increases
from `0.0035270410010464818` to `0.004377105304853054`. Both predictions are finite
and both remain strict failures.

## Availability, symbolic meaning and failure accounting

For `shared` and each integrated configuration, all 12 cases with any passing
candidate also select a passing candidate. The remaining 22 cases have no
passing candidate in the frozen generated portfolio. This is absence of a
successful generated candidate under this search and evaluation, not proof
that 22 underlying formula structures are missing from the grammar.

The `joint` baseline has five available cases but only three selected numerical
successes. Its two available-but-not-selected cases remain in the denominator.
There are no fitting-process or native-evidence failures in any configuration.

Recovery and identity remain separate. The additional shared/integrated recovery
case is `syneq_3373`, seed 41871, recorded as `offset`. The pinned organizer
recovery metric permits a constant additive difference or a nonzero constant
multiplicative ratio. Recovery 7/34 therefore does not mean seven exact identities.

Symbolic identity verification has six timeout diagnostics for each of `shared`
and the integrated configurations, and seven for `joint`. These rows are retained
as unconfirmed, with their original diagnostics; they are not silently excluded
or counted as identities. The brief earlier audit/scoring resource overlap is
documented in [audit-execution-provenance.json](audit-execution-provenance.json).
It limits interpretation of time-limited symbolic diagnostics, not the already
frozen fits or the independently checked native numerical results. No selective
symbolic retry was performed by this audit.

## Verification scope and bindings

The audit independently checked all 170 selected vectors, representing 31,040
external predictions. It reproduced the pointwise condition
`finite(prediction) and abs(prediction-target) <= 1e-8 + 1e-6*abs(target)`.
Selected nonfinite counts, extreme flags and passing-rank lists match the final
tables. Selected scaled RMSE was independently calculated with 80-digit Decimal
arithmetic from exact stored doubles; the maximum difference from the canonical
scored value after conversion to double is 0.0.

The hash and exact-file-set checks cover 34 training matrices, 345 fitting
evidence files, 341 native files, 35 external input files including the manifest,
16 supplemental logs, seven scoring/helper sources and 11,616 original
source/build files. All 34 cases occur exactly once for each of the five
configurations. Both registered seeds occur for every whole family. All native
predictors are available, and every availability row is complete.

| Bound item | SHA-256 or revision |
| --- | --- |
| Frozen source revision | `190a0c4188114096bb4aae37783d9d2a66f3b149` |
| `source-freeze.json` | `93ff430efc761924136eb4347978ac1c32c90e63d65d183880245ce881004d7e` |
| `frozen.json` | `84835bde26061847f04c43b306174b4f73ef008fca00ab40666865da158097b6` |
| `native-frozen.json` | `481b0e37d29248de339b1768139bb942089d5cf697148b189a89e1c405676c5f` |
| `scoring-inputs.json` | `3bc11e0b72c8a8db6f03fec6bdf04a776448622185283c53e479d8b7b8fc89b0` |
| `scores.tsv` | `fce10915f9ad04c281d431bf5fff4f4f695c3dfd39f580d98d12bb8d7bad60d9` |

Recorded fit/export totals exclude the separately recorded startup/warmup time
and later external prediction, symbolic scoring and independent audit work.
The totals and percentiles were checked against the individual fit records.
They describe this one execution, not a population-wide timing estimate.

Every selected vector was independently recomputed against the stored targets.
For non-selected candidates the audit checks the retained native summaries and
their immutable bindings, not an independently rerun prediction vector for
every candidate. Symbolic recovery and identity were audited as frozen result
accounting; this independent reader does not run another computer-algebra test.

The original archive, its ordered binary parts and all review copies of scored
tables are identified in [archive-index.json](archive-index.json). Original
archive bytes and all observed adverse results are preserved.
