---
title: "Implicit Polynomial Feedback Identification for the Silverbox Benchmark"
subtitle: "Method, model selection, free-run evaluation and reproducibility in Regelsuche"
author: "Carsten Hammer"
date: "9 December 2026"
version: "1.0"
---

# Abstract

This technical report documents the method behind the Silverbox results submitted under the name **Regelsuche implicit polynomial feedback**. The method fits a finite set of scalar, discrete-time input/output models by linear least squares on an implicit polynomial equation. A chronological validation block selects a parsimonious model using free-run simulation error, after which the selected structure is refitted on the complete official training partition. The selected model has 20 coefficients, nine input taps, polynomial feedback from three output lags, and a monotone instantaneous cubic term. Using the official data loader and root-mean-square error calculation, the recorded qualification runs give **0.246541, 0.326365 and 0.251528 mV** on the multisine, full-arrow and arrow-without-extrapolation tests, respectively. Each test uses only its first 50 measured outputs for initialization. The corresponding selected linear control gives 6.973351, 14.389203 and 6.630419 mV. The report specifies the data partitions, regression design, numerical implementation, selection rule, fitted coefficients, software revisions and reproduction procedure. The candidate family was motivated by the known Duffing-like circuit; the result demonstrates identification within that family rather than discovery without physical prior knowledge. [1-9]

**Keywords:** nonlinear system identification; Silverbox; implicit polynomial model; free-run simulation; model selection; reproducibility.

# 1. Scope and contribution

Silverbox is an electronic benchmark with a linear dynamic component and cubic nonlinear feedback, commonly described as a realization of a Duffing oscillator. The measurement record and its original publication are supplied by the benchmark organizers. The current platform defines standardized partitions and evaluates models by free-run simulation. [1-4]

The purpose of this report is to make the submitted Regelsuche result understandable without requiring the reader to reconstruct the method from repository code. The scientific object being evaluated is a specific identification procedure: a finite polynomial feedback family, an equation-error least-squares estimator, a chronological simulation-based structure selector, and a final refit. It is not the entirety of Regelsuche's symbolic search system. The implementation is exposed through the discovery SDK and implemented in a reusable mathematical module. [5,6]

The practical contribution is a compact, explicitly specified and reproducible identification workflow. Its selected nonlinear model improves substantially over the linear control tested with the same data and selection rule. This report does not claim that polynomial feedback identification is a new model class, that the selected model is globally optimal, or that a result on this one benchmark establishes general superiority over other identification systems.

The original repository study also discusses synthetic forced-oscillator sweeps, harmonic projections, hysteresis and measurement planning. Those experiments use separately generated data and different algorithms. They are outside the present report and were not used to obtain the three submitted Silverbox scores. No FFT, neural network, language-model call or search over an unrestricted symbolic expression grammar is involved in the submitted Silverbox identification path. [5,6]

# 2. Data and evaluation protocol

## 2.1 Measurement record and preprocessing

The experiment uses `SNLS80mV.mat` from the organizers' Silverbox archive. Its `V1` channel is the input voltage and `V2` is the output voltage. The record contains 131,072 paired samples. The pinned official loader assigns a sampling frequency of 610.35 Hz. All fitting and simulation use the voltage values as stored; the reported error is converted from volts to millivolts. There is no filtering, detrending, output normalization or test-specific offset correction in this identification path. Numerical scaling inside the least-squares solver is undone when coefficients are returned. [3-7]

The Java input is a lossless conversion to interleaved big-endian double-precision input/output pairs. The preparation and qualification scripts verify the archive, MAT file and converted measurement bytes. Appendix B records the SHA-256 values. [6,7]

## 2.2 Official partitions and internal validation

Table 1 uses zero-based, half-open intervals in the original measurement arrays. A notation such as `[100,40575)` includes sample 100 and excludes sample 40,575. These are the default partitions of the pinned official loader, not its alternative frequency-domain realization mode. [4]

