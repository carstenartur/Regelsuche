# Native predictor export and a stable log1p formula

## Result and scope

This change corrects a concrete display/export defect in the coupled dictionary:
the executing operation was `Math.log1p(abs(x))`, but its display said
`log(1+Abs(x))`. The latter loses sufficiently small positive values when `1+x`
rounds to one. The native operation is unchanged; the display now retains
`log1p(Abs(x))`. The expression exporter expands this explicit nonnegative case
to a stable formula accepted by the existing expression grammar.

The new optional CLI/Python native export also transports the selected
predictor without fitting it again. It reports whether its actual operation
tree has an ordinary ordered formula projection and records limitations that
must not be erased. This makes native/formula discrepancies measurable; native
transport alone does not qualify an external formula judge.

The [protocol](PROTOCOL.md) was committed as `212cbab77` before the new
qualification checks. Base source is `5b4f5dc4e`; the separate provider-catalog
correction is `52b393290`. The initial implementation is `97a6b1c51`.
Its individual implementation files, the protocol,
qualification script and vectors are bound by SHA-256 in
[summary.json](evidence/summary.json). No competition observations were loaded,
no external targets chose a model, and no existing measurement or
`NOT_QUALIFIED` decision was changed.

## Stable nonnegative log1p export

For `z >= 0`, let `t = 1+z`. Then

\[
\sinh(\log t)=\frac{t-t^{-1}}2
=z\left(\frac12+\frac{1}{2(1+z)}\right).
\]

Since real `asinh` is the inverse of `sinh`, the exported expression is

```text
asinh(Abs(x_0)*(0.5+0.5/(1+Abs(x_0))))
```

At tiny positive `z`, rounding `1+z` to one makes the multiplier one and
retains `z`, including the smallest subnormal. At large finite `z`, the
multiplier approaches one half; the expression does not square `z` or form
`z*(z+2)`. The real identity does not imply bitwise equality between different
transcendental implementations. The measured errors below remain explicit.

The rewrite is selected only when the parsed `log1p` argument is an explicit
single-argument `abs` or `Abs` call. Applying this identity to an unrestricted
signed argument could extend the original real domain below `-1`, so that
case keeps its existing expansion and remains a separate numerical limitation.
No input or result is clipped, and no difficult point is dropped.

### Predetermined numerical controls

The complete 4,204-point set contains both signed zeros, powers of two at every
binary64 exponent from `-1074` through `1023`, both signs of those powers,
neighbors of one and the largest finite double. Every point is retained in
[boundary-vectors.tsv.gz](evidence/boundary-vectors.tsv.gz), using hexadecimal
float strings to preserve the inputs and results exactly.

| Check against scalar `math.log1p(abs(x))` | Old `log(1+Abs(x))` | Corrected export | SymPy parse and NumPy lambdify of corrected export |
| --- | ---: | ---: | ---: |
| Points | 4,204 | 4,204 | 4,204 |
| Different finite masks | 0 | 0 | 0 |
| Positive values lost to zero | 2,044 | 0 | 0 |
| Unequal finite results | 2,050 | 6 | 6 |
| Largest absolute difference | 2.22045e-16 | 1.11023e-16 | 1.11023e-16 |
| Largest relative difference | 1 | 1.60172e-16 | 1.60172e-16 |

Ten independently evaluated controls use an 800-digit `Decimal.ln` reference,
including subnormal, tiny, near-one and maximum-double inputs. The largest
relative difference is again `1.6017132519074588e-16`; all are within the
predeclared `2e-14` relative tolerance with zero absolute tolerance. General
`log1p(x)` still yields NaN at `-2` and negative infinity at `-1`.

This symbolic parse exercises a real formula consumer, but it is **not the
complete ERBench author pipeline**. It does not settle that pipeline's
simplification, symbolic recovery, timeouts or decision thresholds.

## Actual predictor, ordered formula and display

`ScientificExpressionExport.inspect(model)` inspects `nativeProgram()` rather
than parsing the model's display. A supported pure tree is projected into
`ScientificFormula` with the same operation order and binary64 constants. The
projection is diagnostic only: it is not installed as a search seed, archive
entry or replacement predictor. Unsupported operations are collected even
when more than one occurs in a model.

