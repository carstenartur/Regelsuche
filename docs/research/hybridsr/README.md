# Bounded bidirectional equation candidates

`BidirectionalEquationCandidates` is an optional mathematical-core provider.
It uses the bidirectional-search idea from [HybridSR, section 3.1](https://arxiv.org/abs/2612.12051v1):
enumerate expressions from inputs and reversible transformations from observed
targets, match them up to an affine relation, then reconstruct a candidate for
the original target. The original paper is by Henrik Voigt, Maurice Wenig,
Michael Habeck and Joachim Giesen, *HybridSR: Efficiently Guiding Search-based
Symbolic Regression*, arXiv:2612.12051v1 (2026). Section 3.2 describes the paper's
shared archive and fitting; the bounded archive and common-fitter integration
below are Regelsuche adaptations.

## Integration

```java
var configuration = EquationProviderConfiguration.bidirectional();
var run = RegelsucheDiscovery.discoverConfiguredEquations(
        measurements, targets, options, configuration);
var result = run.result();
var preprocessing = run.evidence().generations();
```

See [platform configuration, CLI and evidence](PLATFORM.md) for executable
commands, canonical settings, active-experiment budgets and portable reports.
The provider factory and `propose()` remain compatible. Its legacy
`diagnostics()` accessor is only the latest call's convenience summary;
retained evidence comes from `generate(context)` or the additive `EquationSearchRun.evidence()` result.

The SDK constructs the core provider and owns no search mathematics. Existing
native formulas enter through the fitting-only `EquationCandidateContext.seeds`
archive. The new forward terms and these seeds share one semantic index. The
provider returns portable `ScientificFormula` trees to the existing joint
parameter fitter and its two unchanged holdouts. It receives no validation
labels, target identifier, reference formula or external evaluation outcome.

No existing search profile enables this provider. The factory overload accepts
explicit `Limits`; zero proposals/evaluations disable preprocessing. A backward
depth of zero supplies a controlled forward-only comparison.

## Implementation and boundaries

Forward enumeration covers input coordinates, fitting-only archived seeds,
elementary unary functions, short arithmetic coordinates and their unary
compositions. Backward paths contain logarithm, exponential, square, square
root, reciprocal and input-dependent addition, subtraction, multiplication
and division. A square path retains the observed sign branch and is not used
when observations cross zero. A zero factor or undefined transformation is
rejected. Trigonometric terms occur in the forward grammar and as factors;
the provider introduces no ambiguous inverse-sine branch.

Several quantizations of standardized output vectors shortlist meetings.
Each semantic hash bucket retains only the first eight terms. Rejected
term/bucket insertions are counted as `indexBucketDrops` (one term may be
rejected from several buckets); `maxIndexBucketTerms=8` is retained in the
limits. Actual drops report `INDEX_BUCKET` and a final `WORK_LIMIT` status
(cancellation takes precedence), without changing which proposals are generated or fitted.
Every hash hit undergoes a complete sampled-vector correlation and affine
fit. The inverse path then reconstructs the original target expression, whose
sampled original-scale error is checked before retaining it. Up to three
different expressions per operation count survive in the invocation-local
proposal archive. The ordinary common fitter evaluates all fitting rows and
the ordinary holdouts choose among its validated models. Sampled finite
values do not prove a global domain or a symbolic identity.

Default preprocessing limits are 96 sampled rows, 512 forward terms, 512
backward states, depth three, 4,096 checked matches, 32 proposals and five
million evaluation units. Units count evaluated formula nodes and scalar
backward transformations. QR, standardization and hashing have separate
finite size bounds. Preprocessing counters are separate from common-fit
node evaluations and must not be presented as one elapsed-time budget.
`maxGenerationEvaluations` caps aggregate metered preprocessing independently
from fitting; `EquationCandidateWorkBudget` carries this extra grant around the unchanged fitting budget.
Unused work is not spent artificially. Interrupted threads retain their interrupt flag.

The finite frontier can fill before its configured depth is reached. Hash
shortlisting can miss noisy relations. Fixed forward shapes do not constitute
arbitrary symbolic regression. The implementation is not the full six-solver
HybridSR portfolio, dynamic sparse dictionary or LLM scheduler, and it does
not inherit that paper's reported benchmark scores.

## Reproduction

The [fixed protocol](PROTOCOL.md) specifies all comparison arms, seeds and
external scoring before the first run. `BidirectionalEquationCandidatesTest`
checks reversible paths, finite-domain rejection, fitting-archive use, exact
resource caps, immutable context snapshots, cancellation, portable replay and
fresh extrapolation. `BidirectionalEquationDiscoveryTest` compares the SDK
with the direct core entry point while retaining both holdouts.

```sh
mvn -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=BidirectionalEquationCandidatesTest,BidirectionalEquationDiscoveryTest,BidirectionalEquationStudyTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Dregelsuche.hybrid.study.output=/absolute/path/results.tsv test
```

Use Java 25. `results.tsv` and `RESULTS.md` retain the measured comparison;
an absent or negative result must not be replaced by a claimed improvement.
