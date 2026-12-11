# Learned projections for compositional equation candidates

Investigation dated 2026-12-10; main baseline `53abf8c`, provider/source freeze
`d380af6`. The [protocol](PROTOCOL.md) was committed before implementation and
the first measurements. No provider changes followed confirmation. The
[stronger-reference addendum](REFERENCE-ADDENDUM.md) was declared after the
primary confirmation and before the additional reference runs.

## Decision

Adopt `ProjectedResponseCandidates` as an explicit optional provider in the
mathematical core. It discovers elementary responses of a learned weighted
combination of anonymous measurement inputs. It uses the existing typed formula
language, shared fitting, validation and provider contract. It changes no
existing default. The independently tested recursive scheduling and parameter
inheritance variants remain research-only: they lost historical recoveries.

The supported positive claim is a constructed, bounded mechanism result for
short single-index compositions. This is not an official ERBench/SRBench score,
a comparison with an external competitor, or evidence that arbitrary functions
can now be discovered.

## What changed mathematically

The earlier composed-coordinate generator considers at most two selected inner
coordinates. The portable language and common fitter can express more general
weighted combinations, but expressing one is different from finding its initial
weights. Existing methods such as translated responses already solve some
multivariable exponential and root laws; their existence is not overlooked here.

The new provider samples fitting rows deterministically, scales their input
coordinates for local regression and estimates a local linear gradient around
each sampled row. It forms a matrix of gradient outer products and extracts up
to two leading directions. Unlike the mean gradient, these outer products do
not cancel merely because the response is even or a periodic derivative changes
sign. The directions initialize short response links; all inner weights and
offsets subsequently remain free parameters of the existing common fitter.

There are six elementary links (`sin`, `cos`, `tanh`, `exp`, `log`, `sqrt`),
single links and compositions of two links, and four initial scales. A fitting
offset gives logarithms and square roots a finite start on the sampled rows.
This changes the proposed hypothesis rather than redefining an operator. It is
not a proof of validity between observations or beyond the observed interval.
The common fitter still rejects nonfinite values on its full fitting fold.

A bounded fitting-only screen retains half the output slots by fitting error
and then preserves different link structures. It sees neither the ordinary
validation labels nor external targets or family identifiers. Target functions
appear exclusively in the study generators and external scoring code.

## Architecture and work limits

`ProjectedResponseCandidates` implements the existing `EquationCandidateProvider`.
`ProjectionDirections` is a package-internal numerical helper in the same core
module. There is no new mathematical implementation in the SDK, no second
parameter optimizer, no new dependency, and no display-string evaluation.
Predictions are represented by portable `ScientificFormula` trees.

The immutable public `Limits` configure preprocessing; immutable diagnostics
describe the last completed invocation. A provider can be reused: mutable arrays
and counters belong to each invocation, with only the final diagnostic snapshot
published through a volatile field. No scalar-time assumption is made, so normal
grouped validation remains applicable.

| Preprocessing ceiling | Standard value |
| --- | ---: |
| Sampled fitting rows / local gradient fits | 64 |
| Neighbor rows per local fit | 32 |
| Projection directions | 2 |
| Screened candidate formulas | 512 |
| Preprocessing AST-node evaluations | 2,000,000 |
| Proposals returned to the common fitter | 32 |

Distance calculations, local fits, screened formulas and preprocessing node
evaluations are recorded separately. The study also grants the common pipeline
768 candidates, 63 nodes, depth 12, 12 parameters, 20 iterations and 20 million
node evaluations. Preprocessing is extra work. Equal upper bounds therefore
do not imply equal consumed work or equal FLOPs. Existing built-in generators
do not all report AST-node counts; a recorded zero is not zero computation.
Zero common work allowance disables preprocessing, and interruption stops its
bounded loops without clearing the thread interruption.

## Primary development and confirmation results

Recovery requires the worse of independent interpolation and extrapolation
NMSE to be at most `1e-3`. The strict column uses `1e-8`. The oracle is a
retrospective availability measure and never selects a model.