| Purpose | Original sample interval | Samples | Scored samples |
|:--|:--|--:|--:|
| Official training and validation | `[40650,105712)` | 65,062 | -- |
| Internal coefficient fit | `[40650,88650)` | 48,000 | -- |
| Internal validation | `[88650,105712)` | 17,062 | 17,012 |
| Multisine test | `[105712,127400)` | 21,688 | 21,638 |
| Full-arrow test | `[100,40575)` | 40,475 | 40,425 |
| Arrow without extrapolation | `[100,32100)` | 32,000 | 31,950 |

*Table 1. Data partitions. Each validation or test simulation is initialized with 50 measured outputs, which are excluded from its score. Sample counts follow directly from the specified intervals.*

The complete 65,062-sample training partition is the only source for coefficient fitting and model selection. Initially, the first 48,000 samples fit candidate models; the remaining 17,062 samples form a chronological validation block. After selection, the winning structure is fitted again to all 65,062 training samples. The reported internal validation error therefore belongs to the model fitted on the 48,000-sample prefix, not to an independently evaluated version of the final refitted model. [5,6]

The arrow-without-extrapolation segment is the first 32,000 samples of the full-arrow segment. The two arrow scores summarize overlapping data and must not be interpreted as independent repetitions.

## 2.3 Free-run score

Let a test segment contain $N$ input/output pairs. The simulator receives its entire input sequence and only the measured output prefix $y_0,\ldots,y_{49}$. For every later sample, output feedback uses the simulator's own previously generated values. The scorer retains the measured continuation solely to evaluate

$$
\mathrm{RMSE}_{\mathrm{mV}} = 1000\sqrt{\frac{1}{N-50}\sum_{t=50}^{N-1}(y_t-\hat y_t)^2}.
$$

The three submitted values follow the official order: multisine, full arrow, and arrow without extrapolation. This is free-run simulation after a permitted initialization prefix. Measured outputs are not supplied anew at each prediction step. The same initialization and scoring convention is used for internal validation. [4,6,7]

# 3. Model family and simulation

## 3.1 Implicit polynomial feedback equation

A candidate structure is specified by the number of output lags $n_a$, the largest input lag $n_b$, the highest output power $d$, and an indicator selecting the instantaneous cubic term. Its equation is

$$
\hat y_t+\gamma\hat y_t^3=c+\sum_{j=0}^{n_b}b_j u_{t-j}+\sum_{i=1}^{n_a}\sum_{p=1}^{d}a_{i,p}\hat y_{t-i}^{p}.
$$

For an explicit candidate, $\gamma=0$ and no cubic coefficient is fitted. For an implicit candidate, $\gamma$ is estimated and the candidate is accepted only if $\gamma\geq0$. The right-hand side includes an offset, linear input taps including the current input, and separate powers of each delayed output. It does not contain products between different lags, input-output cross-products, nonlinear input powers or an explicit stochastic noise model. [5]

The number of fitted coefficients is

$$
K=1+(n_b+1)+n_a d+I_{\mathrm{implicit}}.
$$

Here $I_{\mathrm{implicit}}$ is one for an implicit candidate and zero otherwise. The selected structure is $(n_a,n_b,d)=(3,8,3)$ with the implicit term, giving $K=20$. The maximum lag is eight samples. Appendix A gives the complete final coefficient vector. [5,6]

The known cubic-feedback physics motivated this family. The data determine which of the offered structures is selected and determine all numerical coefficients. The resulting discrete-time coefficients should not be read as uniquely identified physical circuit constants.

## 3.2 Solving the implicit step

For a fixed right-hand side $r_t$, define $f(x)=x+\gamma x^3$. For $\gamma\geq0$, its derivative is $f'(x)=1+3\gamma x^2\geq1$. Together with its limits at positive and negative infinity, this implies exactly one real solution to $f(x)=r_t$. This argument establishes the well-defined scalar inversion at each time step. It does not establish stability of the complete recurrent system.

The Java implementation handles $\gamma=0$ directly. Otherwise it solves for the absolute root, starting from the upper bound

