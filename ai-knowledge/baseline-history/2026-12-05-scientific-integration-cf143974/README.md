# Qualified trend reference for scientific equation discovery

PR #1480 head `cf1439741e69f5db8cbbb5db3f1427c2f3f1c0a7` is the second parent of its main merge `68debe0f8a613b9856832f548647857cf1c9b82b`. It is an ancestor of the scientific integration through main `c0e54d8c0916f8f806b81abf17544092870e951f`. Its source passed all fourteen source jobs and the aggregate checkout-local check. The [original PR CI](https://github.com/carstenartur/Regelsuche/actions/runs/47505094920) checked test merge `714c540ec2132469e7f1b2d427772dd039dcfea5`, with the same tree as the merged PR head, `93ae4a8a608a489c8ac5962db1f7851035bf020d`. The [predecessor policy](../../../docs/ai-knowledge.md#earlier-accepted-predecessors) records earlier use of an independently green PR in a stacked integration.

The [accepted check](accepted-check.json) passed the previous 978,290-token reference with 990,470 estimated context tokens, concept radius 136 and normalized context debt 12.84. The active reference is a byte-for-byte copy of the [native snapshot](metrics-snapshot.json) projected from the [accepted complexity report](accepted-complexity.json).

## Original scientific PR rejection

The [original scientific Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/47508470441/job/145638432078) checked head `04ed795d636382239c3df830229e88ab5865698e` on its then-current main `4125042a54ad0fbee683395908001ff0cf85c915`. The original test merge and PR head have the same tree. Independent comparisons use the exact relevant predecessor for each event.

| Comparison | Reference tokens | Measured tokens | Increase | Native trend |
| --- | ---: | ---: | ---: | --- |
| Original #1483 against its committed seed | 978,290 | 994,250 | 15,960 | [Failed](rejected-trend.json) |
| Same original report against its own accepted main | 985,370 | 994,250 | 8,880 | [Passed replay](rejected-against-original-main.json) |
| Accepted #1480 against its own committed seed | 978,290 | 990,470 | 12,180 | [Passed](accepted-trend-projected.json) |

The [original main push](https://github.com/carstenartur/Regelsuche/actions/runs/47490245021) passed all fourteen source jobs, the aggregate and publication. Its native [check](original-main-check.json), [complexity](original-main-complexity.json) and [projected snapshot](original-main-snapshot.json) establish the historical comparison. The current integration includes the later #1480 branch and must pass fresh extraction against its qualified reference. All comparisons use the same 15,000-token allowance, three-unit concept-radius allowance and ten-unit debt allowance.

## Verification and reproduction

Both original acceptance archives matched their GitHub-reported ZIP sizes and SHA-256 digests. Each complete checkout index contained 294 entries. Every entry matched its byte count and digest, including 64 tracked files compared directly with the Git blobs of the respective accepted tree. The rejected archive also matched its published size and digest. The [provenance record](provenance.json) includes the specific jobs, artifacts, checkout and policy digests.

Follow the [native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) using the four released extractor 0.1.10 source files and the checked-in ProjectionDriver. Two separate compilations produced identical snapshots and trends. The rejected check and complexity projected against [the original seed](previous-baseline.json) reproduce the archived [snapshot](rejected-metrics-snapshot.json) and [failed trend](rejected-trend.json) byte for byte. Repeating that projection with the original main snapshot reproduces the 8,880-token comparison. Projecting the accepted check and complexity against the original seed reproduces the active snapshot.
