# Independent audit of the frozen v2 control panel

Audit date: 2026-12-09. Scope: the completed control panel only. This was a
read-only audit by a separate reviewer of the frozen files and pinned sources;
no fit was rerun, no new data was generated, and no search, selection, scoring
criterion or result was changed. The audit was completed before this report was
added to the publication evidence.

**Conclusion:** the reported counts, paired comparisons, denominators, timing
aggregation and native prediction evidence agree. On these controls, all three
integrated configurations retain exactly the same selected expressions and
prediction vectors as `shared`, with additional observed fitting/export time.
This finding applies to this panel; it is not an aggregate ERBench score.

The same numerical and accounting checks are reproducible with the published
[independent reader](audit_frozen_panel.py); its complete CPU8 rerun is retained
in [audit-v2-controls.json](audit-v2-controls.json). It does not import the study
scorer or invoke fitting. The [evidence instructions](README.md) describe the
required frozen inputs and explicit limits when original build files are absent.

## Evidence and immutable bindings

The original scored archive is retained as `v2-controls.tar.xz`, represented by
the ordered parts in [archive-index.json](archive-index.json). It is byte-for-byte
equal to the original `controls.tar.xz`; no archive member was recompressed or
rewritten. Follow the [reassembly instructions](README.md) before reading it.

| Item | Exact binding |
| --- | --- |
| Frozen solver/source revision | `190a0c4188114096bb4aae37783d9d2a66f3b149` |
| Original archive size | 11,630,844 bytes |
| Original archive SHA-256 | `bda64e1875d37cf7cca083484582e4005c133607b624faf4037021c592f82e04` |
| `source-freeze.json` SHA-256 | `93ff430efc761924136eb4347978ac1c32c90e63d65d183880245ce881004d7e` |
| `frozen.json` SHA-256 | `e7a6baae9c185f12e7232791ed84c4bf48ceda55580179b423c66dc5eb5962af` |
| `native-frozen.json` SHA-256 | `9693ecc1af1e203503d46684690be0885e137f6b5f50257d248b8a4ce5e7dd83` |
| `scores.tsv` SHA-256 | `b7e3678ffcb40b81c76ae0c9f2c4b548270719331b63e12e1a116222bf94db10` |
| Pinned upstream metric revision | `95bf15c27de68c3f170ca6140d2e4a811c60344f` |

The independent hash check covered all 96 training matrices, 965 frozen fitting
evidence files, 961 native evidence files, 97 external scoring inputs including
their manifest, 11 supplemental worker logs, seven scoring/helper sources, and
11,616 files in the original source/build freeze. File-set checks found no
unlisted or missing fitting, training, native or external input files. The panel
contains 96 unique case IDs with consistent training and external associations.

The external-input manifest truthfully records capture phase
`after-native-before-symbolic-scoring`, at `2026-12-09T17:07:06.883360+00:00`.
The corrected scorer is already part of this final v2 freeze; v2 does not use a
post-freeze scorer correction overlay. The original source/build hashes were
checked against the retained local files during the audit. The archive retains
their manifest, not a second copy of the complete source/build tree.

For publication, all 1,946 evidence members were checked against the archive's
`contents.sha256`, with duplicate and unsafe member names rejected. Including
that manifest, the archive contains 1,947 regular files. Regenerable input
matrices are represented by their pinned generation information and retained
hashes; they are not duplicated in the archive. Selected prediction vectors,
candidate-level native summaries, fitting evidence, logs and all required
provenance manifests are retained.

## Results reproduced from the frozen rows

| Configuration | Selected numerical success | Organizer recovery | Confirmed identity | Any passing candidate | Fit/export total |
| --- | ---: | ---: | ---: | ---: | ---: |
| `joint` | 64/96 | 8/88 | 4/88 | 72/96 | 30.251332 s |
| `shared` | 76/96 | 40/88 | 40/88 | 84/96 | 68.045806 s |
| `integrated-1` | 76/96 | 40/88 | 40/88 | 84/96 | 72.418742 s |
| `integrated-5` | 76/96 | 40/88 | 40/88 | 84/96 | 83.793743 s |
| `integrated-45` | 76/96 | 40/88 | 40/88 | 84/96 | 90.296961 s |

The row counts and derived metrics agree with the archived `summary.json`,
`scores.tsv` and `availability.tsv`, and with the separately inspected
`controls-analysis.json` generated from this same `scores.tsv` hash.

For each integrated configuration, all 96 selected raw expression strings are
identical to `shared`. All 96 corresponding stored prediction vectors are also
byte-identical. There are no paired gains or losses in numerical success,
recovery, identity, availability, extreme errors, nonfinite selected predictions
or selected scaled RMSE. The unchanged aggregate scores therefore do not hide
offsetting wins and losses. Additional passing candidate instances do not add
newly covered cases.

Relative to `shared`, the observed fit/export totals increase by 6.4265% for
`integrated-1`, 23.1431% for `integrated-5`, and 32.7003% for `integrated-45`.
The `integrated-5` difference is exactly 15.747937 seconds. Totals were independently
summed from the recorded decimal row values; the reported medians, 95th percentiles
and maxima were also checked. Startup/warmup time is recorded separately and was
not folded into these fit/export totals. These are measurements from one run of
this panel, not statistical estimates of a universal speed ratio.