| Executing structure | New diagnostic | What can be claimed |
| --- | --- | --- |
| Supported pure arithmetic and elementary operations | Ordered formula present, no limitations | Same Java operations and order; an external engine may still reassociate or use another elementary-function implementation. |
| `log1p(abs(...))` | `LOG1P` in native projection; corrected textual export | The real identity and bounded numerical controls above; no claim of bitwise identity in all runtimes. |
| General `log1p`, `cbrt`, native unary negation | `LOG1P`, `CBRT`, `NEGATE` | The current ordinary typed formula language lacks these native primitives. This is a conservative implementation limit, not a proof that every algebraic representation is impossible. |
| Finite guard | `FINITE_GUARD` | Replacing a nonfinite intermediate by NaN is a runtime rule; removing it is not an equivalence transformation. |
| Denominator with a 32-ULP rejection rule | `DENOMINATOR_GUARD` | The current ordinary expression grammar has no ULP/finite guard primitives. The original guard remains in native transport. |
| Signed product evaluated through logarithms | `SIGNED_LOG_PRODUCT` | The sign, base-validity checks and log-space operation order remain native; a printed power product is not an exact replay certificate. |
| Nonfinite literal | `NONFINITE_LITERAL` | No finite ordinary formula is invented. |
| Callback without an executing description | `OPAQUE_PREDICTOR`, native unavailable | The callback stays executable in its original runtime. Display text is not used to invent a native predictor. |

The earlier [native evaluator study](../native-evaluation-programs/README.md)
and [extreme-error diagnosis](../erbench/continuation-20261211/risk-diagnosis/REPORT.md)
remain historical evidence. Genuine poles, negative real-root domains,
overflow, an extrapolating wrong model and indistinguishable constant training
values are not repaired by changing the transport. This change does not
remove, clip or exclude such predictions.

## CLI and Python use

The existing fit CLI accepts optional `--export-native true`. Its default is
false. It exports the already-selected model after selection, adding:

```text
NATIVE_STATUS        available
NATIVE_SEMANTICS     scientific-native-binary64/v1
NATIVE_PROGRAM       <Base64 RNP1 bytes>
NATIVE_LIMITATIONS  <sorted, comma-separated limitations; empty for a projection>
ORDERED_FORMULA      <only when the native tree has a supported pure projection>
```

An opaque model instead reports `unavailable` and `OPAQUE_PREDICTOR`, with no
program. Export retains existing RNP1 limits, including at most 64 columns;
unsupported sizes fail explicitly rather than quietly substituting display.
`EquationPredictCli` accepts a QNP1 binary request containing only program
bytes and anonymous input rows. It accepts at most one MiB of program bytes
and one million rows, verifies the declared width and rejects trailing data.
It outputs QNR1 and the executing JVM's prediction bits. The normal adapter
checks the process status and complete response, so a failed/truncated replay
cannot be accepted as a partial prediction vector.

```python
est = RegelsucheRegressor(export_native=True).fit(X_train, y_train)
native_predictions = est.predict_native(X_test)
comparison = est.audit_native_export(X_test)
```

The existing `.predict(X)` continues evaluating the displayed formula.
`.predict_native(X)` uses the retained program and captured SDK classpath; it
does not search, refit, consult targets or fall back to formula evaluation.
Clone and pickle retain the new parameter/state, but a restored object still
needs its Java runtime and classpath to be available. Every replay launches a
JVM; this prediction overhead must be included in any later timed benchmark.

The audit compares displayed and alias-expanded submission expressions
against native predictions. It separately reports finite-mask differences,
nonfinite-class differences, unequal finite results, signed-zero differences
and maximum absolute/relative finite differences. It observes no target and
does not change the selected model. An audit failure stays a failure rather
than being silently replaced by the native vector.

The coupled dictionary's corrected display can affect lexical tie-breaking
in a fresh search. This report does not claim that every future ranking is
identical. Enabling native export itself adds no candidates or selection rule.

## Verification and retained attempts