$$
z_0=\min\left(|r_t|,\frac{\sqrt[3]{|r_t|}}{\sqrt[3]{\gamma}}\right),
$$

and applies at most 12 Newton steps, stopping early when the floating-point iterate no longer changes. It restores the sign of $r_t$ afterward. Non-finite simulated values cause the remaining trajectory to become invalid. [5]

The separately implemented Python replay uses the closed-form inverse, for $\gamma>0$,

$$
\hat y_t=\frac{2}{\sqrt{3\gamma}}\sinh\left(\frac{1}{3}\operatorname{asinh}\left(\frac{3}{2}\sqrt{3\gamma}\,r_t\right)\right).
$$

The hyperbolic triple-angle identity verifies this expression. The different inversion methods provide a numerical cross-check of the rollout. [7]

# 4. Coefficient estimation and structure selection

## 4.1 Equation-error least squares

For a structure with history length $h=\max(n_a,n_b)$, the fitting routine constructs one regression row for each training index from $h$ onward. A row contains the constant 1, the input taps, the separate powers of measured delayed outputs, and, for an implicit candidate, the additional regressor $-y_t^3$. The target is the measured current output $y_t$. With this feature matrix $\Phi$ and coefficient vector $\theta$, the fit solves

$$
\theta^*=\operatorname{argmin}_{\theta}\|\Phi\theta-y\|_2^2.
$$

Equivalently, the residual being minimized is the difference between the right-hand polynomial and $y_t+\gamma y_t^3$, with measured outputs used throughout the regression design. The problem is linear in its coefficients even though the resulting recursive model is nonlinear. There is no iterative optimization of the free-run simulation error in this fitting step. [5]

The solver rescales each column without centering and normalizes its Euclidean norm. It also scales the response, performs column-pivoted QR with a second orthogonalization pass, solves the triangular system and reverses the scaling. A remaining normalized column norm squared at or below $10^{-20}$ triggers rank rejection when full rank is required. Non-finite designs or coefficients are rejected. An estimated negative $\gamma$ rejects an implicit candidate; it is not clipped to zero and no constrained least-squares solver is used. [5]

For the selected structure, the 48,000-sample prefix supplies 47,992 regression rows. The final 65,062-sample fit supplies 65,054 rows. No regularization penalty is added. Parsimony enters through the later structure-selection rule.

Because measured outputs appear in the regression matrix, and the implicit candidate also uses the noisy current output in $-y_t^3$, the estimator has an errors-in-variables issue. The present study does not derive unbiasedness, parameter confidence intervals or a noise-corrected estimator. Simulation-based validation tests the practical quality of the resulting trajectories but does not remove that statistical limitation.

## 4.2 Candidate menu

The frozen menu contains seven pairs $(n_a,n_b)$:

$$
(2,2),\ (2,4),\ (3,4),\ (3,8),\ (4,4),\ (6,8),\ (12,8).
$$

For each pair, the full search fits degrees one, two and three, each with and without the instantaneous cubic. This gives 42 candidate structures before numerical or sign-based rejection. The linear control uses the same seven lag pairs with degree one and no instantaneous cubic. Both arms use the same fitting data, validation segment, initialization and selection tolerance. [6]

The experiment does not isolate the effect of the instantaneous cubic from the effects of lag length and delayed quadratic/cubic terms. The control establishes the difference between the two offered model families as a whole; a dedicated component ablation would require further experiments.

## 4.3 Selection and final refit

For each admissible fitted candidate, the routine simulates the entire internal validation segment using its input sequence and 50 measured starting outputs. It computes the RMSE on the remaining 17,012 samples. Candidates with non-finite simulation error are excluded. If the best finite error is $E_{\min}$, the eligible set consists of candidates satisfying

$$
E_s\leq1.05 E_{\min}.
$$

From that set, the routine chooses the smallest coefficient count. Equal coefficient counts are resolved by the lower validation error; an exact remaining tie preserves enumeration order. The chosen structure is then refitted on all official training data. If that final fit is invalid, the routine returns no result. There is no test-error-based retry or selection fallback. [5]

