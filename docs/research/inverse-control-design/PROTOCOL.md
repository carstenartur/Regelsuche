# Frozen inverse-control comparison protocol

Protocol version: **1**, frozen **11 December 2026 before the first study run**.
The study records this file's SHA-256 digest. The panel, parameterization,
accuracy threshold and budgets below are fixed before executing the comparison.

## Question and admissible conclusion

For a prescribed smooth displacement and an explicitly known forcing, can
bounded inverse oscillator design attain dense forward error at most `1e-5`
using at least five times fewer forward objective evaluations than direct
simulation-based fitting of the same control schedule?

The inverse arm additionally receives exact analytic velocity and acceleration
at the control knots. The simulation baseline receives displacement samples,
the forcing and the exact initial state. This is a declared information
advantage justified by an inverse-design setting. The comparison is **not**
equivalent-input system identification from noisy displacement measurements.

Count forward objective evaluations, including rejected or failed evaluations,
and the final dense validation evaluation. Count inverse affine projection
evaluations separately. A ratio is a successful accuracy-qualified result only
when both arms meet the frozen dense error threshold. No wall-clock speedup is
inferred from this single deterministic run. Failed or unavailable estimates
remain in the output rather than being dropped.

## Six fixed normalized cases

All cases use `t in [0,2]` and the model
`x'' + gamma(t) x' + k(t) x = f(t)`.
The forcing is explicitly provided as
`f(t)=x''(t)+gamma(t)x'(t)+k(t)x(t)` using the analytic functions in the table.
It is the same known input to both arms, not an optimized quantity.

| ID | Displacement `x(t)` | Fixed control | Varying control |
| --- | --- | --- | --- |
| polynomial-stiffness | `1 + .15t + .04t²` | `gamma=.4` | `k=2+.25t` |
| sine-stiffness | `1 + .2sin(1.3t)` | `gamma=.3` | `k=2.2-.15t` |
| exponential-offset-stiffness | `.5 + exp(-.2t)` | `gamma=.6` | `k=1.5+.2t` |
| cosine-stiffness | `1 + .1cos(2t)` | `gamma=.2` | `k=3-.25t` |
| decay-increasing-damping | `exp(-.5t)` | `k=2` | `gamma=.4+.2t` |
| decay-decreasing-damping | `exp(-.3t)` | `k=2` | `gamma=.8-.2t` |

Every arm has exactly **nine equally spaced control knots** (`t=i/4`,
`i=0..8`) and the same piecewise-linear interpolation. For stiffness cases,
each free knot lies in `[.5,4]`; for damping cases, in `[.1,1.5]`.
The other control is fixed to the tabulated value by equal lower/upper bounds.
All true controls are linear in time and therefore representable by this
schedule. Both arms use the exact initial displacement and velocity. Baseline
initial-state bounds are fixed to these values so they cannot become additional
fit parameters.

## Algorithms and fixed budgets

**Simulation baseline.** Use the existing `MultipleShooting.fit` with one
continuous segment and nine control parameters. Start from the constant nominal
value `k=2` or `gamma=.5`; there is one start, with no tuning after observing
results. The model adapter uses `InverseOscillatorDesign.Schedule` interpolation
and its existing forward model. Observe 129 equally spaced displacement samples.

Fitting options:

- 80 maximum iterations, 5,000 maximum objective evaluations;
- 32 maximum variables, 1,024 maximum residuals;
- 2,000,000 maximum RK4 steps, maximum step `.01`;
- continuity weight `1e4`, continuity tolerance `1e-8`;
- finite-difference step `1e-5`, convergence tolerance `1e-12`.

**Inverse arm.** Use `InverseOscillatorDesign.design` with the exact analytic
`x,x',x'',f` at the nine knots, the identical control boxes and constant nominal
reference. Both control scales are one. Allow nine samples, 2,304 total
projection evaluations and at most 256 evaluations per projection, with
absolute and relative residual tolerances `1e-11`. No forward objective is
used to select the inverse schedule.

**Independent forward validation.** For each returned schedule, call the
existing `MultipleShooting.evaluate` once on a new 513-point displacement grid,
with the exact initial state and maximum step `.002`. Allow one evaluation,
10,000 integration steps, 32 variables and 1,024 residuals. Other numerical
options match the fitting values. The accuracy criterion is displacement RMS
`<=1e-5`; it must not be relaxed after seeing results. Both arms use this same
evaluator and validation grid. A second RK4 implementation is prohibited.

The study reports fit status separately from validation status and accuracy.
Optimizer convergence alone does not establish a successful trajectory.

## Negative controls, excluded from speed ratios

Two fixtures follow the existing inverse-design unit tests:

1. **Unreachable row:** a sample with `x=x'=x''=0` and `f=1` must yield no
   schedule. It is not sent to forward validation.
2. **Inconsistent derivatives:** prescribe `x=1+t`, but supply `x'=0`,
   `x''=0` and initial velocity zero while keeping forcing
   `f=.4+(2+.2t)(1+t)`. Pointwise control feasibility may succeed; dense
   forward validation against `1+t` must expose the inconsistency. Use nine
   knots over `[0,2]`, fixed damping `.4` and stiffness bounds `[1,4]`.

Negative-control rows retain statuses, projection counts and available
validation error. They do not enter the six-case success count or paired
evaluation ratios.

## Reproduction and retained output

The JUnit study is opt-in:

```bash
mvn -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=InverseOscillatorDesignStudyTest -Dsurefire.failIfNoSpecifiedTests=false \
  -Dregelsuche.inverse.study=true \
  -Dregelsuche.inverse.study.output=/absolute/path/results.csv test
```

Without the opt-in property the study is skipped, while its source is still
compiled by the scientific strict-warning gate. The default output, when no
explicit path is given, is `target/inverse-control-design-results.csv` in the
test module. Output uses UTF-8 and includes the protocol digest, both accuracy
outcomes, all forward objective counts, integration steps and inverse projection
work. The report states all six paired outcomes and both negative controls.
