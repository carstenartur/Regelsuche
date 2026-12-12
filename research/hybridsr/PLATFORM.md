# Configuring bounded bidirectional search

The optional `bidirectional` provider is available through the existing equation
pipeline, the equation-fit CLI, active experiments and the scientific monitor.
Existing profiles and constructor defaults keep their previous candidate set.
This integration supplies configuration and retained evidence; it does not add
new benchmark recovery or speed claims to the [historical study](RESULTS.md).

## Source and adaptation

Henrik Voigt, Maurice Wenig, Michael Habeck and Joachim Giesen (2026),
[*HybridSR: Efficiently Guiding Search-based Symbolic Regression*,
arXiv:2612.12051v1](https://arxiv.org/abs/2612.12051v1), sections 3.1–3.2, supplies
the primary bidirectional equation-search and shared-archive motivation.
Regelsuche contributes this bounded implementation, fitting-only integration,
portable configuration, cooperative work ledger and unchanged two-holdout
acceptance. Its small forward grammar, reversible paths and three expressions
per size do not reproduce the paper's full solver portfolio, dynamic dictionary,
global Pareto archive or LLM scheduler. Numerical agreement remains empirical;
neither a hash match nor a fitted equation is a symbolic proof.

## Programmatic configuration

```java
import de.regelsuche.discovery.scientific.EquationProviderPlan;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;

var providers = EquationProviderPlan.named("bidirectional");
var configuration = new EquationSearchConfiguration(
        EquationSearchOptions.broadSearch().withJointCoordinatePairs(), providers);
var run = RegelsucheDiscovery.discoverConfiguredEquations(
        trainingInputs, trainingTargets, configuration);
var result = run.result();
var evidence = run.evidence();
String portableSettings = providers.canonical();
var replaySettings = EquationProviderPlan.parse(portableSettings);
```

The canonical `equation-providers/v1` text contains provider choice, all seven
generation limits, all common-fit budget fields, allocation and the separate
generation allowance. Unknown versions, names, fields, duplicates and
noncanonical numbers are rejected. `none()` preserves the old search path.
`EquationSearchConfiguration` binds base search options and the provider plan
for direct search, cross-validation and active acquisition. The serialized
provider plan alone does not recreate training data, prior archives or base
profiles. Typed portfolios use `equation-providers/v2`; both formats have the
same `EquationProviderPlan` entry point.

Custom limits use the record constructor:

```java
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.discovery.scientific.EquationProviderPortfolio;
import java.util.List;

var customProviders = new EquationProviderPortfolio(
        List.of(new EquationProviderPortfolio.Bidirectional(
                new BidirectionalEquationCandidates.Limits(96, 512, 512, 3, 4096, 32, 5_000_000))),
        EquationCandidateBudget.standard()
                .withAllocation(EquationCandidateBudget.Allocation.FAIR)
                .withGenerationEvaluations(5_000_000));
```

`FAIR` uses the existing fixed reservations by stable provider identifier. Each
provider and optional recursive stage receives a disjoint share of candidates,
fitting evaluations and generation operations; unused reservations are not
redistributed. Arbitrary legacy callbacks remain cooperative and unmetered.

`EquationCandidateWorkBudget` carries the generation grant;
`EquationSearchRun(result, evidence)` pairs the original result with immutable
`EquationSearchEvidence`. Each evidence stage wraps its original diagnostics
stage together with its validation count. Active acquisition uses the same
configuration and returns equations plus search history in one result. The
[numerical API migration](../../discovery/sdk-integration-review-20261212.md)
describes the removed duplicate SDK types and positional configuration calls.

## Real CLI entry points

With Java 25, from an unpacked Regelsuche distribution:

```sh
java -cp 'lib/*' de.regelsuche.sdk.discovery.cli.EquationFitCli \
  --profile translated --selection parsimonious --provider bidirectional < training.bin

bin/regelsuche domains experiment TRAIN.csv MENU.csv 4 17 --provider bidirectional

bin/regelsuche domains monitor TRAIN.csv --provider bidirectional \
  --png trace.png < STREAM.csv
```

`training.bin` is the established big-endian wire format: two 32-bit integers
for rows and columns, followed by each row's input doubles and one target
double. It contains training measurements only. No flags still emits the
original single `FORMULA` line. The selected provider adds
`PROVIDER_CONFIGURATION`, `PROVIDER_GENERATION`, `OPTIONAL_WORK` and
`RANKING_VALIDATION_PREDICTIONS` lines. The tests call the actual `main` method
with this binary format, including its parser and output stream.

All three paths accept `--provider none|bidirectional`, the other explicit
[portfolio names](../../discovery/equation-provider-portfolios.md), or
`--provider-config` followed by the canonical settings string. Unsupported names
fail explicitly. Equation-fit supports providers with `cv`, `cv_symbolic`,
`cv_stable` and `cv_regularized`. Each of six folds and the final full-data fit
gets a fresh provider allowance; the allowance is not a bound for all seven
searches together. The complete final candidate pool and its selected index are
exported. Actual Java-backed Python transport tests cover these combinations;
that integration qualification is not a new official SRBench result.

## Active experiments and immutable evidence

The central SDK facade delegates to discovery's active-experiment service and
uses its options and results directly. One `ConfiguredEquationSearch.Session`
binds its `EquationSearchConfiguration` at construction and retains a
remaining optional-work allowance across the initial fit and every purchased
observation's refit. Each returned `Result.searchHistory()` contains immutable
diagnostics for those searches, including the original canonical settings and
each invocation's actual remaining assignment. A retry or new provider does
not acquire a fresh full allowance. Ordinary native candidates keep their
existing behavior and per-search bounds.

```java
import de.regelsuche.discovery.scientific.ActiveEquationExperiments;

var activeOptions = new ActiveEquationExperiments.Options(
        configuration, .05, 16, 2, ActiveEquationExperiments.Policy.UNIFORM, 17);
var activeResult = RegelsucheDiscovery.runEquationExperiment(
        initialInputs, initialTargets, offers, experimentBudget, activeOptions, observe);
var equations = activeResult.equations();
var history = activeResult.searchHistory();
```

Generation receives only fitting rows and fitting-only formula seeds. No
holdout score is used to decide whether generation runs, to initialize its
parameters or to replenish a budget. Active menu responses are decoded only
after purchase; the scientific monitor fits from `TRAIN.csv` before reading
the stream. External final holdouts remain outside these inputs.

`EquationCandidateProvider.generate(context, assignedGeneration)` receives its
separate generation grant and returns an immutable batch of
proposals and optional generation evidence. The pipeline retains that exact
returned object. Reusing the provider for a second dataset cannot overwrite
the first result's evidence. Legacy providers that implement only `propose`
continue through the same fitter and explicitly have no generation accounting.

## What the counters and limits mean

| Resource | Counted work and scope |
| --- | --- |
| Generation operations | Visited forward/reconstructed formula nodes plus scalar backward transformations; capped by the smaller of the local generator limit and its assigned generation reservation. |
| Fitting node evaluations | Existing common-fitter tree evaluations, including derivative probes and replay. Kept separate from generation operations. |
| Validation predictions | Actual model predictions in the common interior/edge ranking passes, including predictions preceding a nonfinite rejection. These are prediction calls, not tree-node counts. |
| Candidates | Structures consumed by the optional pipeline under the existing candidate budget. |

These are not a complete CPU meter or wall-clock sandbox. Hashing,
normalization and QR are constrained by row/frontier/match/parameter bounds.
Native candidate construction, later parsimony comparisons, coefficient
comparisons, measurement proposals and arbitrary legacy callback work are not
included in the optional generation/fit counters or ranking prediction count.
Elapsed diagnostics are observations, not deadlines.

Each generation records implementation `bidirectional-equation/v1`, status,
assigned and consumed units, configured limits, counters and reached limits:

| Limit | Meaning |
| --- | --- |
| `maxRows` | Deterministic fitting-row subsampling; `ROW_SAMPLE` records omitted fitting rows. |
| `maxForward` | Maximum retained forward terms; a blocked insertion reports `FORWARD_FRONTIER` and `WORK_LIMIT`. |
| `maxBackward` | Maximum retained target-path states; saturation reports `BACKWARD_FRONTIER` and `WORK_LIMIT`. |
| `backwardDepth` | Scope of reversible compositions; `BACKWARD_DEPTH` records a nonempty frontier at that depth. Zero is the forward-only ablation. |
| `maxMatches` | Maximum examined hash hits, including subsequently rejected alignments. |
| `maxProposals` | Retained output cap, further bounded by assigned candidates; `PROPOSALS` records truncation. |
| `maxEvaluations` | Local generation operations; exhaustion reports `GENERATION_EVALUATIONS` and `WORK_LIMIT`. |
| `maxIndexBucketTerms=8` | The semantic index keeps the first eight terms per hash bucket. Actual rejected term/bucket insertions are counted in `indexBucketDrops`; one term can be dropped from several buckets. A positive count reports `INDEX_BUCKET` and final `WORK_LIMIT` (cancellation takes precedence), while retaining the same proposals and fits. |
| Other fixed finite bounds | At most `min(24, maxForward / 4)` seeds, 16 factors and three expressions per size; all are recorded, with truncation reasons. Structural node/depth/parameter limits are also retained. |

Interrupted generation reports `CANCELLED` and preserves the thread's interrupt
flag. Insufficient rows, constant targets and explicit zero allowances remain
distinguishable. A completed bounded grammar is not exhaustive symbolic search.

## Portable reports

`ScientificSearchReportCodec` wraps the existing `ScientificLawArchiveCodec`
without modifying its format. A snapshot contains the canonical provider
configuration, a caller-supplied archive of portable laws and the immutable
diagnostic history. It stores no observation arrays or external outcomes:

```java
import de.regelsuche.discovery.scientific.ScientificSearchReportCodec;

var snapshot = new ScientificSearchReportCodec.Snapshot(
        providers, portableLawArchive, List.of(run.evidence()));
byte[] report = ScientificSearchReportCodec.encode(snapshot);
var restored = ScientificSearchReportCodec.decode(report);
```

For active experiments pass the result's `searchHistory()`. The single snapshot
and decoder support both RSQ1 and RSQ2 records with unchanged canonical bytes. The bounded codec
checks versions, lengths, duplicate fields, nonnegative work, resource ceilings,
configuration binding and canonical re-encoding. Existing archive restrictions
remain: opaque or annotated predictors cannot be exported silently. Transport
preserves evidence; it does not independently authenticate its producer or
promote empirical fits to certificates.
