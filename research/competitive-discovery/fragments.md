# Learned scientific fragments and search actions

## Hypothesis

Subexpressions recurring in independent learned laws can shorten candidate construction on a different outer law. The learned object is a typed expression with free initialization constants, source provenance and coordinate dimensions. Benchmark names and held-out labels are not inputs to learning or proposal generation.

## Core implementation

`ScientificFragmentArchive.learn` extracts bounded subtrees from frozen `ScientificLawArchive` entries. Variables are renamed consistently by their first occurrence; non-exponent literal constants are generalized in the structural key while their exact original values remain available as fit initialization. Literal powers retain their discrete exponent in the key. Support counts distinct source experiment identifiers, so repeated occurrences within a single source do not fabricate cross-task evidence.

The default minimum support is two independent supplied source identifiers. At most 64 fragments are retained; extraction has a shared node-work bound. The archive stores formulas and provenance, never fitting or holdout rows. Proposals bind only compatible coordinate dimensions, apply declared affine unit conversions, and report mapping/proposal exhaustion. Dimensions guide coordinate alignment; this is not a full dimensional-analysis proof for every operator.

## Mechanism qualification

Four core tests pass under the mathematical module's strict Maven production/test compilation. They verify shared `sin(exp(rate*x))` fragments across different outer laws and rates, exclusion of repeated occurrences from only one source, a centimeters-to-meters mapping on the correct input column, work exhaustion and a hard proposal count. These are mechanism tests; they do not establish numerical transfer accuracy or an external competition ranking.

```bash
mvn -B -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=ScientificFragmentArchiveTest test
```

## Integration

The common candidate-provider integration supplies parameter refinement and the existing held-out selector. Training-fit feedback updates bounded action statistics before any holdout access. Independent no-memory, irrelevant-memory and frozen-learning comparisons are recorded with that integration rather than inferred from the mechanism tests above.

## Literature

