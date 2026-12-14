# Silverbox: validation-gated feedback refinement

The new workflow improves the retained Silverbox **training-validation** error
from **0.237720723452 to 0.221227256114 mV**, a **6.94% reduction**, at the same
selected 20-coefficient structure. The original official test scores and published
technical report are unchanged. No official test row was passed to this run.

## Fixed comparison and results

The [protocol](PROTOCOL.md) was committed before the first recorded-data run.
It preserves the historical 42 QR-initialized structures and the rule selecting
the fewest coefficients within 5% of the best finite validation error. Exactly
the chosen fitting-prefix model is refined, with unchanged default options.
Both arms then simulate the validation tail freely after 50 measured initial
outputs. A strictly better finite validation error selects refinement. Only
then is the chosen arm refitted on all supplied training data.

| Selected structure | Original validation RMSE (mV) | Refined validation RMSE (mV) | Reduction | Chosen arm |
|---|---:|---:|---:|---|
| Linear control, 6 coefficients | 6.167801401452 | 6.117672146874 | 0.813% | Refined |
| Cubic feedback, 20 coefficients | 0.237720723452 | 0.221227256114 | 6.938% | Refined |

The cubic model retains three output lags, input lags zero through eight,
degree three, and a monotone instantaneous cubic. The original validation errors
are reproduced within `1e-10 mV`; small floating-point differences from the older
archive remain visible. Refined coefficients, unchanged QR seeds, both
validation errors and the actual final models are retained in each raw row.

| Cubic refinement stage | Initial fitting RMSE (mV) | Final fitting RMSE (mV) | Iterations / objectives | Charged work | Status |
|---|---:|---:|---:|---:|---|
| First 48,000 training rows | 0.238145790606 | 0.218485609455 | 10 / 11 | 10,117,450 | CONVERGED |
| All 65,062 training rows, after arm choice | 0.237349052582 | 0.218990195135 | 10 / 11 | 13,717,532 | CONVERGED |

`CONVERGED` means the local optimizer stopped according to its criterion.
It is not a global optimum or stability certificate. Both fits stay well below
the fixed 100-million-work allowance. The default 40 iterations were not the
limiting factor in this case, so these results do not support raising the budget
as the next intervention.

The first process measured 0.352 seconds for the complete linear workflow and
2.959 seconds for the complete cubic workflow, including the QR menu, validation,
refinement and final refit. The replay measured 0.298 and 2.797 seconds. These
single-process timings are not a controlled speed comparison. Refinement adds
work to the old initializer; its QR arithmetic is outside the explicit work
counter and inside elapsed time.

## Data and verification

Only source indices `[40650, 105712)` from the pinned `SNLS80mV.mat` were exported
for Java. The fitting prefix has 48,000 rows and the validation tail 17,062.
The [converter](prepare_training.py) validates the original MAT hash and emits
only the 65,062 training rows. The [data manifest](evidence/first/data-manifest.json)
records the exact training binary hash. No test score or simulated test trajectory
was computed during this qualification.

- Twenty-one focused Java tests pass, including the old dynamics controls.
  New cases distinguish a validation win, loss and exact tie, prevent later
  validation responses from affecting the prefix refinement, and expose a
  resource-limited full refit after validation selected refinement.
- Both real-data Maven runs pass with strict Java 25 compilation, including
  the research driver. [First log](evidence/first/training.log.gz),
  [replay log](evidence/replay/training.log.gz), [unit-test log](evidence/unit-tests.log.gz).
- The first and replay [model tables](evidence/first/models.tsv) are identical
  in every field except elapsed time. The [comparison](evidence/deterministic-replay.json)
  records both timings without replacing the original run.
- An [independent Python simulator](verify_training.py) replays all 12 stored
  fitting, validation and full-training RMSEs. It uses compensated summation and
  a closed-form monotone cubic inverse instead of Java's iterative inversion.
  The largest difference is `2.8422e-14 mV`.
  [Independent replay results](evidence/independent-replay.json).

The [source manifest](evidence/first/source-manifest.txt) binds the clean local
execution commit and source tree plus each directly changed source. It identifies
local execution commit `bed4f9afe8c2ea36b3371313fdc4f6ef061b93ae`; publishing through
another Git commit does not change those file hashes. The protocol is from
preceding local commit `582be52`. A [compressed source snapshot](evidence/source-snapshot.json.gz)
also preserves the bound files and QR initializer, so later API reorganizations
do not erase the exact execution sources. The [evidence manifest](evidence/manifest.json)
binds retained logs, tables and snapshots.

The [frozen candidates](frozen-candidates.json) hold the final full-training
models and canonical model fingerprints. At that freeze they had not been evaluated on the
official tests. A [separately frozen follow-on evaluation](official-evaluation/README.md)
subsequently tested exactly those coefficients and improved all three cubic
test scores. The original freeze metadata and raw training evidence remain
unchanged evidence of the preceding selection. No new result was submitted as
part of that training-only qualification.

## Follow-up status (14 December 2026)

The finalized [version 2 report](../technical-report-v2.md) documents the refined
method and subsequent frozen test evaluation. The [version 2 update](../submission-v2.md)
was submitted on 12 December 2026; the [receipt](../submission-v2-receipt-20261212.md)
records the form confirmation and the submitted source and report revisions.
Curator acceptance and leaderboard publication remain pending. The
[v1 DOI](https://doi.org/10.5281/zenodo.25021937) continues to identify the original
report. These later steps do not change this qualification's training-only data
boundary or its retained evidence.

The current [report 2.1](../technical-report-v2.1.md), dated 14 December, keeps
the same v2 method and results. Its [complete reproduction instructions](../reproduction-addendum-20261214.md)
and [audit evidence](../reproduction-audit-20261214/README.md) verify the current
source and distinguish the refined SDK entry point from the unchanged v1 path.
The new report does not replace the historical v2 submission receipt or relabel
the v1 Zenodo DOI.

## Reproduction

Run from the repository root with Java 25, Maven, NumPy and SciPy. Reuse an
existing official `SNLS80mV.mat` download; the converter checks its SHA-256.
Choose a fresh output directory so the original results cannot be overwritten.

```sh
docs/research/silverbox/refinement-20261212/qualify.sh \
  /path/to/SNLS80mV.mat "$PWD/target/silverbox-refinement"
python docs/research/silverbox/refinement-20261212/verify_training.py \
  target/silverbox-refinement/training.bin target/silverbox-refinement/models.tsv
```

The generic [SDK/core workflow](../../../discovery/feedback-refinement.md) is not
Silverbox-specific. The existing APIs retain their defaults. Selection uses the
validation tail twice, for structure and arm choice, so the 6.94% improvement is
developmental evidence. External generalization, particularly extrapolation,
was not measured in this training-only qualification; the later frozen official
test evaluation is reported separately above. Broader latent-state initialization,
learned discrete-state encoders and stable block architectures are not implemented
by this experiment.
