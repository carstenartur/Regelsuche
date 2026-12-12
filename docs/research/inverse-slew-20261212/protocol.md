# Frozen protocol: inverse schedules with physical slew limits

## Question and information contract

Can joint affine construction satisfy declared control-rate limits that the
existing independent-knot construction does not enforce, while retaining
independent trajectory accuracy? This is prescribed-control design for a known
forced oscillator, not recovery of an unknown governing equation or an external
competition submission. Both arms receive exactly the same samples, derivatives,
forcing, initial state, box, reference and scales in each pair.

The protocol is frozen before the study executes. Its SHA-256 is checked by the
opt-in Maven test. All declared rows remain in the output, including impossible
local rows, nonconvergence, numerical failure and failed accuracy. The historical
six-case study and its factor-52 forward-evaluation claim are unchanged.

## Compared arms

1. `independent`: existing `InverseOscillatorDesign.design`.
2. `coupled`: `designWithRates`, with Dykstra projection over all knots,
   original-unit feasibility checks and a numerical primal/dual stopping test.

Both use 65 control knots and maximum 4,000,000 constraint evaluations. The
coupled solver additionally allows 100,000 sweeps. Projection tolerances are
absolute `1e-9`, relative `1e-9`, duality `1e-9`. Constraint evaluations in the
two algorithms have different internal costs; their counts are reported, not
interpreted as a runtime ratio.

## Analytic two-control panel

The interval is [0,1]. Each target is a portable formula in time t:

| ID | Position | Damping | Stiffness |
| --- | --- | --- | --- |
| sine | 2 + 0.4 sin(6t) | 0.4 + 0.05t | 2 + 0.08t |
| cosine | 1.5 + 0.3 cos(4t) | 0.5 - 0.06t | 1.8 + 0.07t |
| mixed | 2 + 0.3 sin(3t) + 0.1 cos(7t) | 0.4 + 0.05t | 2 + 0.08t |
| decay | 1 + exp(-0.8t) | 0.3 + 0.04t | 2.1 - 0.05t |
| polynomial | 1 + 0.4t + 0.2t² | 0.4 + 0.1t | 2 - 0.08t |
| unobservable-damping | 1 | 0.4 + 0.05t | 2 + 0.08t |

The exact known forcing is constructed as x'' + damping*x' + stiffness*x.
The last row is a negative identifiability control: no method may claim to have
identified damping from a constant displacement. Success concerns the requested
trajectory and limits only.

The box is damping [0.05,1], stiffness [1,3]. The reference is (0.1,1.2), scales
(0.3,1), and maximum rates (0.3,0.3). No endpoint control is prescribed.

Each family has four data modes:

- `analytic`: position and both derivatives from one symbolic source using the
  existing core differentiator through the new bounded portable adapter;
- `difference-clean`: finite differences of noiseless sampled positions;
- `difference-noise-1e-4` and `difference-noise-1e-3`: Gaussian noise of that
  absolute standard deviation added to the sampled positions before the same
  finite differences. Seed `601229 + familyIndex` is fixed and reused in each
  paired comparison. There are no clean derivatives in these modes.

Centered first/second differences use the adjacent points. Endpoints use the
three-point second-order first difference and four-point second-order second
difference. This transparent diagnostic is deliberately not a claim to have
solved noisy differentiation. The fixed physical initial state is identical in
both arms. It is not re-estimated from the noisy endpoint.

## Independent checks and mismatch

Every returned schedule is integrated using the production RK4 evaluator on
513 independent points, maximum step 1/4096. A second check uses 1025 points and
maximum step 1/8192. Accuracy is RMS displacement <= `1e-4`. Slew qualification
is maximum absolute adjacent control difference minus rate*dt <= `1e-8`, with
box and affine residual diagnostics retained separately.

The evaluator uses the clean external target only for assessment. A third
simulation multiplies the actual forcing by 1.05, without redesigning controls.
This is a fixed model-mismatch stress test, not a robust-controller guarantee.
The mismatch RMS is recorded even if it is worse. Missing schedules retain
their status and empty numerical fields; they remain failures in the full
denominator. All 6*4*2 = 48 main rows are required.

## Offline acoustic-scale pilot

Two additional analytic pairs use [0,0.02] seconds and x=1e-4*sin(2*pi*400*t),
with pi interpreted as the supplied binary64 constant. One uses damping 500
and stiffness 1e7; the other uses damping 500+2500t and stiffness 1e7+1e7t.
Forcing is explicitly manufactured from these parameters and the same target.
Box: damping [100,1000], stiffness [7e6,1.3e7]; reference (500,1e7); scales
(500,1e7); rates (5000,2e7). Dense maximum steps are interval/4096 and
interval/8192; target RMS threshold is `1e-8` metres. Rate excess uses a
relative allowance `1e-8 * max(1, largest allowed knot difference)`.

These are simulated lumped oscillators at acoustic time and displacement scales.
They are not a measured microphone/loudspeaker experiment, inverse acoustic
scattering, hardware actuation, or evidence of acoustic feedback/delay handling.
Their four rows are reported separately from the 48 main rows.

## Reproducibility and adoption

Java 25, local Maven, fixed source checksums, protocol digest and CSV output.
No method or threshold is selected after observing this panel. Mathematical
correctness is additionally checked against independent active-set enumeration
on small quadratic programs and source-bound platform replay tests. A mixed or
negative noisy result remains a documented limitation. Rate-constrained design
is explicitly requested and does not replace the existing independent default.
