# Qualified AI Knowledge reference from main d611d4a

The active reference is the complete native snapshot of accepted main
`d611d4abc06ab825754345870d73ecef6d9de8f2`, tree
`d8b29576f9ad06293b936b07bd863afdb11bea86`.
[Original main CI 46899952486](https://github.com/carstenartur/Regelsuche/actions/runs/46899952486)
completed successfully on attempt 2. Its fourteen source authorities, aggregate
`Checkout-local ciCheck` and report publication all passed. The four optional
manual precision-study jobs were skipped. The complete observed job graph is
retained in [ci-qualification.json](ci-qualification.json).

## Original bytes and source qualification

The downloaded `quality-acceptance-evidence` artifact `15636021054` has SHA-256
`84c5be7c6006c49536d822244e97a65890e59ac7cad110bcec515c96ec14a3b0`, matching the
GitHub artifact metadata. Its index identifies the clean accepted checkout.
An independent audit checked all **294** indexed file sizes and hashes and
matched all **64** tracked source entries against the exact accepted Git blobs.
The remaining 230 entries are generated reports. The
[artifact audit](artifact-verification.json) distinguishes byte/source binding
from execution qualification, which comes from the successful original CI.

The byte-preserved [native check](accepted-check.json) and
[complexity report](accepted-complexity.json) passed with **952,390** estimated
context tokens, concept radius **130** and normalized context debt **12.99**.
Against the [former reference](previous-baseline.json), accepted main itself
increased by **9,720** context tokens, below the existing 15,000 allowance.

The ZIP does not include a native metrics snapshot. The unchanged released
extractor **0.1.10**, commit `b409bed957c31d63ce7b6ef37205890f0f0ebd9a`, projects
the [complete snapshot](metrics-snapshot.json) from the complete original
complexity report through `TrendAnalyzer.snapshot` and `StableIo.writeJson`.
The active baseline is a byte-for-byte copy with SHA-256
`1b87c3d695c47e930a1f9a28136ca2d4cdcb348b8f8ba5ed12393bd38d874677`.
Two separately compiled native projections agree byte for byte.

## Original PR rejection and replay

The original [PR #1460 Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/46970231398/job/143783455713)
measured **958,870** context tokens: **16,200** above the former reference and
therefore over the unchanged 15,000 allowance. Its original
[check](rejected-pr1460-check.json), [complexity](rejected-pr1460-complexity.json),
[snapshot](rejected-pr1460-metrics-snapshot.json) and
[failing trend](rejected-pr1460-trend.json) are preserved. The archive digest,
PR head and actual test-merge identity are recorded in
[provenance.json](provenance.json). The head and test merge have identical trees.

The original extractor reproduces both the rejected snapshot and failing trend
byte for byte. Replacing only the reference with the independently accepted
main snapshot produces a [passing replay](replayed-pr1460-trend.json):
**+6,480** tokens, **+1** radius unit and **−0.06** normalized debt units.
The candidate contributes no baseline values. Thresholds, selectors, claims,
extractor version and method-hotspot policy retain their accepted values.

## Reproduction and scope

Use the existing [native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection)
and its unchanged `ProjectionDriver.java`, selecting this history directory's
`accepted-complexity.json`, `accepted-check.json` and `previous-baseline.json`.
The resulting files must equal `metrics-snapshot.json` and
`accepted-trend-projected.json`. To replay the rejected measurement, use the
four retained `rejected-pr1460-*` files; replacing the reference input with
`metrics-snapshot.json` must produce `replayed-pr1460-trend.json`.

These projections replay retained measurements. A later candidate still needs
fresh extraction and its complete CI. The historical native reports do not
qualify source changes made after those reports were produced.
