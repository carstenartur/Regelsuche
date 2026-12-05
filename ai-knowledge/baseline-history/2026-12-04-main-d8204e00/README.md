# Qualified AI Knowledge reference from main d8204e00

The reference comes from main commit `d8204e00c4b3b1f741a6f58ab2927d208e50bdd5`,
tree `cd40b076cfa206f831aba664f65992ed9c40be27`. Its
[original push CI](https://github.com/carstenartur/Regelsuche/actions/runs/47420171530)
finished successfully on attempt 1. Fourteen source jobs, aggregate
`Checkout-local ciCheck` and report publication passed. The four optional
manual precision-study jobs were skipped. [Complete job graph](ci-qualification.json).

## Accepted source and measurement

The original `quality-acceptance-evidence` ZIP, artifact `15893626364`,
is 29,215,599 bytes. Its SHA-256
`9f054584110706d80870a00da4133ab0eb9862a44ff8db1ccb04812118a6f59e`
matches GitHub's artifact digest. Its index reports a clean checkout at the
revision and tree above. All 294 indexed sizes and hashes match the ZIP.
All 64 tracked files also match their Git blobs at this revision.
The other 230 files are generated reports. [Per-file audit](artifact-verification.json).

The [native check](accepted-check.json) passed with zero trend or claim
failures. The complete [complexity report](accepted-complexity.json) measured
**959,050 estimated context tokens**, concept radius **131**, and normalized
context debt **12.93**. Main had already grown by **6,660 tokens** against the
[previous reference](previous-baseline.json) of 952,390. The accumulated
growth exceeded the trend allowance in each of the two subsequent PRs.

The released extractor 0.1.10 projected the full [snapshot](metrics-snapshot.json)
from the original main complexity report. Two independent compilations of its
pinned sources reproduced identical snapshot and [trend](accepted-trend-projected.json)
bytes. The active reference copies the snapshot, SHA-256
`9463b4b752dd6209dcefbdc70ea15662483b76ab999dc4d2dbac4a1c21b9cfc1`.
Both replay runs used the policy recorded by the accepted native check.

## Original failures and comparison against accepted main

| Diagnostic | Original context tokens | Increase over previous reference | Increase over accepted main | Radius change vs. main | Normalized debt change vs. main |
| --- | ---: | ---: | ---: | ---: | ---: |
| [#1475 Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/47434721099/job/145397804891) | 969,090 | +16,700 | +10,040 | +1 | −0.01 |
| [#1476 Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/47434779924/job/145397926410) | 973,250 | +20,860 | +14,200 | +2 | +0.01 |

Both original checks reported a single violation of the 15,000-token allowance.
For each job the retained check, complexity, snapshot and trend files preserve
the original archive bytes. The [#1475 checkout](rejected-pr1475-checkout.txt)
and [#1476 checkout](rejected-pr1476-checkout.txt) excerpts identify the actual
test merges. Their trees match the respective heads. [Archive digests, source
identities and file hashes](provenance.json).

The native extractor reproduced both original failing trends and snapshots byte
for byte. Replacing the reference input with the accepted main snapshot yielded
passing [#1475](replayed-pr1475-trend.json) and [#1476](replayed-pr1476-trend.json)
comparisons. The thresholds, selectors, claims and method-hotspot policy were
identical across all three revisions. Fresh extraction and CI qualify subsequent
source changes.

## Reproduction

Follow the [native compilation procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection)
with its unchanged `ProjectionDriver.java` and extractor commit
`b409bed957c31d63ce7b6ef37205890f0f0ebd9a`. Starting at the repository root,
use the compiled classpath in `baseline_work/classes` and the Jackson classpath
in `baseline_jackson_cp` from that procedure. The following commands compare all
projections with the retained bytes.

```sh
set -eu
baseline_history=ai-knowledge/baseline-history/2026-12-04-main-d8204e00
baseline_seed="$baseline_work/ai-knowledge"
baseline_cp="$baseline_work/classes:$baseline_jackson_cp"
project() {
  java -cp "$baseline_cp" org.aiknowledge.core.ProjectionDriver \
    "$baseline_history/$1-complexity.json" "$baseline_history/$1-check.json" \
    "$baseline_seed" "$baseline_work/snapshot.json" "$baseline_work/trend.json"
}
cp "$baseline_history/previous-baseline.json" "$baseline_seed/complexity-baseline.json"
project accepted
cmp "$baseline_work/snapshot.json" "$baseline_history/metrics-snapshot.json"
cmp "$baseline_work/trend.json" "$baseline_history/accepted-trend-projected.json"
for pr in 1475 1476; do
  project "rejected-pr$pr"
  cmp "$baseline_work/snapshot.json" "$baseline_history/rejected-pr$pr-metrics-snapshot.json"
  cmp "$baseline_work/trend.json" "$baseline_history/rejected-pr$pr-trend.json"
done
cp "$baseline_history/metrics-snapshot.json" "$baseline_seed/complexity-baseline.json"
for pr in 1475 1476; do
  project "rejected-pr$pr"
  cmp "$baseline_work/snapshot.json" "$baseline_history/rejected-pr$pr-metrics-snapshot.json"
  cmp "$baseline_work/trend.json" "$baseline_history/replayed-pr$pr-trend.json"
done
```
