# Accepted main reference after #1569

[Main push 48193010335](https://github.com/carstenartur/Regelsuche/actions/runs/48193010335) passed for commit `909f120da739e671e0309a9178b4c773c7ea91aa`. Sixteen jobs succeeded, including the Gradle check, the aggregate and report publication. Five optional jobs were skipped. The [provenance](provenance.json) records the job IDs, tree, artifact IDs, SHA-256 digests, original policy blobs and extractor sources.

The downloaded acceptance archive matched the GitHub digest. Its clean checkout index binds all 303 file sizes and digests. All 67 indexed files tracked by Git also matched that commit's blobs. The [accepted native check](accepted-check.json) passed against the [previous baseline](previous-baseline.json). The active reference copies the [snapshot](metrics-snapshot.json) projected from the complete [accepted complexity report](accepted-complexity.json). No candidate measurements enter that reference.

## Expanded-coordinate test merge

The [failed Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/48213979853/job/147997307730) checked `38ba0daa3386d68218fe050d1b81472d23c293f9`, merging #1578 at `60aa7b3d` into `8f9089b1`. Its Git tree matches a local merge of those parents. The accepted main commit is an ancestor of that base. The downloaded repository-verification archive matched its GitHub digest. The [check](rejected-check.json) failed solely on the estimated context increase.

| Measurement | Reference | Estimated tokens | Increase | Result |
| --- | --- | ---: | ---: | --- |
| [Accepted main after #1569](accepted-trend-projected.json) | #1541 | 1,084,295 | 10,880 | Passed |
| [Original #1578 test merge](rejected-trend.json) | #1541 | 1,088,875 | 15,460 | Failed by 460 |
| [Same reports replayed](replayed-trend.json) | #1569 | 1,088,875 | 4,580 | Passed |

All comparisons allow increases of 15,000 estimated tokens, three concept-radius units and ten normalized context-debt units. The replay changes only the reference used to evaluate the original reports. The updated branch still needs its own full CI run.

## Reproduce the comparison

Use Bash, Java 17 or newer and the [pinned extractor and Jackson prerequisites](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection). Set `baseline_extractor` and `baseline_jackson_cp` as described there and run from the Regelsuche root.

```bash
set -eu
h=ai-knowledge/baseline-history/2026-12-09-merged-1569
driver=ai-knowledge/baseline-history/2026-11-24-main-f183aedd/ProjectionDriver.java
test "$(git -C "$baseline_extractor" rev-parse HEAD)" = b409bed957c31d63ce7b6ef37205890f0f0ebd9a
native="$baseline_extractor/core/src/main/java/org/aiknowledge/core"
w=$(mktemp -d)
mkdir -p "$w/classes" "$w/ai-knowledge"
javac --release 17 -cp "$baseline_jackson_cp" -d "$w/classes" \
  "$native"/{TrendAnalyzer,StableIo,JsonSupport,ExtractionOptions}.java "$driver"
project_trend() {
  java -cp "$w/classes:$baseline_jackson_cp" org.aiknowledge.core.ProjectionDriver \
    "$h/$1-complexity.json" "$h/$1-check.json" "$w/ai-knowledge" "$w/snapshot.json" "$w/trend.json"
  cmp "$w/snapshot.json" "$h/$2.json"
  cmp "$w/trend.json" "$h/$3.json"
}
cp "$h/previous-baseline.json" "$w/ai-knowledge/complexity-baseline.json"
project_trend accepted metrics-snapshot accepted-trend-projected
project_trend rejected rejected-metrics-snapshot rejected-trend
cp "$h/metrics-snapshot.json" "$w/ai-knowledge/complexity-baseline.json"
project_trend rejected rejected-metrics-snapshot replayed-trend
```
