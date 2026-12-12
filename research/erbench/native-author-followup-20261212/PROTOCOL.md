# Current-source native and author regression on the saved confirmation draws

## Purpose and frozen scope

This is a technical follow-up to the completed 12 December 2026 confirmation.
It closes the missing full-panel check after the general native/export fixes.
It is **not a new independent confirmation**, another search for a winning
method, or submission authorization. These public draws were already exposed
by the historical work. Historical files and their `NOT_QUALIFIED` decision
remain unchanged.

The authorized product is published research-stack head
`68012a87ed12bad781a6e95797434ddb3590461f`. A separate committed harness is
bound by its full Git ID, individual source hashes, fresh compiled classes,
dependency jars, Java runtime and actual Python implementation inventories.
The harness must not modify product Java/Python sources. Any pre-fit harness
correction is committed and reviewed before execution. A post-start defect
cannot silently restart cases or replace their bytes.

The fixed model is the original `translated` arm with provider `none` and
`parsimonious().or(best)`. The SDK call uses the original cumulative options,
including search diagnostics. It does not enable robust fitting, recovered
coefficients, stable candidates, new providers, cross-validation, tuning,
or a target-dependent alternative. The 2026-12-11 historical reference and
the previous translated scores are immutable contextual comparisons; this
run does not refit either historical source.

## Exact input bytes and phase order

Use all 768 saved draws: the original 256 families and three fixed seeds
`2026121201`, `2026121202`, `2026121203`. Membership is checked against the
existing compressed and uncompressed confirmation-membership hashes. No
observations are regenerated and no case is excluded.

The private completed confirmation archive is version 4, 158,680,371 bytes,
SHA-256 `7143db7db4a00ef41c60eb288bb3a50b3850d72118991890fc107f63939af6b5`.
Its checkpoint manifest SHA-256 is
`0695d956d023ca12cc80106e21e83016846c7f8fa97e36d04afb1f2e6a943ad9`.
The archive binds every original training and evaluation matrix. The new
preparation receipt records their original member paths, hashes and sizes,
plus their new locations; the old paths and provenance are not rewritten.

1. Verify the archive and inventory. Restore only all training matrices,
   pinned author Python implementation files, and the original small analysis
   dependency supplement. Do not read the evaluation matrices or their
   expression-bearing manifest. Reading their names/hashes in the archive
   inventory is permitted. No historical fitted expressions choose settings.
2. Commit this protocol, coordinator, small Java SDK driver and contract tests.
   Build current production classes and the driver. Bind the actual classpath,
   all loaded dependency implementations and build commands/logs in an immutable
   runtime receipt. Check the original package versions rather than silently
   substituting installed alternatives.
3. An independent `ci_diagnosis` review must name the exact harness commit and
   runtime SHA-256 and explicitly approve execution. A separate coordination
   message releases the shared memory window. Both conditions precede fits.
4. Fit every anonymous training matrix exactly once. Each worker receives only
   its training path and its own output directory. Freeze the complete set of
   fit start/completion receipts, raw selected displays, complete ranked
   portfolios, original native training vectors and RNP1 predictor bytes.
5. Only after that global 768-case fit freeze may the archived evaluation
   matrices and expression-bearing scoring manifest be restored. Verify the
   matrix hashes and training associations. Neither replay nor scoring calls
   any fitting or selection method.
6. Produce native vectors with the production `EquationPredictCli`, receiving
   only the frozen RNP1 bytes and input columns. Separately run the actual
   author `utils.predict` and `metrics.recovery` on the exported model.
7. Account for all 768 attempts and retain incomplete components. Publish
   compact authored evidence and a private reproducible archive; do not put
   foreign training/evaluation fixtures into Git or submit them externally.

## Native authority and external formula semantics

`NativeAuthorFit.java` calls the central SDK once per case. Its options and
selection are the original translated configuration. It records every ranked
candidate's display, training fingerprint, complexity, parameters and existing
validation scores; no alternative candidate replaces the selected one.

For the selected model, record the original `model.predict` training vector
and the decoded `model.nativeProgram()` RNP1 training vector. Binary64 bits
must agree, with NaNs canonicalized and signed zero retained. A disagreement
is an explicit fit/transport error. An absent native program remains
`native_unavailable`; there is no display-derived reconstruction, hidden
training replay, refit, or substitute prediction.

Record `ScientificExpressionExport` limitations and the optional ordered
projection. Guards, signed log products, opaque callbacks and missing ordinary
formula primitives remain distinct diagnostic categories. Projection metadata
never selects or replaces the actual formula being judged.

Three external formula vectors remain separate from native replay:

- The displayed expression, evaluated by the existing ordered AST evaluator.
- The current alias-expanded submission expression, evaluated by that AST
  evaluator.
- The actual pinned author `utils.predict(sp.sympify(submission), X_eval)`.
  This reproduces the author's numeric consumer, including its own parsing,
  reassociation and fallback behavior. It is not replaced by our AST vector.

