# Numerical implementation checks before the first panel

The protocol in `9b31c52` is unchanged. No generated panel case was executed
while making the following implementation corrections.

- The first unit run found that repeated one-ULP radial rescaling can leave
  a rounded real pole just outside the requested radius. The constructor
  now uses a small additional binary64 shrink margin and rechecks the
  actual coefficients. Tests include both reflection-coordinate boundaries,
  repeated and conjugate poles, `R=.999999`, and tiny coefficient scales.
- Fit and history errors use the common
  `numeric.RootMeanSquareError` implementation, copied unchanged from
  `41b8ba22f12a52fb734d3d21d0628ad043bb6f26`. Its independently qualified
  residual scaling avoids overflow/underflow and loss of small errors next
  to perfectly predicted large observations. The new fitter does not add
  another target-amplitude-scaled RMSE implementation.
- Matrix reservations include the prediction vector. Work reservations
  include the metric's two normal linear passes and conservatively reserve
  one additional linear pass for its extreme-range exact squared-sum check.
  These units do not claim to price all floating-point or BigDecimal work.
- A zero computed RMSE may stop the fit. Otherwise convergence uses the
  frozen coordinate-step tolerance or the finite evaluation/work budget;
  a large target amplitude does not by itself declare convergence.
- The two-dimensional poll explicitly visits its four coordinate neighbors
  in the frozen order. This separates neighborhood generation from candidate
  evaluation and keeps the existing complexity gate applicable.

The failed first test log is retained with the later green verification
logs. These are engineering corrections before data inspection, not
post-result tuning of the frozen cases or candidate lists.

## Independent review after the first panel

The original runtime and CSV remain archived unchanged. Review clarified
that `poleRadius()` and its comparison with `R` are binary64 estimates,
not an outward-rounded interval certificate. A real pole can exceed the
exact Double value of `R` in its final rounding range; the separate strict
unit-circle check and the margin below one remain in force. Production
JavaDoc/comments were clarified without changing arithmetic.

The public replay compiles hash-bound numerical snapshots and the archived
Core source dependency closure in a fresh directory, without requiring the
local execution commit to exist on a published branch. An initial archive
compile included Jackson Annotations but omitted the Core/Databind classes
referenced by the inherited retention graph. That compile failure is
retained; all three public artifacts are now explicitly hash-bound. The
completed replay reproduces every original CSV byte. This adjusts the
reproduction harness, not the frozen experiment or numerical implementation.
