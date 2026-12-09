# Silverbox result for curator review

The Regelsuche discovery SDK selects and refits a polynomial feedback model on the official training partition. Each rollout uses the input sequence and the first 50 measured outputs. All later feedback comes from simulated outputs. The cubic feedback candidate was motivated by the known electronic Duffing oscillator. All numerical coefficients and the choice among candidate shapes were learned on training data. The recorded selection protocol was committed before the archived models and results.

| Submission field | Value |
|---|---|
| Author names | Carsten Hammer |
| Method name | Regelsuche implicit polynomial feedback |
| Technical report | [Implicit Polynomial Feedback Identification for the Silverbox Benchmark, v1.0](https://doi.org/10.5281/zenodo.25021937) · [PDF](technical-report-v1.pdf) · [Markdown](technical-report-v1.md) |
| Code repository | [carstenartur/Regelsuche](https://github.com/carstenartur/Regelsuche) |
| Model implementation commit | `d11599a2e5422d0ca4616077a4cd21b2aab64a46` |
| Complete reproduction revision | `880936a8e992685b55866aee54c14ac7d27eda47` |
| Benchmark system | Silverbox |
| Free-run test RMSE in mV | [0.247; 0.326; 0.252] (multisine, full arrow, arrow without extrapolation) |
| Approximate training time | 1–60 sec. Feedback model selection and refit took 1.595 s. |
| Training platform | Ubuntu 24.04 x86-64, Intel Xeon 6975P-C, 15.33 GiB RAM (16,078,388 kB reported by Linux), Temurin OpenJDK 25.0.5.1. CPU training. |
| White- to black-box rating | 6 of 10 (proposed self-assessment). Duffing physics motivates the model family. The data determine lag orders, polynomial degree, coefficients and whether the instantaneous cubic is used. |
| Author remarks | Training and validation use the provided 65,062-sample training split. The first 48,000 samples fit candidates. The validation tail selects the smallest model within 5% of the best validation RMSE. The selected 20-coefficient model is refitted on all training samples. Free-run scoring excludes the 50-sample initialization window for each official test. |

The [recorded qualification](https://github.com/carstenartur/Regelsuche/actions/runs/48171529218/job/147850487804) reproduced RMSE values of 0.246541318532729, 0.326364950644111 and 0.251528075848501 mV. Its linear control scored 6.973, 14.389 and 6.630 mV. Both training times exclude Maven startup, data preparation and test simulation.

Carsten Hammer submitted the three rounded scores on 8 December 2026. The organizer’s form confirmed receipt and placed the entry under review for possible publication. A [second run on a fresh worker](https://github.com/carstenartur/Regelsuche/actions/runs/48171959893/job/147851966422) reproduced the reported scores. [Submission form](https://forms.gle/1FNGkpZ5X7kf6ibw7) · [Results reporting](https://www.nonlinearbenchmark.org/results-reporting)

## Dedicated technical report

The report dated 9 December 2026 gives the model equation, all fitted coefficients,
the equation-error estimator, the simulation-based structure selector and the
complete evaluation protocol. The original form submission linked the shorter
[study overview](https://github.com/carstenartur/Regelsuche/blob/d11599a2e5422d0ca4616077a4cd21b2aab64a46/docs/research/silverbox/README.md).
The dedicated report documents the same submitted model and results. Its
reproduction instructions distinguish the model revision from the later
qualification revision, which contains the complete official scoring runner.

## Reproduce the values on the form

On a Linux machine with Java 25, Maven, Python, curl and unzip, install the organizers' loader at its pinned revision in a Python virtual environment. From the repository root run

```sh
git checkout 880936a8e992685b55866aee54c14ac7d27eda47
python -m pip install git+https://github.com/MaartenSchoukens/nonlinear_benchmarks.git@f9fb3883086870a27b31917ccde1f78c95d53cb2
bash docs/research/silverbox/qualify.sh
```

The runner verifies the original ZIP and measurement file, refits both Java models, measures the duration of model selection and training, and applies the organizer's Python loader and RMSE to the exported coefficients. The independent Python simulator takes only the permitted measured prefix. The replay compares all six scores with the Java run and the frozen report with an absolute tolerance of 0.0000001 mV. A second check refits the same shapes via SVD. The output directory defaults to `target/silverbox-qualification`. Passing its path as the first argument allows reuse of the checked original download.

The recorded circuit was measured by T. Wigren and J. Schoukens, *Three free data sets for development and benchmarking in nonlinear system identification*, European Control Conference, 2013. The scoring protocol is described by Schoukens et al., *Benchmarking for nonlinear system identification: Submission platform and baseline results*, 2026. [Benchmark](https://www.nonlinearbenchmark.org/benchmarks/silverbox) · [Scoring example](https://github.com/MaartenSchoukens/nonlinear_benchmarks/blob/f9fb3883086870a27b31917ccde1f78c95d53cb2/submission_examples/silverbox.py) · [Benchmark paper](https://doi.org/10.1017/dce.2026.10067)
