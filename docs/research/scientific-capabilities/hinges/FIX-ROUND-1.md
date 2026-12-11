# Additive-knot review fixes, round 1

This addendum preserves the original `PROTOCOL.md`, study definitions, development
data, confirmation tables, `summary.json` and their historical claims. The two P2
review reproductions justify this narrow changed-source check. They are additional
regressions, not new independent structural families or a new discovery benchmark.

## Changes and their limits

1. The provider uses the independently reviewed
   `ScientificFormulaFit.assessStructure` before the first QR and before each
   extension trial. The trial structure retains every affine/path column with a
   nonzero placeholder coefficient, so the preflight is conservative about
   columns whose eventual fitted coefficient might be exactly zero. The same
   shared preflight checks the actual emitted formula. No separate parameter
   counter or numerical fitter was added. A path with no eligible extension
   stops, and an eligible shorter prefix is retained.
2. Safe original-coordinate materialization keeps its original arithmetic. If
   a raw coefficient, intercept correction or training prediction is nonfinite,
   the provider emits divided coordinates before translation. The divisor is
   `2^e`, where `e = Math.getExponent(axisScale)` is a structural integer. The
   coefficient and knot are converted to that coordinate system. This avoids
   both an overflowing reciprocal and an overflowing raw `x-k`.
3. Encoding the divisor through a moderate free base avoids placing a free
   subnormal literal in the common fitter's finite-difference parameter vector.
   The ordinary POWER semantics keep the integer exponent fixed and count the
   base as a free literal. No AST or fitter exception was introduced. Once a
   chosen prefix needs normalization, subsequent prefixes retain it and are
   preflighted with that actual extra parameter cost.

The provider remains fitting-only, optional, bounded and immutable. No benchmark
identity, target structure, held-out score or family identifier enters production.
No SDK, POM, defaults, dependencies or global research matrix were changed here.

## Boundary evidence before confirmation

`ReviewFixProbe.java` reproduces the review's 128 inputs from
`SplittableRandom(411)`, including the exact tiny/wide scales and offset. Its
separate `fix-round-1-probe.tsv` retains every prefix, parameter count, direct
error, typed-roundtrip comparison, common-refit outcome and nonfinite count.

| Review case | Proposals | Work | QR fits | Common parameters |
| --- | ---: | ---: | ---: | --- |
| Ordinary scale, limit 12 | 4 | 1,315,840 | 43 | 4, 6, 8, 10 |
| Ordinary scale, limit 2 | 0 | 8,192 | 0 | None |
| Ordinary scale, limit 4 | 1 | 214,016 | 13 | 4 |
| Ordinary scale, limit 6 | 2 | 495,616 | 24 | 4, 6 |
| Scale `1e-310`, limit 12 | 3 | 864,256 | 34 | 6, 9, 12 |
| Scale `1.6e308`, limit 12 | 3 | 864,256 | 34 | 6, 9, 12 |
| Scale `1e-310`, limit 6 | 1 | 214,016 | 13 | 6 |

All six tiny/wide proposals are finite and their typed round-trips agree exactly.
All six common refits return `FITTED`, with fitting NMSE from approximately
`1.17e-30` to `9.24e-28`. Unit tests additionally require every such refit to have
NMSE below `1e-20`, maximum error below `1e-9` on an independent 81-point grid,
and exact typed evaluation after refitting. The largest direct, unrefined
quantile-prefix error is about `0.15324`; common fitting still performs the knot
refinement. The extra free scale parameters legitimately reduce four prefixes
to three under the same limit of twelve.

The offset `1e14` probe intentionally retains the ordinary arithmetic and its
conditioning limitation: best fitting NMSE is approximately `9.585e-4`, with
maximum training error approximately `0.1202` for that prefix. At scale `1e308`,
the first three raw prefixes refit but the fourth still reports
`NUMERICAL_FAILURE`, as in the original review. These results rule out a claim of
universal unit/offset invariance or guaranteed successful refitting of every
portable proposal. The fix addresses finite normalization loss in the two
reported overflow cases.

The three existing tests retain deterministic/nonmutation/immutable-output,
work-limit, interruption-preservation, repeated-axis and unseen-knot checks. Two
new tests cover the parameter boundaries, an entirely ineligible eight-axis
dictionary, both extreme scales, normalized prefix budgeting and typed output.

## Retained qualification

All commands use Java 25 and the local Maven wrapper/cache, offline. Existing
scientific production and test compilation gates run with `-Xlint:all -Werror`.

