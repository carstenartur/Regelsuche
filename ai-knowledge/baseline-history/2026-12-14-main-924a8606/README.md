# Accepted main reference: 924a8606

This checkpoint advances the context-trend reference to independently accepted
main `924a8606b65a1853857c520dbd538f75c3ca338d`, tree
`af4dc182e17766f7ba1263c1e3b68fc7760f17ae`. It takes no values from the failing
workflow candidate. The existing policy permits only an independently qualified
predecessor; the final candidate still needs fresh extraction and full CI.

## Accepted source and original evidence

[Push/main CI 49192896636](https://github.com/carstenartur/Regelsuche/actions/runs/49192896636)
completed successfully on that exact commit before the rejected candidate run.
All fourteen source authorities, aggregate `ciCheck` and report publication
passed. Two optional jobs were skipped. The complete observed API payloads for
the workflow, jobs, commit and artifact are preserved in the locally assembled
`accepted-api-metadata.json.gz` record. Gzip preserves that local record's bytes;
byte identity with raw HTTP responses is not claimed. `ci-qualification.json`
is a readable projection of the run and its eighteen jobs.

The original `quality-acceptance-evidence` artifact is **16714562647**, with
**29,683,342 bytes** and SHA-256
`395a76a4381799e0c385f2be64d74d240866d92aab8003031fb5dfa1fb3dafc7`.
Its downloaded bytes match both values from the API. All **465 indexed files**
match their recorded byte length and SHA-256; the ZIP has **467 members**,
including the JSON and Markdown indexes. Every included tracked source file,
**107 files**, matches the Git blob of accepted main, computed from the complete
bytes and Git blob header. The original index identifies the accepted commit
and tree with `trackedChangesPresent: false`.

`artifact-verification.json` records those checks and all source matches.
`accepted-archive-index.json.gz` retains the complete original index. This checks
every included source copy; it does not claim that the artifact includes the
entire repository. The large ZIP and duplicate Java sources are not committed.

The original `accepted-check.json` reports `passed: true`, `trendPassed: true`,
zero trend violations and zero claim failures. Its complete complexity report,
native index and native extraction receipt are also retained unchanged. The
receipt binds the reports, original policy and pinned extractor **0.1.10**:

| Input | SHA-256 |
| --- | --- |
| Released core JAR | `75fbcd25df9f4ad32b047e809ed1a237fb7967bdc9637c397de4ed9b36ce48af` |
| Native policy | `a3e9e5dfbad52891b1fdde31fc2616c6b7aec04d3b7f267433468c87a6fb3957` |
| Original complexity report | `a8eba6315bf7ba6a6953ce811b26ed6586bdd468340755554da193c0fab3d1fe` |
| Original check report | `4b0ee98b1e6d39877bc591d445e35b114b04302f4c0887617c8979147666d45a` |
| Original native index | `c7fb3b1f4291f68d9a50bd895f5824014b6c8102632835d003cdd0f70211fa8a` |

## Native projection and installed reference

The archive contains the complete native check and complexity reports, but no
original `metrics-snapshot.json` or `trend.json`. Those two files here are
**new native projections**, not claimed original hosted bytes. The existing
[`ProjectionDriver.java`](../2026-11-24-main-f183aedd/ProjectionDriver.java) is
compiled unchanged against the verified release JAR and the previously recorded
Jackson dependencies. Only that driver is compiled locally; the native
`TrendAnalyzer`, `ExtractionOptions`, `StableIo` and `JsonSupport` load directly
from the release JAR. `projection-class-origins.log` records those class origins.

`projection-commands.json` retains the exact compile and execution commands,
times, return codes and log hashes. `projection-verification.json` binds the
driver, runtime, dependencies, complete output and installation. This delegates
the snapshot and trend semantics to native 0.1.10; no handwritten estimator or
replacement gate supplies the reference.

| Metric | Previous accepted reference | Accepted main 924a8606 |
| --- | ---: | ---: |
| Estimated context tokens | 1,235,280 | 1,247,080 |
| Concept radius | 160 | 162 |
| Dependency radius | 420 | 424 |
| Normalized context debt | 12.62 | 12.63 |

The projected accepted-main trend passes with **+11,800** estimated tokens under
the unchanged **+15,000** allowance, concept-radius increase **2** under **3**, and
normalized debt increase approximately **0.01** under **10**. It has no warnings
or violations. The original absolute method and context gates already passed;
this projection does not rerun repository extraction.

The complete eleven-field `metrics-snapshot.json` is **342 bytes**, SHA-256
`c51f75718495b4f444d93d4632c73f689cc20eefb0e90e8d17d16b055816ed4b`.
It is copied byte-for-byte to `ai-knowledge/complexity-baseline.json`.
`previous-baseline.json` retains the prior **341 bytes**, SHA-256
`dbcb53176de8a811176aacf10611cf7134e28466c0aeee6d7e000670e0ae16a7`.
Those previous bytes match both accepted main's original artifact and the
existing [220f3e64 checkpoint](../2026-12-13-main-220f3e64/README.md).

## Original rejected candidate

`rejected-pr1717/` preserves the original check, complexity, snapshot, trend and
native extractor failure log from
[CI 49216672949](https://github.com/carstenartur/Regelsuche/actions/runs/49216672949),
product/Docker job **151409275231**, artifact **16719783218**. The job log names
test merge `5d3abd53b21309851ef40965c990724a8f18b38f`, merging head
`2c23ad6fe4846e0a74e2983de0fbc4cbbf8e2c53` into base
`ee49bbe4115964da64fae50a051ef0ebab9f84ab`. This source observation is retained
in `rejected-pr1717/artifact-metadata.json`.

That original measurement is **1,250,680**, an increase of **15,400** against the
old reference, exceeding the unchanged limit by **400**. Its original rejection
is retained as a rejection. The candidate supplies no reference values and this
package does not represent a new candidate qualification.

The rejected artifact's API digest and upload-log digest agreed, but its full
ZIP digest was **not independently recomputed locally**. The selected original
report bytes were extracted without alteration and are now hash-bound in
`provenance.json`. This limitation is distinct from the fully hash-verified
accepted-main archive above; no native success receipt is claimed for the failed
extraction.

## Change boundary

`provenance.json` binds all retained original files, the previous reference,
installed snapshot and protected inputs at the adoption parent. This checkpoint
changes only the reference, its documentation and newly retained evidence.
Native policy, thresholds, selectors, estimator weights, tests, production
sources and existing history remain unchanged. No local full build or new
performance/learning qualification is claimed.
