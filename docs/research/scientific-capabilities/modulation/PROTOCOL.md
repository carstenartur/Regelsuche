# Polynomial modulation investigation: frozen protocol

Protocol frozen before implementing the provider or executing confirmation.
Base: main `53abf8c`; worktree setup `79b9b80`.

## Hypothesis and contract

A bounded frequency/phase seed estimator followed by joint variable projection
can supply missing polynomial-phase and polynomial-envelope formulas. Search sees
one scalar graph's fitting rows, never family names, target expressions, external
observations or evaluation scores. Existing broad search is retained. A method
is not an implementation of SST merely because SST motivates its decomposition.

The initial investigated grammar has phase degree 1 through 4, quadrature-envelope
degree 0 through 2, at most two independently phased modes, and a quadratic trend.
A phase constant belongs to the quadratures. Local periodograms on true coordinates
and phase-crossing regressions are permissible fitting-only seeds; iterative
original-signal variable projection chooses their coefficients. Arbitrary
nonpolynomial phase, phase uniqueness, frequency crossings and arbitrary missing
sampling are not promised.

## Work and architecture

Java 25, local Maven, shared CenteredLeastSquares; new mathematics lives in the
math-algorithms module. A fit-only EquationCandidateProvider emits portable
ScientificFormula trees into the ordinary fitter and independent holdouts.
Single-series providers reject grouped calls. Defaults remain unchanged.

Provider limits include rows (512), phase degree (4), envelope degree (2), modes
(2), windows (9), frequency grid (128), refinement starts (24), iterations (24),
proposals (8), and reserved work units (300 million). A QR reserves
rows*(8*columns^2+8*columns+8) units; array passes, trigonometric evaluations,
scans and comparisons have separate deterministic reservations. These are
algorithmic upper work allowances, not measured FLOPs or wall-time guarantees.
Interrupted/limited runs retain only completed candidates. Every comparison
records provider work separately from common expression-node evaluations.

The common allowance is identical in compared arms: maxCandidates=96,
maxNodes=512, maxDepth=24, maxParameters=32, maxIterations=24,
maxEvaluations=30,000,000, maxPopulation=16, maxGenerations=0, seed=4721.
The baseline is EquationSearchOptions.broadSearch() with this same allowance and
no new provider; treatment appends the new provider. Baseline naturally has no
callback preprocessing; equal caps are not equal total cost. Report this cost.
A diagnostic known-target fit may localize a failure, but never counts as discovery.

## Development and confirmation separation

Development may use hand-constructed constant-amplitude cubic phase, affine-envelope
cubic phase and two stationary separated tones. Existing cubic-phase counterexamples
and old benchmark families are development/regression only.

Confirmation seeds are 71827 and 93491. For each family below, generate 192 independent
uniform fitting coordinates in [-1,1], keeping two endpoints, shuffle their row order,
and independently draw 128 interpolation points in [-1,1] and 128 extrapolation points
in [1,1.35]. Half the families below have stated deterministic irregularity through
independent coordinate draws; there is no substitution of row number for time.
Each seed draws coefficient multipliers uniformly in [0.85,1.15], a phase in [-pi,pi],
a small affine background and independent Gaussian response noise. Run clean and
noise sigma=0.01*clean fitting standard deviation variants on identical coordinates.
External reference responses are clean. This produces 13*2*2=52 tasks per arm.

Families (t denotes the physical coordinate before optional unit changes):

1. `quadratic_envelope_cubic`: (1+.25*t+.15*t^2)*cos(16*t+2*t^2+3*t^3+phase).
2. `linear_envelope_quartic`: (1+.3*t)*cos(18*t-2*t^2+2*t^4+phase).
3. `two_separated_polynomial`: cos(12*t+1.1*t^3+phase)+.6*cos(29*t-2*t^2+.8*t^4-phase).
4. `two_unequal_modulated`: (1+.2*t)*cos(13*t+1.4*t^3+phase)+.3*(1-.15*t)*cos(31*t+1.1*t^2-phase).
5. `changed_units`: family 1 with observed x=1000+0.02*t.
6. `nonpolynomial_periodic_phase`: cos(18*t+.8*sin(2.4*t)+phase).
7. `nonpolynomial_exponential_phase`: cos(8*exp(.7*t)+phase).
8. `crossing_frequencies`: cos(21*t+6*t^2+phase)+.8*cos(21*t-6*t^2-phase).
9. `near_modes`: cos(18*t+.6*t^3+phase)+.8*cos(19*t+.7*t^3-phase).
10. `stationary_control`: cos(17*t+phase)+.5*cos(25*t-phase).
11. `linear_chirp_control`: exp(-.3*t)*cos(18*t+3*t^2+phase).
12. `polynomial_control`: .6+.3*t-.2*t^2.
13. `noise_control`: independent Gaussian observations and independent external targets.

Multipliers apply to nonzero envelope/phase coefficients and component amplitudes;
all formulas receive the same seed-dependent affine background except the last
three controls. For noise_control, noise variants are independent draws, not a
meaningful noiseless recovery claim. The study implementation freezes the exact
sampling order before confirmation. Do not select or remove seeds after seeing scores.

## Measurements and adoption

Primary success: max(interpolation NMSE, extrapolation NMSE)<=1e-3. Record both
errors, selected and any available successful model, formula, nonfinite predictions,
full discovery wall nanoseconds, common counters, provider counters and termination.
Report wins, ties and losses, including controls and limits. Retain all rows.
Execute confirmation twice after source freeze; compare every non-time field.

Adopt the optional production provider only for useful reproduced gains on more than
one structural family, with remaining failures and costs reported. Do not assert
external competitor superiority. If this condition fails, move numerical experiments
out of production and retain research source/evidence only.
