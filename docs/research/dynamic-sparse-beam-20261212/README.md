# Bounded support beam for correlated dictionary terms

The first dynamic dictionary's [retained diagnosis](../dynamic-sparse-20261212/README.md)
located a concrete limitation before common fitting: greedy residual correlation
can select a proxy term that masks the underlying sparse support. Adding terms
can then spend the finite allowance without recovering the useful combination.

This extension uses the existing pivoted QR kernel to compare shortlists of
actual support extensions. It keeps an explicitly bounded number of alternate
supports instead of committing to one early path. The default name remains
greedy; `Limits.withBeam(width, shortlist)` is an explicit choice and both
parameters enter the canonical typed provider configuration.

## Mechanism and bounds

For each retained support, rank eligible dictionary columns by absolute
correlation with its fitting residual. Evaluate only the configured shortlist
with the existing QR fit, then rank the complete expanded supports by their
actual fitting SSE. Canonically sorted column indices deduplicate permutations.
Retain at most the configured beam width and materialize their portable formulas
using the same archive, common fitter and downstream validation as before.
Numerical ties below the fixed SSE floor prefer deterministic column order.

A width of one and shortlist of one keeps the original implementation path
exactly. A width of one with a larger shortlist tests conditional marginal QR
gain, while a wider beam can preserve alternate early choices. Legal maxima
are width 16 and shortlist 32; every trial QR charges the same local algebra
allowance before execution. Dictionary rows/columns, terms, growth, attempts,
trees and proposals retain their existing caps. No additional unmetered QR
loop or cross-call state is introduced. Generation evidence identifies the
explicit mode as `dynamic-sparse-beam/v1` and retains both search limits and
the actual QR trial count.

This is a finite heuristic. A useful support outside the correlation shortlist
or pruned from the beam can still be missed. Increasing breadth may consume
work before deeper supports or later growth can be explored. The original
null result is not relabeled as a successful beam experiment.

## Controls and prospective comparison

The focused Maven output is retained byte-for-byte in [tests.log.gz](tests.log.gz).
[The log manifest](tests.log.manifest.json) records original and compressed
SHA256 values, sizes and the original Git blob. `gzip -dc tests.log.gz`
reproduces the complete original text, including Maven INFO-line whitespace.

A separate engineering control constructs three observed coordinates where
one noisy proxy masks a true two-term affine support. At the same two-term
and work ceilings, the original path has external NMSE above 1e-6 while a 4/8
beam recovers below 1e-20 on independent rows. The test also checks deterministic
reuse, illegal breadth limits and separate work exhaustion. This constructed
control establishes capability, not a population-wide improvement.

The [prospective protocol](protocol.md) fixes six families, two new seeds,
noise 0/0.02 and growth 0/2 before the first run. Its 192 searches compare native,
greedy, 1/8 marginal-QR and 4/8 beam arms using the unchanged broad native
reference and equal global optional allowances. Raw proposal, actual common-fit,
retained-provider, full-pool and selected-model outcomes are reported separately.
The shifted multifrequency product remains a declared negative class control.

Original v1 sources are preserved byte-for-byte in
[`dynamic-sparse-20261212/source-v1.zip`](../dynamic-sparse-20261212/source-v1.zip),
with member/archive checksums and [extraction verification](../dynamic-sparse-20261212/README.md).
The original result tables and manifests remain unchanged alongside that archive.
Concurrent native formula portability changes are outside this source freeze.

## Observed result

All 192 searches completed. **The bounded QR shortlist closes a specific
proposal-coverage gap, while final selected-model quality remains unchanged
against the broad native reference.** Both QR-shortlisted alternatives that examine
eight trial extensions recover the two clean correlated-affine datasets for
each growth setting. The original path recovers neither. The broader beam
does not add further exact recoveries in this panel.

| Outcome, separately for either growth setting (24 cases) | Native | Greedy 1/1 | Marginal QR 1/8 | Beam 4/8 |
| --- | ---: | ---: | ---: | ---: |
| Exact raw-proposal coverage | N/A | 0 | 2 | 2 |
| Raw-proposal error <=1% | N/A | 0 | 3 | 3 |
| Exact retained-provider coverage | N/A | 0 | 2 | 2 |
| Retained-provider error <=1% | N/A | 0 | 3 | 3 |
| Exact selected recovery | 10 | 10 | 10 | 10 |
| Selected error <=1% | 14 | 14 | 14 | 14 |

The two growth settings replay the same underlying datasets; their recoveries
are not independent observations. Across the 48 configuration cases, all
paired selected-model comparisons have 0 wins, 48 ties and 0 losses. The
48-case totals are 20 exact and 28 approximate selected successes, not a
separate increase beyond the table.

Intermediate improvements are mixed. Marginal QR versus greedy has 14 wins,
27 ties and 7 losses in retained-provider error; the four-wide beam has 24
wins, 15 ties and 9 losses. These are external oracle comparisons of the
provider subset, not improvements of the selected model. The shifted-frequency
negative class remains unrecovered in every arm; even the best returned
provider error stays above 1.20. The separate engineering masking control does
not establish recovery of all masked families with native seeds: prospective
exact gains here are confined to the correlated-affine family.

| Work over all 48 cases per arm | Greedy 1/1 | Marginal QR 1/8 | Beam 4/8 |
| --- | ---: | ---: | ---: |
| Common fitting nodes | 19,931,145 | 19,855,635 | 64,083,142 |
| Generation nodes | 4,626,028 | 4,841,853 | 8,754,594 |
| Separate local algebra units | 7,383,926 | 16,288,161 | 44,900,666 |
| Actual QR trials | 246 | 1,936 | 4,830 |
| Descriptive measured seconds | 13.520 | 13.523 | 13.765 |

All individual invocations stayed within the frozen ceilings. The beam reaches
3,999,992 of four million fitting nodes in its most expensive case. Native
alone took 14.191 seconds over its 48 rows, but native work is outside the optional
ledgers and fixed order/JIT/shared-host effects prevent a speedup conclusion.
The marginal path reaches the same recovery thresholds with much less added
work than the wider beam on this panel. That makes breadth an explicit cost/
coverage choice; neither becomes an automatic default.

The [raw rows](results.tsv), [summary](summary.json), [summary script](summarize.py),
[source hashes](source-sha256.txt) and compressed panel log preserve every
outcome. The current implementation also passes 47 focused Java 25 tests in nine
suites, including real CLI execution, canonical transport, both old allocation
policies, interactive exchange and new beam controls. The panel is one
additional passing test. An initial configuration test expected optional beam
fields at the end of the identity instead of alongside the provider's other
fields; the test was corrected without changing the existing canonical order.

This completes the diagnosed bounded QR/beam experiment. It does not solve the
remaining missing frequency/composition classes or the native pool's separate
selection/extrapolation issue, and it does not establish a new benchmark rank.
