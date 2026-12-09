# Shared subexpressions in formula discovery

An intermediate expression can be useful in two places even if it is a poor predictor by itself. For instance, with $z=\log(u)+v$, a model can use $z$ both as a factor and inside a cosine,

$$y=a z\cos(z)+b\sqrt{u}+d.$$

The new optional generator searches for such reuse while constructing candidates. The [controlled study](controls/protocol.md) includes this example. The example is illustrative and is not one of the held-out results.

## Using the search

```java
var options = EquationSearchOptions.standard().withSharedSubexpressions();
var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
```

The option is independent of the other generators. For the [paired comparison](protocol.md) the `shared` competition profile adds just this option to `inner`. The usual validation, complexity and selection rules apply. Standard searches are unchanged.

1. Propose up to 512 intermediate expressions across the input axes, including arithmetic combinations, elementary functions and compositions. On 32 evenly spaced fitting rows, evaluate each proposed intermediate once per row in a temporary column.
2. Remove the variation explained by the intercept, the intermediate, its square, the original inputs and, in an additional pass, immediate nontrivial children. Screen additional terms singly and in pairs. After projecting out the remaining response, complementary terms have parallel or antiparallel residuals. A coarse hash proposes matches. Check the full direction and reject pairs whose cancellation would overwhelm the response. Denominator terms enter as products with the fitting response.
3. Refit up to 96 shortlisted supports on all fitting rows with the existing rank-revealing least-squares solver. Check the executable quotient, prune terms and require at least two distinct direct uses of the temporary column in the surviving expression. Substitute the original typed subtree and check every prediction again. Return at most 12 models with their full tree complexity. The SDK can share their repeated operations when preparing an evaluator.

This is a bounded search for nearly exact laws. It requires at least 36 fitting rows and at most eight inputs. It can miss useful coordinates, especially when probes are degenerate, terms are nearly collinear, a hash bin boundary separates two residuals or the expression needs several interacting intermediate variables. The denominator fit assumes a nonzero constant term after normalization. The tests on independent noise do not establish robustness to noisy measurements.

## Independent comparison

On **192 draws from 96 previously unused public ERBench families**, a passing formula was available in **91** cases, up from **84**. The unchanged selector chose all seven new hits. All seven came from the second panel. The first panel showed no numerical improvement. This is a public paired comparison and does not establish a private competition ranking.