```bash
/workspace/scratch/d2add24f6e2d-recovery/runtime/run-maven.sh -o '-P!product-reactor' \
  -pl regelsuche-math-algorithms -am -Dtest=AdditiveKnotCandidatesTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

- `fix-round-1-red.txt`: the two added tests reproduce both P2 findings on the
  unchanged provider; 5 tests, 2 expected failures, no errors/skips.
- `fix-round-1-normalized-literal-failure.txt`: the first division-only fallback
  preserves emission but fails common refitting at the tiny scale; retained as
  negative development evidence, 5 tests with 1 failure, no errors/skips.
- `fix-round-1-targeted.txt`: final strengthened tests, 5 passed, no
  failure/error/skip, both strict compilation gates executed.
- `fix-round-1-probe-qualification.txt`: exact classpaths and Java commands;
  probe compiled with `--release 25 -Xlint:all -Werror` and executed successfully.

## Changed-source confirmation plan, fixed before execution

Freeze this provider/test change before confirmation. Run the unchanged declared
confirmation families, seeds, observations, noise, common budgets and metrics
once, then perform one exact deterministic replay. Retain all original negative
families. Use new names `fix-round-1-confirmation.tsv` and
`fix-round-1-replay.tsv`; do not overwrite historical tables. The independently
supplied study instrumentation also writes `.complexity.tsv` companions using
the selected model's actual complexity and fitted-parameter count, without
changing the original main TSV format or numerical flow.

`analyse_fix.py SOURCE_COMMIT` will compare all non-time fields between the new
runs, compare those fields against historical `confirmation-a.tsv`, verify all
companion fields, preserve costs and record data/source hashes. Repeated draws
only address changed-source and determinism risks; they add no independent
family coverage. Confirmation results will be appended after execution.

## Confirmation and replay result

Frozen provider/test source: `d1197ac435b85f082d8a45b48ec0ffacb8148457`.
The separately supplied instrumentation was cherry-picked as `15600dc` from
`410c8ec`; it only adds the selected-model companion output. No production or
study code changed after the fix freeze.

The confirmation command enables the five provider tests and the study:

```bash
/workspace/scratch/d2add24f6e2d-recovery/runtime/run-maven.sh -o '-P!product-reactor' \
  -pl regelsuche-math-algorithms -am \
  -Dtest=AdditiveKnotCandidatesTest,AdditiveKnotStudyTest \
  -Dcapability.hinge.study=true -Dcapability.hinge.phase=confirmation \
  -Dcapability.hinge.output=/workspace/scratch/d2add24f6e2d/regelsuche-capability-knots-fix/docs/research/scientific-capabilities/hinges/fix-round-1-confirmation.tsv \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

It passes **6 tests, zero failures/errors/skips**. The production strict gate
recompiles 248 source files and the test strict gate 145 source files. The full
output is retained in `fix-round-1-confirmation-qualification.txt`.

One replay uses the same command with `-Dtest=AdditiveKnotStudyTest` and output
`fix-round-1-replay.tsv`; **1 enabled test passes**, zero failures/errors/skips.
Its complete output is `fix-round-1-replay-qualification.txt`. Analysis runs:

```bash
python3 docs/research/scientific-capabilities/hinges/analyse_fix.py \
  d1197ac435b85f082d8a45b48ec0ffacb8148457
```

All **1,440 non-time fields** in the 96 study rows match between fixed
confirmation and replay; all also match historical `confirmation-a.tsv` exactly.
All **864 companion fields** match between fixed confirmation and replay. The
three data hashes recorded by historical `summary.json` are unchanged. The new
summary retains original/new data hashes and provider/fitter/test source hashes.

Selected recovery remains **14/48 to 28/48**, available recovery **16/48 to
30/48**, with 14 threshold wins and zero losses, 20 continuous improvements and
zero deteriorations. The same negative controls and unresolved families remain.
Provider totals remain **64,426,560** prepaid units and **2,149** QR fits, with
40 `COMPLETED` and 8 `WORK_LIMIT` results; common extension work remains
**19,548,840** AST nodes. All selected predictions remain finite. Broad-search
legacy work is not included in its zero common-extension counter.

Measured search times for broad versus knots are 1.913s versus 1.844s in fixed
confirmation and 2.020s versus 1.946s in replay. These short sequential timings
remain warmup/order sensitive, and no speedup is inferred. The exact equality of
the original ordinary-scale measurements supports retaining that original narrow
opt-in conclusion; it does not add structural coverage or establish general
floating-point invariance.