The nonlinear arm selects the 20-coefficient implicit cubic structure. The linear arm selects $(n_a,n_b,d)=(2,2,1)$, with six coefficients. The stored validation scores are 0.23772072345442688 and 6.1678014014523335 mV, respectively. [6]

The recorded protocol fixes the menu, 48,000-sample prefix, 5% tolerance, refitting procedure and all test intervals. Its commit precedes the commit containing the fitted models and results. The code path does not use scored test outputs for fitting or selection. The Git record alone cannot prove that no earlier exploratory observation of this publicly available benchmark ever occurred; it should not be described as a blinded external evaluation. [6]

# 5. Results and computational cost

## 5.1 Submitted test results

Table 2 contains the official Python score calculation from the recorded qualification. The Java report differs only in the final floating-point digits. The values submitted to the platform were rounded to three decimal places. [7-9]

| Model | K | Multisine RMSE (mV) | Full arrow RMSE (mV) | Arrow, no extrap. (mV) |
|:--|--:|--:|--:|--:|
| Selected linear control | 6 | 6.973351 | 14.389203 | 6.630419 |
| Selected implicit polynomial feedback | 20 | 0.246541 | 0.326365 | 0.251528 |
| Submitted rounded feedback values | 20 | 0.247 | 0.326 | 0.252 |

*Table 2. Free-run test errors after the 50-sample initialization windows. K is the fitted coefficient count. Both fitted models use the same official training partition.*

The full-precision nonlinear scores reported by both recorded qualification runs are 0.246541318532729, 0.326364950644111 and 0.251528075848501 mV. The internal validation score is reported separately in Section 4.3 because it belongs to a different coefficient fit.

The lower errors support the usefulness of the selected nonlinear family on these test segments. They do not establish an error floor, quantify uncertainty across new measurement records, or demonstrate that further model complexity cannot improve the result. No statistical significance claim is made from the three segment scores.

## 5.2 Published comparison values

For context, the platform paper reports full-arrow Silverbox errors of 1.41 mV for its polynomial NARX baseline and 0.772 mV for its Gaussian-process NARX baseline in Table 6. Table 9 lists 0.26 mV for a polynomial nonlinear state-space result drawn from prior literature. The present 0.326365 mV result is below those two baseline values and above the listed state-space value. [2]

These are literature comparisons, not methods rerun in the present experiment. In particular, historical results can involve different identification protocols. The comparison therefore does not establish a current leaderboard rank, a matched-budget speed advantage or a new state of the art. The directly controlled comparison in this study is the linear-versus-polynomial comparison in Table 2.

## 5.3 Recorded training time

The first qualification run reports 0.256 s for linear selection and refitting, and 1.595 s for nonlinear selection and refitting. A second worker reports 0.265 s and 1.603 s, respectively, and reproduces all three submitted nonlinear scores. Both logs identify Ubuntu 24.04, an Intel Xeon 6975P-C CPU and Temurin OpenJDK 25.0.5.1. The first runner reports 16,078,388 kB of total system memory, approximately 15.33 GiB. This is the reported total system memory, not measured peak model memory. [8,9]

The timed region begins immediately before the Java discovery call and ends after structure selection and final refitting. It includes the validation simulations performed during selection. It excludes data acquisition and conversion, Maven startup and compilation, the later official test simulations, and the Python verification steps. The first run's Maven phase alone reports 35.490 s. Thus the 1.595 s figure is not end-to-end reproduction time. The two measurements support a short training time on the recorded machines, without constituting a systematic runtime benchmark.

# 6. Numerical verification and reproducibility

## 6.1 What was checked

The qualification performs three complementary checks. First, Java refits both models from the verified original data and exports their shapes, coefficients and scores. Second, Python reads the exported Java coefficients, simulates them using the analytic cubic inverse, and scores them with the organizers' loader and RMSE function. All six model/segment combinations are compared with the Java result and the archived report at an absolute tolerance of $10^{-7}$ mV. Third, a separate Python routine refits the two Java-selected shapes with NumPy/LAPACK least squares using SVD, then simulates and compares their scores at the same tolerance. [6,7]

