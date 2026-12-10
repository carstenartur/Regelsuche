# Paired observation-balance comparison after the first public run

This protocol is declared after the complete first public run and before the new-seed observations or model outcomes. It is an explicitly adaptive development follow-up, not a blind benchmark. The first run remains immutable under `public-v1/`.

## Fixed matrix and information boundary

Use the unchanged original simulator and grading commit `33b7fa9df96de9c35744efd181ca7e5a8dd60ad5`, the same three contracts (`circle`, `ether`, `hubble`), the unchanged public 5% noise rule, and **new seeds 2 and 3**. Each world/seed acquires exactly five trajectories with the already declared **uniform** controls and menu policy. A single acquisition tape is hashed and shared by all three fitting arms. World identities and original force implementations remain confined to sampling and grading.

The eighteen declared rows are the Cartesian product of three worlds, two seeds and three arms:

1. `velocity_w2`: the original trapezoidal velocity-increment balance, two intervals per window.
2. `velocity_w8`: the same balance with eight intervals per window.
3. `weak_position_w8`: compact-test-function position balance with eight intervals per window and no observed velocity input to a fitting row.

All three arms use exactly the same radial powers, softenings, mass exponents, uniform/individual source candidates, optional affine fields, stationarity alternatives, 5% simplicity tolerance, 512-structure limit and whole-trajectory cross-validation. Prediction uses the same immutable law and Velocity-Verlet step 0.01. No coefficient or candidate is tuned using evaluation data. Initial velocities remain permitted for final trajectory prediction; the weak fitting row does not read them. The original observation-based stationary-hypothesis detector is unchanged and remains a separate limitation under noise.

## Weak position form

Use the separately implemented and reviewed `WeakPositionBalance` core with compact polynomial test function φ(u)=16u²(1−u)². Its discrete integration-by-parts moment is

`-sum_i [(x[i+1]-x[i])/(t[i+1]-t[i])] * [φ[i+1]-φ[i]]`.

The right-hand feature row integrates `φ * feature` trapezoidally; both sides are divided by the same test-function area. This annihilates constant and linear positions and preserves constant acceleration on a nonuniform time grid. It uses no numerical second differences of measured positions and no measured velocity series. Finite-sample bias, position-noise correlation and the short ten-sample public contract remain limitations to measure. This is a fixed compact test function, not a Fourier-/Multitaper implementation.

## Required evidence and decision

Freeze code and protocol before acquisition. Save six shared tapes and their hashes; each of the eighteen rows must identify the same tape hash for its world/seed. Save every fitted law, source, fit-validation error, selected-structure metadata, original normalized MSE and status. Retain all failures, abstentions, timeouts and nonfinite errors in the declared denominator. Runtime/classpath and source hashes are recorded before acquisition and checked after evaluation.

Compare weak-position against both velocity arms pairwise and count threshold transitions, not only average errors. Velocity-window enlargement is its own control. This follow-up may establish better local public-world accuracy but cannot establish a general competitor lead or official pass@k. A negative outcome will be retained and will not replace the first panel.
