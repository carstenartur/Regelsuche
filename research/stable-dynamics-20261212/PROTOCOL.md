# Stable second-order symbolic dynamics: frozen development protocol

Status: frozen before implementation and before executing the first generated case.
Parent runtime: `70854e6`. This is a synthetic development qualification, not an
official nonlinearbenchmark submission or an unseen external benchmark.

## Hypothesis and scope

A stable second-order IIR block driven by a small symbolic input expansion can
represent nonlinear input dynamics that the existing `PolynomialFeedback`
family (linear input taps, polynomial output feedback) does not represent
directly. A bounded simulation-error fit may improve over its temporal ARX QR
initializer in measurement noise. A state estimate from strictly previous
inputs and outputs may improve over two noisy output samples or zero state.
These are separate hypotheses; a negative result for either is retained.

The model is

`y[t] + a1*y[t-1] + a2*y[t-2] = sum_j beta[j]*phi[j](u[t])`.

The `phi[j]` are existing bounded, portable `ScientificFormula` expressions.
The denominator has a declared maximum pole radius `R = 0.999`. A scaled
second-order Schur construction admits both real and conjugate poles:
`a1 = R*k1*(1+k2)`, `a2 = R*R*k2`, with `k1,k2` in `[-1,1]`.
The actual stored coefficients must also pass the strict stability check.
The linear block's stability is not a guarantee of finite symbolic excitation
or of global stability of nonlinear feedback systems.

For fixed denominator coefficients, the input-basis weights and two starting
states are linear parameters and are fitted by existing column-pivoted QR on
free trajectories. A bounded two-dimensional search varies only the stable
denominator parameters, starting from a temporal ARX QR estimate. This is not
a frequency-domain BLA, a learned SUBNET encoder, or a full NL-LFR model.

## Frozen data design

Four fresh seeds: `8451193`, `8451209`, `8451223`, `8451239`. Use Java
`java.util.Random`. For family index `f` (zero based), training seed is
`seed + 1000003*f`; the independent validation seed is
`trainingSeed ^ 0x5deece66dL`. Input samples are independent uniform values in
`[-1.5, 1.5]`. Independent Gaussian measurement noise uses the corresponding
input seed plus 17. Noise standard deviation is either zero or `0.02` times
the clean training-output standard deviation; the training scale is also used
on validation. No parameter is adapted using clean validation targets.

Each training sequence has 512 samples. Each independent validation sequence
has 64 past samples available for initialization, followed by 256 scored
future samples. The initial transposed filter states are `(0.3,-0.2)` for
training and `(0.7,-0.4)` for validation. For the nonlinear-feedback family,
the corresponding two previous outputs use these same pairs. Training
initial states are fitted; validation initial states use only the 64 past
inputs and measured past outputs.

| Family index | Generator | Purpose |
| --- | --- | --- |
| 0 | Conjugate poles `r=.96`, angle `.28`; drive `.01 + .12*u` | Linear control; stable oscillations despite coefficient L1 sum above one |
| 1 | Real poles `.85` and `.35`; drive `.15*u` | Full real-pole coverage |
| 2 | Conjugate poles `r=.975`, angle `.37`; drive `.08*u + .16*u^3` | New cubic input nonlinearity |
| 3 | Conjugate poles `r=.94`, angle `.25`; drive `.05*u + .35*tanh(u)` | New saturating input nonlinearity |
| 4 | Conjugate poles `r=.96`, angle `.28`, drive `.15*u`, then output `tanh(1.7*z)` | Wiener mismatch control |
| 5 | `y + .3*y^3 = 1.65*yPrevious - .81*yPreviousPrevious + .2*u` | Existing implicit cubic feedback control |

This gives `6 families * 4 seeds * 2 noise levels = 48` cases. No case is
deleted because a method fails, diverges, reaches a budget, or loses.

## Frozen candidates and limits

New symbolic input bases, in this order:

1. `1, u`
2. `1, u, u*u, u*u*u`
3. `1, u, tanh(u)`

Each new fit has at most 64 denominator evaluations, 8192 samples, 200000
reserved dense numerical cells and 1000000 reserved scalar work units. Basis
width is capped at eight, each formula at 256 syntax nodes and depth 32. The
denominator coordinate search starts with step `.1`, halves after a complete
unsuccessful coordinate poll, and stops at parameter step `1e-8` or budget.
The initial ARX denominator is mapped into the declared stable domain; its
first variable-projection fit is retained separately from the best fit.

Existing `PolynomialFeedback.Shape` candidates, in this order:

1. `(2,0,1,false)`
2. `(2,1,1,false)`
3. `(2,0,3,false)`
4. `(2,0,1,true)`
5. `(2,1,3,true)`

Every baseline is fitted on exactly the 512 training samples. Its free
validation simulation receives the same 64 measured history samples as its
prefix; the scored 256 outputs never enter its state. This is a comparison
of declared work, not an equal-cost claim: the new method may perform
`3 * 64` denominator evaluations, versus five baseline QR fits.

## Measurements and decisions

Record every candidate and failure before selecting winners. Select the
best candidate within each family of methods using measured validation RMSE;
break exact ties by the frozen list order. This development selection error
is not an independent test estimate. Also report clean-output RMSE for
analysis, never for fitting, candidate selection, or parameter changes.

For each new fitted candidate, retain the first stable variable-projection
fit and the best fit. Compare history QR, the state derived from the last
two measured outputs, and zero state using the same best model. Report
training RMSE, measured and clean validation RMSE, pole radius, selected
basis, denominator evaluations, QR solves, reserved work, and termination.
Record baseline QR design dimensions and simulation samples separately;
do not assign invented comparable FLOP costs.

The new family is useful if it demonstrates a repeatable advantage on at
least one of the cubic or saturating input families. Linear controls and
both mismatched controls remain visible. A negative result for local
refinement or history initialization narrows the claim; it is not grounds
for changing these seeds, families, initializations, or candidate lists.
No global default portfolio or competition result changes follow from this
development experiment alone.

## Correctness and resource checks

Tests cover conjugate, real and repeated poles; both reflection-coordinate
boundaries; `R` near the allowed upper bound; stable examples with L1 sum
above one; actual-coefficient rejection at/above the unit circle; exact
state continuation; history-only state recovery; fit/forecast target
separation; finite best-so-far retention; malformed/undefined excitation;
rank-deficient bases; cancellation; and samples, cells, formula, work and
evaluation limits. Reservations precede dense allocations and QR attempts.
An exhausted budget before the initial fit must return no fitted model.

## Primary sources and deliberate differences

- Forgione and Piga, [dynoNet, section 4.2](https://arxiv.org/html/2006.02250v2):
  stable IIR blocks combined with static nonlinearities. The HTML rendering
  of the Jury upper bound is not used as a formula; stability is checked
  through the poles of the actual stored quadratic.
- Beintema, Tóth and Schoukens,
  [nonlinear state-space identification using deep encoders](https://arxiv.org/html/2012.07697v2):
  initial states depend on past input/output samples. Here the state estimate
  is a two-column linear least-squares solve for a fixed scalar block.
- Floren, Noël and Swevers,
  [inference and learning of nonlinear LFR models](https://arxiv.org/html/2503.14409v3):
  linear initialization followed by nonlinear fitting. Their periodic
  steady-state frequency-domain BLA and latent feedback construction are
  outside this experiment.
