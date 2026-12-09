# Selecting a simpler formula without accepting an unbounded error

**SynEq 3275, seed 41871.** The previous selector chose rank 413 of 415. It passed one of 128 training points and none of 128 external points. The corrected selector chose rank 1, which passed all 128 training and all 128 external points and earned symbolic recovery. Neither the candidate pool nor its ordering changed.

## Paired results

The [protocol](protocol.md) separates a diagnostic replay from a new public development sample. The [solver](https://github.com/carstenartur/Regelsuche/commit/4d9cacf51f87ca3257746d2fb510657650437852) was frozen before generating the transfer data. The old and new builds use the `shared` profile and differ in the model comparison. We verified all 243,616 ranked entries in their original order, including duplicates. The primary numerical check requires every external prediction to be finite and within `1e-8 + 1e-6 * abs(reference)`. Symbolic recovery uses the organizer's evaluator, which also accepts certain additive or multiplicative differences.

| Sample | Choice | Numerical pass | Symbolic recovery | Extreme errors | Any nonfinite prediction |
| --- | --- | ---: | ---: | ---: | ---: |
| Earlier 448 draws | Previous | 178 | 97 | 28 | 18 |
| Earlier 448 draws | Revised | 179 | 98 | 22 | 14 |
| Separate 256 draws | Previous | 100 | 48 | 16 | 7 |
| Separate 256 draws | Revised | 102 | 49 | 12 | 4 |

An [extreme error](../projected-candidates/protocol.md) means a nonfinite prediction or external RMSE above a million times the response scale. The scale is the largest absolute deviation from the training median with a floor of `1e-12`.

**Separate sample.** Both runs completed on all 256 draws from 128 families. All 87,559 ranking entries were preserved. The selector changed its choice on 11 draws. No earlier numerical or symbolic success was lost. SynEq 2659 (99173) moved from rank 192 to 1 and from zero to 64/64 external hits. SynEq 2936 (41871) moved from rank 436 to 1 and from zero to 128/128. Only the former also gained symbolic recovery. Four extreme errors disappeared and none were introduced. The scaled RMSE improved on seven changed draws and worsened on four. On Korns 14 (41871) it rose from 0.00452 to 0.214. Neither choice passed that draw.

The first run took 59.60 seconds for fitting and export and the revised run took 60.39 seconds. The extra identity diagnostic, separate from organizer recovery, timed out on 20 and 21 draws respectively. There were no fit or organizer metric failures. Two draws of the same family are related. This public comparison does not establish a private contest ranking.

**Earlier sample.** The replay covers the two sets of draws in the [shared-expression study](../shared-subexpressions/README.md). All 156,057 entries were preserved and 21 choices changed. No earlier numerical or symbolic success was lost. Seven extreme errors disappeared and one was introduced. Scaled RMSE improved in 16 cases and worsened in five. The additional identity diagnostic timed out 41 times before and 40 times after the change. Of 189 draws with a passing candidate, ten still miss it. In these ten cases the chosen formula is already first in the ranking.

**Constructed controls.** In the [predefined sensitivity checks](controls/protocol.md) the two known failure modes improved from 0/18 to 18/18 each. The 72 other choices stayed the same, including non-first choices with weak effects or noise. Overall, 69/108 checks passed before and 105/108 after. The remaining three failures are scale variants of the same noisy draw with reversed rows and swapped columns. Each law uses only three independent draws. Four laws include supplied candidates, so these checks isolate model choice.

## Why the old rule can fail

Let $d_i$ be the simpler candidate's squared error minus the original validation winner's squared error on row $i$. If one point has excess loss $D>0$ and all the others have zero, the mean and its estimated standard error are **both** $D/n$ for $n>1$. Even an arbitrarily large error can therefore satisfy the paired one-standard-error rule.

The new decision on **each** fold is

$$\bar d \leq \min\left(\mathrm{SE}(d),\ \mathrm{MSE}_{\text{winner}}\right).$$

The second bound uses only the first-ranked fit as its reference. For nonnegative losses $L_i$, $\sum L_i^2\leq(\sum L_i)^2$, so the estimated standard error of their mean cannot exceed the mean itself. We use that upper bound to limit the cost of simplification. Equivalently, the simpler candidate's mean squared error can be at most twice the winner's on the same fold, and it must still pass the paired test. This heuristic makes no claim of statistical significance.

The implementation uses the same scaled residuals for both checks. Predictions within four units in the last place of each other are treated as equal before subtraction. An eight-ULP allowance on the mean loss scale protects the final comparison from rounding. A candidate must pass separately on interior and edge observations. Neither the complexity ordering nor the statistical flags reported by `CoefficientComparison` change. This correction applies to `parsimonious()` without enabling another profile.

## Limits of extrapolation

SynEq 81 (41871) is the new extreme error in the earlier sample. Both choices missed every external target. The rank-1 formula contains a reciprocal square root. Its radicand was positive on every training input and negative at 14 of the 64 external inputs.

A separate, exploratory replay using the existing `withExtrapolationSelection()` option on the 448 earlier draws changed nine selections, gained one numerical hit and reduced extreme errors from 22 to 19. It did **not** catch this draw. Its training-derived interval was approximately [−101.8513, −99.2563], while the external inputs extended from −102.0964 to −99.0568.

When the application can supply a feasible domain, `result.selectForDomain(probes, minimumResponse, maximumResponse)` checks it explicitly. In a retrospective diagnostic, 126 of 1,025 equally spaced probes on [−102.1, −99.05] gave a nonfinite result for rank 1. With finite bounds of ±`Double.MAX_VALUE`, the SDK returned rank 2, which was finite on all external points but still inaccurate. This interval was chosen after review and plays no role in the paired results.

## Reproduction

Use Java 25 and the [pinned public ERBench setup](../erbench/README.md#reproduktion-unter-linux-mit-java-25). Set `src` to the absolute path of the ERBench checkout, `before` and `after` to clean Regelsuche checkouts of [the parent](https://github.com/carstenartur/Regelsuche/commit/c1b05e94415b1b7824988d9f9dde6b0491510e50) and [the frozen change](https://github.com/carstenartur/Regelsuche/commit/4d9cacf51f87ca3257746d2fb510657650437852). Set `work` to a new absolute directory. Run the following in Bash from the checkout containing this report, using two available core IDs.

```bash
set -eu
report="$PWD/docs/research/parsimonious-selection"
export PYTHONPATH="$after/scripts/erbench:${PYTHONPATH:-}"
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 MKL_NUM_THREADS=1 SYMPY_GROUND_TYPES=python
mkdir "$work"
cd "$work"
python3 "$after/scripts/erbench/prepare.py" "$src" panel \
  --split development --skip-families 1800 --families 128
fit_selection_profile() {
  local build="$1" arm="$2" core="$3" classes
  (cd "$build" && mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile)
  classes=$(find "$build" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
  python3 "$build/scripts/erbench/fit.py" "$work/panel/train" "$work/$arm.tsv" shared \
    --core "$core" --seconds 45 --portfolio "$work/$arm-portfolio" \
    --java-classpath "$classes:$build/regelsuche-discovery-sdk/target/test-classes"
}
fit_selection_profile "$before" before 4
fit_selection_profile "$after" after 6
sha256sum before.tsv after.tsv {before,after}-portfolio/*.bin.tsv > frozen.sha256
python3 "$report/compare.py" verify
touch FROZEN
python3 "$report/compare.py" score "$src"
sha256sum --quiet -c frozen.sha256
```

The [evidence archive](evidence.zip) contains the transfer predictions, paired results and hashes, the earlier replay and both sets of controls. Rerunning the fits regenerates the full portfolios. The manifests identify the measured run. Timings and timeout diagnostics can vary.

To reproduce the earlier replay, regenerate the training matrices for ranks 532–595 and 728–791 using the [inner study](../inner-coefficients/README.md#reproduction), and both panels from the [shared study](../shared-subexpressions/README.md#reproduction). Use the same `shared` profile on both revisions. For the exploratory check run [DomainCheck.java](DomainCheck.java) on each panel after compiling the revised SDK. Set `train` to its training directory and `report` as above.

```bash
classes=$(find "$after" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" "$report/DomainCheck.java" "$train"/*.bin
```

The check reports one-based ranks, with zero for an abstention. Compare those rows in the corresponding revised portfolio. The `exploratory/` directory in the archive holds these ranks and the numerical outcomes. Neither the extra probes nor the diagnostic grid are part of the default choice.
