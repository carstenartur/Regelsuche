# Independent-review correction: charge structural eligibility

The independent review found a local-budget gap in `hasEligibleProduct`:
although the dictionary size and AST dimensions were bounded, constructing and
checking every ineligible product AST did not reserve preprocessing work.
Shortlist and final-output eligibility checks likewise needed an explicit local
reservation. The mathematical proposals and ordinary common-fit counters were
not the issue.

## Reproduced failure and correction

The regression uses 128 rows, eight axes, six knots per axis, the smallest
five-node common ceiling, two parameters, and a preprocessing allowance exactly
one unit above the dictionary reservation. The original implementation returns
`COMPLETED` after the uncharged structural scan. The new test requires
`WORK_LIMIT`, no screened observation products, no QR fits and no emitted model.
The preserved [red log](budget-red.log) records the old failure.

The correction computes an upper bound on trial-tree nodes from stored operation
counts and reserves dimension-dependent structural work **before** constructing
or assessing each product AST. Final model eligibility is also charged. The
reservation includes a bounded multiplier for repeated term comparisons in the
common fitter's structural preparation. These are conservative work units, not
an exact instruction count. No preprocessing allowance was increased.

The original source, development and confirmation remain unchanged. A new
source manifest binds the corrected production/test files before inspecting
the separately named `reviewed-confirmation.tsv`. This repeated panel is a
review replay of exposed data, not another independent confirmation sample.
The same fixed threshold, families, seeds, fitting and local caps apply.

## Corrected result

The corrected source is committed as `aae8a1d`. Six core tests and the enabled
study pass. The primary panel falls from the original **32/48 to 24/48** selected
and available recoveries; the unchanged baseline is **18/48**. There are eight
threshold gains, in positive and absolute knot products, and the same two
additive losses. No nonfinite scored predictions occur. The formerly successful
affine-times-knot and opposite-product families no longer fit sufficiently
within the corrected one-million-unit interaction share.

This reduction is a material cost of enforcing the actual declared boundary;
the original 32/48 must not be presented as the current result. The two-family
adoption criterion remains met. No default or allowance is changed to regain
the lost points. A repeated corrected replay reproduces all **1,920 non-time
fields**. See [corrected table](reviewed-confirmation.tsv),
[replay](reviewed-replay.tsv) and [summary](reviewed-summary.json).

The final Java 25 Maven reactor through the SDK passes 23 targeted tests with
no failures, errors or skips, including strict compilation of all changed
production and test sources, the new budget regression, typed configuration,
report replay, SDK delegation, CLI parsing and strategy reference validation.
The seven real-SDK Python provider/portfolio and interaction prediction checks
also pass after the correction. The earlier broader transport run (51 tests
and 15 subtests) is retained separately and is not relabelled as a run of the
corrected source.