The targeted Java reactor ran with strict compilation (`-Xlint:all -Werror`)
and passed **23 tests** without failures, errors or skips: four new kernel
projection/display checks, four new CLI transport checks, five existing
provider CLI checks and ten existing fit CLI checks. Six constructed native
programs are replayed on eleven inputs each: **66 predictions**, including
guards, cancellation, roots, log1p, log-space products, signed zeros,
underflow, overflow and nonfinite inputs. All replay bits agree after NaN
canonicalization. A real coupled-dictionary fit establishes that an executing
log1p predictor now describes that operation accurately.

The combined Python adapter suite passed **52 tests** in 24.16 seconds,
including seven new export checks, real SDK fits, cross-validation, clone,
pickle and the existing real SRBF worker test. The tests validate malformed
and missing metadata rather than synthesizing replacement programs.

[test-logs.json](evidence/test-logs.json) binds all retained logs and exit codes:

- The first Maven attempt exited `247` while starting tests. Its cause is not
  established by the log; it is not claimed to be a passing run or a proven
  memory failure. The bounded `JAVA_TOOL_OPTIONS=-Xmx768m` retry completed.
- The first mathematical Python check passed five tests with two deselected;
  an unrelated installed pytest plugin emitted a warning. Subsequent runs
  disable automatic loading of unrelated plugins.
- The first combined Python run passed 51 tests and failed the SRBF worker
  import because the local test environment lacked the installed
  `regelsuche_srbench_regressor` module alias. Providing the same alias used
  by the adapter packaging fixed the environment. The final complete run
  passed all 52 tests; no production fallback was added for this failure.

### Follow-up: relative differences on binary64-only platforms

Independent review found that the initial audit relied on `numpy.longdouble`
having a larger exponent range than binary64. On platforms where it is an
alias for binary64, subtracting `-1e308` from `1e308` overflows before relative
scaling. This does not alter the earlier log1p measurements or native vectors,
but it makes that audit statistic and its original regression nonportable.

The audit now subtracts same-sign finite values directly and adds the separately
scaled magnitudes for opposite signs. The relative difference therefore stays
at two for the cited case without needing a wider format. Its absolute
difference remains explicitly positive infinity because `2e308` is outside
binary64 range. The regression replaces `longdouble` with `float64`, treats
runtime warnings as errors, and checks both results. The stored
[before/after control](evidence/portable-audit.json) reproduces the old overflow
and the corrected statistic. Original source hashes and logs remain unchanged;
this follow-up has separate source hashes and a separate complete Python log.
The full 52-test matrix passes again without failures in 104.61 seconds; this
elapsed time is a test-run observation, not a performance comparison.

### Reproduction

Use the repository's Java 25 Maven environment and a Python environment with
the adapter's pinned dependencies. From the repository root:

```bash
JAVA_TOOL_OPTIONS=-Xmx768m mvn -B -pl regelsuche-discovery-sdk -am \
  -Dtest=ScientificExpressionExportTest,EquationNativeExportTest,EquationFitCliTest,EquationFitProviderCliTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
python docs/research/native-export-20261212/qualify.py
```

Install the research adapter using its normal packaging, or expose
`research/srbench/experiment` on `PYTHONPATH` together with module aliases
`regelsuche_srbench_equations` for `scripts/erbench/equations.py` and
`regelsuche_srbench_regressor` for its `regressor.py`. Set
`REGELSUCHE_CLASSPATH` to the freshly built SDK runtime and run:

```bash
PYTEST_DISABLE_PLUGIN_AUTOLOAD=1 python -m pytest -q \
  research/srbench/test_native_export.py research/srbench/test_regressor.py
java regelsuche-core/src/test/java/de/regelsuche/docs/StrategyCodeReferences.java --check
```

The separate [completed full technical follow-up](../erbench/native-author-followup-20261212/RESULTS.md)
retains all 768 saved draws on product source `68012a87`: 752 successful fits,
16 fixed-cap timeouts, 742 bitwise training-verified native programs and ten
OPAQUE predictors. Strict numerical counts are 298/768 natively and 297/768
through the actual author; all 752 successful fits retain all three formula
vectors. One strict decision and eight finite masks still differ between
native and actual author consumption. Resource UNKNOWNs, observed extremes
and conservative missing-vector losses are reported separately. Independent
reviews confirm the complete inventories and accounting. This closes the
missing execution, not the historical `NOT_QUALIFIED` gates or entry permission;
it is not an independent confirmation or a qualification of a later product head.
