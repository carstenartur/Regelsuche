# Bounded additive hinge investigation

Frozen before implementation and scoring; base `10ad208` on main `53abf8c`.
This is a constructed capability study, not a held-out competition benchmark.

## Hypothesis and prior art

Friedman's [MARS](https://doi.org/10.1214/aos/1176347963) uses data-selected spline
bases. We test a smaller additive subset: affine terms and `abs(x_j-k)` terms,
where knots come only from fitting observations. This is not a full MARS
implementation, an arbitrary piecewise model, or a method for identifying jumps.

## Candidate algorithm fixed for the first attempt

At most 12 interior quantile knots per input, at most four additional absolute
terms, and at most 16 proposals. Center/scale inputs and targets using only fit
observations; score a greedy forward path by the existing rank-revealing QR.
Propose every useful path prefix; the shared portable fitter may adjust knots
and coefficients. Preprocessing has its own cap of 2,000,000 work units, with
each QR reservation proportional to rows and squared column count. Counts are
work estimates, not FLOPs or an elapsed-time guarantee. Cancellation is checked
before expensive work. No special target/family handling in the provider.

## Paired study

Arms: current `broadSearch` and the same profile plus this provider. The common
extension budget is `(768,127,16,24,30,20000000,32,6,4721)` in both arms (the
empty-provider arm consumes no extra work); total time and preprocessing are
reported, so the comparison is equal caps and extra work, not equal realized cost.

Development seeds: 61103 and 61141. Confirmation seeds, evaluated only after
implementation freeze: 61331 and 61417. Each includes clean and 1% response-SD
Gaussian observation noise. 160 training rows uniform on [-1.5,1.5]^d; 192
independent interpolation rows in that box and 192 external rows on
[-2.25,2.25]^d. Targets for scoring are noiseless except the independent-noise
negative control. The provider receives only the ordinary fitting fold.

Families (continuous coefficients/knots vary per seed):

1. One shifted absolute kink plus affine background (one input).
2. Two distinct knots, with different slopes in three intervals (one input).
3. Additive shifted kinks in two inputs plus an irrelevant third input.
4. Product of two shifted positive hinges (two inputs; deliberate unimplemented
   interaction boundary).
5. Smooth Gaussian pulse with affine background (existing transient boundary).
6. Gaussian-windowed oscillation (wave-packet boundary).
7. Jump between two affine regimes (discontinuity boundary).
8. Lazy conditional root on either side of zero (domain/branch boundary).
9. Affine control.
10. Quadratic control.
11. Stationary sinusoid control.
12. Independent Gaussian-noise control.

Primary recovery: max(interpolation NMSE, external NMSE) <= 1e-3, selected and
best available candidate reported separately. Material continuous change uses
at least 5% relative and 1e-5 absolute NMSE difference. Record finite predictions,
chosen expression, candidate counts, common node work, QR work and full times.
Repeat frozen confirmation and compare every field except elapsed time.

## Information and diagnostic controls

Family identifiers and true formulas exist only in the study generator/scorer.
Search receives numeric fitting data. A separate known-structure-fit control
uses the portable true structure only for families 1-3 and 9-11, from declared
perturbed starts. It is labelled diagnostic and never contributes a candidate
or a recovery point to either discovery arm. Piecewise lazy branching and
multi-valued implicit relations remain separate-contract gaps even if an
elementary approximation happens to achieve low numerical error.

## Adoption

Require reproducible additional recoveries in at least two additive structural
families. Record all losses and noise false positives. A narrow successful
additive-knot provider may be opt-in; no default/profile replacement, no claim
of full MARS, general regime discovery or competitor superiority.