The [protocol](protocol.md) was committed before the solver. We froze [the code](https://github.com/carstenartur/Regelsuche/commit/555a0c42117f27de40a9fe1757dddef93ccf0f81) before generating either panel. Each profile saw only anonymous training matrices. Both panels and both profiles had their prediction tables and all 384 rankings hashed before scoring. The first panel used ranks 440–487. The second combined 792–799, 864–879 and 1040–1063. Seventeen unused families remain.

A numerical pass requires finite predictions on every external point within `1e-8 + 1e-6 * abs(reference)`. Symbolic recovery uses the organizer's evaluator, which also accepts certain additive or multiplicative differences. The [extreme-error diagnostic](../projected-candidates/protocol.md) flags nonfinite predictions or very large scaled errors.

| Panel | Profile | Any passing formula | Numerical selection | Symbolic recovery | Extreme errors | Fit and export |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| First | inner | 42/96 | 40/96 | 18/96 | 2 | 23.025 s |
| First | shared | 42/96 | 40/96 | 19/96 | 2 | 28.098 s |
| Second | inner | 42/96 | 40/96 | 18/96 | 7 | 24.027 s |
| Second | shared | 49/96 | 47/96 | 20/96 | 7 | 29.496 s |
| Both | inner | 84/192 | 80/192 | 36/192 | 9 | 47.052 s |
| Both | shared | 91/192 | 87/192 | 39/192 | 9 | 57.594 s |

Each cell below gives gains / losses in draws, followed by gains / losses in distinct families in parentheses. Each family contributes two related draws.

| Comparison | Outcome | First | Second |
| --- | --- | --- | --- |
| inner → shared | Availability | 0 / 0 (0 / 0) | 7 / 0 (5 / 0) |
| inner → shared | Numerical selection | 0 / 0 (0 / 0) | 7 / 0 (5 / 0) |
| inner → shared | Symbolic recovery | 1 / 0 (1 / 0) | 2 / 0 (1 / 0) |

Timing excludes process startup and scoring. Across the two samples fitting and export took 22.4% longer for shared than for inner.

A family can gain a hit on one draw while already passing on the other. Counting each family once, the number with any passing formula on at least one draw rose from 51 to 54. The number with a passing selection on **both** draws rose from 31 to 35.

- All 67,365 previous ranking entries were retained in their relative order. Of 354 additional distinct expressions, 139 passed numerically. The additional solutions cover five families. The selected expression changed on 12 draws. There were no lost numerical or symbolic hits and the same nine extreme errors remain.
- For SynEq 2524, $z=\cos(v)$ occurs in $(u-1)z+\log(z)$. Both draws gained a numerical pass and a symbolic identity. The other new identity was SynEq 3295, seed 99173. The simpler expression $u+\log(u)-e^u-\cos(e^u)$ drops two spurious small terms. The earlier formula already passed numerically.
- For five of the seven new numerical hits the selected formula did not earn symbolic recovery. For example, SynEq 195 had a fitted weight of `2.3183100000002526` for `2.31831`. Overall the additional strict identity check rose from 32 to 35 successes. It timed out on 19 draws per profile. No fit or organizer recovery call failed, timed out or abstained. No candidate conversion was rejected and no invalid numerical expression was recorded.
- On 101 of the 192 draws neither profile supplied a passing candidate. Four more had one that the selector missed. The generator remains opt-in given the uneven improvement, the additional cost and the remaining extreme extrapolation errors.

## Development and transfer checks

The [earlier 256 draws](../inner-coefficients/README.md) were used during development. Of the 168 previous misses, 96 contained a repeated input-dependent operation in the reference tree. These observations informed the design. They are kept separate from the independent panels. The search itself receives only numeric inputs and targets.

| Version | Any passing formula | Numerical selection | Symbolic recovery | Fit timeouts |
| --- | ---: | ---: | ---: | ---: |
| Previous inner profile | 88 | 83 | 54 | 0 |
| First exploratory implementation | 92 | 86 | 54 | 1 |
| With additional branches and child terms | 91 | 85 | 55 | 0 |
| Frozen solver with cancellation check and distributed refit budget | 98 | 91 | 58 | 0 |

In the final replay there were ten new numerical hits across seven families, eight additional successful selections across five families and four additional symbolic recoveries across two families. None of the three outcomes lost an earlier success. All 87,971 previous ranked entries retained their relative order. Of 366 additional distinct expressions, 143 passed the numerical check, including alternatives on already solved cases. There are still 158 draws without a passing formula and seven more on which selection misses an available solution.

For example, the new generator recovers both draws of SynEq 1019 with $z=u+v$ and $y=\log(z)\sin(vz)$. In both draws of SynEq 2398 it finds $z=\sin(\log v)$ and $y=\log v+uz(u+z)$. In SynEq 943 the fitted weight near 1.20731 is accurate enough for the numerical test but the selected expression fails symbolic recovery. These examples come from the development set.

One selection failure deserves a separate investigation. For SynEq 3275, seed 41871, the first ranked model passes all 128 training and all 128 external points. The existing parsimonious selection chooses rank 413 of 415. It passes just one training point and no external point, with 64 nonfinite external predictions. The full ranking is in `retrospective/d67f63aba590ee7395678a8d.bin.tsv`. This comparison keeps the selector unchanged.

The [controlled extrapolation test](controls/protocol.md) uses 12 signal draws from four constructed families and three independent noise draws. It repeats each draw with a distractor moved to the first column. In **each** order the previous profile found and selected 3/12 signal laws and the new profile found and selected 12/12. Neither had a passing candidate on noise. Reordering the same inputs does not double the sample size. Each pass requires all 200 external predictions to agree within tolerance.

The archive stores the exploratory and intermediate results under `development/` and `intermediate/`, respectively. The frozen solver's replay is under `retrospective/` and its controls are in `controls/stable.tsv`. The initial timeout counts as a miss in its own row. The three versions were evaluated before the fresh data were generated.

## Reproduction

Use Java 25, Linux, Bash and the pinned Python dependencies in the [ERBench guide](../erbench/README.md#reproduktion-unter-linux-mit-java-25). Set `src` to an absolute path for the public ERBench revision in the [protocol](protocol.md) and `root` to a new absolute directory. Run from the repository root at the [frozen solver](https://github.com/carstenartur/Regelsuche/commit/555a0c42117f27de40a9fe1757dddef93ccf0f81). The two panels can run on separate cores. Set the core arguments to the available CPUs on the host.

```bash
set -eu
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 SYMPY_GROUND_TYPES=python
mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
classes="$classes:$PWD/regelsuche-discovery-sdk/target/test-classes"
panels=docs/research/shared-subexpressions/panels.py
for first in 440 792; do
  work="$root/$first"
  mkdir -p "$work"
  python3 "$panels" "$root" --source "$src" --panel "$first"
  arms=(inner shared)
  core=4
  if [[ "$first" == 792 ]]; then
    arms=(shared inner)
    core=6
  fi
  for arm in "${arms[@]}"; do
    python3 scripts/erbench/fit.py "$work/panel/train" "$work/$arm.tsv" "$arm" \
      --core "$core" --seconds 45 --java-classpath "$classes" --portfolio "$work/$arm-portfolio"
  done
  (cd "$work" && sha256sum {inner,shared}.tsv {inner,shared}-portfolio/*.tsv > frozen.sha256)
done
python3 "$panels" "$root" --scoring
for first in 440 792; do
  work="$root/$first"
  python3 docs/research/expanded-candidates/audit.py "$src" "$work" --workers 4 --comparison shared
  python3 docs/research/expanded-candidates/stress.py "$src" "$work" --comparison shared
  (cd "$work" && sha256sum --quiet -c frozen.sha256)
done
python3 - "$root/440" "$root/792" <<'PY'
from pathlib import Path
import csv
import sys

def rows(path):
    with path.open() as stream:
        return list(csv.DictReader(stream, delimiter="\t"))

for panel in map(Path, sys.argv[1:]):
    for arm in ("inner", "shared"):
        cases = {r["id"]: r for r in rows(panel / "availability.tsv") if r["arm"] == arm}
        scores = {r["id"]: r for r in rows(panel / "scores.tsv") if r["solver"] == arm}
        risks = {r["id"]: r for r in rows(panel / "stress.tsv") if r["solver"] == arm}
        assert len(cases) == 96 and cases.keys() == scores.keys() == risks.keys()
        print(panel.name, arm, sum(int(r["passing"]) > 0 for r in cases.values()),
              sum(int(r["extrapolation"]) for r in scores.values()),
              sum(int(r["recovery"]) for r in scores.values()),
              sum(int(r["extreme"]) for r in risks.values()),
              round(sum(float(r["fit_seconds"]) for r in scores.values()), 3))
PY
```

To regenerate the earlier 256 prediction lists, use the [previous panel preparation](../inner-coefficients/README.md#reproduction) with the two current profiles and stop before scoring. The new panel checker deliberately requires 48 families per panel. The [public rehearsal](../erbench/frozen-competition/rehearse.py) accepts `--profile shared`.

The [archive](evidence.zip) contains per-draw predictions, paired outcomes, timing, stress flags and SHA-256 manifests for both panels. The subset of candidates keeps every selected, passing, invalid or profile-specific normalized expression. Rerunning the audit regenerates the full lists including shared failures. The manifests identify the original files. Runtime fields and timeout diagnostics can vary on replay. The controlled and retrospective comparisons are stored separately.
