# Additional blind response laws
Freeze before examining the new implementation, its outputs or previous outcomes on these cases. The public six-family holdout from PR 1494 is a development panel in this follow-up. The six additional cases below are independently authored and hidden from the implementer until test output is final. No per-case search settings. Include every seed, retain the negative outcomes.

NumPy default_rng seeds 73, 819, 3307. Draw calibration parameters once in order frequency U[1.65,3.35], phase U[-1.15,1.15], ramp U[.32,.85], envelope U[.35,.95], and a random permutation of three inputs (same for every split in a draw/seed). For each case and split, use a fresh generator with seed seed+100000*(case index starting at 0)+10000*(split index starting at 0). Three independent features t,a,b: training/ID U[.1,3.9], U[.3,1.8], U[.4,1.6]; OOD U[3.9,4.8], U[.2,2.0], U[.3,1.8]. Respectively 256, 256, 256 rows. Laplace or Gaussian noise not added except where stated. Write unrounded binary-roundtrippable decimal CSV. Shuffle columns according to the frozen permutation. Same data paired between profiles.

A. affine amplitude and independent level on raw time: 5+ramp*b+(1.1+envelope*a)*cos(frequency*t+phase).
B. decaying envelope with independent level: 4+ramp*b+1.7*exp(-envelope*t)*sin(frequency*t+phase).
C. varying amplitude on a combined phase: 4+ramp*a+(1.2+envelope*b)*sin(frequency*(t-a)+phase).
D. independent chirp with affine level: 4+ramp*b+sin(frequency*t+envelope*t*t+phase).
E. clean control: 3+envelope*cos(frequency*t+phase).
F. negative control: independent U[1,8], drawn after feature values. No input information about target.

Use public SDK broad profile on PR 1494 and the new normal broad path. Freeze the model before reading external points. Report regular and relative selectors plus ex post best available candidate coverage, requiring one model to satisfy all 512 points at max relative error <=0.1 and also <=1e-6. Summarize by family, retaining max ID/OOD errors for selected relative models. No family-specific fallback, no retuning from these cases. Wall time diagnostic. Report public 240 task sweep on all four original draws and original six-family suite separately.
