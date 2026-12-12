# Independent completion review

**Result: PASS.** Reviewed on 2026-12-12 at 05:06:17 UTC using independent,
read-only Python standard-library checks. No fitting, symbolic scoring, or model
prediction was repeated; no original measurement file was changed.

The bound machine-readable record is [independent-review.json](independent-review.json).
It records the exact freeze, summary, score-table and inventory hashes.

## Verified scope

- All **2,737 inventoried files** and all source, panel, input and selection hashes.
- All **432 endpoint rows** recomputed from recorded native prediction vectors;
  all group summaries and paired gain/loss lists agree.
- All **96 historical baseline vectors** agree for every non-NaN bit pattern,
  including signed zero and infinities, and for every NaN position. JSON does
  not retain NaN payload bits, which are not claimed equal.
- All **96 selected expressions and training fingerprints** agree with the
  preserved original portfolio.
- All **25 distinct classpath entries containing 7,027 files**, plus the three
  compiled driver classes, match their frozen digests. Only
  `OuterFunctionSearch.class` and `OuterFunctionSearch$Link.class` differ between
  the two production implementations.
- All attempts succeeded, started after the freeze, and ended before scoring.
  The largest relative discrepancy from an independent `hypot` norm was
  **6.49e-16**, with no endpoint disagreement.

## Development results

| Arm | Strict hits | Nonfinite draws | Nonfinite points | Extreme draws |
|---|---:|---:|---:|---:|
| translated | 27 | 24 | 1,675 | 41 |
| translated-stable | 30 | 21 | 1,369 | 38 |
| underflow | 29 | 18 | 1,424 | 36 |
| underflow-stable | 32 | 15 | 1,118 | 33 |

Stable candidates remove three extremes; the underflow correction removes five;
the combination removes eight. No compared arm loses a previous strict hit or
introduces a new extreme or nonfinite draw on this panel. The three stable
candidate gains are the three seeds of **one family, `syneq_3565`**.

For the twelve constructed discovery cases, stable candidates improve
`root-ratio` from 0/3 to 3/3. `log-product` and the affine control already achieve
3/3 without the option; noise remains 0/3. The underflow correction does not
change these constructed counts.

The recorded component points were checked separately against their analytical
targets. Per runtime, all **6,144 revised stress predictions** satisfy the fixed
tolerance; all **104 tested genuine domain violations** remain nonfinite; all
**24 rejection controls** reject the proposed transformation.

## Limits and nonblocking audit finding

This intentionally enriched 96-case development panel does not establish a
new 768-case score, untouched generalization, or qualification. Thirty-three
extreme cases remain. Supplied-formula component controls do not establish
law discovery. The original ERBench result remains **NOT_QUALIFIED**.

The existing `audit.py` collects baseline mismatches without making a nonempty
list fail its `status`. That should be hardened for future uses. It does not
change this result: the present independent comparison confirms an empty list
and exact 96/96 agreement under the stated NaN convention.
