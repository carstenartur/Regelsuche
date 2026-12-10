# Complete generic integration qualification — 2026-12-10

This evidence belongs to local source commit `0229954d9186c5f4ab161edb2dd9f5cd8321f4e7`,
tree `c2671e06273f3392a068ce7687301bd0572930f4`. The feature worktree was clean and
unchanged before and after the completed replay. No feature file was edited by
this recovery audit.

The measured source tree is published as
[`814baf990de48f56b835ae12f23d9999de35dd27`](https://github.com/carstenartur/Regelsuche/tree/814baf990de48f56b835ae12f23d9999de35dd27).
Its Git tree is exactly `c2671e06273f3392a068ce7687301bd0572930f4`, identical to the
local measured commit. This later evidence/documentation commit preserves that
mapping; it does not rename the measured commit or claim another test execution.

## Completed product replay

The unchanged ten-class selector completed with **50 tests, zero failures,
zero errors, zero skips, and 21 successful Maven reactor modules**. Maven reported
46.450 seconds. The exact invocation, Java-heap limits, source identities and
observed exit code 0 are in [replay-invocation.json](replay-invocation.json).
The original Maven log is stored byte-for-byte in [final/maven.log.gz](final/maven.log.gz);
the redundant plaintext copy is omitted from this repository evidence.
The run started at 19:31:25 UTC and completed at 19:32:13 UTC on 2026-12-10.

All ten original Surefire XML files were newly written within that execution
interval; each records the exact selector and Java 25.0.5. The canonical Java
source-link check then exited 0 with a 256-MiB heap limit; see
[strategy-invocation.json](strategy-invocation.json).

| Test class | Executed cases |
|---|---:|
| `DiscoverySdkTest` | 5 |
| `ProgramPlanCliTest` | 1 |
| `ProgramPlanDiscoveryTest` | 9 |
| `RationalProgramDiscoveryTest` | 7 |
| `JavaComputationDiscoveryTest` | 6 |
| `JavaComputationTransportTest` | 2 |
| `SourceTraceSharingTest` | 5 |
| `JointComputationPlanTest` | 5 |
| `DiscoveryDomainWorkbenchTest` | 6 |
| `JavaComputationWorkbenchTest` | 4 |

The [test summary](test-summary.json) binds the original class counts and all 21
successful reactor modules. [verification.json](verification.json) records the
uncompressed and compressed SHA-256 values for the retained originals. Every gzip
was decoded and compared byte-for-byte with its input.

## Strict compiler evidence

The 12 actual strict compiler input lists are retained in `strict-inputs/`.
Their executions in the source POMs use `-Xlint:all`, `-Werror`, and
`failOnWarning=true`; the unchanged POM Git blobs are recorded in
[strict-input-summary.json](strict-input-summary.json). The union binds 479 source
files to Git blobs and SHA-256 values in
[strict-source-manifest.json](strict-source-manifest.json), including all seven
program classes, the computation-domain implementation, both discovery providers,
transport tests, and the relevant SDK/CLI/workbench test classes. This manifest
shows compiler input coverage; it is not a claim that all 479 sources each have
an executed test in this focused selection.

## Existing fresh native measurements

The two native measurements completed before this recovery audit. Their exact
consumed `complexity.json`, resulting report JSON/Markdown, and stdout/stderr logs
are retained without running the extractor again:

| Source | Tree | Result |
|---|---|---|
| Complete integration `0229954d9186c5f4ab161edb2dd9f5cd8321f4e7` | `c2671e06273f3392a068ce7687301bd0572930f4` | PASSED; 17 current hotspots, zero violations, zero active exceptions |
| Computation provider `ddbe83d0893405b3766e0665d4dd634251120272` | `de2bfc81a1dbba23e75ac3e76c1204077cd51aae` | PASSED; 17 current hotspots, zero violations, zero active exceptions |

The provider source tree is also available as published commit
[`25814b75639fc394ba0687dcec989f6b6c2b820b`](https://github.com/carstenartur/Regelsuche/commit/25814b75639fc394ba0687dcec989f6b6c2b820b).
Both runs used the unchanged pinned native extractor v0.1.10 and the respective
worktree's unchanged hotspot policy and report authority. Those authority sources
and their hashes are preserved in `native-inputs/`. The policy and report-main
source are byte-identical across both measured source commits. Tooling/source and
dependency manifests are retained under `tooling/`; the original runner and
classpath intentionally retain the measured local paths. They are provenance
records, not a standalone dependency installer.

## Interrupted and environment attempts

The earlier attempt on the complete source stopped while compiling module 13/21.
It has no recovered build-completion marker or exit status. Its original log and
the **two fresh classes / ten cases explicitly present in that log** are retained
under `interrupted-attempt/`. Eight other selected XML files still belonged to the
earlier 17:59 execution and were excluded from this attempt's proof. The current
50-test replay above stands on its own; no earlier XML or source qualification
was relabeled.

The first direct invocation of the F runner failed before native analysis because
the script lacked execute permission. That launch log is retained under
`environment-attempts/`; the subsequent `bash` invocation produced the native
PASSED report. This launch failure is not a failing native quality measurement.

## Scope

This is a focused product integration replay plus retained native hotspot results
and a fresh source-link check. It does not establish a full Gradle lifecycle,
a rebuilt SDK artifact/archive, native Sandbox UI qualification, or a timing
speedup. No gate, quality baseline, threshold, or exception was changed.
