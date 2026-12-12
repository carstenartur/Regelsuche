# Bounded separable knot interactions

Frozen before implementation and scoring on integrated source `cab9955`.
This is a constructed capability investigation, not an official benchmark.

## Hypothesis and source

Products of one-dimensional nonlinear features can represent interactions that
an additive spline dictionary cannot. The TNKM paper by Saiapin and Batselier,
[arXiv:2608.07043v1](https://arxiv.org/html/2608.07043v1), motivates separable
feature products and explicit rank/complexity limits. This experiment is a
smaller sparse dictionary of two-axis rank-one products. It implements neither
full CP/TT tensors nor ALS, learned high-dimensional cores or a dynamical model.
The existing additive implementation is unchanged.

## First candidate design

Use only fitting inputs/targets. Normalize the finite inputs and targets, form
affine, absolute and positive/negative hinge features at six interior training
quantiles per axis, and consider products across distinct axes. Rank products
by centered residual correlation, fit at most eight shortlisted products per
forward step with the existing pivoted QR, and emit at most four successive
product prefixes. The ordinary portable fitter adjusts constants and independent
holdouts select among old and new models. Repeated literals remain independent
parameters under the existing fitter; no tied-parameter assumption is made.

Limits separately bound knots (6), interaction terms (4), shortlist size (8),
proposals (8), and preprocessing work (2,000,000 default units). Reserve input,
feature/product screening and QR work before execution. These dimension-based
work units are estimates, not FLOPs or wall-clock guarantees. Report termination,
screened products, QR fits and consumed units. Stop on cancellation and preserve
completed proposals. No new provider is added to a default profile or to the
existing five-entry `portfolio` shortcut.

## Equal-cap primary comparison

Both arms use `broadSearch` and the same common budget
`(768,127,24,24,30,20000000,32,6,4721,FAIR)`.

- Baseline: existing additive knots, unchanged limits except its explicit
  preprocessing cap of 2,000,000 units.
- Candidate: additive knots capped at 1,000,000 plus knot interactions capped
  at 1,000,000. Total preprocessing allowance remains 2,000,000. Common fitting
  and candidate ceilings are shared, with the established FAIR allocation.

Equal allowances do not imply equal realized work. The units are both
dimension-based estimates and are not calibrated hardware costs. Record both
provider ledgers separately, common evaluated nodes, candidates and elapsed
times; do not claim a speedup from short same-process timings.

## Fixed data and scoring

Development seeds: 71403 and 71471. Confirmation seeds, first evaluated after
source freeze: 71603 and 71669. Each includes clean and 1% response-SD Gaussian
measurement noise. Use 192 training rows on [-1.5,1.5]^d, 192 independent
interpolation rows on that box and 192 external-box rows on [-2.25,2.25]^d.
Clean scoring targets except the independent-noise negative control.

Families with randomized coefficients/knots:

1. Product of positive hinges on two inputs.
2. Product of absolute knots with affine background.
3. Affine input times a shifted absolute knot on another input.
4. Sum of two opposite-orientation hinge products.
5. Additive absolute knots on two inputs, with an irrelevant third input.
6. Single absolute knot on one input.
7. Affine two-input control.
8. Quadratic/bilinear control.
9. Local two-dimensional Gaussian pulse boundary.
10. Oscillation of an input product boundary.
11. Independent noise negative control.
12. Three-axis hinge product boundary (outside the two-axis dictionary).

Truth and family identifiers occur only in the test generator/scorer; search
receives numeric data. Primary threshold is maximum interpolation/external-box
NMSE <= 1e-3. Report selected and best available scores separately, all gains
and losses, finite predictions, formula complexity and parameter counts.
Confirmation is new samples/coefficients of exposed structural families, not
an unseen structural grammar. Repeat confirmation and compare every non-time
field. Preserve unsuccessful development outcomes and any design revisions.

## Adoption

Require reproducible additional selected recoveries in at least two interaction
families under the equal-cap comparison. Record any losses and unresolved
families. A successful provider is opt-in, exposed through the common typed
plan, SDK and existing transport. No external competition gain is inferred.
