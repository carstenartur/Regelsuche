# Accepted main d6187057 context reference

## Accepted source and original CI binding

This reference comes exclusively from accepted main
`d6187057d41058ffcc3994156e245424524ca775`, tree
`eb432d3047e4ec948517ab4c9c23439cc3a40857`, after the regular merge of #1661.
Its original [push CI 48815780488](https://github.com/carstenartur/Regelsuche/actions/runs/48815780488)
completed successfully: all fourteen source authorities, aggregate `ciCheck` and
generated-report publication passed. Five optional jobs were skipped.

The original connector responses are retained unchanged, together with the exact
successful query. `accepted-main-ci-query.json` records the full commit SHA and
`push` event filters and binds the returned response bytes. The connector did not
return `head_sha`, `head_branch`, event or run timestamps as fields in that response;
those missing fields are not fabricated. `accepted-main-ci.json` summarizes the
retained run, job and query records. The accepted commit's source tree and parents
remain independently identified by Git, rather than inferred from a job title.

## Fresh accepted-source measurement

A complete, unfiltered Git archive of accepted main was measured before this
history was added. The pinned native extractor 0.1.10 at
`b409bed957c31d63ce7b6ef37205890f0f0ebd9a` was freshly compiled from 37 verified
source files with 19 verified dependency artifacts. Both repository Java reporters
were freshly compiled too. The full source manifest binds **9,453 tracked blobs**:
9,451 byte-exact and two completely verified `.bat` CRLF checkout conversions.
There are no unexplained source differences.

The accepted source measures **1,191,435 estimated context units**, concept radius
**157**, and normalized context debt **12.86**. Against its own committed a8e5c76d
reference, its increase is **14,940**, below the unchanged **15,000** allowance.
Native extraction and trend checking, all 17 hotspot checks, historical artifact
validation, eight historical negative controls and current Java artifact validation
pass. The full hosted artifact was not downloaded: these reports are a fresh native
reproduction, not purported original hosted report bytes.

The active baseline is a byte-for-byte copy of the complete generated accepted-main
`metrics-snapshot.json`. No individual metric is selected or edited. The preceding
active reference is retained unchanged as `previous-reference.json`. All previous
history remains intact. No pending candidate provides a reference value.

| Retained item | SHA-256 |
| --- | --- |
| Complete accepted-main snapshot and new active baseline | `875c897a5f5e67372a2d2c36252c58d8a8501620289dd579582b04b44abb35c8` |
| Previous active reference | `135a5337d183cb5cf7e6813fb70ea4bb7c480b82abbd0432bad82dd0911da337` |
| Accepted-main native reproduction archive | `f538e2b69bd669dbee882f0df67be22272bec97c50ceca8cca8d91114035afba` |
| Rejected candidate native reproduction archive | `13acfaaceff3773ca6ea24b7d162159dbb4de1eac315eac472650952d0e8d49b` |

`native-reproduction.tar.gz` retains raw native reports and context packs, hotspot
outputs, commands, logs, the full source inventory, verified extractor/dependency
inventories, all compiled-class hashes, runtime identity, the orchestration source
and original CI/query records. Its separate manifest binds every archived member.
The visible `check.json`, `trend.json` and `metrics-snapshot.json` are exact copies.
Absolute paths describe the original local execution; Git identities, source and
dependency hashes identify the inputs independently of those paths.

## Preserved candidate rejection and analysis

Pending candidate `e9f9d88e0fdd081e4a55a912d9014b0a5a79df4c`, tree
`0fd3404688f459b5a36fe55fad7eb836b4577ae3`, was rejected at **1,191,615** context
units: **15,120** above the old reference and **120** beyond its unchanged allowance.
Its original reports and complete native reproduction remain unchanged under
`rejected-e9f9d88e/`. They identify all 9,471 source blobs and the exact failed gate.

`rejection-analysis.json` records the paired inventories. Both trees have 2,669
classes, 2,037 test classes, 401 dependencies and 17 capabilities. The only increase
in the fixed-weight estimator is one document, `research/srbf/README.md`, from
1,094 to 1,095 documents. The pinned `ReportAnalyzer` assigns every document 180
units, explaining the entire **180** difference from accepted main. This analysis
does not delete documentation, exclude files or change a weight to satisfy the gate.

Some method-complexity counts also increase: one method, seven total cyclomatic
units and nine total cognitive units. All code-complexity and hotspot gates still
pass, with maximum cyclomatic/cognitive values 33/64; no blanket claim of unchanged
code complexity is made. Neither the rejected measurements nor these counts supply
the new baseline.

## Unchanged policy and remaining gates

All seven policy files remain byte-identical to independently accepted main.
Thresholds, selectors, estimator weights, extraction parameters and prior history
are unchanged. This branch carries reference maintenance and its evidence, without
the pending candidate's implementation changes.

Every resulting reference or feature tree still requires its own fresh native
measurement and full CI. The reference update does not qualify the srbf adapter,
waive its remaining external benchmark checks or authorize publication.

## Separately retained hosted evidence for #1665

The hosted-evidence verification in [PR #1665](https://github.com/carstenartur/Regelsuche/pull/1665) is a separate provenance chain for the same accepted main reference. Its [original README at the qualified head](https://github.com/carstenartur/Regelsuche/blob/d780eff10daa8fed84f88d1d7d8c1cbb79a85652/ai-knowledge/baseline-history/2026-12-11-main-d6187057/README.md) records verification of the original hosted ZIP and 307 indexed members, and native replay of the rejected candidate's snapshot and trend. Retain the unchanged [hosted provenance](hosted-1665-provenance.json), [original +15,080 rejection](rejected-1665-trend.json) and [+140 reprojection](reprojected-1665-trend.json). The active snapshot and accepted-main trend are identical to the separate native reproduction above; neither pending candidate supplies baseline values. This historical reprojection is not fresh combined-tree qualification.
