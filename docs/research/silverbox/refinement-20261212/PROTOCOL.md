# Frozen Silverbox training/validation qualification

Written before the first recorded-data refinement run on 2026-12-12.
This is a development qualification, not an official new Silverbox score.

## Data boundary

Use the existing source-hash-pinned `SNLS80mV.mat` archive (MAT SHA-256
`5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4`).
A separate converter extracts only official training indices `[40650, 105712)`
into a 65,062-row big-endian input/output binary. The Java qualification receives
only that binary, never the official test rows. Raw-file reading needed for
extraction is separate from the experiment. No test score, target or simulated
test trajectory is computed in this qualification.

The first 48,000 rows fit parameters. The remaining 17,062 rows select the
model/arm. Every free simulation starts from exactly 50 measured output values;
all later feedback values are simulated, and the 50 prefix rows are unscored.
No new split, normalization, smoothing, filter or outlier treatment is introduced.

## Fixed comparison

Preserve the historical candidate menu and selection: output/input lag pairs
`(2,2), (2,4), (3,4), (3,8), (4,4), (6,8), (12,8)`, degrees 1 through 3,
with and without an implicit monotone cubic. Fit all 42 structures by the
existing QR equation-error initializer on the fitting prefix. Among finite
validation simulations, choose the fewest coefficients within 5% of the best
validation RMSE; break equal-size ties by error. The historical linear-only
menu (seven degree-1 non-implicit structures) is retained as a separate control.

For each selected structure compare its unchanged QR initializer with exactly
one free-simulation refinement using **only the 48,000 fitting observations**.
Use `PolynomialFeedbackRefinement.Options.defaults()` unchanged:
40 iterations, 400 objective evaluations, 100,000 samples,
8,000,000 Jacobian storage cells, 100,000,000 charged work units,
initial damping `1e-3`, convergence tolerance `1e-10`.

Choose the refined arm only when its validation RMSE is finite and strictly
lower than the initializer's. Exact ties and failures retain the initializer.
No refinements of alternative structures, tuning of options, additional restarts
or extra selection passes are part of this comparison. Validation is reused
from the historical structure selection, so its improvement is developmental
evidence and does not establish an unbiased external gain.

Freeze the selected arm in the result. Refit the chosen shape on all 65,062
training observations, then apply the same default refinement only if that arm
won validation. This is a separate fit with its own complete allowance. Keep its
status, initial/final fitting errors, work, evaluation counts and model, including
an unchanged QR fallback on exhaustion or numerical failure. Validation success
does not imply successful final refinement. No final model is tested here.

## Measurements and stopping

Keep every raw result, including resource limits and failures. Record both
validation errors, selected shape/arm, original fitting and final-refit
coefficients, optimizer evidence and the actual final model. Record source,
protocol and data hashes, Java/Maven versions, command, full log and elapsed time.
The paired selection/refinement stages are not described as equal-cost search:
QR menu selection, validation and final QR refitting keep their existing costs;
the refinement adds at most two explicit allowances. Charged work is simulated
output samples plus scalar sensitivity entries; QR arithmetic and selection
simulations remain outside that counter and inside wall time.

The experiment runs once after unit/SDK controls and strict Java compilation.
A separate exact replay may verify deterministic data fields; elapsed time is
not expected to match. Any implementation error or rerun is documented separately.
A positive validation result qualifies a frozen candidate for a later separately
requested official test evaluation; it does not change the published technical
report or submitted benchmark result.
