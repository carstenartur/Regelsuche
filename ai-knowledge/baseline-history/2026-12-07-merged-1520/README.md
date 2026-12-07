# Context reference after merging the radix sequence work

The hosted run for PR #1520 passed 15 jobs, including the Gradle authority and the aggregate `ciCheck`. Its tested merge `8c016081`, the PR head `673d8309` and the commit merged to main `71fdaaa9` all have the same Git tree, `d6d0bb8cb33e202ee3adff491665b4692385f942`. The snapshot from this accepted tree provides the comparison point for the shared power plans in #1522. [Merged PR](https://github.com/carstenartur/Regelsuche/pull/1520) · [Successful CI](https://github.com/carstenartur/Regelsuche/actions/runs/47747672032) · [Commit identities, jobs and hashes](provenance.json)

| Measured source | Reference | Estimated context tokens | Increase | Concept radius increase | Normalized debt increase |
|---|---|---:|---:|---:|---:|
| Accepted #1520 tree | Previous reference | 1,056,215 | 14,480 | 1 | −0.08 |
| Original #1522 tree | Previous reference | 1,058,175 | 16,440 | 2 | −0.09 |
| Same #1522 tree | Accepted #1520 tree | 1,058,175 | 1,960 | 1 | −0.01 |

The previous snapshot counted 14,480 tokens already present on merged main toward the shared power change. The original [Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/47759895907/job/146432179787) reported one violation, an increase of 16,440 against the 15,000-token allowance. The [projected accepted trend](accepted-trend-projected.json), [original rejection](original-power-trend.json) and [replayed power trend](replayed-power-trend.json) all use the same limits of 15,000 context tokens, three concept-radius units and ten normalized-debt units.

The accepted [quality archive](https://github.com/carstenartur/Regelsuche/actions/runs/47747672032/artifacts/16032042553) identifies a clean checkout. Its length and SHA-256 matched GitHub's metadata, as did those of the [rejected archive](https://github.com/carstenartur/Regelsuche/actions/runs/47759895907/artifacts/16033429496). All 294 indexed accepted files passed length and SHA-256 checks. All 64 source-controlled entries also matched their Git blobs. The [accepted check](accepted-check.json) and [complexity report](accepted-complexity.json) are original archive bytes.

Following the existing [projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection), the released v0.1.10 extractor reads the complete complexity report and the thresholds in its corresponding check. Run it with [the previous reference](previous-baseline.json) to reproduce the accepted [snapshot](metrics-snapshot.json) and trend. The active reference copies that snapshot byte for byte. The same procedure with [the original power complexity](original-power-complexity.json) and [check](original-power-check.json) reproduces the rejected snapshot and trend byte for byte. Replacing only the reference input with the accepted snapshot produces the passing comparison in the third row. PR #1522 has its own CI to qualify the final checkout.
