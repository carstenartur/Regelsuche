# Accepted main 64850fc5 context reference

## Accepted source and completed qualification

This reference comes exclusively from actual merged main
`64850fc511e3b611bb6ffa081d3682f42d327e08`, tree
`8a40439f6fbadc240f069538c6ad00940ad80c0e`, after the regular merge of
[PR #1685](https://github.com/carstenartur/Regelsuche/pull/1685) at
**2026-12-12T19:03:58Z**. The original
[PR CI 49003753193](https://github.com/carstenartur/Regelsuche/actions/runs/49003753193)
completed successfully before the merge, at **2026-12-12T19:03:20Z**.
All fourteen source authorities and the actual aggregate
`Checkout-local ciCheck` passed. The complete head-check inventory contains
30 checks: 23 successful and seven conditional skips. The verification
workflow contains 22 jobs: 15 successful and the same seven skips. Those
skips are six optional studies and report publication for the PR event;
the exact names are retained in [ci-qualification.json](ci-qualification.json).

The tested merge is `2a0e07193ac5c26e386248c18f897e0ddd048c01`, with the same
complete tree and the same ordered parents as actual main:
`31094538ac4c773da1749159cce193ac42a6f1b9` and
`fa61176194cf27be9a468e06ec644abe6dc40762`. Git objects, original commit API
responses, the successful run, merged PR metadata and artifact collection
independently bind these identities. [Source parity](source-parity.json)
records the comparison. The existing
[7587702a acceptance precedent](../2026-12-11-main-7587702a/README.md) and
[31094538 reference](../2026-12-12-main-31094538/README.md) accept an independently
qualified PR tree after its regular merge to byte-identical main.
**No completed post-merge main-push run is claimed.**

## Original artifact and source verification

The original `quality-acceptance-evidence` artifact **16632754846** contains
**29,446,794 bytes**, SHA-256
`914952fccd1e8121d421bada0da47a016a89cccae62a7a7607843b3307085e0c`.
The downloaded ZIP matches both the original API length and digest. Every one
of its **307 indexed members** matches its recorded length and SHA-256.
The two collection wrappers, `index.json` and `index.md`, are identified
separately; the ZIP contains no duplicate or unindexed member.

All **67 tracked source copies** match the exact Git blob identities recorded
by `git ls-tree` for accepted main. Each comparison computes SHA-1 over the
complete Git blob header (`blob <byte length>\0`) and the complete member
bytes, then compares it to the accepted tree's blob ID. The independent ZIP
and per-member SHA-256 checks remain intact. This verifies the entire source
copy without materializing another checkout or downloading missing source
blobs. No candidate file supplies the expected identity.

The collection binds the tested merge and the identical accepted tree, reports
no tracked changes or collection problems, and retains the complete finite
evidence map. Collection completeness alone is not a gate result. The actual
successful source jobs and aggregate steps separately establish qualification.
Coverage convergence, acceptance collection and authority recording all passed.

[artifact-verification.json](artifact-verification.json) records every member,
source-copy binding and the verification method.
[accepted-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-12-main-64850fc5/accepted-index.json.gz) losslessly retains the original
index. [accepted-check.json](accepted-check.json) and
[accepted-complexity.json](accepted-complexity.json) are complete,
byte-identical original hosted reports. The original check passes the absolute,
trend, claim and knowledge-quality gates under the existing policy. Original
run, jobs, head checks, merged PR, artifact and commit API responses are retained
without changing their content.

## Complete native snapshot projection

The active baseline is a byte-for-byte copy of the complete snapshot generated
from those original reports by the unchanged native `TrendAnalyzer.snapshot`
in extractor **0.1.10**, commit
`b409bed957c31d63ce7b6ef37205890f0f0ebd9a`. The existing
[ProjectionDriver](../2026-11-24-main-f183aedd/ProjectionDriver.java) is unchanged.
Its four original extractor inputs and the driver were freshly compiled with
Java 25 and the original release-17 target. Their hashes and the Jackson
inputs match the previously accepted projection manifest. Source, dependency,
compiled-class, command and runtime hashes are retained. The projection uses
Git object reads and the pinned inputs; no new full checkout was created.

| Accepted-source metric | Value |
| --- | ---: |
| Estimated context units | 1,225,985 |
| Concept radius | 159 |
| Normalized context debt | 12.66 |
| Increase against its committed 31094538 reference | 14,540 |
| Unchanged context-unit allowance | 15,000 |

All eleven native snapshot fields remain together. No field or threshold is
selected or edited to produce the reference. The generated snapshot and active
baseline have SHA-256
`865d5fab4b25858199cc10ce85d0011071cedcdf71d0fc4b01774b17c6807e12`.
The complete previous baseline remains byte-identical in
[previous-reference.json](previous-reference.json), SHA-256
`97f0e9f3fdcaf29a7489c2ef17f804bb33812030e412794a246f59a455333967`.
The native [accepted trend](accepted-trend.json) passes against this original
committed reference without any policy change.

This provenance covers a native projection of complete original reports. The
original hosted `metrics-snapshot.json` bytes were not downloaded, and this
projection does not measure a later candidate. These boundaries are explicit
in [projection-verification.json](projection-verification.json),
[projection-commands.json](projection-commands.json),
[projection-sources-dependencies.json](projection-sources-dependencies.json)
and [runtime.json](runtime.json). The unchanged historical driver and exact
local invocation make the projection repeatable; local path arguments must be
mapped to the same pinned inputs on another machine.

## Preserved policy and qualification boundary

All seven policy, selector and seed files remain byte-identical to accepted
main and the current checkout; see [unchanged-policies.json](unchanged-policies.json).
The prior reference and all older history remain unchanged. This reference
refresh changes only this new history folder, the complete active baseline
and the existing documentation index.

No pending candidate supplies a reference value. Each resulting candidate
still requires its own fresh complete native verification and the normal
hosted gates. This accepted-source projection neither waives those gates nor
claims that they ran on a future revision. The locally retained original ZIP
is identified by its immutable artifact ID and digest; its full member
inventory and the original reports needed for this projection are preserved
here. [Complete provenance](provenance.json)
