# Immutable archived evidence

The [final execution report](evaluation-report.md) explains the complete result
and its limits. The [run ledger](run-ledger.json) retains freeze/capture chronology
and hashes. Both are unchanged copies supplied by the scoring runner. The
[input/constant diagnostic](input-constant-diagnostic.json) is a descriptive,
read-only supplement; it changes no model or scoring criterion.

`archive-index.json` records each original archive's byte count and SHA-256, followed
by its storage files in reassembly order. Each storage file also has its byte count,
SHA-256 and Git blob SHA. Binary parts contain consecutive original bytes; nothing
was recompressed, removed or rewritten inside an archive.

| Archive | Role | Storage |
| --- | --- | --- |
| `main-baseline.tar.xz` | Independently frozen actual-main joint/shared baseline | One complete file |
| `superseded-v1-controls.tar.xz` | **SUPERSEDED / UNSCORED** v1 control evidence | Two ordered parts |
| `superseded-v1-regression.tar.xz` | **SUPERSEDED / UNSCORED** v1 regression evidence | Six ordered parts |
| `v2-controls.tar.xz` | Frozen, scored v2 controls; [independent audit](audit-v2-controls.md) | Two ordered parts |
| `v2-regression.tar.xz` | Frozen, scored v2 public regression; [independent audit](audit-v2-regression.md) | Seven ordered parts |
| `v2-fresh.tar.xz` | Frozen, scored v2 previously unused families; [independent audit](audit-v2-fresh.md) | One complete file |

The v1 source/build freeze was superseded after behavior-preserving CI complexity
refactors. Its original fitting and native evidence is retained for audit only.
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

## Reassemble and verify

From the repository root, concatenate the parts into a temporary directory outside
the checkout. Verify the whole-archive hashes before opening any archive:

```bash
cd docs/research/adaptive-erbench/evidence
evidence_output=$(mktemp -d)
cat superseded-v1-controls.tar.xz.part-001 \
    superseded-v1-controls.tar.xz.part-002 \
    > "$evidence_output/superseded-v1-controls.tar.xz"
cat superseded-v1-regression.tar.xz.part-001 \
    superseded-v1-regression.tar.xz.part-002 \
    superseded-v1-regression.tar.xz.part-003 \
    superseded-v1-regression.tar.xz.part-004 \
    superseded-v1-regression.tar.xz.part-005 \
    superseded-v1-regression.tar.xz.part-006 \
    > "$evidence_output/superseded-v1-regression.tar.xz"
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
(
    cd "$evidence_output"
    sha256sum -c <<'SHA256'
9e665af0fed3c7c73328140778d842b4892f30507217d7c78d3275f3c05765c0  superseded-v1-controls.tar.xz
0fa5a99785aa31646affb5830fb09bcd9b9bbd2ba330f985114480753f8177f1  superseded-v1-regression.tar.xz
bda64e1875d37cf7cca083484582e4005c133607b624faf4037021c592f82e04  v2-controls.tar.xz
79cf28f9170c9f4597f152debb287154d213c4fff06f90b4bdba5922264e88ba  v2-regression.tar.xz
SHA256
)
sha256sum -c <<'SHA256'
546cb5f7333e7133181f50ea59799dfe303c1873627bf6464146520e882b8af3  main-baseline.tar.xz
dee68a3e8e2a3e35076ff773281b3c7cde38db0bf62d2efcba89c26f1d7d074e  v2-fresh.tar.xz
SHA256
```

The restored v1 control archive is **11,635,768 bytes** and the restored v1
regression archive is **41,283,256 bytes**. The v2 control archive is
**11,630,844 bytes**. The baseline is **7,020,352 bytes**. The ordered part
sizes and individual part hashes in `archive-index.json` support checking a partial
download before reassembly. Preserve the explicit superseded/unscored status when
reusing any v1 material.

The reassembled v2 regression archive is **44,028,052 bytes**. The complete v2
fresh archive is **3,589,596 bytes**. It is below the binary-part
limit and is retained as one unchanged file. SHA-256 checks should precede
extraction or further analysis of every archive.