## Independent numerical recomputation

A separate binary reader decoded the 96 training matrices, each with 128 rows
and four input columns, and the 96 external matrices, each with 192 rows. It
decoded all 480 selected vectors across the five configurations and independently
checked all 92,160 external selected predictions against the pointwise condition:

```text
finite prediction and abs(prediction - target) <= 1e-8 + 1e-6 * abs(target)
```

All success flags, invalid-point counts, nonfinite flags and extreme flags agree
with the stored results. Selected scaled RMSE was separately computed using
80-digit Decimal arithmetic from the exact stored double values. The training
median and scale `max(1e-12, max(abs(training_y - median(training_y))))` were also
computed independently. After conversion to double, the maximum absolute
difference from the recorded selected scaled RMSE across all 480 vectors was
0.0.

The chosen ranks, contiguous candidate ranks and candidate counts agree between
the original frozen fitting records, native summaries and scored records.
Passing and unknown candidate-rank lists match `availability.tsv` exactly.
For non-selected candidates, this audit verified complete native result rows,
hash bindings and availability accounting; it did not independently reevaluate
every candidate because their complete prediction vectors are not all stored.

## Denominators and completeness

The controls comprise 12 constructed families, four seeds per family and two
column orders per seed: 96 evaluation cases, or 48 underlying family/seed designs.
The column permutations are paired sensitivity checks and should not be described
as independent discoveries of additional laws.

Eight cases in `control-11` use independent noise responses and have no symbolic
reference. They correctly have `symbolic_applicable=0`, empty recovery and
`relation=not_applicable`. Consequently numerical success and availability use
96 as their denominator, while recovery and identity use 88. These noise cases
remain in numerical/availability accounting; they are not discarded failures.

All 480 fitting records and scored records have status `ok`. No process failure,
missing native prediction, unknown candidate status or incomplete availability
row was found. All five configurations retain all 96 cases in their applicable
denominators. Selected nonfinite and extreme-error counts are zero.

`integrated-1` reports 18 `TIME_LIMIT`, 61 `SUFFICIENT_FIT` and 17 `COMPLETED`
terminations. The time limits concern the cooperative optional search within
successful overall fits; they are not failed or omitted processes. Both
`integrated-5` and `integrated-45` report 68 `SUFFICIENT_FIT` and 28 `COMPLETED`.
Both `joint` and `shared` report 96 `COMPLETED`.

Zero nonfinite selected outputs does not mean that every generated candidate
was finite externally. There are 431 candidates with nonfinite external
predictions in `joint`, and 495 in each of the other configurations. They are
recorded and excluded from passing-candidate counts.

## Availability versus selection and identifiability

For `shared` and each integrated configuration, the 20 selected numerical
failures decompose into:

- Eight cases with at least one passing candidate, all in `control-10`.
- Four cases without a passing candidate in the weighted-sine family
  `control-03`: seeds 82041 and 82129, each in both column orders.
- Eight independent-noise controls with no passing candidate.

The eight available-but-not-selected cases should not be reported as eight
unambiguous, fixable selection mistakes. The registered `control-10` law is
`x0 + x1 + x2`, but its training data impose exactly `x1 = 2*x0`. The alternative
`3*x0 + x2` is therefore observationally equivalent on those training inputs.
It is the expression actually selected in all four original column orders;
the corresponding renamed expression is selected in all four permutations.

The independent matrix check confirms rank three for all these training input
matrices and rank four for the external input matrices. The alternative agrees
with the rounded training responses to within 5.0e-13, but fails the external
numerical criterion. The permuted columns retain the same exact dependence.
An external oracle can identify a passing candidate retrospectively; these
training data alone cannot uniquely distinguish the intended rule from the
selected alternative. The eight cases represent four seeds and their paired
column permutations, not eight distinct law families.

## Why organizer recovery and identity differ

The pinned upstream `src/metrics.py` function `recovery` accepts a constant
additive difference or a nonzero constant multiplicative ratio. Its criterion
is broader than exact identity. Both that file and `src/utils.py` were verified
byte-for-byte against upstream commit
`95bf15c27de68c3f170ca6140d2e4a811c60344f` during this audit.

The four `joint` cases with recovery but without identity all belong to
`control-07`, whose reference is `1 + 2*x`. Their recorded relation is `offset`.
The exported constant is either `0.9999999999999661` or `1.0000000000000318`,
giving constant reference-minus-estimate differences of 3.39e-14 or -3.18e-14.
These pass the numerical and organizer recovery criteria, but not the stricter
identity check. Together with four identities, they explain recovery 8/88
versus identity 4/88 without a scoring inconsistency.

For `shared` and the integrated configurations, 36 numerically successful cases
lack confirmed identity. They are already present in `shared`; they are not new
regressions caused by the integrated configuration. Numerical agreement,
organizer recovery, confirmed identity and retrospective candidate availability
remain separate measures.

## Interpretation limits

The evidence supports an unchanged selected result with additional observed
runtime on this constructed control panel. It does not show a new coverage or
selection gain over `shared`, and it does not establish that the additional
search can never help on another panel. Public regression and previously unused
families must be reported separately. The actual-main comparison has its own
frozen baseline evidence; this control audit does not enlarge that comparison's
preregistered scope into a native bit-for-bit equivalence claim.
