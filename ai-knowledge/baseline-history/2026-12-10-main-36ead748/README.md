# Qualified main reference before the competition extensions

This reference comes exclusively from already merged main
[`36ead748d6874662d1d519a31b1dc8da6eef7586`](https://github.com/carstenartur/Regelsuche/commit/36ead748d6874662d1d519a31b1dc8da6eef7586),
tree `52e61b725a2e9a230cb6c5ec713418eea4c0fbff`. Its original
[`push/main` CI run 48423056406](https://github.com/carstenartur/Regelsuche/actions/runs/48423056406)
completed successfully on 10 December 2026: all fourteen source authorities,
aggregate `Checkout-local ciCheck`, and report publication passed. Five optional
study jobs were skipped. [CI qualification](ci-qualification.json) retains all
21 jobs, their conclusions and timestamps. None of the pending competition
branches supplies reference values.

## Original archive and exact source binding

The original [quality acceptance archive](https://github.com/carstenartur/Regelsuche/actions/runs/48423056406/artifacts/16349966870)
contains 29,438,808 bytes. Its SHA-256 is
`1b4169bd3d8f8a9010f72adf1d2741ae8f78ad2a529fa14517092372cebb6d8c`.
The [original index](accepted-index.json) records this exact clean checkout,
COMPLETE collection, and no collection problems. All **303** indexed file
lengths and digests were verified; the **67** retained tracked files also match
the corresponding main Git blobs. The [verification receipt](artifact-verification.json)
preserves these checks. Workflow completion, rather than index completeness
alone, supplies the execution authority.

The complete original [complexity report](accepted-complexity.json),
[passing check](accepted-check.json), and [previous baseline](previous-baseline.json)
are retained byte for byte. Main measured **1,113,510** estimated context units,
concept radius **149**, and normalized context debt **13.17**. Its original
comparison against the accepted 1,105,055-unit reference passed at **+8,455**,
below the unchanged **15,000** allowance.

## Complete native projection

The unmodified released extractor **0.1.10**, commit
`b409bed957c31d63ce7b6ef37205890f0f0ebd9a`, projects the complete reports into
[metrics-snapshot.json](metrics-snapshot.json) and
[accepted-trend-projected.json](accepted-trend-projected.json). The active
`ai-knowledge/complexity-baseline.json` copies the **entire** accepted snapshot
byte for byte. [Provenance](provenance.json) binds the accepted CI, archive,
projection driver, released sources, report digests and unchanged policies.

The limits remain 15,000 context units, three radius units, ten normalized debt
units and 21.7 absolute normalized debt. Capability selectors, estimator
weights and method hotspot limits are unchanged. Updating an accepted-main
reference cannot authorize a new method hotspot or excuse a failed test.

The [independent review](independent-review.json) confirms all 303 artifact digests,
67 Git-blob matches, live completed CI and seven unchanged policies. It freshly
compiles the four original projection classes and reproduces all six complete
snapshot/trend files byte for byte. All 37 pinned native sources and three parser
JARs match their provenance hashes. The local maintenance extraction, with all
5,599 tracked Java/Markdown/Maven/Gradle source files present, passes both the
extractor and method gate at 1,113,870 context units; its [receipt](local-verification.json)
distinguishes that run from the final combined integration and hosted CI.

## Preserved rejected integration

The first local integration of the new methods failed both the context trend
and method complexity checks. Its complete original
[complexity](rejected-integration-complexity.json) and
[check](rejected-integration-check.json) reports remain preserved. The
provenance retains that local source revision and its policy hashes. This
integration was a local measurement, not an accepted main or completed hosted
CI run.

| Unchanged measurement | Estimated units | Reference | Increase | Native trend |
| --- | ---: | ---: | ---: | --- |
| Accepted main 36ead748 | 1,113,510 | 1,105,055 | 8,455 | Passed |
| First combined integration | 1,121,270 | 1,105,055 | 16,215 | [Rejected](integration-previous-trend.json) |
| Same integration, accepted-main reference | 1,121,270 | 1,113,510 | 7,760 | [Passed](integration-accepted-trend.json) |

These are native projections of the same original reports. Only the reference
input changes. The accepted-main growth of 8,455 units is already qualified by
the independent successful main workflow. No candidate metric has been used
as an acceptance threshold or reference value.

The original integration's method violations are **not** cleared by this
projection. They require separate source refactoring and a fresh complete
extraction. The final candidate must still pass every original policy and the
full hosted CI. This maintenance adds documentation of its own, which is also
included in that fresh extraction.

## Reproduction

Use the existing [pinned native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection).
Compile the original `TrendAnalyzer`, `StableIo`, `JsonSupport` and
`ExtractionOptions` sources at the pinned release with the existing historical
`ProjectionDriver.java` and its Jackson dependencies. Supply the complete
accepted reports and `previous-baseline.json` to reproduce the accepted
snapshot and original trend. Supply the rejected integration reports with
that previous baseline to reproduce the original rejected trend. Repeat with
`metrics-snapshot.json` as the seed to reproduce the accepted-main comparison.
Compare complete output bytes, including all metrics and thresholds.

The downloaded ZIP remains external to this history; its GitHub identity,
digest, original index, native reports and verification receipt preserve the
binding without duplicating unrelated binary reports. A projection does not
replace a repository scan or a complete candidate CI run.
