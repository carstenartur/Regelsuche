# Do nested formulas and short decimals improve recovery?

On two previously unused public ERBench samples the nested search supplied a passing formula in **86 of 256 draws**, up from **76**. This covered ten additional draws in seven families. The ordinary SDK choice passed numerically in **80** draws, up from **70**, and recovered **37** equations by the organizer's symbolic metric, up from **28**. Short decimal alternatives alone produced no extra successes on either new sample. Both changes remain optional.

## Independent comparison

The [protocol](protocol.md) fixes the samples, budgets and criteria. The [solver](https://github.com/carstenartur/Regelsuche/commit/689686b0f6a4e72458329018cf0c97ffbb00c9e0) was frozen before either sample was generated. Each sample has 64 families with seeds 41871 and 99173. The six prediction tables and all 768 ranked portfolios were hashed before opening either scoring directory. Each fit used one logical CPU and 768 MiB of heap, with a 45-second limit. Each model saw only anonymous training matrices.

A numerical pass requires finite real predictions at **every** external point within `1e-8 + 1e-6 * abs(reference)`. The symbolic metric evaluates the selected expression. Extreme error means a nonfinite prediction or external RMSE above a million times the maximum absolute deviation of training responses from their median, using a scale floor of `1e-12`. These public trials establish no private leaderboard result.

| Holdout ranks | Profile | Any passing formula | Numerical selection | Symbolic recovery | Extreme errors | Fit and export |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| 312–375 | projected | 42/128 | 39/128 | 15/128 | 8 | 22.731 s |
| 312–375 | decimal | 42/128 | 39/128 | 15/128 | 8 | 22.729 s |
| 312–375 | nested | 47/128 | 43/128 | 18/128 | 7 | 24.964 s |
| 376–439 | projected | 34/128 | 31/128 | 13/128 | 10 | 21.416 s |
| 376–439 | decimal | 34/128 | 31/128 | 13/128 | 10 | 21.972 s |
| 376–439 | nested | 39/128 | 37/128 | 19/128 | 10 | 25.058 s |
| Both | projected | 76/256 | 70/256 | 28/256 | 18 | 44.147 s |
| Both | decimal | 76/256 | 70/256 | 28/256 | 18 | 44.701 s |
| Both | nested | 86/256 | 80/256 | 37/256 | 17 | 50.021 s |

Each cell below gives gains / losses in draws, followed by gains / losses in distinct families in parentheses. Each family contributes two related draws.

| Comparison | Outcome | 312–375 | 376–439 |
| --- | --- | --- | --- |
| projected → decimal | Availability | 0 / 0 (0 / 0) | 0 / 0 (0 / 0) |
| projected → decimal | Numerical selection | 0 / 0 (0 / 0) | 0 / 0 (0 / 0) |
| projected → decimal | Symbolic recovery | 0 / 0 (0 / 0) | 0 / 0 (0 / 0) |
| decimal → nested | Availability | 5 / 0 (4 / 0) | 5 / 0 (3 / 0) |
| decimal → nested | Numerical selection | 4 / 0 (3 / 0) | 6 / 0 (4 / 0) |
| decimal → nested | Symbolic recovery | 3 / 0 (2 / 0) | 6 / 0 (3 / 0) |
| projected → nested | Availability | 5 / 0 (4 / 0) | 5 / 0 (3 / 0) |
| projected → nested | Numerical selection | 4 / 0 (3 / 0) | 6 / 0 (4 / 0) |
| projected → nested | Symbolic recovery | 3 / 0 (2 / 0) | 6 / 0 (3 / 0) |

Timing excludes process startup and scoring. Across the two samples fitting and export took 1.3% longer for decimal and 13.3% longer for nested than for projected.

## What changed

- In nine of the ten newly covered draws the selected formula also passed. SynEq 5219 at seed 99173 had a passing candidate but the choice still failed. The tenth numerical gain came from a previously covered draw. Neither new sample lost a prior numerical or symbolic success.
- Both draws of SynEq 801 recovered a product of the form `log(u) * (sin(v) / w)^2`. Both draws of SynEq 1452 recovered `sqrt(log(u)) / (u/log(u) + 1)`. These examples come from the frozen choices. The search uses neither task names nor reference expressions.
- The initial 84,457 ranked entries remained in their original relative order in both subsequent profiles. After competition conversion and deduplication within each draw, decimal added 425 distinct expressions, 271 passing. Nested added a further 428, 283 passing. Multiple passing representations on a draw count once towards coverage. Decimal changed two selections. Nested changed another 43 relative to decimal.
- With nested enabled, 170 draws still had no passing expression and six more had a passing alternative that the SDK did not select. The larger remaining gap is in candidate generation. More varied arguments and inner coefficients warrant a separate test on unused families.
- Every fit completed. There were no abstentions, fit timeouts or unconvertible candidates. The organizer metric reported `Empty` for one shared prediction on SynEq 663 at seed 99173. Projected and decimal both retain zero for this case. Nested also scored zero. A separate replay of the three frozen predictions returned zero for each without an error. The original diagnostic and the replay are both archived. The separate four-second identity check timed out 10 times per profile in the first sample, then 16, 16 and 13 times respectively in the second.

## What the two options do

```java
var projected = EquationSearchOptions.broadSearch()
        .withJointCoordinatePairs()
        .withRecombinedResponses()
        .withExpandedCoordinateLaws()
        .withProjectedCoordinateLaws();
var decimal = projected.withShortDecimalCoefficients();
var nested = decimal.withNestedCoordinateLaws();
var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, nested);
var selected = result.parsimonious().or(result::best);
```

Both additions are optional and implemented in the mathematical core. The public experiment layers them as shown. Neither changes the built-in defaults.

**Decimal alternatives.** For a typed fit with at least one fitted parameter and no separate signal component, the solver tries rounding real literals to ten significant digits. It skips exponent subtrees, integers and subnormal values. A replacement must be within 16 representable double steps. On every fitting and validation row, the prediction must stay within 64 steps of the original and the absolute error may rise by at most 64 ulps of the response. The original stays ranked. Only a validated alternative of the previous parsimonious choice can take its place in this step. This recovers some short decimals. It cannot certify an unknown physical constant or distinguish two values below the resolution of the observations.

**Nested formulas.** The generator screens at most 24,000 expressions on 24 rows of the fitting fold. It first varies each elementary operation across the input columns. A tree can apply another function to a sum, difference, product or ratio of two transformed inputs. To combine trees, center both value vectors and remove their projections onto the centered response. For a law of the form `y = a + b f + c g`, the residual vectors for `f` and `g` are parallel up to sign. A small hash index finds possible partners. The full directions are then compared. Probes that were already collinear before projection do not use up a sum fit.

The same index can recognize products through `y/f` and shifted quotients through `y*f`. A separate fit handles a constant numerator over a shifted denominator. For products the final system uses `f` and `f*g` as columns so zero factors remain testable. The search tries small rational coefficients and also allows continuous estimates. It checks the reconstructed expression on **all** fitting rows in the original response units before the ordinary validation folds are used.

The search needs at least 36 fitting rows and supports up to eight inputs. It keeps at most four representatives per bucket, tries at most 96 full fits and returns at most 16 new models before decimal alternatives. Quantization, extreme scales, limited depth and a strict pointwise fitting tolerance can all exclude valid laws. The method is aimed at nearly exact data.

## Diagnostics on known data

The earlier ranks 600–727 were used to formulate the hypotheses. They are excluded from the independent results.

| Profile | Any passing formula | Numerical selection | Symbolic recovery |
| --- | ---: | ---: | ---: |
| projected | 77/256 | 68/256 | 29/256 |
| decimal | 77/256 | 68/256 | 35/256 |
| nested | 85/256 | 74/256 | 37/256 |

Decimal alternatives restored six symbolic successes without a loss. In both draws of SynEq 3338 the coefficient became `-7.28056` in place of `-7.280560000000002` or `-7.280559999999999`. The nested search added eight covered draws across four families. Numerical selection gained nine draws and lost three. Symbolic recovery gained five and lost three relative to decimal.

The three lost selections illustrate distinct failure modes. In SynEq 2485 a new square root of a quotient effectively replaced a signed denominator by its absolute value. One of 128 training observations already distinguished the two. The selected model missed 64 of 128 external points. In both draws of SynEq 3565 an algebraic rearrangement placed an exponential inside a logarithm. Its evaluation became nonfinite on 46 and 90 external points respectively. All previous choices were still present in the ranking.

The [constructed controls](controls/protocol.md) compare 12 signal draws and three independent noise draws in two column orders. The decimal profile found and selected 3/12 signal laws in either order. The first nested implementation achieved 12/12 and 11/12. Highly concentrated exponential columns exhausted the refit budget on the permuted case. After filtering collinear probes and interleaving input transformations, the frozen version found and selected 12/12 in each order. Neither profile passed any noise draw. These controls informed development. The second column order is a paired check on the same data.

## Reproduction

Use Java 25, Linux, Bash and the pinned Python dependencies in the [ERBench guide](../erbench/README.md#reproduktion-unter-linux-mit-java-25). Set `src` to an absolute path for the public ERBench revision in the [protocol](protocol.md) and `root` to a new absolute directory. Run from the repository root. The [frozen solver](https://github.com/carstenartur/Regelsuche/commit/689686b0f6a4e72458329018cf0c97ffbb00c9e0) and the final branch use the same fitting code.

```bash
set -eu
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 SYMPY_GROUND_TYPES=python
mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
classes="$classes:$PWD/regelsuche-discovery-sdk/target/test-classes"
for first in 312 376; do
  work="$root/$first"
  mkdir -p "$work"
  python3 scripts/erbench/prepare.py "$src" "$work/panel" --split holdout --skip-families "$first" --families 64
  arms=(projected decimal nested)
  if [[ "$first" == 376 ]]; then arms=(decimal nested projected); fi
  for arm in "${arms[@]}"; do
    python3 scripts/erbench/fit.py "$work/panel/train" "$work/$arm.tsv" "$arm" \
      --seconds 45 --java-classpath "$classes" --portfolio "$work/$arm-portfolio"
  done
  (cd "$work" && sha256sum {projected,decimal,nested}.tsv {projected,decimal,nested}-portfolio/*.tsv > frozen.sha256)
done
for first in 312 376; do
  work="$root/$first"
  (cd "$work" && sha256sum --quiet -c frozen.sha256)
  python3 docs/research/expanded-candidates/audit.py "$src" "$work" --workers 4 --comparison nested
  python3 docs/research/expanded-candidates/stress.py "$src" "$work" --comparison nested
  (cd "$work" && sha256sum --quiet -c frozen.sha256)
done
```

For a retrospective replay use ranks 600 and 664 in both loops. The earlier baseline tables are also in the [previous report](../projected-candidates/README.md). The [public rehearsal](../erbench/frozen-competition/rehearse.py) accepts `--profile decimal` and `--profile nested`.

The [evidence archive](evidence.zip) contains per-draw predictions, paired outcomes, timing, stress flags and SHA-256 manifests for the two independent samples. The candidate subset keeps each arm-specific, selected, passing or invalid normalized expression. Rerunning the audit regenerates the full lists including shared failures. The manifests identify the original files. Runtime fields and timeout diagnostics can vary on replay. The initial and final controls and the retrospective cases are stored separately.
