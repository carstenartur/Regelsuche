# Frozen confirmation for bounded active-face proposals

The whole-chain PAVA version retains the same 3/6 main analytic successes and
0/3 new confirmation successes at the declared cap. All raw outcomes remain in
`results-v2.csv` and `confirmation-v2.csv`; these cases are now development
comparisons for subsequent algorithm changes. Known linear damping/stiffness
fixtures witness feasibility for the analytic cases, so the limits are not
an inferred impossibility of the physical rate contract.

A bounded active-face proposal may use the existing column-pivoted QR kernel
to solve the same small quadratic program. Face guesses, dual-sign checks,
primal violation correction, dense dimension/cell limits and accounting must
remain bounded. Every proposed solution must pass the original independent
primal/dual checks. No larger budget or relaxed acceptance is allowed.

Before implementing the proposal, declare eight new analytic pairs by Java
`Random(145172)`. For each case draw, in order, phase=nextDouble(),
frequency=2+8*nextDouble(), amplitude=0.1+0.3*nextDouble(),
base=1.4+0.4*nextDouble(), damping=0.3+0.2*nextDouble(),
dampingRate=0.02+0.06*nextDouble(), stiffness=1.8+0.4*nextDouble(),
stiffnessRate=-0.08+0.16*nextDouble(). Position is
base+amplitude*sin(frequency*t+phase); damping and stiffness use the drawn
linear initial values and rates. All sixteen rows remain, regardless of outcome.

The original [0,1] common contract, 65 knots, boxes, reference, scales,
maximum rates (0.3,0.3), budgets, 513/1023 finite assessment grids, step limits,
RMS threshold 1e-4 and fixed 5% forcing mismatch are unchanged. Forcing is
manufactured from the same analytic trajectory and supplied linear controls.
These are additional manufactured controls, not blind external data or physical
measurements. The known generating controls are also recorded as finite
feasibility witnesses, never supplied to either solver arm.

The opt-in driver checks this protocol's digest and emits the complete fresh
sixteen rows separately as `confirmation-v3.csv`. The former panels may be
replayed under v3, keeping their earlier artifacts and qualified status.
