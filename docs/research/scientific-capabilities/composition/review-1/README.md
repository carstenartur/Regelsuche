# Compositional candidates: independent-review corrections

This supplement resolves review findings R1 and R2 and records the explicit R3
protocol deviation. It preserves all 16 original evidence files and their hashes,
including the original protocol, raw rows, summary, archive and manifest. The
original production source remains recoverable from `d380af6`/`6a3c3b7` and the
original archive. These are measurements on already exposed data, not a new
independent confirmation panel.

## R1: infeasible proposals no longer displace useful candidates

The provider previously screened formulas without the common fitter's exact
parameter accounting. Under a one-candidate, six-parameter budget, a nested
square root needing eight parameters could occupy the only shortlist position.
The common fitter rejected it correctly, but feasible alternatives had already
been displaced. A five-parameter fixture likewise returned a six-parameter
proposal and reported `PROPOSED`.

Two regression tests fail on the original production source and pass after the
correction. The useful-shortlist test covers candidate caps one and 32 with six
parameters and zero refinement iterations; every returned formula must actually
produce a common fitter model. The all-ineligible fixture now returns an empty
list, zero screened candidates/proposals and `DEGENERATE` status. Remaining
bounded intermediate-direction work is not misreported as a successful proposal.

`ScientificFormulaFit.java` was copied byte-for-byte from shared commit
`b7d9fce376f0821e241ee30847292f06f8213cee`, in separate dependency commit
`9919667`. Its `assessStructure` uses the same collected terms and compiled
literal parameters as fitting, including profiled coefficients and the
observation-count guard. The two-line provider correction invokes that common
assessment before screening/shortlist admission. There is no second parameter
counter, new operator, changed candidate policy, altered budget or default.

Correction and focused tests were frozen at
`c246ae9a5f396cb6ab72ad246b0e2479d0114f74` before the corrected studies. The
preflight's bounded structural compilation is CPU work included in full elapsed
time, not an observation AST evaluation falsely added to that counter.

## R2: direct selected-model metrics, on the original production source

Instrumentation commit `7326eba` adds separate study output lines for the actual
selected `EquationModel.complexity()` and `fittedParameterCount()`. The original
result lines, search, scoring, measured time intervals and production files were
unchanged. All six panels were rerun before importing the dependency or changing
the provider; their sidecars were committed in `2fd941b`.

The 264 unique draw/arm rows agree with the archived evidence in all 3,972
original non-time fields, including selected display expressions. Sidecars join
by panel, family, seed, noise when applicable, and arm. They also apply to both
original repeated confirmation/reference files; these 104 additional retained
rows were checked against the same replay. Unknown parameter counts would remain
`-1`, and a missing model would be explicit; none of these selected models has an
unknown count. Complexity is read from the model, not inferred from expression
length or AST operation count.

Selected-model metrics across the 16 stronger-reference signal draws:

| Arm | Complexity median (min–max) | Fitted parameters median (min–max) |
| --- | ---: | ---: |
| recursive | 55 (12–63) | 10 (4–11) |
| shared | 65 (48–97) | 13 (8–25) |
| shared + projection | 18.5 (15–24) | 7 (6–9) |

The complete sidecars also retain development, boundary, historical and control
metrics. The 12-parameter limit governs the common AST fitter and its provider/
recursive candidates. Older native shared generators can yield selected models
with more parameters, as the table shows. The ordinary portfolio is the same in
paired arms; this is not a claim that every native generator has an identical
parameter cap or that total computation is equal.

## Corrected-source requalification

Both primary confirmation and stronger references were repeated twice with the
original seeds, families, noise, budgets and selection. There was no tuning.
Every original non-time field agrees with the corrected-source first run. The
second corrected run reproduces 1,688 original fields and 784 newly recorded
metadata fields exactly across 104 rows, including expressions, complexities and
parameter counts. The parameter-admission defect matters under the reduced
limits from the regression tests; it did not alter these standard-budget panels.

| Arm | Clean selected / oracle | Noisy selected / oracle |
| --- | ---: | ---: |
| Primary standard | 0/8 / 0/8 | 0/8 / 0/8 |
| Standard + projection | 8/8 / 8/8 | 7/8 / 7/8 |
| Existing recursive | 0/8 / 0/8 | 1/8 / 1/8 |
| Strong existing shared | 2/8 / 2/8 | 2/8 / 2/8 |
| Shared + projection | 8/8 / 8/8 | 7/8 / 7/8 |

The threshold remains max(interpolation NMSE, extrapolation NMSE) <= 1e-3.
The three-family incremental gain is unchanged. The noisy log/cos failure,
historical recursive losses, extreme-unit limitation and negative controls are
preserved. These counts do not claim competition leadership or general coverage.

The first corrected stronger-reference run takes 7.697586 seconds for shared and
8.615678 seconds for shared + projection across 16 calls. Recorded additional
work remains 206,249,131 common AST nodes and 7,585,280 preprocessing nodes.
These are descriptive shared-host timings; the archive retains every full
elapsed time and the independent second run. Existing native stage counters are
incomplete; their recorded zero is not zero computation.

## R3: omitted-input condition remains unperformed

The frozen protocol promised a confirmation condition with a required input
omitted. The original driver did **not** implement it. Family 8 supplies all three
causal inputs and adds two irrelevant columns. It tests irrelevant columns only;
its successes provide no evidence for missing-causal-input handling. The
omitted-input condition is **unperformed and unresolved**. No retrospective arm
has been added, and the original protocol has not been rewritten. This deviation
limits coverage without changing the observed three-family projection result.

## Qualification and reproduction

The focused red run produces the two expected failures. After the fix, the five
unit/regression classes pass 30 tests with no failures, errors or skips: provider
10, common fitter 6, recursive 5, candidate pipeline 6 and research helper 3.
The three original-source evidence runs and both corrected runs each pass their
two study-driver tests. Changed provider/test sources pass existing strict
compiler executions. Root owns the already completed strict-helper include,
SDK integration and overall independent qualification; those files were not
edited in this correction branch.

The exact Maven commands and outcomes are in `commands.json`. The original
provenance snapshot is `original-provenance.json`. The new archive and its
`evidence-manifest.json` retain complete red/green/study logs, frozen and corrected
production files and metric-driver sources. The original archive is untouched.

```bash
python3 docs/research/scientific-capabilities/composition/review-1/analyse.py
```

This read-only script checks preservation of the original evidence, sidecar
joins, original replays, corrected differences and both new replays, and emits
`summary.json`. `collect.py` extracts the supplementary TSVs from the full logs;
neither script generates observations, fits models or selects candidates.
