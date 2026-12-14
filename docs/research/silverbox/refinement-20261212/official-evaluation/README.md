# Frozen official Silverbox evaluation

The already selected cubic refinement improves all three official test segments:
**0.225626, 0.290589 and 0.239058 mV**, compared with the frozen QR baseline's
**0.246541, 0.326365 and 0.251528 mV**. This is a local evaluation under the
authors' official protocol. The later [version 2 submission](../../submission-v2-receipt-20261212.md)
was received on 12 December 2026; curator acceptance remains pending.

## Results retained in full

| Frozen model | Multisine RMSE (mV) | Arrow full RMSE (mV) | Arrow without extrapolation RMSE (mV) |
|---|---:|---:|---:|
| Linear, QR baseline | 6.973351325495 | 14.389203074146 | 6.630418854910 |
| Linear, validation-selected refinement | 6.957601052289 | 14.408658657712 | 6.584311052482 |
| Cubic, QR baseline | 0.246541318537 | 0.326364950656 | 0.251528075850 |
| Cubic, validation-selected refinement | **0.225625724272** | **0.290589415346** | **0.239057698438** |

The cubic reductions are 8.484%, 10.962% and 4.958%, respectively. The linear
control improves multisine and arrow without extrapolation, but **worsens full
arrow by 0.135%** despite its validation improvement. That negative result is
retained and limits general claims about refinement. The model was not switched
back after seeing this test result.

## Binding and checks

The [new protocol](PROTOCOL.md) was written after the separate training-validation
selection and before this test run. The two profiles, baseline and refined
coefficients, three segments, 50-output prefix and author metric were fixed.
The [bound plan](evidence/plan.json) has SHA-256
`0f209d4a29baf01e9b3008adbc3783afd2d4344a852094f568e1cf80462cd5a5`.
Two separate internal reviews checked that concrete plan before execution.

Execution used clean local commit `9a5a329160ae671d2020844ee9c795db87d4050c`.
The native driver only calls `PolynomialFeedback.Model.simulate`; it never fits
or selects a model. Each simulator receives the full input sequence and only
the 50-output measured prefix. The measured continuation is used solely for
scoring. The unmodified author loader/metric at `f9fb3883086870a27b31917ccde1f78c95d53cb2`
scores the native predictions. This revision was also the author's current
`origin/HEAD` when cloned for the evaluation.

All twelve prediction vectors are finite. The independent Python simulator,
using compensated summation and closed-form cubic inversion, agrees with the
native trajectories within **3.6083e-16 V**. All twelve RMSE comparisons pass
the frozen tolerance. Source/model hashes were verified before and after the
single native run and author scoring. No model was fitted again, no extra variant
was tried, and no test observation changed a coefficient, shape or option.

[Complete author scores](evidence/results.json) ·
[Native vector index](evidence/native-index.tsv) ·
[Native predictions, gzip](evidence/native-predictions.bin.gz) ·
[Native Maven log](evidence/native-evaluation.log.gz) ·
[Author-scoring log](evidence/author-scoring.log.gz) ·
[Bound source snapshot](evidence/source-snapshot.json.gz) ·
[Evidence hashes](evidence/manifest.json).

The original report and submitted scores are retained. The finalized
[v2 report](../../technical-report-v2.md) and [submitted update](../../submission-v2.md)
describe this evaluation. They do not establish curator acceptance or a
leaderboard position.

[Report 2.1](../../technical-report-v2.1.md) and its
[complete reproduction instructions](../../reproduction-addendum-20261214.md)
document the verified run of 14 December at the
[public corrected source](https://github.com/carstenartur/Regelsuche/tree/c9b5a7d6ac9fade88b7dafa4bfe83357c9267adf).
All twelve result objects and the native prediction bytes match this historical
evaluation. The [separate audit evidence](../../reproduction-audit-20261214/README.md)
retains the new plan and its independent review; this directory's original
plan and results remain unchanged. The corrections record the installed
`progressbar` dependency and return a failing exit after retaining results when
numerical verification fails. They do not change the scoring formulas.

## Reproduction without fitting

Use the source snapshot accompanying the plan, or the corresponding reviewed
repository revision. Prepare a clean checkout and a local checkout of the
pinned author repository; install its dependencies. The cache must have this
layout, reusing the hash-verified original download:

```text
CACHE/Silverbox/SilverboxFiles.zip
CACHE/Silverbox/SilverboxFiles/SNLS80mV.mat
```

From the Regelsuche root, choose a new output directory, bind the concrete plan,
review it, then evaluate. The first command does not read test observations.

```sh
study=docs/research/silverbox/refinement-20261212/official-evaluation
python "$study/score_frozen.py" plan \
  --loader /path/to/nonlinear_benchmarks \
  --cache /path/to/CACHE --output "$PWD/target/frozen-silverbox"
bash "$study/evaluate.sh" /path/to/nonlinear_benchmarks \
  /path/to/CACHE "$PWD/target/frozen-silverbox"
```

`PYTHON_COMMAND` and `MAVEN_COMMAND` may name the local Python and Maven
executables. Java 25 must be selected. Existing result directories cannot be
overwritten. The repository retains the original native vectors and both
scorers, so a follow-on code change must preserve these historical results
rather than silently replacing them.

## Scorer regression qualification

The focused Maven job in the [CI workflow](../../../../../.github/workflows/gradle.yml)
runs the real Python scorer against the archived native vectors and an
intentionally damaged copy. Both cases must execute without skips; the required `Checkout-local ciCheck` depends on this job. The first
retains all twelve verified historical results and exits successfully. The
second changes one post-initialization prediction, updates its transport hash,
and requires numerical rejection with a nonzero exit status while retaining all
twelve result rows. No fitting or model selection is performed.

The same qualification can be run locally from a clean committed checkout,
using the pinned author repository and the hash-verified data cache above:

```sh
study=docs/research/silverbox/refinement-20261212/official-evaluation
python -m pip install -r "$study/scorer-requirements.txt" /path/to/nonlinear_benchmarks
SILVERBOX_AUTHOR_REPO=/path/to/nonlinear_benchmarks \
SILVERBOX_CACHE=/path/to/CACHE \
SILVERBOX_TEST_OUTPUT=/path/to/new/scorer-results \
python -m unittest discover -s "$study" -p test_score_frozen.py -v
```

The Maven entry used by CI also works locally with a prepared interpreter and
cache:

```sh
mvn --batch-mode --no-transfer-progress -pl maven-build-contract \
  -Dtest=MavenSilverboxScorerQualification -DfailIfNoTests=true \
  -Dregelsuche.silverbox.checkout=/path/to/nonlinear_benchmarks \
  -Dregelsuche.silverbox.python=/path/to/venv/bin/python \
  -Dregelsuche.silverbox.cache=/path/to/CACHE test
```

With `-Dregelsuche.silverbox.provision=true`, the same Maven entry can create a
new virtual environment, install the pinned dependencies and download the
original archive when absent. Existing data are verified by SHA-256. A new
`maven-build-contract/target/silverbox-scorer/run-*` directory retains command
logs, both CLI outcomes and the qualification receipt for every invocation.
Provisioning never replaces an existing virtual environment.

Without the two source/cache environment variables the direct Python tests
explicitly skip; that is not a successful qualification. The Maven entry
configures both and requires fresh, complete output artifacts from each case,
so an empty or skipped suite fails qualification. This focused check covers
the scorer and archived-vector replay; native Java reproduction remains the
separate plan-and-evaluate procedure above.
