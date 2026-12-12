# Fixed development panel for feedback refinement

Status: development experiment, not an official benchmark or a claim of unseen
function-family generalization. This protocol is recorded before the first panel
execution. The official Silverbox test observations are not read.

## Question

Does free-run simulation-error refinement improve an already available feedback
structure beyond the existing equation-error QR initializer? This separates
parameter fitting from candidate generation. The mechanism is motivated by the
final simulation refinement stage in
[Floren, Noël and Swevers](https://arxiv.org/abs/2503.14409) and the simulation-loss
discussion in [Beintema, Tóth and Schoukens](https://arxiv.org/abs/2012.07697).
It does not reproduce either complete architecture.

## Fixed cases and access

- Three known generating models: persistent linear AR(1) with coefficients
  `[0.01, 0.12, 0.96]`; explicit cubic with `[0, 0.3, 0.75, 0, -0.08]`;
  implicit cubic with `[0, 0.35, 0.8, 0.02, -0.04, 0.2]`.
- Output lags one, input lag zero; degree one for the linear case and three
  otherwise. Only the third case has an instantaneous left-hand cubic.
- Four seeds `12001..12004`, crossed with observation-noise standard deviations
  `0.002` and `0.02`, produce 24 paired cases.
- Each case has an independent 1,024-sample fitting input and separate
  512-sample validation and external inputs. Inputs are uniform on `[-1,1]`.
  Generate each noiseless trajectory from a zero initial output. Add independent
  Gaussian observation noise, including to the initialization prefix.
- Use eight measured samples for initialization in every simulation; exclude
  them from all errors. No later measured output enters recursive feedback.
- All arms receive the same known structure. The baseline uses
  `PolynomialFeedback.fit` on the fitting observations. The candidate refines
  that baseline using only the same fitting observations and default bounded
  refinement options.
- Report both raw arms, then a validation-selected arm that accepts refinement
  only if its validation RMSE against noisy observations is lower. The external
  data never affect selection, stopping, parameters or structures.

## Measurements and stopping

Record every case, including missing baseline fits and nonfinite errors, without
replacement. Record fitting, validation and external RMSE, chosen arm, optimizer
status, objective attempts, sensitivity passes, work and wall time. Report
external errors against both the noiseless generating trajectory and noisy
observations. Lower error is a win, higher a loss; exact ties remain ties.
No post-panel tuning or extra candidate families will be included in this panel.
The original raw TSV is retained even if a later separate experiment is needed.

The defaults allow 40 iterations, 400 objective attempts, 100,000 samples,
8,000,000 Jacobian storage cells and 100,000,000 work units. One work unit is a
reserved predicted output sample or a scalar sensitivity recurrence entry. QR
arithmetic is bounded separately by the dimensions; elapsed time includes it.

The implementation must first pass independent finite-difference checks of its
analytic recurrence. A development failure in that check must be retained in the
report. Successful controls do not establish unbiasedness, global convergence,
global stability or a competition gain.
