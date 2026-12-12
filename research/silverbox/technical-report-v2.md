---
title: "Implicit Polynomial Feedback Identification for the Silverbox Benchmark"
subtitle: "Validation-gated free-run refinement and frozen test evaluation in Regelsuche"
author: "Carsten Hammer"
date: "12 December 2026"
version: "2.0"
status: "Technical report - not peer reviewed; benchmark update pending"
page_label: "TECHNICAL REPORT / VERSION 2.0"
footer: "Version 2.0 | 12 December 2026 | Earlier v1 remains independently citable"
pdf_status: "technical report, not peer reviewed"
---

# Abstract

This report extends the previously submitted Regelsuche Silverbox method with optional local optimization of free-run simulation error. The original polynomial feedback family, 42-structure menu, chronological split, parsimony rule and initialization convention are preserved. After QR equation-error estimation selects a structure, exactly that fitting-prefix model is refined. The refinement is retained only if it improves the separate training-validation trajectory, after which the chosen arm is refitted on all official training data. The selected nonlinear structure remains at 20 coefficients. Before opening the test segments, both the refined model and its QR baseline were frozen by source and coefficient hashes. Evaluation with the unchanged organizer loader and RMSE gives **0.225626, 0.290589 and 0.239058 mV** on multisine, full arrow and arrow without extrapolation, respectively. Relative to the frozen QR baseline, these are reductions of **8.48%, 10.96% and 4.96%**. The linear control worsens full-arrow error slightly, showing that validation improvement does not guarantee test improvement. All twelve model/segment trajectories are finite and agree with an independent analytic simulator within 3.61e-16 V. This is a local evaluation under the official protocol, not a curator acceptance or a leaderboard-rank claim. [1-6]

**Status.** Version 2.0 is a technical report, not a peer-reviewed publication. It documents the frozen refined-model evaluation. The original report remains separately citable under its v1 DOI. Publication of this report does not imply acceptance of the updated benchmark results by the curator. [4]

# 1. Scope and method change

Silverbox is an electronic realization of Duffing-like dynamics with a second-order linear component and cubic nonlinear feedback. The benchmark supplies measured input and output voltages and a standardized free-run evaluation protocol. The physical form motivates the candidate family used here. The data determine its lag structure, polynomial degree, coefficients and whether an instantaneous cubic is retained. [1-3]

The earlier Regelsuche report used equation-error QR estimation followed by simulation-based structure selection and a full-training QR refit. This update adds a bounded simulation-error refinement of the already selected model. It introduces no extra structure candidates, nonlinear input terms, cross-lag products, preprocessing, measurement filter or test-specific correction. It does not implement a latent-state encoder, full NL-LFR architecture or unrestricted symbolic regression. The use of initialization followed by simulation refinement is consistent with established nonlinear identification workflows; the NL-LFR initialization work of Floren, Noël and Swevers motivated this limited next step. [4,5]

The mathematical implementation is reusable outside Silverbox. `PolynomialFeedbackSelection` orchestrates the original initializer and `PolynomialFeedbackRefinement` in the mathematical module. The discovery SDK's `discoverRefinedFeedbackLaw` delegates to that workflow. Existing discovery and standalone refinement paths keep their explicit behavior. The result retains the validation decision separately from the actual full-data refit and its possible fallback. [6]

# 2. Data boundaries and evaluation

The record is `SNLS80mV.mat`: 131,072 pairs of input voltage V1 and output voltage V2. Calculations use stored volts; RMSE is reported in millivolts. No filtering, detrending or output offset correction is applied. The author loader is pinned to commit `f9fb3883086870a27b31917ccde1f78c95d53cb2`, also its current repository head when cloned for this evaluation. [2,3]

| Role | Original sample interval | Rows | Scored after initialization |
|:--|:--|--:|--:|
| Complete official training partition | `[40650,105712)` | 65,062 | Depends on fitting stage |
| Initial fitting prefix | `[40650,88650)` | 48,000 | 47,950 for refinement |
| Internal validation tail | `[88650,105712)` | 17,062 | 17,012 |
| Multisine test | `[105712,127400)` | 21,688 | 21,638 |
| Full-arrow test | `[100,40575)` | 40,475 | 40,425 |
| Arrow without extrapolation | `[100,32100)` | 32,000 | 31,950 |

*Table 1. Zero-based, half-open intervals. Fifty measured output values initialize every free simulation. The two arrow segments overlap and are not independent repetitions.*

