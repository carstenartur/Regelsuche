# Qualified main reference before the checked computation plans

This reference comes exclusively from independently accepted, merged main
[`f2546b980407df2f7267f3db95b81443762218e8`](https://github.com/carstenartur/Regelsuche/commit/f2546b980407df2f7267f3db95b81443762218e8),
tree `825efa2bd433f4bde9bc9ce5d386a6da28a3b05e`.
Its original [push/main CI run 48535307892](https://github.com/carstenartur/Regelsuche/actions/runs/48535307892)
completed successfully: all fourteen source authorities, aggregate
`Checkout-local ciCheck`, and report publication passed. Five optional study
jobs were skipped. The [qualification record](ci-qualification.json) retains all
21 observed job identities and conclusions. Pending checked-plan branches do
not supply any reference values.

## Accepted main and unchanged policies

The original [quality acceptance archive](https://github.com/carstenartur/Regelsuche/actions/runs/48535307892/artifacts/16410966196)
contains 29,438,321 bytes and has SHA-256
`15adbdd16df55030b4da3efcbb8bacbffd1d479f4ec12d729e8f2d4da5f9f71f`.
The [complete original index](accepted-index.json.gz) is retained with lossless
gzip compression; decompression restores the original 469,464 bytes and SHA-256
`e3fc28f6fb1286ee273a40b6a205b075b24143e12ea6e3724c6892ad50085dcf`.
It records this exact clean checkout, COMPLETE collection, and no collection
problems. All **303** indexed file lengths and digests were verified; the **67**
retained tracked files also match the accepted main Git blobs. The
[artifact receipt](artifact-verification.json) records those bindings. The
completed workflow supplies execution authority separately from index integrity.

The complete original [complexity report](accepted-complexity.json),
[passing check](accepted-check.json), and [previous baseline](previous-baseline.json)
are retained byte for byte. Main measured **1,126,810** estimated context units,
concept radius **150**, and normalized context debt **13.26**. Its original
comparison against the accepted 1,113,510-unit reference passed at **+13,300**,
below the unchanged **15,000** allowance.

The unmodified released extractor **0.1.10**, commit
`b409bed957c31d63ce7b6ef37205890f0f0ebd9a`, projects the complete reports into
[metrics-snapshot.json](metrics-snapshot.json) and
[accepted-trend-projected.json](accepted-trend-projected.json). The active
`ai-knowledge/complexity-baseline.json` copies the **entire** accepted snapshot
byte for byte; its SHA-256 is
`d705463d45e8a8da84b6cc725fc2d7d66d447b78a31295646d0981b61b7029ca`.
[Provenance](provenance.json) binds the accepted CI, archive, released projection
sources, historical driver, parser JARs, original reports, and policy hashes.

All eight recorded policy/configuration files match both accepted main and the
maintenance parent. The limits remain **15,000** context units, **three** radius
units, **ten** normalized debt units, and **21.7** absolute normalized debt.
Capability selectors, estimator weights, method thresholds, and hotspot
exceptions are unchanged. This reference maintenance changes no feature code.

## Separate Scratch comparison

The [Scratch comparison provenance](scratch-comparison/provenance.json) records
the original #1622 PR head and GitHub test merge. These are diagnostic candidate
identities and never reference inputs. The original
[Gradle job 149237951459](https://github.com/carstenartur/Regelsuche/actions/runs/48570413278/job/149237951459)
failed only the context trend. Its `repository-verification` artifact
`16417513103` contains 2,657,149 bytes and has SHA-256
`40fd7bce12306280466b9d84772471a74161efa30dd41cd06f84a255c3563592`.
The complete original [complexity](scratch-comparison/original-complexity.json),
[check](scratch-comparison/original-check.json),
[snapshot](scratch-comparison/original-metrics-snapshot.json), and
[rejected trend](scratch-comparison/original-trend.json) are preserved byte for byte.

| Unchanged measurement | Estimated units | Reference | Increase | Native trend |
| --- | ---: | ---: | ---: | --- |
| Accepted main f2546b98 | 1,126,810 | 1,113,510 | 13,300 | Passed |
| Original Scratch test merge | 1,131,610 | 1,113,510 | 18,100 | [Rejected](scratch-comparison/replayed-previous-trend.json) |
| Same Scratch report, accepted-main reference | 1,131,610 | 1,126,810 | 4,800 | [Passed](scratch-comparison/replayed-main-trend.json) |

Replaying the original extractor reproduces the candidate's original snapshot
and failing trend **byte for byte**. Only the reference input changes in the
second comparison; every threshold stays identical. The already qualified
main growth of 13,300 units is separated from the pending change's growth.
[The local replay receipt](projection-verification.json) records all six
complete snapshot/trend byte comparisons and their hashes.
Neither comparison is a fresh extraction or full candidate qualification.
The final candidate, including this additional documentation, still requires
the original native scan and full CI. This history can accompany another
candidate without treating Scratch results as that candidate's evidence.

The [local verification receipt](local-verification.json) records six passing
method-policy tests, including the retained Scratch report against the unchanged
checkout policy, and eight passing capability-coverage contract tests. These
focused checks do not claim a fresh candidate context measurement.

## Reproduction

Use the existing [pinned native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection).
Compile the four original released classes listed in `provenance.json`, the
unchanged historical `ProjectionDriver.java`, and the recorded Jackson JARs.
Supply the complete accepted reports and `previous-baseline.json` to reproduce
the accepted snapshot and its original +13,300 comparison. Supply the complete
Scratch reports with that previous baseline to reproduce its original snapshot
and +18,100 rejection. Repeat using `metrics-snapshot.json` as the seed to
reproduce the +4,800 comparison. Compare all output bytes, not selected fields.

The original index can be restored with
`gzip -dc accepted-index.json.gz > accepted-index.json` in a temporary directory.
The downloaded ZIPs remain external; their GitHub identities, digests, complete
native reports, index, and verification receipts preserve the source binding
without duplicating unrelated binary reports. Native projection establishes the
report comparison; independently completed main CI qualifies the reference.
