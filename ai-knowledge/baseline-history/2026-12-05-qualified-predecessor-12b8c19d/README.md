# Qualified predecessor for the finite-design trend

The completed [CI for merged PR #1477](https://github.com/carstenartur/Regelsuche/actions/runs/47456488982) independently qualified the tree that became main before #1478. All 14 required source jobs and the aggregate passed. The four opt-in precision jobs and push-only publication were skipped. The original main push later recorded an infrastructure failure. Its fresh Maven SDK consumer log reports HTTP 429 from Maven Central resolving the JUnit and Testcontainers BOMs. The [job](https://github.com/carstenartur/Regelsuche/actions/runs/47471899091/job/145523540377) and artifact identifiers are retained in [provenance.json](provenance.json).

| Git identity | Commit | Tree |
| --- | --- | --- |
| Qualified #1477 test merge in the original acceptance index | `2d0ebbb0f223e19e844ec27a21c36d71abe1bb26` | `3aba1d99f9627014489f7ea5e166be0ad814c2a2` |
| #1477 head | `e5c9cc913cc3aec587ebab8062893b47ff074286` | `3aba1d99f9627014489f7ea5e166be0ad814c2a2` |
| Merged main, direct parent of #1478 | `12b8c19db01a29c01f31aaff4b84e59d9824a37d` | `3aba1d99f9627014489f7ea5e166be0ad814c2a2` |

The repository accepts independently qualified predecessors, including independently green PRs and matching merged trees. Earlier examples include #959 and the identical-tree records of #985 and #997 in [the policy history](../../../docs/ai-knowledge.md#earlier-accepted-predecessors). The source of this measurement is the original successful predecessor PR run. The concurrent failure of the separate main push remains in its record.

The original predecessor acceptance ZIP (artifact 15911242477, 29,215,662 bytes) matched the SHA-256 in GitHub's artifact metadata. Its checkout index identified a clean test merge with the tree above. All 294 indexed lengths and SHA-256 digests matched, and all 64 tracked files matched their Git blobs at merged main. The [native check](accepted-check.json) passed with zero violations. The original [complexity report](accepted-complexity.json) measured 978,290 estimated context tokens, a concept radius of 134 and normalized context debt 12.93. This tree passed against its own prior reference of 965,350. The active reference contains only its [native snapshot](metrics-snapshot.json).

## Original rejection and replay

The [#1478 Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/47475837020/job/145535164795) checked test merge `aed14cec12107afb795a0e7b4fac6fb2e189291b` with the same Git tree as candidate `01013d94c1b6020f557c139b5c615e3f43425e8c`. Its native report measured 985,190 tokens. Compared with 965,350 that is +19,840 and exceeds the 15,000 allowance. Compared with the qualified predecessor it is +6,900. The [native trend replay](replayed-trend.json) passed all three original thresholds. The actual candidate's old snapshot and failing trend were both reproduced byte for byte. Threshold settings, claims, capability selectors and method-hotspot policies matched at both trees. Future source changes require fresh extraction and CI.

To reproduce, follow the [pinned native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection), using extractor 0.1.10, its unchanged four source files and the existing ProjectionDriver. With the seed named `ai-knowledge/complexity-baseline.json`, run the following projections and compare the outputs byte for byte.

| Complexity and check inputs | Seed file | Expected snapshot | Expected trend |
| --- | --- | --- | --- |
| `accepted-*.json` | `previous-baseline.json` | `metrics-snapshot.json` | `accepted-trend-projected.json` |
| `rejected-*.json` | `previous-baseline.json` | `rejected-metrics-snapshot.json` | `rejected-trend.json` |
| `rejected-*.json` | `metrics-snapshot.json` | `rejected-metrics-snapshot.json` | `replayed-trend.json` |

The archived job IDs, checked trees, original artifact digests, policy digests and projector revision are recorded in [provenance.json](provenance.json).
