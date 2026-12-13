# Immutable archived evidence

The [final execution report](evaluation-report.md) explains the complete result
and its limits. The [run ledger](run-ledger.json) retains freeze/capture chronology
and hashes. Both are unchanged copies supplied by the scoring runner. The
[input/constant diagnostic](input-constant-diagnostic.json) is a descriptive,
read-only supplement; it changes no model or scoring criterion.

`archive-index.json` records each original archive's byte count and SHA-256, followed
by its storage files in reassembly order. Each storage file also has its byte count,
SHA-256 and Git blob SHA. Binary parts contain consecutive original bytes; nothing
was recompressed, removed or rewritten inside an archive. The actual-main baseline
and the scored v2 bodies are restored on demand from the fixed storage commit
[`2897509b4299c7793bd53884fd9b4b6fd3c400e4`](https://github.com/carstenartur/Regelsuche/commit/2897509b4299c7793bd53884fd9b4b6fd3c400e4).
The [shared storage manifest](../../../maintenance/archived-evidence-20261213.json)
binds their original paths and bytes without changing `archive-index.json`.
The [immutable Git-history index](ARCHIVE-HISTORY.md) links all bodies, including
the superseded v1 parts at their separate historical anchor. Current checkouts
retain the original indices, reviewable tables, audits and frozen study sources.

| Archive | Role | Storage |
| --- | --- | --- |
| `main-baseline.tar.xz` | Independently frozen actual-main joint/shared baseline | [Git history: complete file](ARCHIVE-HISTORY.md#v2-and-actual-main-baseline) |
| `superseded-v1-controls.tar.xz` | **SUPERSEDED / UNSCORED** v1 control evidence | [Git history: two ordered parts](ARCHIVE-HISTORY.md#historical-unscored-erbench-v1-archives) |
| `superseded-v1-regression.tar.xz` | **SUPERSEDED / UNSCORED** v1 regression evidence | [Git history: six ordered parts](ARCHIVE-HISTORY.md#historical-unscored-erbench-v1-archives) |
| `v2-controls.tar.xz` | Frozen, scored v2 controls; [independent audit](audit-v2-controls.md) | [Git history: two ordered parts](ARCHIVE-HISTORY.md#v2-and-actual-main-baseline) |
| `v2-regression.tar.xz` | Frozen, scored v2 public regression; [independent audit](audit-v2-regression.md) | [Git history: seven ordered parts](ARCHIVE-HISTORY.md#v2-and-actual-main-baseline) |
| `v2-fresh.tar.xz` | Frozen, scored v2 previously unused families; [independent audit](audit-v2-fresh.md) | [Git history: complete file](ARCHIVE-HISTORY.md#v2-and-actual-main-baseline) |

The v1 source/build freeze was superseded after behavior-preserving CI complexity
refactors. Its original fitting and native evidence is retained in Git history for audit only.
No v1 score or performance gain is reported. The final comparison uses separately
frozen v2 runs. The original matrix-hash records and pinned generation information
remain inside the unchanged evidence archives; regenerable matrices need not be
duplicated in Git.

The v2 control audit confirms the scored counts and denominators. All integrated
configurations retain the same selected expressions and prediction vectors as
`shared`, with additional observed fit/export time. The eight available-but-missed
cases all use deliberately nonidentifiable training inputs. See the audit for
the numerical recomputation, exact bindings and interpretation limits. Controls,
public regression and previously unused families are separate panels.

On public regression, the integrated configurations add no numerical, recovery,
identity or candidate-availability successes over `shared`. They remove
nonfinite/extreme predictions on the two seeds of one family and change several
approximate selections in both directions. The report retains the paired nulls,
the diagnostic improvements and deteriorations, and the observed runtime costs.

The fresh panel adds no selected numerical, recovery, identity or candidate
availability success over `shared`. It contains one additional selected
nonfinite/extreme case in every integrated configuration. The complete adverse
result and its typed-expression domain check are retained in the fresh audit.

## Reviewable tables and independent reader

The following tables are unchanged copies of the corresponding archive members,
provided directly for review. Their byte counts, SHA-256 values and original
archive/member names are recorded in the index.

| Panel | Scores | Availability | Summary | Independent numeric/accounting audit |
| --- | --- | --- | --- | --- |
| Controls | [TSV](controls-scores.tsv) | [TSV](controls-availability.tsv) | [JSON](controls-summary.json) | [JSON](audit-v2-controls.json) |
| Public regression | [TSV](regression-scores.tsv) | [TSV](regression-availability.tsv) | [JSON](regression-summary.json) | [JSON](audit-v2-regression.json) |
| Previously unused families | [TSV](fresh-scores.tsv) | [TSV](fresh-availability.tsv) | [JSON](fresh-summary.json) | [JSON](audit-v2-fresh.json) |

Additional unchanged paired/family aggregations from the scoring runner are
available for [controls](controls-analysis.json), [public regression](regression-analysis.json)
and [previously unused families](fresh-analysis.json). Each is bound to the exact
scored-table hash and is also recorded in the run ledger. They remain distinct
from the independently recomputed audit JSON files.

[audit_frozen_panel.py](audit_frozen_panel.py) uses the Python standard library,
reads the frozen input/output files and does not invoke fitting or symbolic
scoring. Its full mode checks all final score rows and recomputes selected native
numerical criteria with 80-digit Decimal arithmetic. Non-selected candidate
availability is checked against complete hash-bound native summaries. The
script's source hash and its observed execution time/CPU affinity are retained
in the resulting audit JSON.

After reconstructing a complete panel directory and regenerating the exact
hash-matching matrices using the pinned study preparation, a typical invocation
from this directory is:

```bash
python3 -B audit_frozen_panel.py /path/to/complete/panel \
    --upstream /path/to/pinned/upstream > independent-audit.json
```

For the regression panel, add `--baseline /path/to/main-baseline` to independently
compare selected expressions and ordered `(family, expression)` portfolios.
That comparison does not claim native baseline bit equality. Original source
and build files are checked at the paths recorded in `source-freeze.json`.
If those files are unavailable after archive transfer, `--skip-build-files`
explicitly skips that part and records the weaker verification scope; all
available panel, matrix, native and score bindings remain checked. During a
concurrent timed study, place independent auditing on a separate idle CPU.
The earlier audit/scoring overlap and subsequent CPU8 isolation are disclosed
in [audit-execution-provenance.json](audit-execution-provenance.json).

## Restore, reassemble and verify v2 and main baseline

From the repository root, restore the eleven v2/baseline storage files into a
temporary directory outside the checkout, then concatenate the original ordered
parts. Verify the whole-archive hashes before opening any archive. The separate
[historical-audit instructions](ARCHIVE-HISTORY.md#restore-for-a-historical-audit)
restore the superseded v1 archives from `c41d7c3ffb0598d135fc1581602e05a9cdfbdf86`:

```bash
set -euo pipefail
evidence_output=$(mktemp -d)
python3 scripts/maintenance/restore-historical-evidence.py --group erbench --output "$evidence_output/restored"
evidence_restored="$evidence_output/restored/docs/research/adaptive-erbench/evidence"
(
    cd "$evidence_restored"
    cat v2-controls.tar.xz.part-001 \
        v2-controls.tar.xz.part-002 \
        > "$evidence_output/v2-controls.tar.xz"
    cat v2-regression.tar.xz.part-001 \
        v2-regression.tar.xz.part-002 \
        v2-regression.tar.xz.part-003 \
        v2-regression.tar.xz.part-004 \
        v2-regression.tar.xz.part-005 \
        v2-regression.tar.xz.part-006 \
        v2-regression.tar.xz.part-007 \
        > "$evidence_output/v2-regression.tar.xz"
    sha256sum -c <<'SHA256'
546cb5f7333e7133181f50ea59799dfe303c1873627bf6464146520e882b8af3  main-baseline.tar.xz
dee68a3e8e2a3e35076ff773281b3c7cde38db0bf62d2efcba89c26f1d7d074e  v2-fresh.tar.xz
SHA256
)
(
    cd "$evidence_output"
    sha256sum -c <<'SHA256'
bda64e1875d37cf7cca083484582e4005c133607b624faf4037021c592f82e04  v2-controls.tar.xz
79cf28f9170c9f4597f152debb287154d213c4fff06f90b4bdba5922264e88ba  v2-regression.tar.xz
SHA256
)
python3 docs/research/adaptive-erbench/pack.py verify "$evidence_output/v2-controls.tar.xz"
python3 docs/research/adaptive-erbench/pack.py verify "$evidence_output/v2-regression.tar.xz"
python3 docs/research/adaptive-erbench/pack.py verify "$evidence_restored/v2-fresh.tar.xz"
python3 docs/research/adaptive-erbench/pack.py verify "$evidence_restored/main-baseline.tar.xz"
```

The restore helper preserves the original storage files and checks their bound
identities. The existing `pack.py verify` then checks each complete archive's
portable manifest and fit/native/source-freeze bindings; it does not rerun fitting
or scoring. The verifier, `study.py`, archive index and frozen manifests are unchanged.

The [historical index](ARCHIVE-HISTORY.md) retains archive sizes, hashes and immutable
links for both storage anchors. The v2 control archive is
**11,630,844 bytes**. The baseline is **7,020,352 bytes**. The ordered part
sizes and individual part hashes in `archive-index.json` support checking a partial
download before reassembly.

The reassembled v2 regression archive is **44,028,052 bytes**. The complete v2
fresh archive is **3,589,596 bytes**. It is below the binary-part
limit and is retained as one unchanged file. SHA-256 checks should precede
extraction or further analysis of every archive.