| Panel | Existing standard selected | Standard + projection selected | Projection oracle | Projection strict |
| --- | ---: | ---: | ---: | ---: |
| Development, six signal structures × two seeds | 4/12 | 12/12 | 12/12 | 12/12 |
| Confirmation, four new compositions × two seeds, clean | 0/8 | 8/8 | 8/8 | 7/8 |
| Same confirmation structures with observation noise | 0/8 | 7/8 | 7/8 | 0/8 |

Confirmation uses `sqrt(2+tanh(u))`, `exp(cos(u))`, `log(2+cos(u))` and
`sin(sqrt(4+u))`, where `u` is an unknown weighted combination of three to five
inputs. Their complete coefficients, seeds and observation distributions were
fixed in the original protocol. They are new compositions relative to the
development panel, but all belong to the same broad single-index problem class.

The provider source was frozen before the first confirmation run. A second run
reproduces all 56 rows and all 19 non-time fields exactly: 1,064 compared fields,
zero differences. All outcomes, including the noisy failure, are retained.

### Comparison with stronger existing strategies

The primary table above compares with the standard profile. The subsequent
check tests the unchanged source against the existing cumulative `shared`
portfolio used in the earlier ERBench work, and against the original recursive
search with the same 20-million-node allowance. These already exposed cases are
not counted again as fresh evidence.

| Arm | Clean selected / oracle | Noisy selected / oracle |
| --- | ---: | ---: |
| Existing recursive search | 0/8 / 0/8 | 1/8 / 1/8 |
| Existing `shared` portfolio | 2/8 / 2/8 | 2/8 / 2/8 |
| `shared` + projection | 8/8 / 8/8 | 7/8 / 7/8 |

Relative to `shared`, the extra threshold recoveries occur in three structural
families. The `sin(sqrt(...))` family already passed with `shared`; its improved
accuracy is not counted as a new threshold recovery. No previously successful
draw loses its threshold recovery. Both strong-reference runs reproduce all
48 rows and all 13 non-time fields exactly (624 fields).

In the first reference run, 16 full `shared` calls took 7.624 seconds and the
same calls with projection took 8.338 seconds. Medians were 447.533 and 534.545
milliseconds. These are descriptive shared-host measurements, not guaranteed
latencies. Projection added 206,249,131 common fitting node evaluations and
7,585,280 preprocessing node evaluations across those 16 calls. The original
recursive arm used 319,999,891 recorded fitting node evaluations. The complete
second timing run and all stage counts are preserved separately.

## Controls, failures and diagnoses

- Affine confirmation controls retain 4/4 threshold recoveries in both arms;
  independent-noise controls remain 0/4. These counts include clean/noisy
  observation variants, not eight independent structures.
- Adding two irrelevant columns to the weighted sine gives 4/4 confirmation
  recoveries with projection and 0/4 in the standard profile.
- Duplicate and constant input columns each receive two additional recoveries
  in the engineering boundary panel.
- On the deliberately badly scaled/translated inputs, the standard approximate
  predictor remains selected: projection adds no improvement. The separate
  known-structure **and known-initialization** fit succeeds to about `5e-25` NMSE.
  This diagnoses initialization/conditioning, not an expression-language gap.
- A logarithmic response finite on training inputs but undefined on part of the
  requested external set is retained as an explicit invalid-domain control.
  Both arms receive infinite external error; the provider does not certify
  extrapolation across a mathematical domain boundary.

The remaining noisy confirmation failure is `log(2+cos(u))` with five inputs,
seed 19001. The selected simpler cosine has external NMSE `0.00743294085507`;
the best available candidate has `0.00179227470423`. A separately labelled fit
given the correct structure **and true initial coefficients** also reaches only
`0.00179227738230` after optimizing the noisy observations. Consequently this
failure cannot be attributed solely to missing syntax: parameter estimation
and identifiability under this noise matter, and model selection adds another
loss. Neither diagnostic known-structure fit counts as discovery. No provider
or selection tuning followed these diagnoses.

## Rejected recursive variants

