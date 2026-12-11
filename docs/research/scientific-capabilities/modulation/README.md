# Polynomial amplitude/frequency modulation

The original frozen results remain below. [Review fixes and metadata](#review-fixes-and-metadata)
document the later limit corrections, unchanged prediction results and separately
measured formula complexity. The historical source and raw files were not replaced.

## Decision and measured scope

The optional provider adds useful discoveries in this constructed confirmation:
selected recovery increases from **10/52 to 23/52**, and availability of at least
one successful candidate increases from **11/52 to 26/52**. There are **14 threshold
wins and one threshold loss**. This meets the predeclared criterion of reproduced
gains in more than one structural family. The provider is suitable for explicit
opt-in use; existing search defaults do not change.

This is not an external competition score, a proof of universal AM/FM recovery,
or evidence that all unsolved function classes are covered. Two seeds per family
are limited coverage. The changed-units cases reuse the first family's physical
laws and do not constitute an independent formula family.

[Protocol](PROTOCOL.md) was committed as `63c5e37` before implementation. The exact
confirmation generator, production implementation and existing core dependencies
were frozen at `30d6531`. Additional numerical regression tests were added afterward
without changing that measured production code. [Analysis script](analyse.py),
[complete first run](run-1.tsv), [complete replay](run-2.tsv) and
[machine-readable summary](summary.json) retain every case. All **1,872 non-time
cells per run** (104 rows, 18 non-time columns) replay identically. There are no
rerolled or excluded confirmation tasks.

## Results

Success requires both independent interpolation and extrapolation NMSE <= 1e-3.
Each table row contains two coefficient/sample draws, each clean and with 1% response
noise. External target curves remain noise-free, except independent noise controls.
All training coordinates are actual independently drawn, irregular coordinates;
the generator also shuffles their row order. The protocol's wording about half the
families does not imply a uniform subset: its explicit sampling rule and the frozen
generator both use independent uniform coordinates for every family.

| Family | Broad selected | Plus provider selected | Broad available | Plus provider available |
|---|---:|---:|---:|---:|
| Quadratic envelope, cubic phase | 0/4 | 3/4 | 0/4 | 3/4 |
| Affine envelope, quartic phase | 0/4 | 4/4 | 0/4 | 4/4 |
| Two separated polynomial phases | 0/4 | 2/4 | 0/4 | 2/4 |
| Two unequal modulated modes | 0/4 | 0/4 | 0/4 | 0/4 |
| Changed units of first family | 0/4 | 2/4 | 0/4 | 2/4 |
| Periodically modulated phase | 0/4 | 0/4 | 0/4 | 0/4 |
| Exponential phase | 0/4 | 0/4 | 0/4 | 0/4 |
| Crossing frequencies | 0/4 | 1/4 | 0/4 | 2/4 |
| Near modes | 0/4 | 2/4 | 0/4 | 2/4 |
| Stationary control | 4/4 | 4/4 | 4/4 | 4/4 |
| Damped linear chirp control | 4/4 | 3/4 | 4/4 | 4/4 |
| Polynomial control | 2/4 | 2/4 | 3/4 | 3/4 |
| Independent noise control | 0/4 | 0/4 | 0/4 | 0/4 |
| **Total** | **10/52** | **23/52** | **11/52** | **26/52** |

The lost noisy damped-linear-chirp task is seed 93491. Its maximum external NMSE
increases from 0.0000389486 to 0.00242916 while a passing original candidate remains
available. This is a real selection regression, not a missing-candidate failure.
The periodic and exponential phase limits remain open. The unequal two-mode family
has smaller continuous errors in every draw but no threshold recovery. A successful
crossing example does not establish reliable separation of crossing frequencies.

The first-family noisy seed 71827 also remains unsolved (maximum NMSE 0.13620).
Changing units preserves the two clean discoveries but a noisy first-family success
at seed 93491 becomes NMSE 0.00720 in shifted/scaled coordinates. Compact centered
materialization protects the clean evaluation; it does not make the unconstrained
common parameter fitter fully invariant to units.

## Full costs

Both arms use identical observations and common candidate/AST/parameter ceilings,
but the treatment performs additional provider work. This is **not equal-total-work
or equal-wall-time evidence**. The baseline uses no extra portable candidate calls;
its zero common AST counter does not mean the pre-existing broad portfolio is free.

| Measured quantity, 52 calls | Broad | Broad plus provider |
|---|---:|---:|
| Total wall seconds, run 1 | 2.45918 | 6.27497 |
| Total wall seconds, replay | 2.53751 | 6.63714 |
| Common extra AST node evaluations | 0 | 616,525,568 |
| Provider work reservations | 0 | 4,517,615,691 |
| Provider nonlinear refinements | 0 | 1,161 |
| Provider QR systems | 0 | 44,802 |
| Provider completed runs | — | 52/52 |

Wall times are descriptive measurements on a shared host, including complete
original discovery and preprocessing. Provider units are documented deterministic
upper allowances, not FLOPs. The provider is bounded by 300 million units per call;
common fitting additionally has its own 30-million node ceiling.

Both complete pools contain the same 629 nonfinite external predictions from
previously available formula candidates; the new provider adds none in these runs.
This pooled diagnostic is separate from success of the selected result. Every
selected predictor is finite on its external observations.

## Architecture and method

`PolynomialModulationCandidates` is an optional `EquationCandidateProvider` in
`regelsuche-math-algorithms`. Its immutable result carries completed formulas and
work/termination diagnostics. One instance stores its last report and is intended
for sequential invocation. The SDK delegates to this mathematical implementation.

- `LocalFrequencyRidges` derives starts from phase crossings and local nuisance-
  projected periodograms on true coordinates. Bounded greedy peak paths supply
  alternative frequency polynomials, whose coefficients are integrated into phase.
  This is not a full SST or the published dynamic-programming ridge algorithm.
- `PolynomialModulationFit` profiles quadratic trend and polynomial quadratures
  by the existing rank-revealing QR. It jointly refines all phase coefficients,
  including when a second mode was proposed from residuals. Every such joint fit
  uses the original observations. Frequency extrema inside the fitting interval
  are checked at derivative roots, not merely a sampled grid.
- `ModulationFormula` emits portable polynomial/cosine expressions. Quadrature
  coefficients are compressed to a common phase and polynomial amplitude; a
  general pair of independent envelope polynomials need not admit this exact
  compression. Actual emitted predictions are replayed and the common original-
  signal fitter and independent holdouts make the final decision.
- `ModulationWork` bounds and reports callback-owned work separately from the
  existing common expression budget. It checks interruption before each reservation.

Limits expose phase degree 1–4, envelope degree 0–2, at most two modes, rows,
windows, grid, refinement count, iterations, proposals and work. Duplicate times,
multiple feature columns or too few rows produce no additional formula. Grouped
entry points reject this single-series provider before its numerical work. A
limited/interrupted run exposes only already completed and replayed candidates.

Portable trees do not assert shared parameter identities. The downstream common
fitter may vary repeated numeric occurrences independently. Bounds on the initial
phase are not certificates for that freely refined final predictor. Neither a
small fitting error nor a phase decomposition proves a physical law.

## Reproduction

Use Java 25 and the project's Maven dependency cache. From the repository root:

```sh
mvn -o '-P!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=PolynomialModulationStudyTest \
  -Dregelsuche.modulation.study=true \
  -Dregelsuche.modulation.output=/absolute/path/run-1.tsv \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Run again with a distinct `run-2.tsv`, put both files alongside `analyse.py`, then
run `python3 docs/research/scientific-capabilities/modulation/analyse.py`.
The study is explicitly disabled in ordinary CI. Numerical contract tests run
normally as `PolynomialModulationCandidatesTest`. The existing strict scientific
compilation includes both production and test code with `-Xlint:all -Werror`.

## Literature and remaining routes

The existing solver already uses variable projection. This work extends that
structure rather than claiming the underlying technique as new:

- O'Leary and Rust, [Variable Projection for Nonlinear Least Squares Problems](https://www.cs.umd.edu/users/oleary/software/varpro.pdf): eliminate linear coefficients while optimizing nonlinear ones. This motivates the joint phase fit; it is not a global convergence guarantee.
- Daubechies, Lu and Wu, [Synchrosqueezed Wavelet Transforms](https://arxiv.org/abs/0912.2437): mathematically controlled mode recovery under separation and slow modulation. Those hypotheses do not cover every crossing mixture.
- Pham and Meignen, [High-Order Synchrosqueezing Transform for Multicomponent Signals Analysis](https://arxiv.org/abs/2004.09399): higher-order local phase/amplitude estimates for stronger modulation. A potential improved seed front-end, not implemented here.
- Yen et al., [High-Order Synchrosqueezed Chirplet Transforms](https://arxiv.org/abs/2405.06937): frequency/chirp-rate separation helps with crossings. The larger numerical implementation is still research for this project.
- Do, Lee and Lozano, [Multidimensional Polynomial Phase Estimation](https://arxiv.org/abs/2411.06885): polynomial bases and differencing for complex sampled phase, with aliasing considerations. Its observation contract is different from real mixed scalar signals.
- McKilliam et al., [Polynomial phase estimation by phase unwrapping](https://arxiv.org/abs/1211.0374): aliasing and least-squares unwrapping on uniform complex observations. Do not infer uniqueness from an apparently good real-wave fit.
- Iatsenko, McClintock and Stefanovska, [On the extraction of instantaneous frequencies from ridges](https://arxiv.org/abs/1310.7276): path optimization and adaptive ridge tracking. The current bounded greedy alternatives are a simpler experimental choice.

A next attempt should diagnose whether the remaining two-mode failures originate
in starts, nonlinear refinement, portable compression or final selection. Better
SST/ridge seeds address the first of those causes. General nonpolynomial phase
laws and wave packets need fresh independent studies; this confirmation is now
development data for any such follow-up.

## Review fixes and metadata

Independent review reproduced two limit defects after the original confirmation.
They were corrected at **`b7d9fce`**, without changing any confirmation family,
seed, algorithmic cap, default or numerical search allocation.

1. A failure during the ranking-work reservation could leave two retained proposals
   under a one-proposal cap. Ranking work is now reserved before list mutation.
   The exact 7,108,299-unit reproduction and a cutoff one unit before the new
   final reservation are regression tests.
2. A very accurate proposal with twelve fitter parameters could displace an
   already available feasible proposal when the caller allowed one candidate
   and ten parameters. `ScientificFormulaFit.assessStructure` now exposes the
   exact shared term-collection/compilation preflight used by the fitter itself.
   The provider rejects infeasible formulas before ranking; this includes both
   the parameter ceiling and the requirement for more observations than parameters.
   No duplicate literal-count approximation or extra data fit was introduced.

The two precise reproductions first failed against the earlier production code
([red log](review-red.txt)). After correction, **19 covering tests plus the explicit
study test pass**, with strict production/test compilation
([qualification](review-qualification.txt)). The unchanged 52-task/two-arm study
was run twice from the revised source. The [first revised run](fixed-run-1.tsv)
and [replay](fixed-run-2.tsv) retain all 104 rows each. Every one of their 1,872
non-time cells agrees between runs.

Compared with the original frozen runs, every formula, score, threshold decision,
pool size, nonfinite count and common AST/refinement/QR counter is unchanged.
The only changed non-time field is provider work in 50 calls: the newly accounted
symbolic preflight raises the total from 4,517,615,691 to **4,530,441,395 units**.
The selection regression and unsolved families remain. Revised wall totals are
2.13490 versus 6.15836 seconds, and 2.71799 versus 6.03012 seconds on replay;
these are again descriptive shared-host times, not an equal-cost experiment.

The original report omitted selected-model complexity and fitted-parameter
metadata. This reporting gap was repaired by first freezing instrumentation at
**`81389bc` while all production files still matched `30d6531` exactly**, and
running the original study again. [Frozen metadata](complexity-frozen.tsv) records
selected `EquationModel.complexity()` and `fittedParameterCount()`, keyed by family,
seed, noise and arm, alongside the exact formula and both external errors.
The [complete metadata replay](complexity-replay.tsv) agrees with every original
non-time value; its [verification record](complexity-verification.json) identifies
the measured source and sidecar hash. All 104 parameter counts are known here.
The [revised metadata](complexity-fixed.tsv) is identical to that frozen metadata.

Run `python3 docs/research/scientific-capabilities/modulation/verify-revision.py`
to verify raw-file preservation, keyed sidecar agreement and the revised replay.
[Machine-readable verification](revision-verification.json) lists every changed
work counter. To reproduce a sidecar, append
`-Dregelsuche.modulation.metadata=/absolute/path/complexity.tsv` to the Maven study
command. The two original TSVs and their original hashes remain unchanged.

Public limits now also spell out that windows/grid are per seed pass (at most two
passes), and iterations are per refinement. Those bounded meanings were already
used in the original implementation and study.
