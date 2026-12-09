# Can partial regression uncover more equations?

The search generated a numerically passing formula on **77 of 256 draws**, up from **72**. The ordinary SDK choice passed on **68**, up from **64**. Symbolic recovery stayed at **29**. Both samples used previously unused public ERBench families. These numbers do not estimate a change to the private leaderboard.

## Independent comparison

The [protocol](protocol.md) fixes two non-overlapping samples of 64 families with two related draws per family. The solver was [frozen](https://github.com/carstenartur/Regelsuche/commit/20d32ab03bef14fce7a9fa4968825bb3d74a48e7) before generating either sample. The four selected-model tables and all 512 ranked lists were hashed before opening either scoring directory. Each fit used one logical CPU and 768 MiB of heap, with a 45-second limit. The second sample reversed the execution order. Fits and scoring used separate processes.

| Holdout ranks | Profile | Any passing candidate | Numerical selection | Symbolic recovery | Extreme errors | Fit and export |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| 600–663 | expanded | 34/128 | 30/128 | 13/128 | 9 | 17.015 s |
| 600–663 | projected | 35/128 | 31/128 | 13/128 | 8 | 19.622 s |
| 664–727 | expanded | 38/128 | 34/128 | 16/128 | 15 | 18.324 s |
| 664–727 | projected | 42/128 | 37/128 | 16/128 | 15 | 20.879 s |
| Both | expanded | 72/256 | 64/256 | 29/256 | 24 | 35.339 s |
| Both | projected | 77/256 | 68/256 | 29/256 | 23 | 40.500 s |

Numerical success requires a finite real prediction at **every** external point within `1e-8 + 1e-6 * abs(reference)`. The upstream symbolic metric scores only the selected model. The extreme-error definition uses training scale and is fixed in the protocol. Runtime increased by 14.6% in this trial, excluding startup and scoring.

| Paired outcome | First sample, gains / losses | Second sample, gains / losses |
| --- | --- | --- |
| Availability | 1 / 0 draws in 1 / 0 families | 4 / 0 draws in 3 / 0 families |
| Numerical selection | 2 / 1 draws in 2 / 1 families | 3 / 0 draws in 2 / 0 families |
| Symbolic recovery | 0 / 0 draws | 2 / 2 draws in 1 / 1 families |

The expanded profile supplied 81,982 ranked entries. The projected profile kept every entry in the same relative order and added 174 distinct expressions, of which 52 passed. Repeated successes within a draw count only once. There were no fit failures, abstentions, timeouts, unscorable expressions or organizer metric errors. The separate four-second identity diagnostic timed out 13 and 12 times on the first sample, then eight times per arm on the second.

## What changed

- Three of the five newly covered draws became numerical successes. The other two, SynEq 4742 and 4142 at seed 41871, still chose a failing model. Two more successes arose on already covered draws. One prior success on SynEq 2757 at seed 99173 was lost even though 19 passing expressions remained in its portfolio.
- Both draws of SynEq 561 recovered `x + cos(x) + log(x) * sin(x) + log(x) * cos(x)` numerically and symbolically. Both draws of SynEq 3338 retained numerical accuracy but lost symbolic recovery. The selected quotient used a coefficient of `-7.280560000000002` or `-7.280559999999999` in place of `-7.28056`. This suggests testing shorter decimal hypotheses independently.
- There are still 179 draws with no passing model and nine further misses with a passing alternative. The generator stays optional. The independent gain is smaller than the result on previously studied families.
## How the candidates are generated

```java
var options = EquationSearchOptions.broadSearch()
        .withJointCoordinatePairs()
        .withRecombinedResponses()
        .withExpandedCoordinateLaws()
        .withProjectedCoordinateLaws();
var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
var choice = result.parsimonious().or(result::best);
```

The last option runs an additional generator in the mathematical core. The previous candidates, their fit budgets and the two validation folds are retained. The new path sees only the fitting fold. It first fits a shared background of elementary functions. Two passes of orthogonalization remove that background from the response and each proposed interaction. The search can then recognize two terms that explain the remaining variation together, even when neither has a strong correlation with the original measurements. A second path looks for dependencies between ordinary columns and columns multiplied by the response. Such a dependency yields an equation of the form `N(x) = y D(x)`. The denominator may lack a constant term. The executable quotient must be finite and accurate on the fitting rows.

The method requires at least 36 fitting rows and at most eight input columns. It screens up to 1,024 possible interactions and refits up to ten active columns, with a fixed anchor for the quotient. A pivoted QR solve estimates coefficients. Small rational replacements are tried on the fitting fold. Every emitted expression must predict each fitting value within `1e-10 * max(abs(fit_y)) + 1e-9 * abs(y)`. This stringent filter targets clean observations. Performance on noisy physical measurements remains open. The limited basis and interaction pool can make success sensitive to column order.

## Development checks

The [earlier study](../expanded-candidates/README.md) provided 197 failures to investigate. In a retrospective replay of all 256 earlier draws, availability rose from 59 to 76, ordinary numerical successes from 58 to 72, and recovery from 29 to 33. All original ranked formulas and their relative order were preserved. Of the 17 newly covered draws, 14 also gained a successful selection. The remaining three illustrate why a larger portfolio alone does not guarantee success. These data informed development and are excluded from the new comparison.

In the first [constructed controls](controls/protocol.md), the projected generator recovered none of the 12 signal draws. In a nearly dependent design, projecting the original response independently onto each successive QR direction left spurious coefficients. Updating the response residual alongside the uncentered full-rank design restored all 12 cases in each of two column orders. All were selected at rank one. The previous profile solved none. Neither method solved any of the three independent noise controls. Permutations reuse observations and do not double the sample size. This is a regression test after a numerical repair.

## Reproduction

Use Java 25, Linux, Bash and the pinned Python dependencies in the [ERBench guide](../erbench/README.md#reproduktion-unter-linux-mit-java-25). Set `src` to an absolute path for the public ERBench revision in the [protocol](protocol.md) and `root` to a new absolute directory. Run from the repository root. The [frozen solver](https://github.com/carstenartur/Regelsuche/commit/20d32ab03bef14fce7a9fa4968825bb3d74a48e7) and the final branch use the same fitting code. Use the final branch for the supplementary stress command.

```bash
set -eu
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 SYMPY_GROUND_TYPES=python
mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
classes="$classes:$PWD/regelsuche-discovery-sdk/target/test-classes"
for first in 600 664; do
  work="$root/$first"
  mkdir -p "$work"
  python3 scripts/erbench/prepare.py "$src" "$work/panel" --split holdout --skip-families "$first" --families 64
  arms=(expanded projected)
  if [[ "$first" == 664 ]]; then arms=(projected expanded); fi
  for arm in "${arms[@]}"; do
    python3 scripts/erbench/fit.py "$work/panel/train" "$work/$arm.tsv" "$arm" \
      --seconds 45 --java-classpath "$classes" --portfolio "$work/$arm-portfolio"
  done
  (cd "$work" && sha256sum {expanded,projected}.tsv {expanded,projected}-portfolio/*.tsv > frozen.sha256)
done
for first in 600 664; do
  work="$root/$first"
  (cd "$work" && sha256sum --quiet -c frozen.sha256)
  python3 docs/research/expanded-candidates/audit.py "$src" "$work" --workers 4 --comparison projected
  python3 docs/research/expanded-candidates/stress.py "$src" "$work" --comparison projected
  (cd "$work" && sha256sum --quiet -c frozen.sha256)
done
```

For the retrospective replay use ranks 912 and 976 as the starting points in both loops. The [public rehearsal](../erbench/frozen-competition/rehearse.py) accepts `--profile projected`. Its default remains unchanged.

The [evidence archive](evidence.zip) contains the fit tables, hashes, per-draw outcomes, risk flags and summary for both new panels. The two control runs and the retrospective replay are separate. The audit regenerates every normalized candidate. To limit archive size the subset keeps each arm-specific, selected, passing or invalid expression and omits shared unselected failures. The `risk.tsv` columns correspond to `id`, `solver`, `scaled_rmse` and `extreme` in the stress output. Fit times and the independent identity diagnostic's timeout counts can vary on replay.