The initial qualification exported only the 65,062 training rows for Java. It used the first 48,000 to fit coefficients and the remaining 17,062 to select the structure and refined arm. Only after that choice did the final model use all 65,062 training observations. The stored validation error therefore describes the fitting-prefix model, not the later full-data refit. [6]

A separate test protocol was frozen after training selection. It bound the two profiles, two coefficient vectors per profile, the author implementation, three test segments and source code before test access. Each simulator receives the complete input sequence and only the permitted measured output prefix. Subsequent output feedback is recursively generated. The measured continuation enters only the score:

$$
\mathrm{RMSE}_{\mathrm{mV}}=1000\sqrt{\frac{1}{N-50}\sum_{t=50}^{N-1}(y_t-\hat y_t)^2}.
$$

# 3. Model and QR initializer

For a structure with output-lag count n_a, largest input lag n_b and output degree d, the model is

$$
\hat y_t+\gamma\hat y_t^3=c+\sum_{j=0}^{n_b}b_j u_{t-j}+\sum_{i=1}^{n_a}\sum_{p=1}^{d}a_{i,p}\hat y_{t-i}^{p}.
$$

Explicit candidates use gamma = 0 without fitting a gamma coefficient. Implicit candidates require gamma at least zero. The number of coefficients is one constant, n_b + 1 input taps, n_a times d output-power terms, plus one optional gamma. The selected cubic model has n_a = 3, n_b = 8, d = 3 and gamma greater than zero, hence 20 coefficients. The selected linear control has two output lags, input lags zero through two, no gamma, and six coefficients. [4,6]

For nonnegative gamma, the scalar function x + gamma times x cubed is strictly increasing. This makes the instantaneous implicit solution unique, but does not prove stability of the recurrent model. Java uses an upper-bounded Newton inversion with at most twelve steps; the independent replay uses the hyperbolic closed form. Nonfinite recursive values invalidate a trajectory. [4,6]

The QR initializer regresses measured current output on a constant, input taps, measured delayed-output powers and, for implicit models, minus the measured current-output cube. The regression is linear in its coefficients. It uses the existing column-scaled, column-pivoted QR solver with a second orthogonalization pass; invalid or deficient fits are rejected. No normal-equation matrix is formed. Because noisy measured outputs also occur among the regressors, this initializer does not establish an unbiased parameter estimate. [4,6]

The menu contains output/input-lag pairs (2,2), (2,4), (3,4), (3,8), (4,4), (6,8) and (12,8), each with degrees one through three and with or without the implicit cubic: 42 candidate structures. The linear control keeps the seven degree-one explicit structures. Free simulation on validation identifies the best finite error. Among models within 5% of that error, selection chooses the fewest coefficients, then the smaller error, preserving enumeration order on an exact tie. This rule is unchanged. [4,6]

# 4. Bounded simulation-error refinement

## 4.1 Objective and sensitivities

For a fixed structure and fixed measured prefix, refinement minimizes free-run squared residuals. Later measured outputs never re-enter the recurrent state. The residual and Jacobian are divided by a fixed fitting-only response scale, the largest absolute scored output, with one used only for the all-zero case. This numerical scaling is unrelated to test-data normalization. [6]

The derivative of the simulated output with respect to coefficient theta_j follows the same recurrence. Let S_t,j denote that derivative, and let D_t,j be the direct derivative of the right-hand polynomial while holding prior simulated states fixed. Then

$$
S_{t,j}=\frac{D_{t,j}+\sum_{i=1}^{n_a}\left(\sum_{p=1}^{d}p\,a_{i,p}\hat y_{t-i}^{p-1}\right)S_{t-i,j}-I_{j=\gamma}\hat y_t^3}{1+3\gamma\hat y_t^2}.
$$

Prefix sensitivities are zero. The direct terms are a constant, an input tap, a delayed-output power, or zero for gamma. The denominator is positive under the imposed gamma constraint. Independent finite-difference tests check the implementation's recursive sensitivities. [6]

At each iteration, the existing QR solver computes a damped step using an augmented least-squares system. If J and r are the normalized Jacobian and residual, the step minimizes

$$
\|J\,\Delta\theta+r\|_2^2+\lambda\|D\,\Delta\theta\|_2^2.
$$

Here D is diagonal: each entry is the maximum absolute value in its Jacobian column, or one for an all-zero column. This makes the damping relative to parameter-column scale. Up to eight step fractions, from one down to 1/128, are tried. Gamma is projected to the nonnegative half-line. Only a strictly better finite objective replaces the current best model. Damping is multiplied by 0.3 after acceptance and by 10 when no fraction improves the fit. [6]

