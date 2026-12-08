# Frozen evaluation design

SNLS80mV, recorded data, official default split. The exploratory comparisons
on the training partition informed the candidate menu below. Freeze this
protocol before scoring the three official tests. The known Duffing circuit
motivates a polynomial output feedback and a monotone implicit cubic candidate.

Use the official training interval [40650,105712), retain its final 17,062
points for model selection. Fit on the first 48,000. Score free simulations
after 50 measured initialization samples. For each of the shape pairs
(output lags, largest input lag) (2,2), (2,4), (3,4), (3,8), (4,4), (6,8)
and (12,8), compare linear through cubic lag powers with and without a
monotone instantaneous cubic. Select the fewest coefficients within 5% of
the best validation RMSE, resolving ties by validation error. Refit this
shape on the entire training partition. Repeat the same selection with only
linear models as an ablation. Report all three official test RMSEs in mV.
Use no held-out response after initialization. The target of 0.772 mV applies
only to Arrow full. The official records have no bifurcating regime.

Separately generate quasi-steady stepped sinusoidal sweeps in both directions
from a forced cubic oscillator using a numerical ODE reference. Train on
complete sweeps at two drive levels and test at new levels. Compare a linear
model, cubic balance with the first harmonic, and cubic balance with first
and third harmonics using the same signals. Report amplitude and phase errors
and largest adjacent amplitude changes. The synthetic experiment is separate
from the recorded Silverbox scores.
