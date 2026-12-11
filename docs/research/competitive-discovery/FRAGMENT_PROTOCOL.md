# Frozen learned-fragment transfer protocol v1

Frozen before the first panel run. The purpose is to distinguish useful cross-task structure from simply giving every target an extra search budget. No performance expectation is an assertion in the test.

## Prior knowledge and calibration

Three reusable subexpressions are supplied through six independently identified prior laws: `sin(exp(a*x))`, `exp(sin(a*x))`, and `tanh(exp(a*x))`. Each occurs in two different parents, `fragment+x1` and `fragment²+x1`, with different initial constants. This is deliberately relevant prior knowledge, not a claim of discovering these primitives without sources. The new target outer structures are `1.3+2.1*fragment*x1` and `0.4+1.2*fragment+0.7*x1²`.

Action statistics are calibrated on six additional fitting datasets, one for each target outer structure/motif combination, with independent seed 83,901 and only fitting outcomes exposed by the common provider boundary. Calibration cost is printed separately and the resulting action statistics are frozen before any evaluation datasets are constructed. No validation or external score enters calibration. An online-learning arm begins empty and receives only the current run's fit feedback; it can affect later runs in the predeclared order. Its result is order-dependent and reported separately.

The irrelevant archive uses `cos(cos(a*x))`, `sin(tanh(a*x))`, and `exp(tanh(a*x))` in the same prior parents. All archives use anonymous input units. This panel therefore does not validate physical dimensional inference.

## Paired evaluation

- Six signal families (three motifs × two target parent structures), two seeds: 1,937 and 7,331. Independent 96-row discovery samples on [-1,1]² and 256-row external samples on [-1.25,1.25]²; seed XOR 0x58ab37 for external samples.
- One affine family and one independent Gaussian-noise control, each with both seeds: 16 datasets total.
- Five arms: no fragment provider, irrelevant frozen fragments, relevant fragments with frozen empty action statistics, relevant fragments with frozen calibrated statistics, relevant fragments with initially empty statistics updated online across evaluation tasks.
- Every arm retains the ordinary standard portfolio. Additional proposals share ceilings of 128 candidates, 63 nodes, depth 12, 12 parameters, 12 refinement iterations, 2,000,000 primitive node evaluations, population 16. Recursive evolution is disabled. A no-provider arm can leave this optional allowance unused; equality means ceilings, not equal consumed work.
- Arm execution order rotates with dataset index. The online provider is newly instantiated per dataset with the previous immutable action snapshot.
- Primary output is external NMSE of the SDK's ordinary `best()` choice. Recovery threshold is 1e-8. Oracle coverage is separately marked and never used for selection. Each row includes provider candidates/refits/evaluations, total call time, termination and selected expression.
- Print every row, including unsuccessful/nonfinite predictions. No post-panel tuning. Report calibration work, aggregate fitting work and regressions as well as recoveries. Timings are local observations, not a hardware-independent speed claim.

## Run

```sh
mvn -B -P!product-reactor -pl regelsuche-discovery-sdk -am \
  -Dtest=ScientificLearningStudyTest -Dfragment.study=true test
```

The implementation tests separately require immutable fitting-only contexts, identical learned memory after held-out target perturbations, bounded snapshots, canonical metadata checks, frozen learning and rejection of unsupported exact proofs. The synthetic transfer panel establishes a mechanism only; it is not an external competition result.