The result always retains the best accepted finite model, or the unchanged seed if no usable objective was evaluated. `CONVERGED` denotes local stopping, including the implementation's small-objective, small-relative-improvement or excessive-damping condition. It is not a global-optimum certificate. [6]

## 4.2 Fixed limits and validation gate

| Refinement option | Frozen value |
|:--|--:|
| Maximum iterations | 40 |
| Maximum objective evaluations | 400 |
| Maximum supplied samples | 100,000 |
| Combined sensitivity and damped-QR storage cells | 8,000,000 |
| Maximum charged work units | 100,000,000 |
| Initial damping | 0.001 |
| Convergence tolerance | 1e-10 |

*Table 2. Unchanged default limits, applied independently to each refinement.*

Exactly one refinement is attempted after the original structure selection, using only the fitting prefix. Both the QR seed and its refined candidate simulate the validation tail. A strictly lower finite validation RMSE selects the refined arm; a tie or invalid prediction retains the QR arm. Useful accepted progress can still be selected if the optimizer reaches a resource limit. This comparison does not refine the other structures. [6]

The chosen shape is then fitted again by QR on all official training data. Only a selected refined arm receives a second refinement, starting from that full-training QR seed and using the same options. Thus there are at most two complete refinement allowances. Their statuses are separate: successful validation selection does not guarantee that the larger full-data refinement fits within its limits. A full-data resource failure can leave the actual final model at its QR seed, and this fallback remains explicit in the result. [6]

Charged work counts reserved predicted-output samples and scalar sensitivity-recurrence entries, including rejected trials. QR arithmetic is separately limited by dimensions and included in elapsed time, but is not counted as these units. The pre-existing QR menu selection and validation simulations are outside this refinement counter.

# 5. Frozen results

## 5.1 Training-validation selection

| Profile | QR validation RMSE (mV) | Refined validation RMSE (mV) | Chosen arm |
|:--|--:|--:|:--|
| Linear, six coefficients | 6.167801401452 | 6.117672146874 | Refined |
| Cubic, twenty coefficients | 0.237720723452 | 0.221227256114 | Refined |

*Table 3. Errors of fitting-prefix models on the training-validation tail. The structure is unchanged, and the cubic reduction is 6.94%.*

For the cubic prefix refinement, fitting RMSE decreases from 0.238146 to 0.218486 mV. After arm selection, full-training refinement decreases its fitting RMSE from 0.237349 to 0.218990 mV. Both stop after ten iterations and eleven objective evaluations, using 10,117,450 and 13,717,532 charged units. The limit of forty iterations is therefore not the limiting factor in this recorded case. [6]

## 5.2 Official test segments

| Frozen model | Multisine RMSE (mV) | Full-arrow RMSE (mV) | Arrow, no extrap. (mV) |
|:--|--:|--:|--:|
| Linear QR baseline | 6.973351325495 | 14.389203074146 | 6.630418854910 |
| Linear refined | 6.957601052289 | 14.408658657712 | 6.584311052482 |
| Cubic QR baseline | 0.246541318537 | 0.326364950656 | 0.251528075850 |
| Cubic refined | **0.225625724272** | **0.290589415346** | **0.239057698438** |

*Table 4. Author RMSE applied to the frozen Java prediction vectors, excluding each measured initialization prefix. Every row is retained. The refined cubic candidate's three-decimal values are [0.226; 0.291; 0.239] mV.*

The cubic model improves all three segments by 8.484%, 10.962% and 4.958%, respectively. The linear model improves multisine and arrow without extrapolation but worsens full arrow by 0.135%. Its validation-selected model is not replaced after observing that loss. This control demonstrates that the local workflow is not guaranteed to improve every test trajectory. [6]

The recomputed cubic baseline agrees with the previously submitted values to about 1.2e-11 mV. The tiny differences in the last digits are recorded; they are not described as an algorithmic gain. The substantial new comparison is against the frozen baseline fitted from the same training data in the same qualification. [4,6]

No competing algorithm was rerun for this update. Consequently these results do not establish a current leaderboard rank, a matched-budget advantage over other participants, or a new state of the art.

## 5.3 Cost and environment

