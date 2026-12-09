# Synthetic validation of residual weighting

Freeze the driver, cases and outcomes before fitting. Compare ordinary least squares (LS), robust fitting with the residual median absolute deviation alone (MAD), and robust fitting with the automatic spectral check (AUTO). The latter can fall back to MAD. Both robust variants retain all rows. All three arms have the same supplied bases and an intercept. They measure coefficient estimation with a known structure.

Use two signals on 256 evenly spaced times from −1 to 1. The quadratic is $0.36+0.92t-0.47t^2$. The harmonic signal is $-0.25+0.16t+0.8\sin(17.3t)-0.55\cos(41.8t)$. Reuse the same 12 seeds, 15013 + 1009i for i from 0 to 11, across the two laws and eight cases. These 192 paired trials share noise streams across cases.

| Case | Observations |
| --- | --- |
| CLEAN | Exact signal |
| WHITE | Independent Gaussian noise with standard deviation 0.02 |
| SPIKES | WHITE plus isolated signed errors of magnitude 0.6 to 1.4 with probability 0.04 |
| COLORED | Stationary Gaussian AR(1) noise, correlation 0.9 and marginal standard deviation 0.02 |
| GAPS | Every seventh row omitted, white noise and spikes as above on retained rows |
| JITTER | Time jitter up to 0.2 grid steps, white noise and spikes as above |
| BIAS | WHITE with systematic offset +0.10 |
| TRANSIENT | A genuine Gaussian pulse of height 0.65, center 0.22 and width 0.018 plus WHITE. The pulse is deliberately absent from the supplied bases and present in the test target |

For the quadratic law also run the standard SDK search with and without robust fitting (STANDARD and ROBUST). Supply no bases or transfer models. Evaluate the regular parsimonious choice, falling back to the first rank if absent. This measures the effect of generating and selecting hypotheses, independently of the direct basis fits.

Measure untrimmed RMSE against the true signal on all 512 cell midpoints of [−1.25, 1.25]. Missing or nonfinite predictions count as infinite error. Report per-case median RMSE by arm, paired wins and losses with a numerical tie tolerance of 1e−12 in normalized units, scale source and estimate, and how often the final weight falls below 1−1e−9 or below 0.25. Count injected errors separately. A low weight is a diagnostic, not proof of corruption.

For AUTO versus MAD, count paired wins, ties and losses within each case. Report the median of the per-draw AUTO/MAD RMSE ratios on that case, excluding exact or practically zero denominators (MAD RMSE ≤ 1e−12) and showing how many ratios remain. Include all AUTO decisions in the primary comparison. Separately report the same ratios on the subset that actually used the FFT and count how often AUTO uses FFT, MAD or the exact-fit path. Compute median absolute relative scale errors against 0.02 only on WHITE, where residual noise is the injected independent Gaussian process. No other case contributes to that scale-accuracy comparison.

For seed 15013 only, repeat each case and law at response multipliers 1e−9 and 1e9, then shuffle the original rows. These 48 checks are separate from the primary trials. Normalize predicted values and scale estimates by the response multiplier. The fixed reference signal, affected-row mask and test outcomes never enter fitting or selection.

Run with Java 25 and `study` set to the absolute directory containing this file.

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" "$study/NoiseStudy.java" > "$study/noise.tsv"
```
