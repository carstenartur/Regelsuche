# Native evaluation programs (2026-12-12)

## Contract and scope

`EquationModel.nativeProgram()` exposes an optional, immutable
`ScientificNativeProgram` describing the executing binary64 predictor. A program
can execute directly, emit a bounded neutral trace, and round-trip through
`ScientificNativeProgramCodec`. The native language retains ordered arithmetic,
finite-value guards, `Math.cbrt`, `Math.log1p`, the existing signed log-space power
product policy, and both existing rational denominator policies. It preserves
invalid inner operations and signed zeros; it does not simplify algebraically.

The representation is separate from `ScientificFormula`. Existing `formula()`
and `archiveFormula()` eligibility is unchanged, so newly represented native
models do not become candidate-pipeline seeds. A portable formula can be adapted
only when its portable tree is its executing evaluator. A formula with an opaque
direct evaluator remains opaque. The simple-constant wrapper can expose its
underlying native predictor without changing its existing formula eligibility.

```java
var program = model.nativeProgram().orElseThrow();
byte[] data = ScientificNativeProgramCodec.encode(program, columns);
var restored = ScientificNativeProgramCodec.decode(data).program();
double prediction = restored.applyAsDouble(row);
var trace = restored.trace(row, 256);
```

The transport is a versioned data envelope (`RNP1`,
`scientific-native-binary64/v1`), with at most 1 MiB, 8,192 native nodes, depth 128,
and 64 measurement columns. Typed operations, literal bits, arities and columns
are checked. Decoding uses the existing bounded AST codec, rejects malformed
UTF-8 and noncanonical/trailing data, and admits no callbacks or source code.
Trace retention is limited to 65,536 events. Evaluation continues when the
retention budget is exhausted, with the final prediction and truncation status
reported separately. Events record raw operand/result bits and guard rejection.
A nonfinite intermediate alone does not classify the final prediction as failed.

These are representation limits, not discovery limits. Existing predictors whose
input width or composed program exceeds the native bounds retain their original
callback. Optional metadata construction catches construction failures only;
prediction exceptions are not swallowed.

## Family coverage

The preceding residual-cause audit identified 19 opaque model occurrences among
33 extremes (14 of the 15 nonfinite occurrences were opaque). The implementation
covers the family construction paths corresponding to these three groups:

| Audit group | Historical occurrences | Implemented paths and retained semantics |
| --- | ---: | --- |
| Elementary/forward/outer/coupled/recalibration | 11 | Elementary finite-inner guards; forward mean, additive and beam compositions; positive/negative exponential and logarithmic outer responses; actual cbrt/root-square/log1p coupled responses; native residual recalibration |
| Power products and residual wrappers | 5 | Raw/shifted/elementary factors, simple-power and simple-constant wrappers, ordered log-space evaluation, exponent parity and invalid-base guards, residual sums |
| Rational families | 3 | Sparse rational axes and polynomial sums, finite/cancellation guard; linked polynomial groups and their distinct cancellation-only guard; existing square-root/sign/scale order |

The counts classify the historical inventory; the old opaque artifacts were not
retrofitted or rerun. Newly generated models on the corresponding supported
paths carry native programs. Unknown callback components and oversized programs
can still yield an empty `nativeProgram()`. Other opaque families, including
direct optimized/dynamic evaluators, output/implicit-power policies, two-power
products, and growth-profile `expm1` paths, are outside this change.

The existing human-readable/algebraic formula exporters remain separate. This
codec does not teach symbolic equivalence engines the native guards or add a new
CLI export mode. Repeated subexpressions can execute more than once in the native
tree; trace event counts describe this evaluator and are not historical operation
work counters. No performance or benchmark-recovery claim follows from this work.

## Targeted tests and review corrections

The final Maven reactor completed with **43 tests, zero failures/errors/skips**:
41 in math algorithms and 2 in discovery. New contract coverage exercises native
execution/trace/tree replay, actual cbrt/log1p behavior, signed zeros, gradual
underflow, overflow, invalid inner operations, log-space cancellation, both
rational guard policies, finite outputs after nonfinite intermediates, bounded
trace retention, immutable inputs, malformed/bounded transport, raw literal bits,
family coverage, and candidate-seed isolation. Existing power, rational, forward,
portable dictionary, simple-constant and underflow tests remain green. The new
codec and its tests are included in discovery's strict compiler gates.
The standalone compatibility replay fixture is explicitly included in the
mathematical module's strict test-compilation gate as well; the final added
include passed `process-test-classes` with all compiler warnings fatal.

Independent review found two compatibility regressions before finalization. Both
were reproduced as failing tests and fixed with the optional native-construction
fallback:

1. Standard discovery on 16 rows and 65 columns (columns 1–64 constant, `y=2*x0`)
   must remain valid although native transport supports at most 64 columns.
2. Residual fitting from a valid depth-128 native source must return the same
   refinements as its opaque equivalent when a larger composed program cannot
   be represented.