The complete initial linear and cubic workflows took 0.352 and 2.959 seconds, respectively, in one JVM execution. An exact-data replay took 0.298 and 2.797 seconds. Those regions include QR menu fitting, internal validation, the prefix refinement, full-data QR refitting and selected full-data refinement. They exclude data acquisition, preparation, Maven startup/compilation, official test simulation and Python verification. They are measurements of these executions, not a controlled runtime benchmark. [6]

The recorded platform is Linux x86-64 on an AMD EPYC 9V74 80-Core Processor, using Temurin OpenJDK 25.0.5+8-LTS. CPU model does not state that all cores were used by this fitting path. Official scoring used Python 3.12.16, NumPy 2.3.5 and SciPy 1.17.0; the complete package/version record is in the frozen plan. [6]

# 6. Verification, provenance and reproduction

Twenty-one targeted Java controls pass, including the existing dynamics controls. New tests distinguish validation acceptance, rejection and ties; prevent later validation responses from affecting the prefix refinement; and expose a full-data resource fallback after validation selected refinement. Strict Java 25 compilation includes both research drivers. [6]

The training-only experiment ran twice with identical nontiming fields. An independent Python simulation replays all twelve fitting/validation/full-training errors with a maximum difference of 2.85e-14 mV. The official evaluation then ran once on the frozen coefficients, with no refitting. All twelve native test vectors are finite. The author scorer and an independent compensated-sum, analytic-inversion simulator agree on every score, and the largest prediction difference is 3.61e-16 V. The native vectors, vector hashes, source snapshots, complete logs and every outcome are retained. [6]