The SVD check does not independently repeat the 42-candidate selection procedure. It checks coefficient estimation and simulation for the two already selected structures. In the first recorded run, the SVD full-arrow nonlinear score prints as 0.326364950656 mV, compared with 0.326364950644111 mV from the official scoring of Java coefficients. This agreement supports numerical consistency; it does not establish that the model assumptions are correct. [8]

The two CI workers are repeated executions of the project's procedure. They are not an independent scientific replication by an external research group. This report describes the archived measurements and the inspected implementation; it does not introduce a newly retuned model or replace the submitted scores.

## 6.2 Software provenance

Two repository revisions serve different purposes:

- **Submitted model revision:** `d11599a2e5422d0ca4616077a4cd21b2aab64a46`.
- **Complete reproduction revision:** `880936a8e992685b55866aee54c14ac7d27eda47`.

The later revision contains the qualification shell script and the official Python scoring wrapper. The fitted-model implementation and archived coefficient/result table are identical between the two revisions. The study test adds timing around the same identification call. A checkout of the submitted model revision alone does not contain the later qualification script. [5-7]

The official loader is pinned to commit `f9fb3883086870a27b31917ccde1f78c95d53cb2` of `MaartenSchoukens/nonlinear_benchmarks`. The recorded installation identifies package version 1.0.1, NumPy 2.5.5 and SciPy 1.18.1. The qualification pins the loader revision, but does not itself lock every transitive Python dependency. Archive checksums and numerical score assertions provide additional reproducibility checks. [4,7,8]

## 6.3 Reproduction commands

Use a Linux environment with Java 25, Maven, Python, Git, curl and unzip. The following commands start a separate checkout and Python environment. Java 25 must be selected for Maven. The original measurements are downloaded by the qualification script and are not redistributed with this report.

```sh
git clone https://github.com/carstenartur/Regelsuche.git
cd Regelsuche
git checkout 880936a8e992685b55866aee54c14ac7d27eda47
python3 -m venv .venv-silverbox
. .venv-silverbox/bin/activate
silverbox_loader=https://github.com/MaartenSchoukens/nonlinear_benchmarks.git
silverbox_revision=f9fb3883086870a27b31917ccde1f78c95d53cb2
python -m pip install "git+$silverbox_loader@$silverbox_revision"
bash docs/research/silverbox/qualify.sh
```

The runner writes `models.tsv`, `scores.txt`, `training-platform.txt` and `training.log` under `target/silverbox-qualification`, alongside the verified download and converted samples. Its first argument can select another output/cache directory, allowing the downloaded archive to be reused. The Maven invocation selects the optional `SilverboxStudyTest`; an ordinary build that skips this data-dependent test is not a Silverbox reproduction. [6,7]

For reference, the core Maven invocation inside the runner is:

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=SilverboxStudyTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -DsilverboxSamples="$PWD/target/silverbox-qualification/samples.bin" \
  -DsilverboxReport="$PWD/target/silverbox-qualification/models.tsv"
