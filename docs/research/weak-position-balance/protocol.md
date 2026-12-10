# Weak position balances: declared protocol

Declared on 10 December 2026 before implementation or simulator evaluation.

The public DiscoverPhysics observer supplies velocity noise scaled by the inverse
measurement interval. This motivates an alternative integral equation that uses
only observed positions. It does not motivate changing the simulator or recovering
unobserved clean velocities.

For each complete window use the compact test function
`phi(u) = 16*u^2*(1-u)^2`, with `u = (t-t0)/(t1-t0)`. Its value and first derivative
vanish at both endpoints. The continuous equation is
`integral(phi'' * x) = integral(phi * acceleration(x))`.

For piecewise linear observed positions, compute the left side by integration by
parts as `-sum((x[k+1]-x[k])/dt[k] * (phi[k+1]-phi[k]))`. Integrate force features
with the trapezoidal rule and divide both sides by the same positive window area.
This discretization annihilates affine positions and reproduces constant
acceleration even on nonuniform grids. It avoids naively sampling `phi''`, whose
discrete moments need not annihilate constants. The model still has quadrature
bias for nonlinear motion and errors in position-dependent force features.

Expose an immutable row with averaged force features, the acceleration moment,
and the L2 norm of the normalized position weights. Multiplying that norm by an
independent equal-variance position-noise standard deviation gives the standard
deviation of this row's target. It is not a full uncertainty estimate for noisy
features or overlapping windows.

Before any benchmark result, check constant/linear/quadratic positions on a
nonuniform grid, affine changes of coordinates, the analytical noise gain against
independent single-coordinate perturbations, finite physical input bounds,
immutability, and explicit rejection of arithmetic overflow. Compare the noise
gain on a fixed 41-point window with that of a central three-point second
difference. This is a linear-estimator calculation, not a simulator success rate.

The existing velocity-increment simulator study remains unchanged. A particle
adapter may later select this alternative only in a separately frozen protocol,
with a paired old/new comparison on new seeds. No benchmark-specific force terms,
world names, clean velocities, or hidden simulator state enter this primitive.