The public [implementation and experimental source snapshots](https://github.com/carstenartur/Regelsuche/tree/3b28bca56006924b32dd0107d947673bf3d29430/docs/research/silverbox/refinement-20261212) retain the original protocol, coefficients, all twelve outcomes and negative control. The local training execution commit is `bed4f9afe8c2ea36b3371313fdc4f6ef061b93ae`; the frozen test driver execution commit is `9a5a329160ae671d2020844ee9c795db87d4050c`. These identify local evidence snapshots, not promised public Git URLs. File hashes and accompanying source snapshots retain their contents when publication uses a different commit. The official evaluation plan SHA-256 is:

```text
0f209d4a29baf01e9b3008adbc3783afd2d4344a852094f568e1cf80462cd5a5
```

The original MAT hash is:

```text
5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4
```

The frozen model-table hash is:

```text
d64591ca0e8789f538b34dc05c846ed20367e30fc5a3edd105af86d9e51acffd
```

A clean checkout of the accompanying reviewed source, Java 25, Maven and the pinned author's Python dependencies are required. First reproduce training in a fresh directory, or inspect the already retained frozen coefficients. Reuse the official MAT download; its checksum is checked.

```sh
study=docs/research/silverbox/refinement-20261212
bash "$study/qualify.sh" /path/to/SNLS80mV.mat \
  "$PWD/target/silverbox-refinement"
python "$study/verify_training.py" \
  target/silverbox-refinement/training.bin \
  target/silverbox-refinement/models.tsv
```

The separate official evaluator always reads the originally frozen coefficient table. It does not select newly generated coefficients. Clone the author repository at the pinned revision, and prepare a verified cache containing `Silverbox/SilverboxFiles.zip` and its extracted `SilverboxFiles/SNLS80mV.mat`. Bind and review a new concrete plan before executing its test command:

```sh
study=docs/research/silverbox/refinement-20261212/official-evaluation
python "$study/score_frozen.py" plan \
  --loader /path/to/pinned-author-repository \
  --cache /path/to/cache --output "$PWD/target/frozen-silverbox"
bash "$study/evaluate.sh" /path/to/pinned-author-repository \
  /path/to/cache "$PWD/target/frozen-silverbox"
```

Each runner refuses to overwrite an existing result. The corresponding README files give full paths, source-binding details and commands. New work must preserve the historical evidence instead of replacing its scores. [6]

# 7. Interpretation and limits

The new evidence supports a specific, moderate improvement: simulation refinement of the existing, physically motivated 20-coefficient structure reduces all three official test errors in this local evaluation, including full arrow by approximately 11%. Its parameter fitting, validation and final-refit evidence are reusable through the mathematical core and SDK.

The family and lag menu use knowledge of the Silverbox circuit and earlier training exploration. The validation tail is used both for structure selection and for choosing refinement. This is developmental selection on one public measurement record, not a blinded study or an estimate of unseen-family generalization. The two arrow segments overlap. No parameter confidence intervals, noise-model identification, global stability proof or global convergence proof are supplied. The linear-control loss remains a concrete counterexample to universal improvement from the workflow.

The method does not show that the remaining error is measurement noise or irreducible. Nor does it establish that larger budgets, more structures, latent-state encoders or stable LFR blocks would improve this record. Those hypotheses need separate predeclared experiments. The new cubic result supports a revised submission for review. Its acceptance remains a separate curator decision; the original report and previous submission retain their historical status.

# Appendix A. Final refined coefficients

The following vectors are the frozen full-training models used for Table 4. Volt units are unchanged. The storage order is constant, input taps, powers in increasing order for each output lag, and optional gamma. The baseline and fitting-prefix vectors remain in the accompanying raw table. [6]

| Cubic model term | Coefficient |
|:--|--:|
| `c` | -0.003727619426407757 |
| `b_0` | 0.039531966505040324 |
| `b_1` | 0.41752531273955207 |
| `b_2` | 0.19031441995487575 |
| `b_3` | 0.06140975010208354 |
| `b_4` | -0.039612305095598835 |
| `b_5` | 0.02884396598776018 |
| `b_6` | -0.01722338328703559 |
| `b_7` | 0.0074967580022499885 |
| `b_8` | -0.001885486298038949 |
| `a_1,1` | 0.9931617303415613 |
| `a_1,2` | 0.015015284098488329 |
| `a_1,3` | -1.0437915368866897 |
| `a_2,1` | -0.22223017744693135 |
| `a_2,2` | 0.007426634361290298 |
| `a_2,3` | -1.4205789328404477 |
| `a_3,1` | -0.45085555668735866 |
| `a_3,2` | 0.00032766695020976976 |
| `a_3,3` | 0.17583240603760622 |
| `gamma` | 0.4342674889494074 |

*Table A1. Twenty frozen refined cubic coefficients.*

| Linear model term | Coefficient |
|:--|--:|
| `c` | -0.0024815972140198638 |
| `b_0` | 0.041861367251640594 |
| `b_1` | 0.3845753584633297 |
| `b_2` | 0.03837897120776006 |
| `a_1` | 1.4586719582102994 |
| `a_2` | -0.9322903108893162 |

*Table A2. Six frozen refined linear coefficients, including the control that worsens full arrow.*

# References and accompanying artifacts

[1] T. Wigren and J. Schoukens. *Three free data sets for development and benchmarking in nonlinear system identification.* European Control Conference, pp. 2933-2938, 2013. [DOI](https://doi.org/10.23919/ECC.2013.6669201).

[2] Nonlinear Benchmark. *Silverbox system* and *Results reporting*. [Benchmark](https://www.nonlinearbenchmark.org/benchmarks/silverbox); [reporting rules](https://www.nonlinearbenchmark.org/results-reporting). Accessed 12 December 2026. The current platform requires an accompanying publication or technical report, public implementation, and figures computed using the supplied split and metrics.

[3] M. Schoukens and contributors. *nonlinear_benchmarks*, revision `f9fb3883086870a27b31917ccde1f78c95d53cb2`. [Source repository at the pinned revision](https://github.com/MaartenSchoukens/nonlinear_benchmarks/tree/f9fb3883086870a27b31917ccde1f78c95d53cb2). The bound plan hashes the unchanged loader and error-metric source files.

[4] C. Hammer. *Implicit Polynomial Feedback Identification for the Silverbox Benchmark*, version 1.0, 9 December 2026. [Published v1 report](https://doi.org/10.5281/zenodo.25021937). The original report and submitted values are preserved.

[5] M. Floren, J.-P. Noël and J. Swevers. *Inference and Learning of Nonlinear LFR State-Space Models*. IEEE Control Systems Letters, 2025. [arXiv:2503.14409v3](https://arxiv.org/abs/2503.14409v3); [DOI](https://doi.org/10.1109/LCSYS.2025.3580354). Cited as methodological motivation for initialization followed by nonlinear simulation refinement, not as the implementation reproduced here.

[6] Regelsuche. *Silverbox refinement qualification and frozen evaluation artifacts*, 12 December 2026. Accompanying repository directory: `docs/research/silverbox/refinement-20261212/`. It contains the two prior protocols, fitting and frozen-test source snapshots, model table, frozen candidates, raw training and test evidence, vector hashes, native vectors, independent scorer and API documentation links. [Project repository](https://github.com/carstenartur/Regelsuche). The source snapshots and complete evidence are publicly retained at the revision linked in Section 6. This report does not claim that the revised results have been accepted by an external curator. The earlier v1 DOI identifies v1 only.
