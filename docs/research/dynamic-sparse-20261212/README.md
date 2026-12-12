# Bounded dynamic sparse formula dictionary

This directory retains the first greedy implementation's frozen 252-search
comparison and 72-search diagnosis. The subsequent explicitly bounded support
beam has its own [protocol and results](../dynamic-sparse-beam-20261212/README.md).
The nine original source/protocol files are preserved byte-for-byte in
[`source-v1.zip`](source-v1.zip), with [member checksums](source-v1-members.sha256)
and an [archive checksum](source-v1.zip.sha256). Both original manifests,
`source-sha256.txt` and `diagnosis-source-sha256.txt`, remain unchanged. Current
production and test sources remain in their normal module directories.

From the repository root, extract to a fresh directory and verify both the
ZIP and every historical file against the original manifests:

```sh
archive_dir="$PWD/docs/research/dynamic-sparse-20261212"
historical_copy="$(mktemp -d)"
(
  cd "$archive_dir"
  sha256sum -c source-v1.zip.sha256
)
python3 -m zipfile -e "$archive_dir/source-v1.zip" "$historical_copy"
(
  cd "$historical_copy"
  sha256sum -c "$archive_dir/source-v1-members.sha256"
  sha256sum -c "$archive_dir/source-sha256.txt"
  sha256sum -c "$archive_dir/diagnosis-source-sha256.txt"
)
```

The archive uses the original repository-relative member paths. Its nine
members contain seven Java sources and the two frozen protocols; no current
implementation is moved into the archive. Extraction preserves the original
bytes and leaves a reviewable historical copy outside the current source inventory.

`dynamic-sparse` is an explicit optional provider on the existing configured
SDK/CLI path. The default profiles and the original five-entry `portfolio`
alias retain their previous definitions. Mathematics lives in
`regelsuche-math-algorithms`; the discovery layer only serializes its complete
typed limits and constructs the core provider.

## What is new

Existing `CoordinateDictionary`, `SparseAdditiveSearch` and related native
searches already fit sparse combinations over finite predefined grammars.
The new contribution is iterative growth from fitting-only equations and useful
terms, plus use of preceding providers' fitted formulas when the caller selects
`Allocation.INTERACTIVE`. It does not replace existing sparse fitting.

An invocation starts with input axes, their bounded unary transforms, up to 12
seed roots and bounded seed subtrees. Greedy residual correlation selects up to
four terms by default; the existing pivoted-QR least-squares implementation
refits their coefficients. One path fits sums on normalized observations. If
the sampled responses have a constant nonzero sign, another fits a sparse sum
of `log(abs(term))` against `log(abs(response))` and materializes its exponential,
preserving the observed sign. Every resulting formula is replayed and compared
on the original response scale. Nonfinite columns are rejected.

The best fitting candidates and the terms selected by these sparse fits seed
the next dictionary: unary composition, products and quotients. The initial
dictionary and growth use only the context's fitting rows. Stopping depends on
the explicit round/resource limits, cancellation, no new columns or no further
fitting-error improvement. `maxRounds=0` disables growth while keeping the
initial dictionary, fit method and other ceilings the same.

Proposals are portable `ScientificFormula` trees and use the ordinary common
fitter afterwards. The same interior/edge holdouts still rank and accept them.
Neither external labels nor internal validation scores enter growth, archive
selection or resource allocation. Absolute values in product expressions are
observational domain choices, not proofs that the unknown function keeps its
sign outside the measured region.

