# How often does the search generate a suitable equation?

Across two disjoint public ERBench samples the expanded search produced a passing expression on **59 of 256 draws**, up from **31**. The ordinary selector chose a passing expression on 58 draws, up from 30. The remaining 197 draws without a passing equation limit what a different ranking could achieve on these same portfolios.

## Results

The [primary protocol](protocol.md) and [confirmation protocol](confirmation/protocol.md) fix 64 families each, two related draws per family and the same fit budget. The [frozen solver](https://github.com/carstenartur/Regelsuche/commit/298b41fbc514348f3a83db837c336a06600b751c) received anonymous training matrices. Both model tables and all ranks were frozen before scoring each panel. The organizer's public recovery implementation scores only the selected equation. These results do not update a private leaderboard.

| Public sample | Profile | Passing candidate present | Selected numerical pass | Selected symbolic recovery | Fit and export |
| --- | --- | ---: | ---: | ---: | ---: |
| 912–975 | recombined | 23/128 | 23/128 | 8/128 | 17.20 s |
| 912–975 | expanded | 35/128 | 35/128 | 18/128 | 19.41 s |
| 976–1039 | recombined | 8/128 | 7/128 | 2/128 | 23.51 s |
| 976–1039 | expanded | 24/128 | 23/128 | 11/128 | 32.03 s |
| Both | recombined | 31/256 | 30/256 | 10/256 | 40.71 s |
| Both | expanded | 59/256 | 58/256 | 29/256 | 51.44 s |

- Every external point must have a finite real prediction with absolute error at most `1e-8 + 1e-6 * abs(reference)`. A numerical pass alone does not establish a symbolic identity.
- Availability and numerical selection gained the same 12 draws in six families and 16 draws in nine more families. No previously successful draw was lost on either measure. The 19 additional symbolic recoveries comprise 15 of those new numerical successes and four previously numerical-only successes. There were no symbolic losses.
- On both draws of SynEq 5079 the baseline had no passing expression. The new search recovered `log(x) * log(x + cos(x))` after the active input changed position. In the confirmation panel it also recovered `sin(u) * (sin(v) - sqrt(cos(w)))` for both column assignments of SynEq 3694.
- In both arms draw `c3729af0ccf1dfc522cd1e36` selected a failing `linked_rational` model at rank 1. Its first passing model, a residual refinement, was at rank 11. The remaining misses had no passing candidate.
- The two arms ranked 80,952 and 85,597 formulas. After competition conversion, the sum of distinct strings per draw increased from 76,742 to 81,147. All 4,405 additions were scored and 1,332 passed. No earlier string disappeared. Different strings can express the same law.
- All 512 primary and confirmation fits completed within 45 seconds each. There were no malformed candidates or organizer metric errors. The separate four-second identity check timed out 11 and 13 times on the first panel and 15 and 10 times on the second, in table order. Its timeouts can vary between runs. Times cover one trial on one logical CPU per fit, including portfolio export and excluding startup and scoring. They imply about 26% more total time in this run.

## SDK

```java
var options = EquationSearchOptions.broadSearch()
        .withJointCoordinatePairs()
        .withRecombinedResponses()
        .withExpandedCoordinateLaws();
var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
var choice = result.parsimonious().or(result::best);
```

The optional generator fits `m(x) L(a + b u(x) + c v(x))` in the mathematical core. Its dictionary interleaves nested functions, transforms of arithmetic terms, products and directional quotients, up to 768 finite nonconstant directions on at most 48 screening rows. It requires at least 36 fitting observations and at most eight inputs. With a unit multiplier it can screen every pair, including two late terms. Other multipliers use the first 48 anchors and up to 12 later anchors with high marginal correlation. A single-term fit can end the screen early. The search refits up to 16 structures on the fitting fold and checks restricted rational coefficients against the free fit. Sine and cosine use principal inverse branches. Both validation folds evaluate the forward law.

The previous search finishes first, preserving its candidate budget. The expanded search uses neither task IDs nor reference formulas. A subsequent correction to the separate relative-error choice prevents a stale rounded alternative from masking a new winner. A replay of all 256 expanded fits reproduced the frozen ordinary expressions, training hashes and every ranked portfolio byte for byte.

## Additional comparisons

The earlier `joint` profile selected 21 and 7 numerical passes and 8 and 2 symbolic recoveries. It was added after the primary comparison and specified in advance for confirmation. Its runs omit portfolio export.

An exploratory run combined the expanded generator with the existing [stability check](../erbench/stable-selection/README.md) and the existing competition median fallback. We counted a prediction as extreme if it was nonfinite or its external RMSE exceeded a million times `max(1e-12, max(abs(train_y - median(train_y))))`.

| Profile | Extreme on 912–975 | Extreme on 976–1039 | Selected numerical passes | Symbolic recoveries |
| --- | ---: | ---: | ---: | ---: |
| joint | 5 | 9 | 28 | 10 |
| recombined | 5 | 9 | 30 | 10 |
| expanded | 4 | 10 | 58 | 29 |
| expanded-stable | 1 | 7 | 58 | 29 |

Expansion alone removed three extreme errors and introduced three others. The additional stability check removed six without losing a successful draw here. A fresh comparison is needed before recommending a default change.

On the [earlier eight development families](../recombined-response/erbench/README.md), the baseline reproduced all 5,435 ranked expressions with their generators and ranks. Availability, numerical selection and symbolic recovery each improved from 0/16 to 6/16, including both draws of `x² + log(cos(x))` in SynEq 1554. These families were already known. The [synthetic controls](controls/protocol.md) improved from 0/12 to 12/12 for both availability and selection under each of two column orders. Neither arm passed any of three independent noise controls in either order. These checks are excluded from the public sample totals.

## Reproduction

Use Linux, Java 25, Maven and the Python dependencies in the [ERBench guide](../erbench/README.md#reproduktion-unter-linux-mit-java-25). Set `src` to a clean upstream checkout at revision `95bf15c27de68c3f170ca6140d2e4a811c60344f` and `root` to a new absolute output path. Run Bash from the repository root. The current checkout includes the subsequent stability experiment. For the frozen search revision omit the two exploratory commands after the paired comparison.

```bash
set -eu
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 SYMPY_GROUND_TYPES=python
mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile
classes=$(python3 -c 'from pathlib import Path; print(":".join(str(p.resolve()) for p in [*Path(".").glob("*/target/classes"),Path("regelsuche-discovery-sdk/target/test-classes")]))')
for first in 912 976; do
  work="$root/$first"
  mkdir -p "$work"
  python3 scripts/erbench/prepare.py "$src" "$work/panel" --split holdout --skip-families "$first" --families 64
  python3 scripts/erbench/fit.py "$work/panel/train" "$work/joint.tsv" joint --seconds 45 --java-classpath "$classes"
  for arm in recombined expanded; do
    python3 scripts/erbench/fit.py "$work/panel/train" "$work/$arm.tsv" "$arm" \
      --seconds 45 --java-classpath "$classes" --portfolio "$work/$arm-portfolio"
  done
  sha256sum "$work"/{joint,recombined,expanded}.tsv "$work"/{recombined,expanded}-portfolio/*.tsv > "$work/frozen.sha256"
  python3 docs/research/expanded-candidates/audit.py "$src" "$work" --workers 4
  python3 scripts/erbench/paired_score.py "$src" "$work/panel/scoring" "$work/three-scores.tsv" \
    "$work/joint.tsv" "$work/recombined.tsv" "$work/expanded.tsv"
  sha256sum --quiet -c "$work/frozen.sha256"
  python3 scripts/erbench/fit.py "$work/panel/train" "$work/expanded-stable.tsv" expanded-stable --seconds 45 --java-classpath "$classes"
  python3 docs/research/expanded-candidates/stress.py "$src" "$work"
done
```

For the historical replay use a separate directory, prepare with `--split development --skip-families 1440 --families 8`, run the two portfolio arms and add `--retrospective` to the audit. The [public rehearsal](../erbench/frozen-competition/rehearse.py) accepts `--profile expanded` and `--profile expanded-stable`. Its default remains `joint`.

## Evidence

The [evidence archive](evidence.zip) contains per-draw fit tables, training hashes, scores, availability counts, stability measurements and synthetic control results. The historical replay is separate. The frozen checksums cover the original fit tables and raw portfolios, with paths made relative. Fit times change on reruns. The primary panel's checksum list predates the additional joint run.

The audit writes all normalized expressions to `candidates.tsv.gz`. To keep the archive small, `candidates-subset.tsv` includes every arm-specific, selected or passing expression. Only shared, unselected failures are omitted. The first occurrence identifies the representative generator for each string. The selected rank and generator in `availability.tsv` come from the Java object selected, even when a duplicate appears earlier.
