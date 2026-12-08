# Silverbox result for curator review

The Regelsuche discovery SDK selects and refits a polynomial feedback model on the official training partition. Each rollout uses the input sequence and the first 50 measured outputs. All later feedback comes from simulated outputs. The cubic feedback candidate was motivated by the known electronic Duffing oscillator. All numerical coefficients and the choice among candidate shapes were learned on training data. The selection rule was frozen before evaluating the test outputs.

| Submission field | Value |
|---|---|
| Author names | Carsten Hammer |
| Method name | Regelsuche implicit polynomial feedback |
| Technical report | [Silverbox study](https://github.com/carstenartur/Regelsuche/blob/d11599a2e5422d0ca4616077a4cd21b2aab64a46/docs/research/silverbox/README.md) |
| Code repository | [carstenartur/Regelsuche](https://github.com/carstenartur/Regelsuche) |
| Model implementation commit | `d11599a2e5422d0ca4616077a4cd21b2aab64a46` |
| Benchmark system | Silverbox |
| Free-run test RMSE in mV | [0.247; 0.326; 0.252] (multisine, full arrow, arrow without extrapolation) |
| Approximate training time | Select the form interval containing the measured **feedback selection and refit** time in the qualification log. |
| Training platform | Use the CPU, RAM and Java version recorded by the same run in `training-platform.txt`. |
| White- to black-box rating | 6 of 10 (proposed self-assessment). Duffing physics motivates the model family. The data determine lag orders, polynomial degree, coefficients and whether the instantaneous cubic is used. |
| Author remarks | Training and validation use the provided 65,062-sample training split. The first 48,000 samples fit candidates. The validation tail selects the smallest model within 5% of the best validation RMSE. The selected 20-coefficient model is refitted on all training samples. Free-run scoring excludes the 50-sample initialization window for each official test. |

The organizer also requests a contact email and states that submitted details may be published after review. The address is supplied directly on the form by the submitter. The result is subject to curation. [Submission form](https://forms.gle/1FNGkpZ5X7kf6ibw7) · [Results reporting](https://www.nonlinearbenchmark.org/results-reporting)

## Reproduce the values on the form

On a Linux machine with Java 25, Maven, Python, curl and unzip, install the organizers' loader at its pinned revision in a Python virtual environment. From the repository root run

```sh
python -m pip install git+https://github.com/MaartenSchoukens/nonlinear_benchmarks.git@f9fb3883086870a27b31917ccde1f78c95d53cb2
bash docs/research/silverbox/qualify.sh
```

The runner verifies the original ZIP and measurement file, refits both Java models, measures the duration of model selection and training, and applies the organizer's Python loader and RMSE to the exported coefficients. The independent Python simulator takes only the permitted measured prefix. The replay compares all six scores with the Java run and the frozen report with an absolute tolerance of 0.0000001 mV. A second check refits the same shapes via SVD. The output directory defaults to `target/silverbox-qualification`. Passing its path as the first argument allows reuse of the checked original download.

The recorded circuit was measured by T. Wigren and J. Schoukens, *Three free data sets for development and benchmarking in nonlinear system identification*, European Control Conference, 2013. The scoring protocol is described by Schoukens et al., *Benchmarking for nonlinear system identification: Submission platform and baseline results*, 2026. [Benchmark](https://www.nonlinearbenchmark.org/benchmarks/silverbox) · [Scoring example](https://github.com/MaartenSchoukens/nonlinear_benchmarks/blob/f9fb3883086870a27b31917ccde1f78c95d53cb2/submission_examples/silverbox.py) · [Benchmark paper](https://doi.org/10.1017/dce.2026.10067)
