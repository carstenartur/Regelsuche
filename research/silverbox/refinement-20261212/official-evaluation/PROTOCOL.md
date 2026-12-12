# Frozen official-test evaluation of the already selected models

Written on 2026-12-12 after the training-validation experiment and before this
new official-test evaluation. The original training protocol and raw results
remain immutable. This phase performs no fitting or model selection.

## Fixed inputs and arms

Use exactly `../evidence/first/models.tsv`, SHA-256
`d64591ca0e8789f538b34dc05c846ed20367e30fc5a3edd105af86d9e51acffd`.
For both frozen profiles (`linear`, `feedback`), evaluate only:

- `baseline`: the row's `refitting_seed` coefficients;
- `refined`: the row's `final_model` coefficients, already chosen exclusively
  by training validation and then refitted on all official training data.

The `../frozen-candidates.json` SHA-256 is
`60fb3c7a2859d117572827961559e435f4e1851baf88211ebce65ac8201c702a`.
Its canonical model fingerprints must agree with the final-model columns.
Neither coefficients, structure, preprocessing, warmup nor options may change
after the first test is opened. No new variants, restarts or tuning are allowed.
Keep all outcomes, including worsening and nonfinite predictions.

Use the previously verified original `SNLS80mV.mat` with SHA-256
`5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4`.
The existing complete-pair converter produces big-endian input/output data
SHA-256 `464675f5955b7db971509a68b046be85af61fe5d119baab8ccffb4a0222a86bc`.

## Fixed official evaluation

Use the authors' unchanged loader and `RMSE` at Git revision
`f9fb3883086870a27b31917ccde1f78c95d53cb2` of
https://github.com/MaartenSchoukens/nonlinear_benchmarks.
The default split gives the following three test intervals, in this order:

| Test | Source interval | Total rows | Measured initialization |
|---|---|---:|---:|
| Multisine | `[105712, 127400)` | 21,688 | 50 |
| Arrow full | `[100, 40575)` | 40,475 | 50 |
| Arrow without extrapolation | `[100, 32100)` | 32,000 | 50 |

Every simulator receives the input sequence and only the permitted measured
50-output prefix. All remaining outputs are generated recursively. Exclude
that prefix from every score. Report RMSE in millivolts for every profile, arm
and segment, twelve rows in total. The three tests overlap in their physical
origin; do not treat them as independent scientific datasets.

Primary predictions use the unchanged Java `PolynomialFeedback.Model.simulate`
on the serialized frozen coefficients. Save each complete prediction-vector
hash and its native RMSE. The unchanged author `RMSE` scores those same vectors.
As an independent check, the already written Python simulator replays the same
coefficients with compensated summation and closed-form cubic inversion; its
function receives only the 50-output prefix. Compare all finite prediction
vectors within `1e-9 V` and RMSEs within `1e-7 mV`. Record nonfinite predictions
explicitly instead of dropping a model or inventing a finite score.

## Source binding and review gate

Before the first test run, record the model/protocol/source hashes, clean
execution commit/tree, pinned author-source hashes, package versions and the
planned command in `plan.json`. An independent review of that concrete plan
precedes execution. Verify the same hashes immediately before loading test
observations and after scoring. Never overwrite an existing plan or result.
If a mechanical runner failure occurs, retain its log and partially written
results; a correction receives a separate explanation and source binding.

A better test RMSE can justify preparing an updated technical report/submission
for review. A worse score remains evidence against replacing the submitted
model. This evaluation does not send anything to the organizers, publish a new
report version or change the prior official submission. It cannot establish
unseen-family generalization on this already public benchmark.
