# Qualified main reference after the 0.5.5 integration

This reference comes exclusively from already merged main
[`60b093012bc27fbe1589c55eb1501ed5a52a4bd1`](https://github.com/carstenartur/Regelsuche/commit/60b093012bc27fbe1589c55eb1501ed5a52a4bd1),
tree `3c91cc7f53794f07e5ca3dec5a60d6bc4b86d09d`. Its original
[`push/main` CI run 48326308468](https://github.com/carstenartur/Regelsuche/actions/runs/48326308468)
completed successfully: all fourteen source authorities, the aggregate
`Checkout-local ciCheck`, and report publication passed. Five optional study
jobs were skipped. [CI qualification](ci-qualification.json) retains each job,
status and timestamp. The accepted measurement is independent of the pending
ERBench implementation branches.

## Original archive and source binding

The original [quality acceptance archive](https://github.com/carstenartur/Regelsuche/actions/runs/48326308468/artifacts/16306051405)
contains 29,438,279 bytes. SHA-256
`71622cf41fc7f7a86d6aadc8fe80b2c8f02d7989c5776b25bbd6c221c085ee54`
matches GitHub's artifact metadata. The [original index](accepted-index.json)
records a clean checkout of this exact main revision and COMPLETE collection.
All **303** indexed file lengths and digests were verified; all **67** retained
tracked files additionally match main's Git blobs. The
[verification receipt](artifact-verification.json) records zero discrepancies.
The completed original workflow supplies execution authority; index completeness
alone does not establish a successful gate.

The complete original [complexity report](accepted-complexity.json),
[passing check](accepted-check.json), and [previous baseline](previous-baseline.json)
are retained byte for byte. Main measured **1,105,055** estimated context units,
concept radius **148**, and normalized context debt **13.00**. It passed the
previous 1,091,095-unit checkpoint at **+13,960**, within the unchanged **15,000**
allowance. The original check has zero trend violations and zero claim failures.

## Native projection and unchanged policy

The archive retains the full native reports, not a metrics snapshot. The
unmodified released extractor **0.1.10**, commit
`b409bed957c31d63ce7b6ef37205890f0f0ebd9a`, projects those reports into
[metrics-snapshot.json](metrics-snapshot.json) and
[accepted-trend-projected.json](accepted-trend-projected.json). A fresh complete
native compilation and an independent projection-only compilation reproduce
both files byte for byte. The snapshot also matches the earlier clean extraction
of this exact source tree. [Projection verification](projection-verification.json)
distinguishes projection from a repository scan.

The active `ai-knowledge/complexity-baseline.json` copies the **entire** accepted
snapshot byte for byte. [Provenance](provenance.json) binds the accepted CI,
archive and report identities, all 37 released native source files, the existing
projection driver, parser dependencies, and unchanged policy/selector hashes.
No pending candidate supplies baseline values. The limits remain 15,000 context
units, three radius units, ten normalized debt units, and 21.7 absolute normalized
debt. Method thresholds, capability selectors, hotspot policy and estimator
weights remain unchanged.

## Preserved ERBench rejections

The original diagnostics, stability and adaptive-search Gradle jobs failed against the previous
checkpoint. Their full check, complexity, snapshot and trend reports, and checkout
log excerpts, are retained under `rejected-diagnostics-*` and
`rejected-stability-*` and `rejected-adaptive-*`. The provenance distinguishes each PR head from GitHub's
actual test merge and binds both parents and source trees. These completed Gradle
failures do not establish the final result of their other workflow jobs.

| Original measurement | Estimated units | Increase from old checkpoint | Original trend | Increase from accepted main | Native replay |
| --- | ---: | ---: | --- | ---: | --- |
| Accepted main 60b09301 | 1,105,055 | 13,960 | Passed | 0 | Reference |
| Diagnostics #1593, 44b4041a | 1,106,515 | 15,420 | Rejected | 1,460 | [Passed](replayed-diagnostics-trend.json) |
| Stability #1594, f7c484bf | 1,107,415 | 16,320 | Rejected | 2,360 | [Passed](replayed-stability-trend.json) |
| Adaptive search #1595, 984824cb | 1,109,015 | 17,920 | Rejected | 3,960 | [Passed](replayed-adaptive-trend.json) |

The native implementation reproduces all three original failed snapshots **and**
failed trends byte for byte. The replays change only the reference input. They
are neither fresh candidate extractions nor complete candidate CI results.

The pinned estimate counts production files at 260 units, test files at 140,
documents at 180, dependencies at 35, and capabilities at 80. Diagnostics adds
four production files and three test files: 1,460 units. It crosses a checkpoint
whose accepted main growth already used 13,960 of 15,000 units. The reference
maintenance follows the existing accepted-main procedure; no source or test was
removed to reduce this proxy. This maintenance adds its own documentation and
therefore still requires fresh extraction and full CI on each resulting head.

## Reproduction

Follow the existing [pinned native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection).
Use the complete accepted reports and `previous-baseline.json` to reproduce the
accepted snapshot and original comparison. Use each retained rejected report pair
with the old baseline to reproduce its original failing snapshot and trend. Then
use the accepted `metrics-snapshot.json` as the replay seed to reproduce the three
new comparisons. Compare output bytes, not selected numeric fields.

The complete downloaded ZIP remains external to this history; its GitHub identity,
digest, original index, native reports and verification receipt preserve the
audit trail without duplicating unrelated binary reports. Fresh native extraction
and the existing artifact, coverage-control and hotspot checks qualify the local
reference change. They do not replace the required hosted `ciCheck`.
