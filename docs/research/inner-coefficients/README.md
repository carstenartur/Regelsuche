# Do inner coefficients recover missing formulas?

Across two previously unused public ERBench samples the new search found a numerically passing formula on **88 of 256 draws**, up from **82**. The SDK selected a passing formula on **83** draws, up from **78**. Symbolic recovery rose from **48 to 54**. Five of the six newly covered draws came from fitting weighted sums inside products or quotients. The other came from a continuous frequency inside a trigonometric function. Fitting and export took 16.6% longer. The option remains off by default.

## Independent comparison

The [protocol](protocol.md) specifies both samples, the ordering and the criteria. The [solver](https://github.com/carstenartur/Regelsuche/commit/e5e008eb0d1fb3b62708788c899333a1eaccb23d) was frozen before generating either sample. The four selected-model tables and all 512 ranked portfolios were hashed before opening either scoring directory. Each JVM used one logical CPU and 768 MiB of heap, with 45 seconds per draw. Search received only anonymous training matrices. Both draws in a family were retained. These data do not determine an official competition ranking.

A numerical pass requires finite real predictions at **every** external point within `1e-8 + 1e-6 * abs(reference)`. The upstream symbolic metric scores the selected expression. Extreme error denotes nonfinite predictions or external RMSE above a million times the maximum absolute deviation of training targets from their median, using a scale floor of `1e-12`.

| Holdout ranks | Profile | Any passing formula | Numerical selection | Symbolic recovery | Extreme errors | Fit and export |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| 532–595 | nested | 41/128 | 39/128 | 22/128 | 12 | 24.762 s |
| 532–595 | inner | 42/128 | 39/128 | 23/128 | 11 | 28.048 s |
| 728–791 | nested | 41/128 | 39/128 | 26/128 | 10 | 23.199 s |
| 728–791 | inner | 46/128 | 44/128 | 31/128 | 8 | 27.852 s |
| Both | nested | 82/256 | 78/256 | 48/256 | 22 | 47.961 s |
| Both | inner | 88/256 | 83/256 | 54/256 | 19 | 55.901 s |

Each cell below gives gains / losses in draws, followed by gains / losses in distinct families in parentheses. Each family contributes two related draws.

| Comparison | Outcome | 532–595 | 728–791 |
| --- | --- | --- | --- |
| nested → inner | Availability | 1 / 0 (1 / 0) | 5 / 0 (4 / 0) |
| nested → inner | Numerical selection | 1 / 1 (1 / 1) | 5 / 0 (4 / 0) |
| nested → inner | Symbolic recovery | 1 / 0 (1 / 0) | 5 / 0 (4 / 0) |

Timing excludes process startup and scoring. Across the two samples fitting and export took 16.6% longer for inner than for nested.

## What changed

- All six newly covered draws across five families became numerical successes. The first sample contributed one, the second five. Both draws of SynEq 1697 recovered the equivalent of `u + exp(sin(u)) * (sqrt(v) - sin(u))`. The two independent weights share a nonlinear factor.
- On SynEq 1480 at seed 99173 the continuous search found `sin(0.5707963267948939 + 8.04156 / u)`. The reference also contains a term with an exponential that is tiny in the sampled range. The candidate matched all 256 external measurements but did not recover the complete symbolic formula. An additional symbolic gain on SynEq 3122 at seed 41871 came from a previously covered draw.
- The one lost numerical selection was SynEq 3754 at seed 99173. The selected approximation matched all 64 training points within tolerance but missed 30 of the 64 external points. Three passing alternatives remained ranked. Neither selected formula recovered the symbolic law on that draw.
- All 87,225 baseline entries survived in their original relative order. The new search added 746 ranked entries. After normalization and deduplication within each draw, 716 new expressions remained, 291 passing. Multiple passing representations on a draw count once. The two samples yielded 11 and 16 changed selection strings.
- Every fit completed. No conversion errors, invalid candidate evaluations or organizer metric failures were recorded. The separate four-second identity check timed out eight times per profile in the first sample, then 15 and 14 times respectively in the second.
- The remaining 173 numerical misses comprise 168 draws without a passing expression and five with one or more passing alternatives. Most of the new coverage came from one sample. Further work should test whether repeated subexpressions can be shared across several terms, while keeping the selection robust to a change in input range.

## Using the new search

```java
var nested = EquationSearchOptions.broadSearch()
        .withJointCoordinatePairs()
        .withRecombinedResponses()
        .withExpandedCoordinateLaws()
        .withProjectedCoordinateLaws()
        .withShortDecimalCoefficients()
        .withNestedCoordinateLaws();
var result = RegelsucheDiscovery.discoverEquationsWithOptions(
        x, y, nested.withInnerCoordinateCoefficients());
var choice = result.parsimonious().or(result::best);
```

The example reproduces the comparison profile. The new option also works independently on `EquationSearchOptions.standard()`. Both generators run in the mathematical core, use only fitting observations and produce typed formulas that the SDK can prepare for evaluation. Both require at least 36 fitting rows and at most eight input columns. The ordinary validation and simplicity rules still select the model.

### Continuous parameters inside functions

For a candidate argument such as a product, ratio or difference, the search estimates an inner rate for an exponential or a sinusoid. It also tries waves with two independent weights, such as `sin(k u + h sqrt(v) + phase)`. At a trial frequency a linear fit to sine and cosine determines amplitude and phase. If folding the two columns into a single shifted wave loses precision at large angles, the search can retain the original two-column form.

For roots and logarithms, the search considers both orientations of the input. It measures the shift from the boundary of the real domain on the fitting rows. The square-root endpoint is tested separately because its derivative is singular. The function can also carry a multiplicative factor. A coarse shift can make the wrong factor look better, so the search narrows the shift interval before comparing structures.

On 32 probes a candidate needs a squared projection of at least 0.85 to reach the shortlist. At most six starts per function family go to the full fit. Up to 24 Gauss–Newton steps adjust the inner parameters. Each trial re-estimates the outer linear coefficients. A trial that increases squared error is shortened or discarded. The final executable formula must reproduce every fitting observation to numerical tolerance.

### Weights inside products and quotients

The second generator considers up to 96 shared factors and 256 terms on 24 probes. For products use `T = y` and `Z = f`. For quotients use `T = y f` and `Z = y`. In either case the search looks for a linear relation `T = a + b Z + c G + d H`, where each of G and H is an ordinary term or a term multiplied by Z. Removing the constant, Z and T leaves parallel residuals for G and H. A hash lookup proposes pairs for at most 64 full regressions and 12 accepted models. The reconstructed quotient is evaluated directly. A zero denominator cannot pass as a solution of a cross-multiplied equation.

For longer weighted sums, the existing projection solver fits many candidate columns together, removes weak terms and refits the remaining support. The product search reserves half the design budget for columns multiplied by the shared factor. This prevents a long list of elementary terms from crowding out the interactions. The supplemental pass stops after eight accepted formulas. All earlier ranked models and both validation folds remain available.

The bounded grammar can still miss a valid expression. A noisy observation, a poor starting frequency, severe cancellation or an unrepresentative screen can prevent recovery. The pointwise checks favor nearly exact data. Two fitted constants can agree numerically without establishing their symbolic identity.

## Development diagnostics

The earlier public ranks 312–439 informed the design. They are excluded from the independent comparison. Both variants below preserve the complete baseline ranking in its original relative order.

| Profile on earlier data | Any passing formula | Numerical selection | Symbolic recovery |
| --- | ---: | ---: | ---: |
| nested | 86/256 | 80/256 | 37/256 |
| Inner functions and paired factors | 88/256 | 82/256 | 37/256 |
| Final inner profile with longer sums | 92/256 | 86/256 | 39/256 |

The two initial gains came from a shifted logarithm with a multiplier on both draws of SynEq 2257. The inferred shift and amplitude agree closely, but the metric did not recover the symbolic expression. Longer sums brought four more numerical gains and two symbolic gains, including the numerator of `(-u + 2 v + sqrt(w)) / sin(w)`. There were no paired losses on these earlier draws. The archive keeps both development runs separate.

The [constructed controls](controls/protocol.md) used 12 signal draws and three independent noise draws in two column orders. The nested profile supplied a passing candidate on 6/12 and selected one on 5/12 in each order. The new profile reached 12/12 for both measures in each order. The largest changes came from the shifted logarithm of a quotient and the cosine with independently weighted arguments. Neither profile passed any noise draw. Permuting columns tests the same observations twice and does not double the sample size.

## Reproduction

Use Java 25, Linux, Bash and the pinned Python dependencies in the [ERBench guide](../erbench/README.md#reproduktion-unter-linux-mit-java-25). Set `src` to an absolute path for the public ERBench revision in the [protocol](protocol.md) and `root` to a new absolute directory. Run from the repository root. The [frozen solver](https://github.com/carstenartur/Regelsuche/commit/e5e008eb0d1fb3b62708788c899333a1eaccb23d) and the final branch use the same fitting code.

```bash
set -eu
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 SYMPY_GROUND_TYPES=python
mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
classes="$classes:$PWD/regelsuche-discovery-sdk/target/test-classes"
for first in 532 728; do
  work="$root/$first"
  mkdir -p "$work"
  python3 scripts/erbench/prepare.py "$src" "$work/panel" --split holdout --skip-families "$first" --families 64
  arms=(nested inner)
  if [[ "$first" == 728 ]]; then arms=(inner nested); fi
  for arm in "${arms[@]}"; do
    python3 scripts/erbench/fit.py "$work/panel/train" "$work/$arm.tsv" "$arm" \
      --seconds 45 --java-classpath "$classes" --portfolio "$work/$arm-portfolio"
  done
  (cd "$work" && sha256sum {nested,inner}.tsv {nested,inner}-portfolio/*.tsv > frozen.sha256)
done
for first in 532 728; do
  work="$root/$first"
  (cd "$work" && sha256sum --quiet -c frozen.sha256)
  python3 docs/research/expanded-candidates/audit.py "$src" "$work" --workers 4 --comparison inner
  python3 docs/research/inner-coefficients/attribution.py "$work"
  python3 docs/research/expanded-candidates/stress.py "$src" "$work" --comparison inner
  (cd "$work" && sha256sum --quiet -c frozen.sha256)
done
```

For a retrospective replay use ranks 312 and 376 in both loops. The earlier baseline tables are also in the [previous report](../nested-recovery/README.md). The [public rehearsal](../erbench/frozen-competition/rehearse.py) accepts `--profile inner`.

The [evidence archive](evidence.zip) contains per-draw predictions, paired outcomes, timing, stress flags and SHA-256 manifests for the two independent samples. The candidate subset keeps each arm-specific, selected, passing or invalid normalized expression. Rerunning the audit regenerates the full lists including shared failures. The manifests identify the original files. Runtime fields and timeout diagnostics can vary on replay. The constructed controls and the two retrospective comparisons are stored separately.

The [attribution script](attribution.py) writes `sources.tsv` after the portfolio audit. It checks all generators of each passing expression on newly covered draws, including short decimal variants. The archive additionally retains `attribution.tsv` for every passing new representation. The supplementary scripts belong to the final branch.
