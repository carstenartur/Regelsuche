# Historical evidence in smaller checkouts

Current checkouts retain the sources, current test inputs, policies and evidence
indices. Large original archives from completed research and quality runs are
available from immutable Git objects when their historical audits are needed.
Their contents and scientific classification are unchanged.

The [storage manifest](archived-evidence-20261213.json) identifies 76 files with
their original repository path, byte count, SHA-256, Git blob identity and one
immutable storage commit. The storage commit is a location for the archive bytes;
the original source freezes and qualification commits inside those archives remain
the authority for the experiments.

| Group | Files | Original archive bytes | Historical instructions |
| --- | ---: | ---: | --- |
| `erbench` | 11 | 66,268,844 | [Baseline and v2 evidence](../research/adaptive-erbench/evidence/README.md) |
| `ai-history` | 65 | 39,560,119 | [Original quality runs](../../ai-knowledge/baseline-history/ARCHIVE-HISTORY.md) |
| **Total** | **76** | **105,828,963** | |

These bodies no longer need to be copied into every new checkout or current
source archive. The small manifest, restoration helper and documentation remain.
Full-history Git clones still retain the original objects. No history is rewritten.
The previously removed 52,919,024 bytes of superseded ERBench v1 evidence are
separate and remain covered by their [existing history guide](../research/adaptive-erbench/evidence/ARCHIVE-HISTORY.md).

## Restore only the evidence needed for an audit

From the repository root:

```bash
evidence_output=$(mktemp -d)
python3 scripts/maintenance/restore-historical-evidence.py \
  --group erbench --output "$evidence_output/restored"
```

Choose `ai-history` for the quality archives or `all` for both groups. The output
must be a new directory. Its contents retain the original repository-relative
paths, so the existing archive reassembly and verification commands can use that
directory. The helper checks every byte count, SHA-256 and Git blob identity before
publishing the restored directory. It does not extract archives, run experiments,
fetch dependencies or overwrite an existing destination.

The helper reads a local Git repository. For a shallow clone that does not yet
contain the storage commit, fetch that exact commit once when an audit is needed:

```bash
git fetch --no-tags origin 2897509b4299c7793bd53884fd9b4b6fd3c400e4
```

Then rerun the restoration command. A Git-free source archive can use
`--repository /path/to/an/existing/Regelsuche-checkout` or the individual immutable
download links in the group-specific guides. The normal Maven lifecycle does not
need these historical archive bodies and performs no such fetch.

Seven small Git-fixture tests cover restoration, corrupt manifests and objects,
existing destinations and use from a Git-free source distribution. They run in
the existing network-isolated Maven script verification container, with their
exit code and output included in its normal verification receipt.

## Inputs retained in current checkouts

- The two historical JSON fixtures read by `ComplexityHotspotsTest` remain in
  place, byte-for-byte. Together they occupy 44,647 bytes.
- The pinned OSV database remains available for the current security gate.
- Original manifests, source freezes, scoring code, classifications and checksums
  remain unchanged. A historical document that is itself hash-bound is kept
  unchanged; the group guide links its original Git view where its relative
  archive links still resolve.
- The frozen public reproduction environments v1–v4 remain unchanged.

Future retention changes should identify actual consumers before moving data,
keep immutable locations and checksums, and verify complete restoration before
removing original bodies from the current tree. Cache cleanup is a separate task:
deleting reusable dependencies merely to reduce a displayed directory size can
make subsequent builds slower.
