# Short events and measurement faults

This is a synthetic development study with a fixed driver. It does not estimate prevalence or accuracy on real instruments. The solver receives training inputs and measurements only. No event labels, shape parameters, fault masks, clean targets or evaluation times enter fitting. Input axes and output units are unchanged between arms. No tuning, exclusions or retries based on outcomes.

Twelve seeds (863101 + 2053 i for i from 0 to 11), two backgrounds and 13 cases give 312 paired fits. The backgrounds are a quadratic and a linear trend with a sine and a cosine. Each arm with supplied terms gets the same background terms and an implicit intercept. LS is ordinary least squares, HUBER is the original robust fit, EVENT allows additional localized terms. Report estimated event counts only for EVENT. Separately, on the 156 quadratic series, run standard search with robust fitting (SEARCH) and standard search with transient fitting (SEARCH_EVENT). Use the validation winner returned by best(), with no basis supplied. Every series contains 288 training rows, ordered by time. All seeds share the same random streams across scenarios for paired comparisons.

| Group | Cases |
| --- | --- |
| Negative controls | Exact background, independent Gaussian noise, AR(1) noise, scattered large errors, 11-row rectangular sensor offset, 11-row alternating burst |
| Signal | Gaussian pulse, squared hyperbolic secant, asymmetric compact polynomial, two opposite signed pulses, Gaussian with scattered errors, asymmetric pulse with sampling jitter |
| Identifiability check | A smooth sensor fault with exactly the same observations as the Gaussian pulse, but no real event in the evaluation target |

The training interval is [−1, 1]. Noise standard deviation is 0.018 and AR(1) correlation is 0.87. Scattered errors strike with probability 0.035. Pulse signs, centers, widths and amplitudes vary by seed. The source specifies the distributions. A smooth fault and a Gaussian event are deliberately observationally identical, so their two interpretations are reported separately.

Primary endpoint is untrimmed RMSE over 576 new, noise-free times inside the observation interval. Secondary endpoints separate event points from the background using a threshold of 10% of the primary amplitude in absolute true event contribution. No extrapolation is measured. A missing model or nonfinite prediction counts as infinite error. Report per-case and group medians, plus paired counts of lower, tied and higher errors, with an absolute tolerance of 1e-10. Also report training weights below 0.25 on uncorrupted event samples and on injected faults. Weight counts are descriptive and are not an event classifier. A skipped region or an unavailable weight is marked with a dash.

Run the Bash reproduction script with Java 25 and Python 3.9 or newer after compiling the Discovery SDK and its dependencies. The hashes in frozen.sha256 bind this protocol, the driver, the scoring script and the reproduction script before the first solver run.