The final tests pass both cases. The retained red log records the original
failures, and the final log records the green combined run. The independent
reviewer also replayed both fixes and checked maximum-depth/near-maximum-size
transport, defensive copies, malformed UTF-8, and the construction-only fallback.

```sh
mvn -B -ntp '-P!product-reactor' \
  -pl regelsuche-discovery -am \
  -Dtest=ScientificNativeProgramTest,NativeFamilyProgramTest,ScientificNativeProgramCodecTest,OuterFunctionUnderflowTest,PowerProductSearchTest,SimpleConstantSearchTest,SparseRationalSearchTest,LinkedRationalSearchTest,ForwardEquationSearchTest,PortableSparseDictionaryTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

## Constructed compatibility evidence

`NativeEvaluationCompatibilityReplay` uses only the old API so that the identical
compiled fixture can run against the original and modified classes. Its eight
fixed constructed datasets each have 96 rows and two columns. It records ten
stages per case: power, elementary, simple power, forward, beam, outer, coupled,
rational, residual, and broad discovery/ranking. For each model occurrence it
hashes family, display, complexity, parameter count, existing formula/portable
seed status, and 83 predictions including extrapolation, both zero signs,
subnormals, large finite inputs, infinities and NaN. Broad-discovery captures
also include ranking scores and selected model expressions.

The final capture after both review fixes is identical before and after:

| Quantity | Result |
| --- | ---: |
| Case/stage captures | 80 |
| Model occurrences | 3,550 |
| Existing portable-seed occurrences | 1,306 |
| Predictions compared | 294,650 |
| Nonfinite prediction occurrences | 58,324 |
| TSV SHA-256, both captures | `6328d4afdabad2c832235afceafc9f7b3597b566a57e3a09a438dd4a79af3cbc` |

Numeric fingerprints use `Double.doubleToLongBits`: finite values, infinities and
signed zeros are bit-exact; NaNs are canonicalized. This is not a claim about NaN
payload/sign identity or cross-JDK `Math` results. Raw literal-bit transport has
separate targeted tests. This constructed compatibility panel is not the public
competition corpus, a new search-quality benchmark, or evidence that all possible
candidate populations are unchanged.

### Source and runtime provenance

The original scientific source is commit
`550638e90fbdce0d9941daf85332e9242ff55505`. Because the integration worktree's build
had already advanced to numeric changes, the baseline scientific classes were
privately reconstructed: all 148 scientific package sources were extracted from
that commit and compiled together with Temurin 25.0.5+8-LTS,
`javac -Xlint:all -Werror`. The complete copied scientific class directory was
replaced by this compilation. The remaining dependency classes were copied from
the available integration build at `e1b44b48fe809ef8919ab5abe466c1ccf2cb577a`;
their non-scientific source paths were verified unchanged from `550638e`.
No reactor installation or mutable main-worktree scientific classes were used
as the private baseline.

That local plan commit changes documentation only. Its scientific sources are
identical to the publicly available baseline commit
[`c41d7c3ffb0598d135fc1581602e05a9cdfbdf86`](https://github.com/carstenartur/Regelsuche/tree/c41d7c3ffb0598d135fc1581602e05a9cdfbdf86).
The recorded hashes allow verifying those bytes independently of the local
integration ancestry. The build command above uses ordinary Maven with Java 25;
the recorded run additionally used a temporary proxy configuration and a shared
dependency cache.

`baseline-reconstruction.json.gz` binds the 148 original scientific source files
and all 4,028 private baseline class files to SHA-256 values. Its uncompressed
SHA-256 is `3d793723f6a3edf47fb3d882ced0aa42f771a003957812f32989d9f4791f2d88`.
The candidate was compiled by the final Maven command above in the isolated
runtime worktree. `runtime-binding.json.gz` records the actual ordered classpaths,
full commands, JDK version, candidate scientific source hashes, fixture class
hashes, baseline/candidate class hashes and dependency jar hashes. The capture
script took these bindings before the final comparison and checked that every
bound source/runtime file remained unchanged afterward. The containing Git
commit identifies the candidate source patch; its base is `550638e`.

The final comparison used the same six module class roots in both processes
(core, egraph, search, validation, measurement-core, math-algorithms), followed by
the identical fixture test classes and the same frozen ordered dependency jars.
`capture.py` records and executes this procedure. The first exploratory comparison
had the same fingerprint; this retained final comparison binds the post-review
sources and runtimes explicitly.

Artifacts in `evidence/`:

- `baseline.tsv`, `modified.tsv`, `summary.json`: final paired fingerprints and totals.
- `runtime-binding.json.gz`: exact final process/source/class/jar bindings.
- `baseline-reconstruction.json.gz`: private original scientific-source reconstruction.
- `targeted-tests.log.gz`, `review-regressions-red.log.gz`: final green and prior red verification.
- `baseline.log`, `modified.log`: process output (empty on success).
