# Frozen confirmation for block projection of slew chains

The original 52-row output is retained as `results-v1.csv`. That panel exposed
slow convergence of local adjacent slab updates: three analytic families,
their clean-difference variants and the variable acoustic-scale case reached
the fixed 4,000,000-evaluation cap. These are resource-limit results, not
infeasibility claims.

## General algorithm change under investigation

Replace local slab updates by projections of each full upper and lower chain.
Subtracting or adding cumulative rate bounds transforms each chain into a
monotone-cone projection. Pool-adjacent-violators (PAVA) solves that projection.
Dykstra retains separate chain corrections, and the same original-unit primal
checks plus numerical duality gap remain necessary. Chain dual corrections
must have nonnegative inequality multipliers; infinite support outside the
polar cone must not be treated as a finite old scalar-slab formula.

No numerical acceptance threshold, case, knot count, evaluation cap, box or
reference from the first panel changes. The first panel is replayed as a
**development comparison**, not relabelled independent confirmation. The
existing independent 24-small-QP active-set oracle must still pass.

## Fresh confirmation cases frozen before implementing block projection

Three new analytic pairs use the same common [0,1] contract, 65 knots,
box, reference, scales, maximum rates (0.3,0.3), budgets, 513/1023 assessment
points, maximum steps, RMS threshold 1e-4 and 5% forcing mismatch as the
original main panel. The paired arms have exactly the same supplied information.

| ID | Position | Damping | Stiffness |
| --- | --- | --- | --- |
| confirm-phase | 1.7 + 0.25 sin(5t + 0.2) | 0.35 + 0.03t | 2.2 - 0.04t |
| confirm-fast | 1.2 + 0.15 cos(9t) + 0.05t² | 0.45 - 0.05t | 1.9 + 0.06t |
| confirm-mixture | 0.8 + exp(-0.6t) + 0.08 sin(4t) | 0.55 + 0.04t | 2.05 - 0.03t |

Forcing is manufactured by x'' + damping*x' + stiffness*x. This known feasible
fixture does not make the underlying controls identifiable. All six rows,
including any resource or accuracy failures, must be written separately as
`confirmation-results.csv`; no failed case is dropped or replaced. These are
new manufactured cases chosen to vary phase, frequency and target structure,
not a blind external dataset or acoustic hardware evidence.

The confirmation protocol's SHA-256 is checked by the opt-in driver before
execution. Independent finite-grid assessment and mismatch remain numerical
checks, not continuous error or robust-stability certificates.
