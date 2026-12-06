# Prefix-conditioned angle forecasting protocol

Reuse the public, previously studied 45 Xu et al. recordings from revision
`cbf82673641ecd65e902ad5c38a048387649a2a0`. This is a new chronological
task on known recordings. Use the original five leave-one-length-out folds,
36 training and nine held-out runs each. Keep one sample per 0.15 s in
[0, 12) s, matching the existing frequency discovery experiment. No peak
labels or angular velocities enter any estimator.

1. Fit the production SDK frequency law using the 36 other runs. Freeze it.
2. Calibrate separate runs using their first 0.75, **1.50** (primary) or
   3.00 seconds. Estimate offset and sine/cosine coefficients only, keeping
   frequency fixed. All arms score exactly the same [3,12) second suffix
   (60 points per recording), regardless of prefix length.
3. Controls use the prefix mean, the fixed small-angle pendulum law
   sqrt(9.80665/L), its one-parameter version c/sqrt(L) calibrated using
   the 36 training runs, and a single-run sinusoid which fits its frequency
   from the held-out prefix alone. For the latter and for calibrating c,
   minimize least-squares error on a frequency grid 0.5..20.0 rad/s with
   0.1 steps and refine within one step of the best grid frequency.
   Apply the same linear waveform fit to each frequency. Use a prefix mean
   fallback on an unresolved fit and distinguish it in the raw output.
4. Record every series and arm, angular frequency, suffix RMSE in radians,
   aggregate pooled RMSE, per-record wins and per-length behavior.
   Compare at equal prefix and horizon. No model, prefix, or measurement
   window will be selected using held-out suffixes.
