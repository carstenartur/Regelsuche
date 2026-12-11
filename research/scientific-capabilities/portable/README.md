# Portable closure of existing scientific candidates

## Result and scope

The existing sparse additive dictionary is now constructed as executable
`ScientificFormula` trees. `atan()` and `sign()` use `Math.atan` and `Math.signum`.
Portable tree restoration, prepared evaluation, common fitting and fitting-only
providers can therefore reuse candidates that previously remained opaque Java
callbacks. Learned harmonic terms and their linked coefficient blocks retain
the same capability.

This is an architecture and numerical-compatibility result. It does not show a
discovery-rate improvement, faster execution or superiority to another symbolic
regression system. Ordinary discovery and native fits are unchanged in the
frozen comparison. Explicitly enabled providers/recursive search can see more
portable seeds; their changed opportunity is intentional and requires its own
quality/cost experiment before a performance claim.

That integrated experiment has now exposed a concrete optional-search loss:
the existing recursive reference changes from **1/16 to 0/16** selected
recoveries, while the strong native reference and the new projection provider
retain their respective 4/16 and 15/16 results. Additional portable seeds alter
the recursive initialization and subsequent population under the same fixed
work budget. The native/default parity below remains valid; it must not be
extended to this optional recursive path. The complete comparison and all
changed fields are retained in the integration report accompanying this change.
The [controlled seed/budget diagnosis](recursive-interaction/README.md) restores
the previous candidate using the historical seeds with the current fitter.
All 22 old seeds remain among the 64 current seeds, but the changed population
allows only one instead of three generations within the same 20-million-node
budget. That historical seed filter is diagnostic only. No case-specific
retuning is included.

The baseline is main `53abf8c` through planning commit `79b9b80`.
The protocol, unchanged replay runner and baseline were committed before any
production mutation in `736be5e`. The
[protocol](PROTOCOL.md), [baseline](baseline.tsv) and [modified capture](modified.tsv)
are retained separately.

## What changed

| Component | Change and preserved contract |
| --- | --- |
| `ScientificFormula` | Adds unary atan/sign with Java Math semantics, portable names and existing unary arity validation. Signed zero, infinities and NaN classification are preserved. |
| `SparseAdditiveSearch` | Constructs every retained fixed-dictionary feature, polynomial product and learned sine/cosine term directly as a typed tree. Existing expression labels, term order, complexity labels and fitted-parameter counts remain unchanged. Fourth/fifth powers retain `Math.pow`; squared/cubed products retain multiplication and association. |
| `LinkedAdditiveSearch` | Builds a portable sum only when every factor is portable. Each block retains its initial +0, ordered integer-weighted sum and outer amplitude multiplication; the model retains its ordered sum of blocks. Opaque factors keep their original evaluator fallback. |
| `FormulaDomain` | Bounds atan monotonically with the existing outward allowance and bounds sign from its endpoint signs. Every intermediate must still be finite: a finite outer atan/sign cannot hide a pole, invalid logarithm or overflowing product. This is a finite-value screen, not a differentiability certificate. |
| `StableFormulaCandidates` | Treats atan/sign as potentially masking infinite intermediate values. The conservative rewrite screen therefore cannot repair an undefined original input into a finite output under these operators. |
| Generic consumers | Portable reconstruction, `FormulaTreeOps`, common fitting and prepared execution already dispatch through the shared operator language. Focused tests qualify the new operators there without a second implementation. |

No new dictionary family, default flag, ranking formula, SDK implementation or
module was added in this task. The Discovery JSON proposal whitelist is an
integration concern outside this task's owned files; it must explicitly accept
the new names before an external provider can submit them over JSON.

## Frozen native comparison

The same runner observes fit-only dictionary values, complete native model
metadata, rank scores and predictions in each arm. The 83 probes per model
include independent ordinary/extrapolation points and repeated-coordinate
signed-zero, tiny/huge, infinite and NaN values. NaN payload/sign is canonicalized;
all other binary64 bits enter the fingerprint unchanged.

| Stage | Captures | Features/models | Prediction values | Nonfinite values |
| --- | ---: | ---: | ---: | ---: |
| Fixed dictionaries | 4 | 222 | 18,426 | 831 |
| Sparse fitting | 16 | 1,693 | 140,519 | 8,259 |
| Ordinary discovery rankings | 16 | 2,159 | 179,197 | 10,141 |
| Total | 36 | 4,074 | 338,142 | 19,231 |

Every row is identical. Both TSV files have SHA256
`30ce44da5dcf3754ef495eb784fc158614b2cd5217a87bba82f0fca3012190d9`.
The unchanged runner has SHA256
`f2858c32cec3ffcfd6d42bc551e922928983180727c73144ad836f63170071f1`.
Other final source hashes are in [source-sha256.tsv](source-sha256.tsv).