The dynamic-library idea is credited to Voigt, Wenig, Habeck and Giesen,
*HybridSR: Efficiently Guiding Search-based Symbolic Regression*,
[arXiv:2612.12051v1, section 3.1](https://arxiv.org/abs/2612.12051v1).
The bounded Java provider, deterministic QR selection, finite growth rules,
ledgers and protocol are this repository's implementation. This is not a
reproduction of the paper's complete solver portfolio, CPU budget or scores.

## Explicit limits and evidence

The public `Limits` record binds rows, columns, sparse terms, growth rounds,
proposals, expression evaluations and linear-algebra reservations. Defaults are
96 rows, 256 columns, four terms, two growth rounds, 24 proposals, five million
generation-node operations and twenty million local linear-algebra units.
Dictionary attempts are bounded by eight times the column ceiling. Logged
columns are cached once; invalid logarithms are also remembered. A per-call
archive is trimmed at twice the proposal limit. There is no cross-call mutable
dictionary or learned global state.

Stored numeric columns are O(rows × columns), including their logged variants
and centered directions. Retained expression trees, seen terms and proposals
have finite attempt/count and structural bounds. The greatest permitted row,
column, term and growth limits are 256, 512, eight and eight. The existing
context bounds inputs, seeds and tree structure. A caller cannot turn this
provider into an unbounded dictionary by increasing only its work allowance.

The `dynamic-sparse/v1` evidence distinguishes the shared
`formula-nodes-and-scalar-transforms/v1` ledger from the local dimension-based
linear-algebra reservation. QR, centering, correlations and copies reserve
local units before execution. These are conservative deterministic counters,
not measured CPU instructions or elapsed-time enforcement. The final report
retains actual columns, attempts, rounds, QR fits, proposals, separate work
counters, local ceilings and limit reasons. Cooperative cancellation preserves
the thread interruption state.

`EquationProviderPortfolio.DynamicSparse` serializes every local field. For
example, `EquationProviderPlan.named("dynamic-sparse,bidirectional")` selects
both providers; the caller can replace the standard FAIR fitting budget with
an explicitly constructed INTERACTIVE budget via `withBudget(...)`.
`--provider dynamic-sparse` exercises the same typed configuration through the
binary CLI. Existing indexed report keys carry its generation evidence.

## Verification and paired evidence

The focused Maven output is retained byte-for-byte in [tests.log.gz](tests.log.gz).
[The log manifest](tests.log.manifest.json) records original and compressed
SHA256 values, sizes and the original Git blob. `gzip -dc tests.log.gz`
reproduces the complete original text, including Maven INFO-line whitespace.

The core controls cover sparse sums at small response scales, a negative
fractional-power product, real growth against the zero-round ablation,
independent work exhaustion, cancellation, deterministic reuse and portable
formula replay. Integration controls cover canonical configuration, malformed
identities, actual configured execution, unchanged holdout use, report bytes
and real binary CLI execution.

The [frozen protocol](protocol.md) fixes nine families, two seeds, two noise
levels and seven arms before any panel results were inspected. Raw rows keep
both provider orders, the strong native reference, negative controls and all
adverse outcomes. [Source hashes](source-sha256.txt) bind that implementation
and protocol. The panel is a development comparison, including families used
for unit-test development; it cannot establish a new external benchmark rank.

### Observed result

The first frozen run completed all 252 searches. **No selected-model quality
gain was observed on this panel.** Every arm recovered 10/18 clean cases
numerically and selected a model with at most 1% external NMSE in 14/36 cases
(including 2/18 noisy cases). Every planned comparison has zero wins, 36 ties
and zero quality losses under the prespecified 1% relative rule and 1e-10 floor.
That is a null quality finding, not evidence that the extra work is free.

| Arm, 36 cases each | Fit-node total | Generation-node total | Separate dictionary algebra total | Measured seconds |
| --- | ---: | ---: | ---: | ---: |
| Native reference | 0 | 0 | 0 | 7.980 |
| Bidirectional | 0 | 6,488,914 | 0 | 7.355 |
| Fixed dictionary | 22,772,920 | 1,117,080 | 5,354,339 | 7.301 |
| Dynamic dictionary | 92,199,582 | 17,283,163 | 32,319,948 | 7.975 |
| FAIR bidirectional, dynamic | 60,984,871 | 23,772,077 | 32,319,948 | 7.781 |
| INTERACTIVE bidirectional, dynamic | 92,199,582 | 23,772,077 | 32,319,948 | 7.856 |
| INTERACTIVE dynamic, bidirectional | 60,984,871 | 24,007,051 | 32,319,948 | 7.932 |

These are sums of optional-work counters, not total native search work. Native
work is outside those ledgers, and its zero validation-prediction field means
unrecorded diagnostics, not that it skipped validation. The fixed execution
order, JIT warm-up and shared host make these wall-time samples unsuitable for
speedup claims. In particular, the lower later-arm timings cannot counter the
observed rise in instrumented work.

Growth adds 406 entries to the whole returned candidate list across the 36
cases versus 258 for the fixed dictionary, including downstream variants;
these are neither new selected winners nor distinct
mathematical identities. External oracle coverage is 10 numeric recoveries
and 20/36 cases below 1% NMSE in every arm. Two individual oracle errors improve
over native (noisy signed product and noisy shifted root), without changing
those counts or selected outcomes. Only the shifted-root oracle improvement
also improves over the fixed dictionary. These oracle diagnostics do not
justify changing selection using external labels.

Resource recycling uses additional fit work: INTERACTIVE in forward order
consumes about 51% more fitting-node evaluations than FAIR, with no selected
gain here. Reverse order returns to the smaller fitting total. Both cost and
order effects remain visible. Neither the dictionary nor interaction should
become a default on this evidence. The separate direct capability control
establishes that growth can improve proposal coverage on its constructed
exponential-composition case; the broad reference already solves that family
in the frozen panel.

The [raw results](results.tsv), [machine-readable summary](summary.json),
[reproducible summary script](summarize.py) and retained logs preserve this
finding. The 44 focused core/configuration/codec/CLI tests in eight suites
passed under Java 25 with strict compilation; the panel is one additional
passing test. The new binary CLI control initially expected the legacy
unindexed reporting key. The test was corrected to the existing portfolio
`PROVIDER_GENERATION_1` key; no production reporting behavior was changed.

### Where the gain is missing

A separately declared [post-panel diagnosis](diagnosis-protocol.md) replayed
the 36 cases for both dictionary arms, transparently recording actual raw
proposals and actual common-fitter feedback. All 72 selected formulas and
external errors reproduced the frozen rows exactly. The diagnosis scores
intermediate candidates only after discovery ends; these remain oracle
coverage measurements.

| Actual pipeline stage, 36 cases | Fixed dictionary | Dynamic dictionary |
| --- | ---: | ---: |
| Generated proposals | 256 | 493 |
| Common-fit attempts | 256 | 447 |
| Common-fit models | 256 | 409 |
| Retained models with provider family | 256 | 403 |
| Cases with a raw numerical recovery | 0 | 0 |
| Cases with a common-fit numerical recovery | 1 | 1 |
| Cases with a retained provider numerical recovery | 1 | 1 |
| Cases with a retained provider error <=1% | 6 | 5 |

Thus the new generator's restricted search already misses the exact external
law in these cases. There is no exact raw recovery subsequently lost by the
common fitter, nor a <=1% common-fit case lost in subsequent retention or
validation. This does not claim that every individual intermediate candidate
survives. Evaluation ceilings leave 46 dynamic proposals unattempted; some
fitted materializations exceed structural bounds, and finite retention removes
six fitted models. The raw per-case records keep those outcomes and statuses.

One adverse coverage effect is visible: on clean AFFINE, seed 87121, the fixed
provider's best retained error is 0.00287828 but growth yields 0.0111663. Native
already supplies an exact winner, so the final selection is protected. The
greedy correlation rule and the larger fitting queue are real limitations;
adding dictionary terms is not monotonically beneficial under finite work.

The greedy sparse selection can favor correlated nonlinear approximations
over the underlying axes. Fixed unit-frequency unary terms do not cover the
shifted multifrequency product, and the finite compositions do not fully
cover the shifted-root or piecewise classes. This diagnosis motivated bounded
beam and marginal-QR-gain selection over candidate sparse supports, now
implemented and evaluated in the [separate follow-up](../dynamic-sparse-beam-20261212/README.md).
Its outcomes are not attributed to this original run. Existing frequency/knot providers are complementary explicit
options, not capabilities newly supplied by this dictionary.

The broader retained native pool already has 20/36 <=1% models while the
ordinary validation winner reaches 14/36. This is a separate observed
selection/extrapolation issue under noise, not evidence that generating more
formulas solves it. Existing provider-aware CV and finite-domain selection
policies need a separately frozen comparison before changing the selector.
The current external oracle must not be used for that decision.

[Diagnosis rows](diagnosis.tsv) and source hashes preserve this extra passing
Java-25 diagnostic test. No implementation or setting was changed for those
first results after they were inspected. The separately versioned beam
extension preserves this record and evaluates new cases under a new protocol.
