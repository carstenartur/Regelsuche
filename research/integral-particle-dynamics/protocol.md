# Integral particle dynamics prototype protocol

Declared before implementation and result execution on 10 December 2026.

## General model

Identify position-dependent vector acceleration from complete trajectories:

`a_i = m_i^(-q) * sum(j != i) c_j * (|x_j-x_i|^2+s^2)^((p-1)/2) * (x_j-x_i) + h*x_i + b`.

Compare common and per-particle source coefficients; mass exponents 0 and 1; optional isotropic linear field and constant vector field. Radial powers and softening scales are explicit bounded options. An optional stationary-particle hypothesis must be inferred from fitting observations, compete against a moving-particle hypothesis, and pay for its extra complexity. Stasis caused only by symmetry must not be presented as evidence for an immobile anchor.

Use velocity increments against trapezoidal integrals of force features across disjoint windows; no numerical second differentiation. Leave entire trajectories out for model selection, then refit selected structure on all observations. Choose the simplest model within a declared 5% validation-error tolerance; exact ties favor fewer independent source weights and fewer fixed particles. All mathematics lives in the Java math core; SDK only delegates. States, trajectories, models and option arrays are immutable. Prediction uses bounded velocity-Verlet integration and fails explicitly for nonfinite dynamics.

## Fixed controls and transfer panel

Before outcomes are known, test analytical harmonic particle motion (uniform source weights, masses irrelevant), analytical mass-dependent anchored motion with an affine external field, independent nonlinear RK4 trajectories with heterogeneous source weights, and ballistic negative controls. Check unseen initial positions/velocities, different nonunit masses, particle permutation, rotation/translation where the model's affine field permits it, and finite-duration prediction. Include underdetermined/degenerate data, invalid masses/times, immutability and integration-budget checks.

For bounded transfer measurements use a deterministic Java Random seed 20261210 for training initial conditions and seed 20261211 for held-out initial conditions. Freeze selected models before held-out generation. Compare against ballistic motion and a restricted uniform-source/no-body-field variant under the same observations. Count all attempted cases, finite failures and abstentions. These synthetic cases demonstrate capability only, not official DiscoverPhysics performance. No tuning to external simulator laws or names is allowed.

## Limits and promotion

The model does not cover hidden moving sources, explicitly time-varying forces, arbitrary velocity-dependent forces or all possible many-body interactions. Trapezoidal integral bias and position noise remain limitations. Correct input parsing alone cannot establish official coverage. Leave the existing unsupported-contract labels until complete adapter execution against the actual pinned public simulator and independent evaluator has succeeded. No new Python mathematical solver is introduced.

## Numerical panel details fixed before its first execution

The checked-in `ParticleDynamicsStudy` uses three constructed families, each with four training trajectories of 61 samples separated by 0.04 time units. The search compares radial powers `[1, -1]` and softenings `[0, 0.1]`, two-interval windows and at most 128 structures. These are deliberately representable synthetic controls, not an unseen formula benchmark. For each family, fit clean data and data with independent Gaussian position/velocity noise of standard deviation `1e-4` (noise seed `20261212`). Retain the immobile-source case under noise even if the strict stationarity detector fails.

For each of those six training sets, freeze the full and uniform-source/no-field fits before generating eight independent initial conditions. Mass-dependent held-out controls use different positive masses from training. Predict at time 2.4 with maximum integration step 0.002. Record all 96 attempted variant/case rows, ballistic error, every selected law and fit wall time. This numerical panel is separate from the unit tests; its outcomes have not been opened at this protocol amendment.

## Public-observation clarification after the synthetic run

The actual pinned simulator exposes noisy velocity time series, not hidden clean velocities. Its position noise has standard deviation σ and its independent velocity noise has standard deviation σ/Δt, where Δt is the median requested sampling interval. The synthetic equal-σ panel above is not a reproduction of that protocol. Any public-world qualification must use the unchanged simulator output and retain this distinction.
