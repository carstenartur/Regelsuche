# Independently verified reference from the merged ERBench change

The reference is the complete native snapshot of GitHub's tested merge of PR #1511, revision `853de0eded968d1f7e02d4e87b3b2fa401f6ed33`, tree `e7cf5c7d6a54e2ad563bddeb4a2de3c777af214e`. The public CI run completed with 15 successful jobs and five skipped conditional jobs. The archive identifies a clean checkout. It measured 1,041,735 context tokens against its contemporary reference of 1,031,335, an increase of 10,400. Against the active reference immediately before this qualification, 1,036,155, its increase is 5,580. Both comparisons pass the 15,000-token limit. [Merged PR](https://github.com/carstenartur/Regelsuche/pull/1511) · [Successful CI](https://github.com/carstenartur/Regelsuche/actions/runs/47693711522) · [Contemporary trend](accepted-trend.json) · [Comparison with the previous active snapshot](accepted-vs-previous-baseline-trend.json)

## What landed on main

GitHub tested PR head `f380d268` on main `69f36b12`. The tested merge is on a pull-request ref. The first-parent history of main records the rebased changes through `10463389`. Against its main parent the tested merge changed 59 paths. All 15 changed Java files, including nine production files, match main `006e37c4` byte for byte. The same is true for every changed Python script and result table. Of the 59 paths only two documentation files have additional changes on main.

Comparing the two *complete* trees identifies 15 other Java differences. Ten paths belong to the root-reachable footprint change from PR #1512. The remaining five belong to the per-recording waveform calibration from PR #1513. The file lists and source identities are recorded in the provenance. The clean main revision `006e37c4` itself measures 1,043,775 tokens. Using the earlier verified reference counts that additional 2,040-token difference toward the next integration. [Reachable footprint](https://github.com/carstenartur/Regelsuche/pull/1512) · [Waveform calibration](https://github.com/carstenartur/Regelsuche/pull/1513) · [Provenance and hashes](provenance.json)

## Original evidence and reproduction

The hosted acceptance archive matches GitHub's 29,216,018 bytes and SHA-256. All 294 indexed entries passed byte-count and SHA-256 checks. All 64 indexed, source-controlled entries also matched their Git blobs. A fresh extraction on the exact archived checkout reproduced the hosted check and complexity reports byte for byte, passed the native lifecycle, semantic coverage and all 17 hotspot checks. The repository checksums of the threshold configuration, hotspot policy and semantic coverage policy are identical between the tested merge and main. [Original archive](https://github.com/carstenartur/Regelsuche/actions/runs/47693711522/artifacts/16009253095) · [Check](accepted-check.json) · [Complexity](accepted-complexity.json) · [Complete reference snapshot](metrics-snapshot.json)

To repeat the projection, use the released v0.1.10 extractor and the repository's existing projection driver. Supply the archived `complexity.json`, `check.json` and the original seed directory from the recorded revision to reproduce the reference. To repeat the comparison, run the extractor on the same combined sources twice, using each retained baseline as `ai-knowledge/complexity-baseline.json`. Compare the context estimate and every threshold. The active baseline is byte-identical to the archived source's projected snapshot. [Projection commands](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) · [Previous active baseline](previous-baseline.json)

## Five-feature integration

| Candidate and comparison | Measured tokens | Change | Native trend |
|---|---:|---:|---|
| Original five-feature evaluation, previous reference | 1,055,855 | +19,700 | Failed |
| Same five-feature evaluation, independently verified reference | 1,055,855 | +14,120 | Passed |
| Published feature heads, previous reference | 1,056,035 | +19,880 | Failed |
| Same published feature heads, independently verified reference | 1,056,035 | +14,300 | Passed |

The five-feature candidate combines source-law transfer and rational fitting, fixed-exponent power plans, depth scheduling, waveform calibration with a frequency prior and the sequence forecast work with its prerequisites. All limits are unchanged, including 15,000 tokens, 10 units of cognitive-debt increase and three units of concept-radius increase. The candidate contributes no values to the accepted reference. [Original rejection](original-integration-trend.json) · [Replay against the independently verified reference](replayed-integration-trend.json)


The final product tree `b3cde4e69282debaf5af4e3d92a098564945a147` combines the five published feature heads in the order recorded in provenance. The archive and baseline update are a separate prerequisite. A fresh scan of the product tree including this qualification directory measured 1,056,215 tokens, an increase of 14,480 against the accepted reference. The qualification on main alone measured 1,043,955, an increase of 2,220. Semantic verification and all 17 hotspot checks passed in both checkouts. [Final original rejection](final-original-integration-trend.json) · [Final product comparison](final-replayed-integration-trend.json)