This fixture is evidence on Temurin 25.0.5+8-LTS. `Math` permits implementation
variation for some functions; these hashes are not a cross-JDK bit guarantee.
The study is bounded to its recorded dimensions, cases and probes. It does not
prove that every possible input, optional search profile or external callback
has identical behavior or cost.

## Tests and verification

The contract qualification passed 56 tests. A second consumer qualification
passed 22 tests, including the same 10 new tests: **68 distinct tests** passed in
11 classes. Both Maven runs execute the existing scientific-package strict
production/test compilations with `-Xlint:all -Werror`. The standalone replay
runner is additionally compiled explicitly with those flags.

| Test group | Count | Evidence |
| --- | ---: | --- |
| New portable unary contracts | 7 | Direct, archived, prepared and reused evaluation; constant folding; arity; signed zero/extremes/nonfinite inputs; domain crossings; masking of undefined intermediates; common affine fitting. |
| New dictionary/provider contracts | 3 | Every retained native feature is portable; archive/prepared values match; sparse and learned harmonic models preserve parameter accounting; fit-only providers receive atan/sign seeds. |
| Existing domain/witness, stable rewrite, fit, pipeline and sparse tests | 46 | Existing numerical and API constraints continue to pass. |
| Existing linked, recursive and simple-constant tests | 12 | Consumers of the newly typed models continue to pass. |

Direct input-only features have no operations, so the existing planner returns
no prepared plan for them. The dictionary test checks that contract explicitly;
every nontrivial retained feature is tested through prepared and reused plans.

The initial test-first run failed because atan/sign builders did not exist.
An expanded-plan test initially assumed input-only features should have a plan;
that test assumption was corrected after reading the existing zero-operation
guard. No production behavior was changed to satisfy that assumption. The raw
logs, including both failures, remain available. Only trailing whitespace in
the log text is normalized for repository checks:

- [Baseline sparse tests](baseline-test.log)
- [Pre-implementation failing tests](preimplementation-red.log)
- [Contract tests: 56 passing](contract-tests.log)
- [First consumer run: invalid zero-operation assumption](consumer-test-assumption.log)
- [Final consumer tests: 22 passing](consumer-tests.log)

Reproduce the two Maven qualifications from the repository root using Java 25
and the local dependency cache. In the recorded environment the executable is
`/workspace/scratch/d2add24f6e2d-recovery/runtime/run-maven.sh`:

```bash
run-maven.sh -o '-P!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=PortableScientificUnaryTest,PortableSparseDictionaryTest,SparseAdditiveSearchTest,FormulaDomainTest,FormulaDomainWitnessTest,StableFormulaCandidatesTest,ScientificFormulaFitTest,EquationCandidatePipelineTest \
  -Dsurefire.failIfNoSpecifiedTests=false test

run-maven.sh -o '-P!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=PortableScientificUnaryTest,PortableSparseDictionaryTest,LinkedAdditiveSearchTest,RecursiveFormulaSearchTest,SimpleConstantSearchTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

For native replay, compile
`regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PortableDictionaryNativeReplay.java`
with `javac -Xlint:all -Werror` against the reactor's `*/target/classes`, then run
`de.regelsuche.math.algorithms.scientific.PortableDictionaryNativeReplay` with
`-Xmx384m` and one output TSV path. The baseline file must not be overwritten.
Compare the complete output bytes with `baseline.tsv`. The runner's input rows,
targets, probes, seeds and ordering are frozen in its source.

## Separate compatibility check of pending calculus work

The independently published calculus source at
`01fbffe360ecfd1da2d3398cc8aadd7e343d6d70` is not included in this branch.
Its unmodified `ScientificAntiderivatives.java` and `ScalarIntegralDomain.java`
were compiled against the new formula enum, together with the standalone
[compatibility probe](PendingCalculusUnaryProbe.java), using
`-Xlint:all -Werror`. The [probe transcript](pending-calculus-probe.log) records
the external source hashes and outcomes:

- Nonconstant atan/sign primitives explicitly return `UNSUPPORTED` for orders
  one and two; no invalid primitive is produced.
- The pending scalar integral-domain checker conservatively rejects both new
  unary forms. It would need a separate qualified extension to accept them.
- Finite constant atan/sign expressions fold before integration and remain
  supported as constants.

The first standalone compile omitted Jackson's annotation jar from the manually
assembled classpath and failed strict lint. Adding the existing cached
`jackson-annotations-2.23.jar` resolved that harness issue; the
[initial compiler output](pending-calculus-classpath-incomplete.log) is preserved.
No calculus production file was modified or copied into the current module.
These checks establish explicit conservative compatibility, not new integration
rules for atan/sign, differentiability of sign at zero, or a full merged-branch
qualification.
