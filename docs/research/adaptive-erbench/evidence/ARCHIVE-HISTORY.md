# Immutable ERBench archive history

The actual-main baseline and the completed v2 panels are retained byte-for-byte
in the fixed Git commit
[`2897509b4299c7793bd53884fd9b4b6fd3c400e4`](https://github.com/carstenartur/Regelsuche/commit/2897509b4299c7793bd53884fd9b4b6fd3c400e4).
The [shared storage manifest](../../../maintenance/archived-evidence-20261213.json)
binds their original repository-relative paths, byte counts, SHA-256 values and Git
blob identities. The original [archive index](archive-index.json), source/build
freezes, run ledger, result tables and audits retain their original bytes.

This commit is the storage anchor; it does not identify a new experiment or
replace the recorded v2 solver source `190a0c4188114096bb4aae37783d9d2a66f3b149`.
Moving the stored bodies out of the current checkout changes neither their
scientific role nor the separate **SUPERSEDED / UNSCORED** classification of v1.

## V2 and actual-main baseline

| Original archive | Bytes | SHA-256 | Original files at the immutable commit |
| --- | ---: | --- | --- |
| `main-baseline.tar.xz` | 7,020,352 | `546cb5f7333e7133181f50ea59799dfe303c1873627bf6464146520e882b8af3` | [Complete file](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/main-baseline.tar.xz) |
| `v2-controls.tar.xz` | 11,630,844 | `bda64e1875d37cf7cca083484582e4005c133607b624faf4037021c592f82e04` | [001](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-controls.tar.xz.part-001), [002](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-controls.tar.xz.part-002) |
| `v2-regression.tar.xz` | 44,028,052 | `79cf28f9170c9f4597f152debb287154d213c4fff06f90b4bdba5922264e88ba` | [001](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-regression.tar.xz.part-001), [002](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-regression.tar.xz.part-002), [003](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-regression.tar.xz.part-003), [004](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-regression.tar.xz.part-004), [005](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-regression.tar.xz.part-005), [006](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-regression.tar.xz.part-006), [007](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-regression.tar.xz.part-007) |
| `v2-fresh.tar.xz` | 3,589,596 | `dee68a3e8e2a3e35076ff773281b3c7cde38db0bf62d2efcba89c26f1d7d074e` | [Complete file](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/docs/research/adaptive-erbench/evidence/v2-fresh.tar.xz) |

These eleven storage files account for **66,268,844 bytes (63.20 MiB)** omitted
from current checkouts and source archives. Full-history clones still retain
the original Git objects; no history is rewritten or archive recompressed.

### Restore v2 and the baseline on demand

From the repository root, restore the `erbench` group into a new temporary directory:

```bash
evidence_output=$(mktemp -d)
python3 scripts/maintenance/restore-historical-evidence.py --group erbench --output "$evidence_output/restored"
```

The helper writes the original repository-relative paths below that output root.
The eleven files are therefore under
`$evidence_output/restored/docs/research/adaptive-erbench/evidence`.
Continue with the [existing reassembly, SHA-256 and `pack.py verify` checks](README.md#restore-reassemble-and-verify-v2-and-main-baseline)
on those restored bytes. Restoration does not regenerate fits, scores, archives
or their frozen manifests. The helper does not restore the separately anchored
v1 parts; use the v1 instructions below when that historical audit is needed.

## Historical unscored ERBench v1 archives

The two superseded v1 archives remain byte-for-byte in the merged Git commit
[`c41d7c3ffb0598d135fc1581602e05a9cdfbdf86`](https://github.com/carstenartur/Regelsuche/commit/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86).
Their eight storage parts are no longer included in current checkouts. They
contain historical fitting/native evidence marked **SUPERSEDED / UNSCORED**;
the final comparison uses the separately frozen v2 panels. The original
[archive index](archive-index.json), run ledger and execution report keep
their original content and hashes. The index records every part in order,
with its byte count, SHA-256 and Git blob identity.

| Original archive | Bytes | SHA-256 | Original parts at the immutable commit |
| --- | ---: | --- | --- |
| `superseded-v1-controls.tar.xz` | 11,635,768 | `9e665af0fed3c7c73328140778d842b4892f30507217d7c78d3275f3c05765c0` | [001](https://github.com/carstenartur/Regelsuche/blob/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86/docs/research/adaptive-erbench/evidence/superseded-v1-controls.tar.xz.part-001), [002](https://github.com/carstenartur/Regelsuche/blob/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86/docs/research/adaptive-erbench/evidence/superseded-v1-controls.tar.xz.part-002) |
| `superseded-v1-regression.tar.xz` | 41,283,256 | `0fa5a99785aa31646affb5830fb09bcd9b9bbd2ba330f985114480753f8177f1` | [001](https://github.com/carstenartur/Regelsuche/blob/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86/docs/research/adaptive-erbench/evidence/superseded-v1-regression.tar.xz.part-001), [002](https://github.com/carstenartur/Regelsuche/blob/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86/docs/research/adaptive-erbench/evidence/superseded-v1-regression.tar.xz.part-002), [003](https://github.com/carstenartur/Regelsuche/blob/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86/docs/research/adaptive-erbench/evidence/superseded-v1-regression.tar.xz.part-003), [004](https://github.com/carstenartur/Regelsuche/blob/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86/docs/research/adaptive-erbench/evidence/superseded-v1-regression.tar.xz.part-004), [005](https://github.com/carstenartur/Regelsuche/blob/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86/docs/research/adaptive-erbench/evidence/superseded-v1-regression.tar.xz.part-005), [006](https://github.com/carstenartur/Regelsuche/blob/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86/docs/research/adaptive-erbench/evidence/superseded-v1-regression.tar.xz.part-006) |

These v1 parts account for **52,919,024 bytes (50.47 MiB)** omitted from current
checkouts and source archives, in addition to the v2/baseline files listed above.
Full-history clones still retain the original Git objects. No history is rewritten.

## Restore for a historical audit

The linked parts can be downloaded individually. A checkout that contains
the historical commit can restore the original archives directly from Git:

```bash
evidence_output=$(mktemp -d)
evidence_history_commit=c41d7c3ffb0598d135fc1581602e05a9cdfbdf86
evidence_prefix=docs/research/adaptive-erbench/evidence
for part in 001 002; do
    git show "${evidence_history_commit}:${evidence_prefix}/superseded-v1-controls.tar.xz.part-${part}"
done > "$evidence_output/superseded-v1-controls.tar.xz"
for part in 001 002 003 004 005 006; do
    git show "${evidence_history_commit}:${evidence_prefix}/superseded-v1-regression.tar.xz.part-${part}"
done > "$evidence_output/superseded-v1-regression.tar.xz"
(
    cd "$evidence_output"
    sha256sum -c <<'SHA256'
9e665af0fed3c7c73328140778d842b4892f30507217d7c78d3275f3c05765c0  superseded-v1-controls.tar.xz
0fa5a99785aa31646affb5830fb09bcd9b9bbd2ba330f985114480753f8177f1  superseded-v1-regression.tar.xz
SHA256
)
```

For a shallow clone without that commit, fetch it explicitly only when
the historical material is needed:

```bash
git fetch --no-tags origin c41d7c3ffb0598d135fc1581602e05a9cdfbdf86
```

Keep the superseded/unscored classification when inspecting or quoting v1.
Current v2 reassembly and verification remain in the [evidence guide](README.md).
