# Candidate availability on eight external ERBench families

After freezing the solver and the [public comparison protocol](https://github.com/carstenartur/Regelsuche/blob/bbb55c0a92bb9c0cd691f94769cc0ff63ed6b270/docs/research/recombined-response/external-protocol.md), the two Java profiles trained on identical anonymized matrices for 16 draws from eight public ERBench families. Both profiles selected exactly the same expressions on all 16 draws. No selected expression achieved official symbolic recovery or passed the strict external numerical criterion. This sample covers public development-partition ranks 1440 to 1447. It is disjoint from the holdout partition used in the other studies.

| Measured outcome | Existing joint profile | Joint plus recombination |
| --- | ---: | ---: |
| Completed fits | 16/16 | 16/16 |
| Selected official recoveries | 0/16 | 0/16 |
| Selected strict extrapolations | 0/16 | 0/16 |
| Draws with any numerically passing ranked candidate | 0/16 | 0/16 |
| Ranked candidates, including duplicates | 5,307 | 5,435 |
| Fresh recombined candidates, selected / ranked | — | 0/128 |
| Summed fit and ranking export time, one CPU | 3.99 s | 4.88 s |

Every additional candidate could be scored. None passed the same strict numerical threshold as the ordinary selected result. Changing the final selector alone would therefore yield zero additional numerical recoveries on this panel. For example, the published reference for SynEq 1554 contains a logarithm applied to a cosine, together with a square. The two-child sum/product generator cannot represent that nesting by taking one primitive nonlinear response per child. This post-scoring observation did not alter the generator.

The [selected scores](scores.tsv) include the upstream symbolic metric, exact identity diagnostic and strict extrapolation. Identical predictions within each draw were evaluated once by the paired scorer. The [per-draw counts](availability.tsv) include unscorable expressions. The [ranked candidate archive](candidates.tsv.gz) has one line per candidate with original rank, family, expression, training checksum and external numerical result. The ordinary selections and timings for both the [existing profile](joint.tsv) and the [extended profile](recombined.tsv) were frozen before evaluation.

## Reproduction

Use the pinned source checkout and Python dependencies from the [ERBench guide](../../erbench/README.md#reproduktion-unter-linux-mit-java-25). The observed environment used Java 25, Python 3.12.16, NumPy 2.3.5, SymPy 1.14.0, SciPy 1.17.0, pandas 2.2.3, scikit-learn 1.8.0 and zss 1.2.0. In the following commands, assign `src` to the clean upstream checkout and `work` to a new directory. Run from the repository root.

```sh
mkdir -p "$work"
python scripts/erbench/prepare.py "$src" "$work/panel" --split development --skip-families 1440 --families 8
mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile
classes=$(python -c 'from pathlib import Path; print(":".join(str(p.resolve()) for p in [*Path(".").glob("*/target/classes"),Path("regelsuche-discovery-sdk/target/test-classes")]))')
for arm in joint recombined; do
  python scripts/erbench/fit.py "$work/panel/train" "$work/$arm.tsv" "$arm" \
    --java-classpath "$classes" --portfolio "$work/$arm-portfolio"
done
python docs/research/recombined-response/portfolio.py "$work/panel/scoring" "$work"
python scripts/erbench/paired_score.py "$src" "$work/panel/scoring" "$work/scores.tsv" \
  "$work/joint.tsv" "$work/recombined.tsv"
```

The archived symbolic evaluation used four independent processes, each calling the same paired scorer with `--case-index` for one complete draw. One wall-time trial per arm does not establish a general runtime ratio.
