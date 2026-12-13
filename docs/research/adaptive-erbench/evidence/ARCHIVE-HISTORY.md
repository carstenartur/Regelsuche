# Historical unscored ERBench v1 archives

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

Current checkouts and source archives omit **52,919,024 bytes (50.47 MiB)**.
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