The source inspection found a schedule coupling operator choice to tree size,
and the normal mutation path inherited initial rather than fitted constants.
The `BalancedFormulaResearch` experiment changes the schedule and optionally
inherits the fitted portable tree. A regression test verifies that repeated
profiling does not accumulate outer affine wrappers. Fits and domain-start
evaluations share the same 20-million-node ledger.

| Panel including controls | Legacy schedule | Balanced | Balanced + fitted inheritance |
| --- | ---: | ---: | ---: |
| Development, 18 draws | 4/18 | 4/18 | 4/18 |
| Historical recursive panel, 18 draws | 9/18 | 7/18 | 6/18 |
| Historical strict `1e-8` count | 6/18 | 6/18 | 6/18 |

The variants sometimes reduce continuous errors but do not establish a useful
recovery improvement. Both remain solely in test/research sources. The public
recursive implementation and `ScientificFormulaFit.Result` are unchanged.

## Qualification and reproduction

A local Java 25 Maven reactor run passed 30 tests with no failures, errors or
skips: eight new provider tests, three research-schedule tests, 17 existing
formula-fitting/recursive/pipeline tests and two enabled study drivers. Existing
strict production and test compiler executions ran with their unchanged
`-Xlint:all -Werror` configuration. The research helper requires its explicit
strict-test include when this branch is integrated; the root integration owns
that POM change. Subsequent confirmation/reference/diagnostic drivers passed.

One confirmation JVM reported a shared `/tmp/hsperfdata` lock, producing a
Surefire native-channel warning. The test completed successfully and the entire
non-time replay was identical. It was not a compiler warning; no compiler or
test gate was suppressed.

```bash
mvn -B -o -P!product-reactor -pl regelsuche-math-algorithms -am \
  -Dtest=ProjectedResponseCandidatesTest,BalancedFormulaResearchTest,ScientificFormulaFitTest,RecursiveFormulaSearchTest,EquationCandidatePipelineTest \
  -Dsurefire.failIfNoSpecifiedTests=false test

mvn -B -o -P!product-reactor -pl regelsuche-math-algorithms -am \
  -Dtest=ProjectedResponseStudyTest -Dprojection.study=confirmation \
  -Dsurefire.failIfNoSpecifiedTests=false test

mvn -B -o -P!product-reactor -pl regelsuche-math-algorithms -am \
  -Dtest=ProjectedResponseReferenceTest -Dprojection.references=true \
  -Dsurefire.failIfNoSpecifiedTests=false test

python docs/research/scientific-capabilities/composition/analyse.py
```

Use `projection.study=development` or `boundaries` for those panels,
`balanced.study=development` or `historical` with `BalancedFormulaStudyTest`,
and `projection.diagnostics=true` with `ProjectionFailureDiagnosticTest` for
the explicitly non-discovery controls. Raw TSVs, checksums and derived counts
are in `results/`, `evidence-manifest.json` and `summary.json`. The source and
Maven log archive is losslessly base64/XZ encoded in `qualification-logs.tar.xz.b64`.

## Primary literature and limits of the transfer

[Kommenda et al.](https://link.springer.com/article/10.1007/s10710-019-09371-3)
analyze parameter optimization in symbolic regression, including sensitivity
to starting values. The shared fitter already implements the relevant general
separation of structural and numeric work; it was reused, not replaced.

[Xia et al.](https://www.stat.purdue.edu/~yuzhu/stat598m3/Papers/AdaptiveEstimation.pdf)
provide local-linear gradient and outer-product dimension-reduction methods.
[AI Feynman 2](https://proceedings.neurips.cc/paper_files/paper/2020/file/33a854e247155d590883b93bca53848a-Paper.pdf)
uses gradient signatures to expose modular structure. Our bounded proposal
method is inspired by these ideas but implements neither full MAVE nor the
neural graph-modularity pipeline.

[Zhu et al. (2026)](https://arxiv.org/abs/2605.15082) prove central-subspace
recovery properties for gradient products of kernel regression in specified
multi-index polynomial settings. This is relevant evidence that structure may
be learnable before accurate full prediction; those guarantees are not claimed
for this implementation. [Dick (2017)](https://arxiv.org/abs/1704.04998) motivates
domain-aware variation; the finite fitting starts here are not interval proofs.
