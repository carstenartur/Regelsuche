# Pre-outcome harness review: correction round 1

Reviewed source: `33399d0c9826bfda15c823a49d06befffaf247e3`. The three blocking
findings were accepted before any public observation was generated or fitted.
No solver, selection, sampling, fitting budget, or success threshold changed.

## Corrections and evidence

1. **Independent native outcomes.** The current worker now reconstructs exactly
   the requested arm. The legacy `unused` argument retains the earlier all-arm
   study behavior. The new harness runs all five arms separately with independent
   120-second deadlines and statuses, with one resident replay JVM. A constructed
   damaged bidirectional archive first caused a valid requested joint replay to
   fail; after correction, joint succeeds and the damaged arm fails alone.
   [Before](native-isolation-red.log), [after](native-isolation-green.log).
2. **Consumed-byte integrity.** Shared exact-set/content verifiers bind the actual
   `panel/scoring` aliases, native prediction files/status, and scored artifacts.
   They run at the declared before/after phase boundaries and before summary.
   Constructed tests replace an external alias while preserving the original
   sealed file, add an unexpected external file, and mutate a native vector after
   its first verification; every change is rejected.
3. **Complete input-failure branch.** Every generation failure emits five explicit
   availability rows as well as scored rows. Previously, a wholly failed panel
   reached the untyped-empty-table error. The corrected constructed test runs all
   768 planned failures through fit freeze, native phase, scoring, scoring freeze
   and summary. It retains all 3,840 scored/availability rows, infinite quality
   errors and a no-go result. The test substitutes an inline executor and uses
   no public observations, external generator, Java fits, or source formulas.
   [Before](all-generation-red.log), [four passing Python controls](review-fixes-python.log).

The recorded process exit code is also read after forced close, preserving the
actual final code instead of an empty pre-termination poll result.

## Focused commands and results

```sh
env JAVA_HOME=/workspace/scratch/90458e956b79/runtime/jdk25 \
  JAVA_TOOL_OPTIONS=-Xmx768m \
  /workspace/scratch/90458e956b79/runtime/apache-maven-3.9.16/bin/mvn \
  -B -o -Dmaven.repo.local=/tmp/regelsuche-43771-runtime/m2 \
  -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=AdaptiveErbenchStudyTest,EquationFitProviderCliTest \
  -Dsurefire.failIfNoSpecifiedTests=false test

env PYTHONPATH=/tmp/erbench-qualification-python python -m unittest discover \
  -s docs/research/hybridsr/erbench-prequalification \
  -p 'test_qualification.py' -v
```

The Java reactor passed with the existing strict compiler executions: eight
executed tests passed; the opt-in Maven study launcher was skipped. The new worker
control includes direct per-arm native replay with a damaged unrelated archive.
All four Python controls passed, including the complete 768-case failure pipeline.
The separate real Java worker process reproduced the native-isolation correction.
Five constructed native/export scorer controls also passed; their finite masks
and raw prediction values agree exactly. [Scorer control values](scorer-smoke.jsonl).

The Maven log is `/tmp/erbench-review-fixes-java.log`; its XML reports remain in
the worktree's SDK `target/surefire-reports`. These checks validate harness behavior,
not public ERBench quality or competition improvement.
