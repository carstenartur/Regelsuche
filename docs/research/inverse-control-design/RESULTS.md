# Frozen inverse-control comparison: results

## Outcome

Both algorithms satisfy the predeclared dense displacement RMS threshold
`1e-5` on **all six cases**. The simulation baseline uses **312 forward
objective evaluations** in total, including six dense validation evaluations.
The inverse arm uses **six**, consisting entirely of the same dense validation
step for each returned schedule. This is **52 times fewer forward evaluations
in aggregate**, with individual paired ratios from **42 to 72**.

Inverse design additionally performs **1,021 affine projection evaluations**.
They are retained separately; they are not represented as free work or equated
with full trajectory integrations. The measured counts establish the frozen
fivefold forward-evaluation goal for this panel. They do not establish a
wall-clock speedup, a result for noisy measurements, or equal-information
identification: the inverse arm receives exact analytic first and second
derivatives at its nine design knots.

## Frozen design

The [protocol](PROTOCOL.md) was written before the first run, with SHA-256
`9dac58af880882c5b0bb873763f437ac2863a85b5e986e495bb5ccf8784e6c2d`.
The executable study verifies this digest before running. The threshold,
six analytic target families, nine linearly interpolated control knots,
control bounds, nominal starting controls and work budgets were unchanged
after inspecting results.

Both arms have the same control parameterization and exact fixed initial
state. The simulation baseline fits 129 displacement samples; inverse design
uses the prescribed trajectory and derivatives at nine knots. Both receive
the same explicitly known forcing. Their final schedules are evaluated by
the same existing `MultipleShooting.evaluate` implementation on 513 points
with maximum integration step `.002`. No additional integrator is implemented
in the study.

## All paired results

Forward counts below include each arm's one dense validation evaluation.
Full-precision values and statuses are retained in [results.csv](results.csv).

| Case | Baseline dense RMS | Inverse dense RMS | Baseline forward evaluations | Inverse forward evaluations | Inverse projections | Accuracy-qualified forward ratio |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Polynomial, varying stiffness | `3.1797e-10` | `2.8762e-14` | 42 | 1 | 42 | 42 |
| Sine, varying stiffness | `1.6528e-10` | `2.9586e-12` | 42 | 1 | 253 | 42 |
| Exponential offset, varying stiffness | `3.9879e-11` | `2.0922e-12` | 42 | 1 | 255 | 42 |
| Cosine, varying stiffness | `4.6450e-11` | `1.4508e-13` | 52 | 1 | 43 | 52 |
| Decay, increasing damping | `1.9531e-11` | `2.9911e-12` | 72 | 1 | 232 | 72 |
| Decay, decreasing damping | `1.6923e-9` | `9.8628e-13` | 62 | 1 | 196 | 62 |

The maximum dense RMS is `1.692343079768329e-9` for the baseline and
`2.9910742149391877e-12` for inverse design. Every baseline fit reports
`CONVERGED`, every inverse construction reports `FEASIBLE`, and every paired
forward validation reports `EVALUATED`. These statuses are reported separately
from the numerical accuracy criterion.

The integration ledger also remains visible: **84,480 RK4 steps** for baseline
fitting plus validation, versus **6,144** for inverse validation. Each dense
validation uses 1,024 steps. Each baseline objective evaluation on its 129-point
training grid uses 256 steps. These different grid lengths explain why the
aggregate integration-step ratio is **13.75**, rather than 52. Neither count
is a measurement of CPU time.

## Negative controls

The two negative controls are excluded from paired success counts and
evaluation ratios.

| Control | Pointwise design result | Forward result | Interpretation |
| --- | --- | --- | --- |
| Unreachable row with `x=x'=x''=0`, `f=1` | `INFEASIBLE`; 106 projection evaluations including the failed row; no schedule | Not evaluated | Local affine reachability is checked before accepting a complete schedule. |
| Inconsistent supplied derivatives and initial velocity | `FEASIBLE`; 309 projection evaluations | `EVALUATED`, dense RMS `0.5223134399367205` | A small pointwise residual does not certify a dynamically consistent trajectory. Independent forward validation rejects it against the fixed accuracy goal. |

For the inconsistent control, the maximum pointwise equation residual is
approximately `9.31e-11`, while the trajectory error is approximately `.5223`.
This explicitly separates algebraic feasibility from successful forward
tracking. Both controls reproduce the failure mechanisms covered by the
existing inverse-design unit tests.

## Reproduction and verification

The first frozen run used Java 25, the existing Maven dependency cache and
the following selected tests through the discovery SDK reactor:

```bash
mvn -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=InverseOscillatorDesignStudyTest,BoundedAffineProjectionTest,InverseOscillatorDesignTest,InverseOscillatorDiscoveryTest,MultipleShootingEvaluationTest,MultipleShootingTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Dregelsuche.inverse.study=true \
  -Dregelsuche.inverse.study.output=/absolute/path/results.csv test
```

**28 tests passed**, with zero failures, errors or skips. This includes the
opt-in study, projection and schedule boundary tests, evaluation accounting,
existing multiple-shooting regressions and the SDK facade test. The applicable
strict compiler passes use `-Xlint:all -Werror`.

The source base was `a8e5c76dda156efc530580a981d3a97019b64188` plus the
inverse-design changes accompanying this report. Source fingerprints bind the
first retained run independently of subsequent documentation changes:

| File | SHA-256 |
| --- | --- |
| `InverseOscillatorDesign.java` | `0dc78eaf3dde92af9a182f2140c4b5ef7af99ec8f9c39cf560fae2194641fa5d` |
| `BoundedAffineProjection.java` | `53e234546da5205067016bfa7634110702f48595ac066a74e50e9dadad383b4f` |
| `MultipleShooting.java` | `13eadf9b64c3b04c521b0491787f5b9d70ba0fb85cbdc20ad5b7a98eeca49b22` |
| `InverseOscillatorDesignStudyTest.java` | `2634f8ffdac104cf6ef1c9701db9636b0bd74784e561d9002b2cffe7d489b0ef` |
| `results.csv` | `ac9e9cc9052f3306a99e64937955a28495b715bd1c96462bffb488b48cfb4829` |

The [study source](../../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseOscillatorDesignStudyTest.java)
is opt-in through `regelsuche.inverse.study=true`. Without that property it
is compiled but skipped. Forward-objective accounting comes from the existing
solver and includes its finite-difference and rejected-trial evaluations;
inverse projection accounting comes from the production projection solver.

## Limits of the finding

This is a fixed six-case demonstration with smooth analytic trajectories,
exact derivatives, known forcing, one varying control and linearly
representable true schedules. Its main reduction follows from replacing
trajectory optimization with feasible affine inversion when that additional
information is available. Simultaneously varying controls, noisy or estimated
derivatives, model mismatch, delayed forces, discontinuities and an independent
external benchmark were not evaluated here. The documented negative controls
show why forward validation remains necessary even in the supported setting.