- [Bayesian Program Learning by Decompiling Amortized Knowledge](https://proceedings.mlr.press/v235/palmarini24a.html): learned component libraries and search policies.
- [ReGAL](https://proceedings.mlr.press/v235/stengel-eskin24a.html): reusable abstractions from program refactoring.
- [Deliberate Evolution](https://proceedings.mlr.press/v306/pang26f.html): separate candidate proposal and training-feedback search control.

## Executable learning and persistence

`ScientificFragmentSearch` implements the shared fitting-only provider. It interleaves reuse, addition, multiplication and coordinate composition. A bounded `ScientificSearchMemory` orders these actions from prior common-fit quality and counted node work, retaining exploration of untried actions. Feedback is issued only after a consumed common fit and before its holdout validation. It contains the proposal and fitting diagnostics, never holdout labels or scores. Duplicate/unissued feedback cannot update the provider. A provider instance belongs to one sequential experiment stream; independent parallel runs use separate frozen snapshots.

`ScientificLearningCodec` persists a versioned, at-most-four-MiB data-only snapshot of fragments, source identifiers, units and aggregate action statistics. It reuses the existing law/tree transport. Canonical keys and node counts are revalidated when decoded; no executable source, credentials or measurement rows are stored. Filesystem persistence is the caller's explicit choice.

SDK entry points are `RegelsucheDiscovery.learnEquationFragments`, `fragmentCandidateProvider`, `encodeScientificLearning` and `decodeScientificLearning`. Providers feed `discoverEquationsWithOptions`; the common fitter jointly adjusts their constants and the existing independent holdouts perform numerical selection.

The core integration passes 23 targeted tests across archive, provider, fitting boundary, exact formula checks and constrained selection. The additional Discovery codec and SDK path pass five tests under strict production/test compilation. Tests demonstrate changed fitted parameters on a different outer law and invariant learned statistics when only holdout targets change. The [frozen transfer protocol](FRAGMENT_PROTOCOL.md) defines the independent numerical panel; its results are reported separately when run.


## First frozen panel result (v1)

The committed v1 protocol produced all 80 rows. Every arm recovered **0/12 signal targets**, **2/2 affine controls** and **0/2 Gaussian-noise controls** at external NMSE ≤1e-8. Adding relevant fragments therefore did not establish an accuracy gain. The relevant frozen arm used 31,999,952 counted primitive evaluations across the 16 datasets, compared with no optional evaluations in the no-provider arm; its observed call time summed to 735 ms versus 234 ms. Calibrating action priorities separately used another 11,999,970 evaluations. Calibration and online updates did not change the signal recovery count. All rows, coverage and costs are preserved in [fragment-results-v1.tsv](fragment-results-v1.tsv).

Inspecting the generic enumeration exposed a breadth limitation: within each action, all seed combinations of the first fragment precede combinations of later fragments. Frequently shared elementary fragments can consequently use most fitting work before less frequent nested fragments are combined with a useful seed. A subsequent development revision interleaves fragments before advancing the seed index. This is a general fairness change, not a benchmark-specific formula or task rule. The original negative result is retained; any new measurements are labelled a later revision and are not substituted for v1.


## Breadth revision on fresh development samples (v2)

Producing integration commit: `aeee5e63ac84a5e01e3f2cbf092b34ee74927736`, including the independently reviewed common-fitter literal-occurrence/depth repairs and current main. The [v2 protocol](FRAGMENT_PROTOCOL_V2.md) was fixed before running its new seeds. All 80 rows are retained in [fragment-results-v2.tsv](fragment-results-v2.tsv).

| Arm | Signal numerical recoveries | Affine controls | Gaussian-noise controls | Optional node evaluations | Sum of observed call times |
| --- | ---: | ---: | ---: | ---: | ---: |
| No fragments | 0/12 | 2/2 | 0/2 | 0 | 229 ms |
| Irrelevant frozen archive | 0/12 | 2/2 | 0/2 | 31,999,932 | 718 ms |
| Relevant fragments, frozen empty action memory | 6/12 | 2/2 | 0/2 | 31,999,926 | 664 ms |
| Relevant fragments, calibrated frozen action memory | 6/12 | 2/2 | 0/2 | 31,999,926 | 654 ms |
| Relevant fragments, online fitting-only action memory | 6/12 | 2/2 | 0/2 | 31,999,926 | 745 ms |

The threshold is external NMSE ≤1e-8, not formal formula equivalence. Relevant fragments recover all six product-parent cases; the six additive-quadratic cases remain below the recovery criterion. Oracle coverage reaches 7/12 for relevant fragments and 1/12 without/with irrelevant memory; it is reported only as a diagnostic and never chooses the output. Calibrated action priorities required an additional 11,999,977 primitive evaluations and 904 ms. They establish no additional recovery gain here; neither does the online arm. Every new provider remains opt-in.

This is evidence that prior subexpressions can transfer to a new outer combination under bounded fitting. V2 uses fresh observations of the same development families, after the v1-informed generic enumeration repair. It is not an untouched-family test, proof of a universal advantage, or official competition result. The no-provider arm leaves its optional allowance unused, so the extra accuracy has a measured computational cost. The first negative panel remains visible rather than being overwritten.

```bash
mvn -B -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=ScientificLearningStudyTest -Dfragment.study=true \
  -Dfragment.study.version=2 test
```

## Frozen new-outer-structure confirmation (v3, reconstructed)

The recovered [v3 protocol](FRAGMENT_PROTOCOL_V3.md) replaces the development
parents with rational and exponential outer structures and replaces online
updates with a direct `RecursiveFormulaSearch` comparator. Archives,
calibration families, ordinary portfolio and optional work ceilings remain
fixed. Source/protocol commit `85627a13e3378e721143e763b5157950e2e8f56b` was
made before either reconstruction measurement; no production implementation
changed.

Two complete runs each retain all 80 rows. Every arm reaches **0/12 selected
signal recoveries and 0/12 oracle signal coverage**, **2/2 affine controls**
and **0/2 Gaussian-noise controls**. Every arm has median selected signal NMSE
`0.0002202422598855`. Relevant frozen and calibrated fragments each use
31,999,911 optional node evaluations; direct recursive proposals use
31,999,897. Calibration adds another 11,999,977 evaluations per repetition.
Only the already recovered affine controls have smaller floating-point
errors; signal predictions are unchanged. All 80 rows and 880 emitted fields
outside observed call time replay exactly.

The [full report, raw results, replay and costs](FRAGMENT_TRANSFER_V3_RECOVERED.md)
retain the negative result and its limitations. The original v3 source edits
and raw rows were lost; this reconstructs the recovered frozen protocol from
the available v1/v2 source. The historical aggregate was already known, and
agreement with it cannot prove source identity or reproduce the lost rows.
The repeat validates this committed reconstruction, not a new independent
confirmation sample. The opt-in mechanism remains; broad unseen-structure
transfer is unsupported by this panel.