Variable names follow the current production Python adapter (`x0` to `x_0`)
and the existing parser treats `^` as `**`. The raw floating-point literal
spellings are retained, as in the current production adapter. The older
research worker removed some integral `.0` suffixes; comparisons with its
symbolic results therefore have that additional serialization difference and
must not be attributed solely to the log1p correction.

Scalar numeric function outputs are broadcast over rows, with their original
shape recorded. Other invalid shapes/types are errors. Complex vectors remain
complex and fail the real strict-numeric criterion; they are not silently
coerced to real. No nonfinite point, domain failure, overflow or large residual
is clipped, replaced or dropped.

Keep each completed numeric vector and its component receipt before later
symbolic work. Recovery uses the unmodified author's `metrics.recovery` with
its original difference/ratio semantics. The separate exact-identity diagnosis
retains the existing rational-literal interpretation and `score.classify`.
Infrastructure exceptions/timeouts are `UNKNOWN`, never a false identity or
an inferred recovery success. The author's internal timeout behavior remains
the author's behavior; this wrapper does not patch its decisions.

## Fixed resources and attempts

| Phase | Wall cap per case, including process startup | Memory | Concurrency |
| --- | ---: | --- | ---: |
| SDK fit and native export | 45 s | JVM `-Xmx768m` | 2 |
| RNP1 replay | 120 s | JVM `-Xmx768m` | 1 |
| Author numeric and symbolic worker | 30 s | 768 MiB address space, 31 s CPU, 1 MiB per file | 2 |

CPU affinity is fixed to logical CPUs 0 and 1, one CPU per worker; replay uses
CPU 0. JVM active processor count is one. BLAS/OpenMP/MKL threads are one;
`PYTHONHASHSEED=0`, `SYMPY_GROUND_TYPES=python`, and bytecode writing is disabled.
The original author recovery and strict-identity alarms remain 10 and 4 s.
There is no public-data warmup, increased allowance for a difficult family,
or retry of a begun case. The new cold JVM startup is included in each fit cap;
the older persistent-worker timing is not directly comparable.

Every case gets an exclusive immutable start receipt before launch. The
completion binds request identity and all files. A start without a valid
completion is `interrupted`, retained in the denominator and never relaunched.
Resumption processes only previously unstarted cases. Parent-death cleanup
uses the reviewed fork-safe SIGTERM handling; a normal terminated author
subprocess does not terminate its parent worker group. Timeout/abnormal exit
kills the entire worker process group and retains partial artifacts/logs.

Worst-case caps are bounds, not runtime forecasts. Two fit workers permit
up to 4.8 hours of aggregate scheduling wall time at the cap; two author
workers permit 3.2 hours. Native replay is serial. No deadline is increased
after seeing public outcomes.

## Predeclared accounting and interpretation

Each phase reports the full denominator 768, success, failure, missing and
unknown counts. Report observed counts separately from conservative missing
predictions. For native and all three formula consumers, use the historical
strict criterion `abs(pred-y) <= 1e-8 + 1e-6*abs(y)` at every external row.
Scaled RMSE uses the existing training-response scale and all rows; report
median, p95, p99, maximum, nonfinite predictions and errors above `1e6`.
The existing numerical accounting implementation and its actual NumPy binary
are frozen; no new residual scale or favorable tail censoring is introduced.

Compare vectors without targets as well: finite masks, nonfinite classes,
unequal finite results, signed-zero changes, largest absolute and relative
finite differences, and agreement under the historical pointwise tolerance
using native predictions as the reference. The relative statistic must remain
portable for opposite-sign large finite numbers. Bit inequality alone is not
an external mathematical failure; a finite-mask/domain difference must remain
visible even when aggregate thresholds happen to agree.

List current strict successes gained/lost against the old translated result,
native-to-author strict decisions, log1p display counts and native limitations.
These are paired technical observations on already used cases, not a new
population estimate, competition win or proof of generalization. No cluster
bootstrap is needed for this technical regression.

A technically complete run may still reveal unavailable native metadata,
author exceptions, export discrepancies and extreme wrong-model errors.
Such outcomes are findings, not reasons to rerun or omit cases. The final
report states which implementation gates are satisfied and which remain
unresolved. It preserves historical `NOT_QUALIFIED` and `entry_authorized=false`
regardless of the current aggregate score. Final main/release CI and an
official submission are outside this run.

## Retained pre-fit corrections

The first independently reviewed freeze (`6c88a8a0`, runtime file SHA-256
`1d392356daba680897c8dcdfa377bdcdce01f8f049ad902c7b6c7313ae46ce29`)
had not started any public fit when an additional constructed affine consumer
check found a harness file-name collision. Both its numerical author component
and final symbolic report used `author.json`; the immutable writer correctly
rejected the second write. The original freeze, review and failing control
remain retained. They do not authorize a public run after that finding.

The follow-up harness uses `symbolic.json` for the final symbolic report and
keeps `author.json` for the numerical component. A real pinned-author regression
exercises affine, constant-scalar and nonnegative-log1p controls, without fitting
or opening public observations, and requires both components to survive. The
new commit/runtime must receive a fresh independent approval before any public
fit. This correction changes neither the method nor an executed public case.
