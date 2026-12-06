# Follow-up registered before changing or running the search

The first [experiment](../learned-equation-transfer/README.md) found that an
acquired winner competes for residual correction with other training fits.
The existing explicit model-refinement entry point always includes its model
among residual baselines. The intervention under test passes the winner of
`withPrior` to that same path when residual refinement is enabled. Every other
generative, fitting and validation decision stays in the production SDK.

Compare the three originally specified SDK arms on the original code and
with this single change. Use seeds 3583, 8663, 12703 and the new acquired
source $g(x,y,z)=a x y+\sin(z)$, with the same parameter draw as in the first
study. In order, the four new primary targets are:

1. $g+0.55y$, a linear drift in a measured coordinate;
2. $g-0.4x^2$, a quadratic background;
3. $g+0.25z/(2.9+y)$, a shifted rational nuisance term;
4. $\tanh(g)$, saturation of the source response.

The controls are $1.75g+0.225$, $xy+0.5z^2$ independently of the acquired
source, and independent uniform noise. Coordinate streams use the ordinal
within this panel (source 0, targets 1 through 7). All other data-generation
rules, fitted sample sizes, independent test domains, arm definitions, budget
limits, CPU accounting, numerical thresholds and the primary 12-pair denominator
are identical to [the first protocol](../learned-equation-transfer/protocol.md).
A dedicated acquisition is charged once per seed and learned arm, in both
versions. Results and raw predictions for both executions shall be retained.
The unchanged arms are paired controls for implementation drift. No change
to either panel follows from inspecting the output. These are prospectively
chosen project-authored tasks, not independently collected physical data.
