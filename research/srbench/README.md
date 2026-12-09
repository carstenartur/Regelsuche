# Regelsuche in CAVA SRBench

The two directories `algorithms/regelsuche` and `experiment/methods/regelsuche` follow [the upstream contribution guide](https://github.com/cavalab/srbench/blob/1a15b21e78b2b2ae45e5c45679f53d00452e4b16/CONTRIBUTING.md). Copy them into an SRBench checkout under the corresponding directories. The installer fetches the Java SDK at commit `baea77640bc16cffa9809b93668ac769f0098efa`, builds it with Maven and installs its runtime JARs and expression reader into the active environment. The estimator returns the validated equation from the SDK and evaluates the submitted formula in its original units. The reported expression uses the original feature names.

With Java 25 and Maven 3.9.9 or later on PATH, run the same checks locally:

```sh
python -m venv .venv-srbench
. .venv-srbench/bin/activate
python -m pip install numpy pandas scikit-learn sympy pyyaml pytest pytest-order
bash research/srbench/verify.sh
```

The check uses the pinned CAVA checkout, the upstream method-layout checker and its two method test modules. It then runs Regelsuche and the upstream ordinary least-squares estimator on the vineyard and Strogatz shear-flow fixtures with seed 42, the same standard 75/25 splits and a harness limit of 45 seconds per fit. JSON results go to `target/srbench` or the directory set by `SRBENCH_RESULTS`. These small runs check integration and record held-out performance. An official comparative run covers many datasets and repeated seeds. For an offline rerun, use a checkout containing the pinned CAVA commit in `SRBENCH_REPOSITORY` and populate the Maven cache ahead of time.

`max_time` includes the startup of the single-CPU JVM. A timeout or absence of a validated equation fails the fit. Domain errors in a fitted formula remain visible when predicting.

## Held-out fixture results

| CAVA fixture | Training / test rows | Regelsuche test R² | Linear regression test R² |
| --- | ---: | ---: | ---: |
| `192_vineyard_small` | 15 / 5 | −1.73844 | 0.84402 |
| `strogatz_shearflow1` | 300 / 100 | 0.96674 | 0.18922 |

The vineyard fit selected a rational function with a nearby pole. On shear flow, the selected nonlinear formula improved the predictive score. Neither fixture establishes symbolic recovery or an overall SRBench ranking. [SDK fit and original evaluator output](https://github.com/carstenartur/Regelsuche/actions/runs/48173051233/job/147855765065)

The archived qualification at commit `381cb212c2d3723da07ec97a09b04f70f9332458` contains the four upstream result files. [Download the qualification outputs](https://github.com/carstenartur/Regelsuche/actions/runs/48173051233/artifacts/16224045486)