```

This call assumes that the preparation step has already produced the verified sample file. The shell runner also performs the official Python scoring and the independent SVD check; the Maven call alone does not replace those checks.

# 7. Interpretation and limits

The result demonstrates that a small, physically motivated candidate menu combined with inexpensive coefficient estimation and simulation-based validation can produce accurate free-run predictions on the official Silverbox segments. Its final model is explicit enough to inspect through a short equation and a 20-number coefficient vector.

Several limits govern that interpretation. The cubic family and lag menu are supplied by the experimenter, informed by the known system and training-partition exploration. The 5% parsimony tolerance is a specified design choice. Parameter estimation is based on equation error with noisy output regressors. There is no global recurrence-stability proof or uncertainty model. Validation uses a single chronological split, and final evaluation uses one public measurement record with overlapping arrow segments. The existing linear control does not determine the isolated contribution of each nonlinear term. The recorded runtime is narrower than complete setup and execution time.

Accordingly, the report supports the submitted numerical result and an auditable account of how it was obtained. It does not infer general-purpose scientific discovery performance, a globally best Silverbox model, or a method-independent speed ranking from this experiment.

# Appendix A. Complete final model

All coefficients below are the archived Java values after refitting the selected structures on all 65,062 official training samples. Inputs and outputs are in volts. Consequently $c$ has voltage units, $b_j$ and $a_{i,1}$ are dimensionless, $a_{i,2}$ has inverse-voltage units, and $a_{i,3}$ and $\gamma$ have inverse-square-voltage units. The implementation stores the left coefficient column from top to bottom, followed by the right coefficient column from top to bottom. [5,6]

| Term | Value | Term | Value |
|:--|--:|:--|--:|
| $c$ | -0.00299715527332096 | $a_{1,1}$ | 1.28219008974371 |
| $b_0$ | 0.042831548605980166 | $a_{1,2}$ | 0.012731511270432525 |
| $b_1$ | 0.396425366445031 | $a_{1,3}$ | -1.0239342309929138 |
| $b_2$ | 0.09106897922474061 | $a_{2,1}$ | -0.6486282112304486 |
| $b_3$ | 0.03959901349696515 | $a_{2,2}$ | 0.0045908282539553966 |
| $b_4$ | -0.03264683116131731 | $a_{2,3}$ | -1.0589555060165763 |
| $b_5$ | 0.02524439595555551 | $a_{3,1}$ | -0.18106577987393224 |
| $b_6$ | -0.015803486294386975 | $a_{3,2}$ | 0.0007942640085368099 |
| $b_7$ | 0.007562227018201817 | $a_{3,3}$ | 0.33598461949078967 |
| $b_8$ | -0.0023056397062695567 | $\gamma$ | 0.329838856558734 |

*Table A1. The 20 coefficients of the submitted nonlinear model.*

For completeness, the selected linear control is

$$
\hat y_t=c+b_0u_t+b_1u_{t-1}+b_2u_{t-2}+a_1\hat y_{t-1}+a_2\hat y_{t-2},
$$

with coefficients:

| Term | Value |
|:--|--:|
| $c$ | -0.002483073358384004 |
| $b_0$ | 0.049073086262536154 |
| $b_1$ | 0.3710148824843834 |
| $b_2$ | 0.045057914467280864 |
| $a_1$ | 1.4593044190399012 |
| $a_2$ | -0.9335776862128505 |

*Table A2. The six coefficients of the linear control.*

# Appendix B. Data and execution identifiers

**SHA-256 of the original Silverbox ZIP**

```text
2398dda503ac4c30f46c7a1ba09d8a8864d001cc71bbeb59f207a054cc592d8c
```

**SHA-256 of SNLS80mV.mat**

```text
5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4
```

**SHA-256 of the converted big-endian sample pairs**

```text
464675f5955b7db971509a68b046be85af61fe5d119baab8ccffb4a0222a86bc
```

The protocol was introduced at commit `488f5f1b6375c1c97edf59ee41aaab194f78cd3e`. Its direct child `ca0deee5583040e3f0f31e02ba4618df3f2e1517` introduced the implementation and archived results. The submitted model and later reproduction revisions are listed in Section 6.2.

The first recorded qualification ran at the pull-request integration commit `3de44dbaa96d4c60792834a4841c5cbddf66d84f`. The run and job identifiers are 48171529218 and 147850487804. The second recorded qualification has run and job identifiers 48171959893 and 147851966422. Both logs and the later permanent reproduction revision are linked below. The first run also uploaded the `silverbox-official-qualification` artifact with identifier 16222427122. CI logs and artifacts are supplementary evidence; the pinned repository scripts, data checksums and complete coefficients are the durable recipe for recomputation. [7-9]

# References and implementation sources

[1] T. Wigren and J. Schoukens. **Three free data sets for development and benchmarking in nonlinear system identification.** 2013 European Control Conference (ECC), pp. 2933-2938, 2013. [doi:10.23919/ECC.2013.6669201](https://doi.org/10.23919/ECC.2013.6669201).

[2] M. Schoukens, M. Champneys, G. I. Beintema and T. J. Rogers. **Benchmarking for nonlinear system identification: Submission platform and baseline results.** Data-Centric Engineering, 7, e40, 2026. [doi:10.1017/dce.2026.10067](https://doi.org/10.1017/dce.2026.10067). Published baseline and literature comparisons: Tables 6 and 9.

[3] Nonlinear Benchmark. **Silverbox system** and **Results reporting**. [Benchmark and original data](https://www.nonlinearbenchmark.org/benchmarks/silverbox); [submission and evaluation requirements](https://www.nonlinearbenchmark.org/results-reporting). Accessed 9 December 2026.

[4] M. Schoukens and contributors. **nonlinear_benchmarks**, revision `f9fb3883086870a27b31917ccde1f78c95d53cb2`. [Data loader](https://github.com/MaartenSchoukens/nonlinear_benchmarks/blob/f9fb3883086870a27b31917ccde1f78c95d53cb2/nonlinear_benchmarks/benchmarks.py); [official Silverbox submission example](https://github.com/MaartenSchoukens/nonlinear_benchmarks/blob/f9fb3883086870a27b31917ccde1f78c95d53cb2/submission_examples/silverbox.py).

[5] C. Hammer / Regelsuche. **Model, estimator and structure selector**, submitted model revision `d11599a2e5422d0ca4616077a4cd21b2aab64a46`. [PolynomialFeedback.java](https://github.com/carstenartur/Regelsuche/blob/d11599a2e5422d0ca4616077a4cd21b2aab64a46/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedback.java); [CenteredLeastSquares.java](https://github.com/carstenartur/Regelsuche/blob/d11599a2e5422d0ca4616077a4cd21b2aab64a46/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CenteredLeastSquares.java).

[6] C. Hammer / Regelsuche. **Silverbox protocol, study and archived results**, same submitted model revision. [Frozen protocol](https://github.com/carstenartur/Regelsuche/blob/d11599a2e5422d0ca4616077a4cd21b2aab64a46/docs/research/silverbox/protocol.md); [study test](https://github.com/carstenartur/Regelsuche/blob/d11599a2e5422d0ca4616077a4cd21b2aab64a46/regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SilverboxStudyTest.java); [coefficients and scores](https://github.com/carstenartur/Regelsuche/blob/d11599a2e5422d0ca4616077a4cd21b2aab64a46/docs/research/silverbox/official.tsv).

[7] C. Hammer / Regelsuche. **Official qualification and numerical replay**, reproduction revision `880936a8e992685b55866aee54c14ac7d27eda47`. [Qualification runner](https://github.com/carstenartur/Regelsuche/blob/880936a8e992685b55866aee54c14ac7d27eda47/docs/research/silverbox/qualify.sh); [official scorer](https://github.com/carstenartur/Regelsuche/blob/880936a8e992685b55866aee54c14ac7d27eda47/docs/research/silverbox/official_score.py); [SVD and analytic simulation replay](https://github.com/carstenartur/Regelsuche/blob/880936a8e992685b55866aee54c14ac7d27eda47/docs/research/silverbox/replay.py); [data conversion](https://github.com/carstenartur/Regelsuche/blob/880936a8e992685b55866aee54c14ac7d27eda47/docs/research/silverbox/prepare.py).

[8] Regelsuche. **Recorded official-loader qualification**, 8 December 2026. [Run 48171529218, job 147850487804](https://github.com/carstenartur/Regelsuche/actions/runs/48171529218/job/147850487804). Contains measured training time, platform, six official scores and SVD replay output.

[9] Regelsuche. **Repeated qualification on a second worker**, 8 December 2026. [Run 48171959893, job 147851966422](https://github.com/carstenartur/Regelsuche/actions/runs/48171959893/job/147851966422). Repeats the six official scores and records the second training-time measurement.
