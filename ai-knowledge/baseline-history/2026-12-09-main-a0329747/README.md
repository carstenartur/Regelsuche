# Qualified main reference after expanded coordinate search

Merged [PR #1578](https://github.com/carstenartur/Regelsuche/pull/1578) supplies this reference. Its original [CI run 48246572595](https://github.com/carstenartur/Regelsuche/actions/runs/48246572595) passed all fourteen source authorities and the [aggregate ciCheck](https://github.com/carstenartur/Regelsuche/actions/runs/48246572595/job/148140961059). Five optional studies and PR report publication were skipped. The [Gradle authority](https://github.com/carstenartur/Regelsuche/actions/runs/48246572595/job/148106847272) produced the original reports.

The tested merge `473949e85f764ff866394b140f2186d35a91a9f6` and the already merged main commit `a032974747b0cad03c9178d99c87fe2708809236` share tree `dfcd12a986be47c5b3ff07fc634d0d49c5feb669` and ordered parents `5331b7391dc9b37ef08e292b1a2ba9f10aab519e` and `2823ea7c1adcd969b2eb06f3706812aeb25d16e3`. Their commit metadata differ. The exact source-tree qualification follows [#1483](../2026-12-05-scientific-predecessor-8c8d17e2/README.md) and [#1477](../2026-12-05-qualified-predecessor-12b8c19d/README.md); it does not claim that a separate post-merge push has completed, or qualify a later candidate.

## Original artifact and native projection

The downloaded [quality acceptance archive](https://github.com/carstenartur/Regelsuche/actions/runs/48246572595/artifacts/16261059231) has 29,437,725 bytes and SHA-256 `710c1ba5d5a867125dc84614cb4576ea57d7f49cb87441b370b7e22a83ca6fea`, matching GitHub's metadata. The [original index](accepted-index.json) reports COMPLETE collection and a clean checkout of the tested merge. The [verification receipt](artifact-verification.json) records all 303 indexed file length/digest checks and the 67 tracked-file bindings to their Git blobs in accepted main. Run, job, source, policy, archive and report identities are retained in [provenance.json](provenance.json). The complete ZIP was verified locally. This directory retains the complete original native check and complexity reports, their original baseline, the full original index and the verification receipt; it does not duplicate the ZIP or unrelated binary reports.

The [original check](accepted-check.json) passes the [previous baseline](previous-baseline.json). The complete [original complexity report](accepted-complexity.json) is projected by unchanged extractor v0.1.10 into [metrics-snapshot.json](metrics-snapshot.json). Two compiled copies of the unchanged native projection reproduce the snapshot and [original comparison](accepted-trend-projected.json) byte for byte. A separate clean extraction of actual main also reproduces both files exactly and passes repository artifact validation, eight coverage controls and seventeen hotspot checks.

The active baseline copies that entire snapshot byte for byte. It measures 1,091,095 estimated context tokens, concept radius 147 and normalized context debt 12.73. It passed the preceding reference at +6,800 tokens. No candidate values supply this reference.

## Preserved candidate rejection

The complete local scientific integration `6af79024f210a0ce9ff191fadc0d3aabc8201fe1`, tree `a78fce9822fc4a4dab0984d1faaf39639e41c314`, was rejected against the old reference. Its identical remote checkpoint is `680c9f1bedd7a20982d55cd372c56a93dda5ef03`. The retained [check](rejected-check.json), [complexity](rejected-complexity.json), [snapshot](rejected-metrics-snapshot.json) and [trend](rejected-trend.json) come from that clean local pinned extraction, not from completed candidate CI.

| Measurement | Reference | Estimated tokens | Increase | Native trend |
| --- | --- | ---: | ---: | --- |
| Accepted main | Previous qualified reference | 1,091,095 | 6,800 | Passed |
| Local integrated candidate | Previous qualified reference | 1,104,695 | 20,400 | Rejected |
| Same candidate reports | Accepted main | 1,104,695 | 13,600 | Passed |

The last row is a [native replay](replayed-trend.json) of the unchanged rejected reports. It does not replace fresh extraction or full CI for the new integration. The token allowance remains 15,000, concept-radius increase 3, normalized debt increase 10, and absolute normalized debt limit 21.7. Selectors, method thresholds, hotspot policy and estimator weights remain unchanged.

## Reproduction

Use the existing [pinned native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection). Provide the complete retained complexity and check reports. For the accepted original comparison and rejected original comparison, copy `previous-baseline.json` to an isolated `ai-knowledge/complexity-baseline.json`; for the qualified replay, copy `metrics-snapshot.json` there. Run the unchanged `ProjectionDriver` and compare the emitted snapshot and trend byte for byte with the corresponding retained files. No repository scan is performed by projection; source qualification is established separately above.
