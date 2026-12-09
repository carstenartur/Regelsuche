# Synthetic calibration and independent event confirmation

Freeze the driver, scoring code, reproduction command and this plan before the first solver run. The Java study estimates a single reference lag from calibration samples only. It then uses that one estimate for four different event tasks on a separate time interval. No event labels, sensor fault flags, event times, known lags or evaluation targets enter the estimator. This is a paired synthetic development experiment. It does not measure sensor reliability in the field.

Use 12 seeds (1202309 + 1033 i, i from 0 to 11), with the same random streams reused across scenarios. A positive lag means the reference measurement is later. For nonzero valid lags the injected magnitude is uniform on [0.078, 0.178), with six positive and six negative examples. The search bound is 0.27 in all cases. Calibration covers four time units around [−6, −2], using independent sensor noise and 28 irregularly placed smooth markers per trace. Event observations cover [−1, 1], using separate noise and event generators. Each mode has 12 calibration pairs.

| Group | Mode | Calibration conditions |
| --- | --- | --- |
| In range | ZERO, REGULAR | 513 samples on each side, zero or nonzero shift |
| In range | UNEQUAL | 513 primary and 401 reference observations |
| In range | JITTER | Unequal grids, timestamps independently perturbed by up to 19% of a sample |
| In range | INVERTED | Unequal grids, inverted reference gain |
| In range | GAPS | Unequal grids, two blocks of reference data removed |
| Negative control | FLAT, PERIODIC | Constant values or repeated sinusoid with period 0.14 |
| Negative control | UNRELATED | Independent realizations of the smooth marker process |
| Negative control | OUTSIDE | Injected lag ±0.41, outside the search bound |

The negative controls have no unique trustworthy delay within the allowed range. Count every estimate on these controls as a potentially unsafe acceptance. For in-range cases report the acceptance count, median and maximum absolute lag error over estimates, and number within 0.01 (one nominal sample on the coarser full grid). Count abstentions separately. Repeated uses of the same calibration do not add evidence about lag accuracy.

For each calibration, generate two quadratic sensor backgrounds on unequal time grids (245 and 207 points). Fit both using a constant, linear and quadratic basis. The primary Gaussian excursion has a variable sign, center, width and amplitude. The event sensor uses the same physical lag as its calibration and possibly inverted polarity. SHARED has a true pulse on both sensors. SINGLE_FAULT has the primary excursion only, which is a measurement error. COMMON_FAULT repeats SHARED observations but scores the excursion as a shared error. MIXED contains the true shared excursion plus a second, separate primary-only fault. The known correct target for SINGLE_FAULT and COMMON_FAULT is the primary background. For SHARED and MIXED the target includes the first pulse.

Compare direct event fitting (direct), confirmation assuming a shared clock (same), confirmation with estimated lag (aligned), and reference timestamps corrected with the true lag before fitting (oracle). The oracle is a diagnostic only. If the estimator abstains, aligned uses the exact same-clock result. This fallback is specific to the study. Report all-trial comparisons and accepted-only comparisons separately. Every error is the untrimmed RMSE on 512 new noiseless times inside the primary interval. A nonfinite prediction counts as infinite error. A failed fit stops the run. Count lower, tied and higher errors with absolute tolerance 1e-10. Do not select or exclude results by observed performance. Summaries separate genuine signal, single-channel and common-mode faults.
