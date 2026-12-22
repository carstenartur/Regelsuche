# Production JMH latency protocol: more warmup v1

## Decision and failure addressed

Issue #981 already compared seven protocols in a finite three-replica study.
Main commit `4ac122f3b012d12529dd10be907e5236d7615d84`, CI run `35417755959`
attempt 1, then failed closed with INCONCLUSIVE for `preparedTargetedSearch`:
`0.797142255 ms/op` with error `7.097983189`, above the unchanged ceiling
`0.729862817`. Its measurement iterations decreased from approximately 1.234
to 0.670 to 0.487 ms/op. This is not evidence of an established regression;
it shows why the existing two-warmup measurement is inadequate for this decision.
The original failed artifact remains evidence, regardless of the diagnostic rerun.

We choose **more-warmup: six warmups / three measurements / one fork**, with
one second for each warmup and measurement iteration. In the retained v2 study
it had zero LOW_PRECISION rows among 87 observations, median relative error
0.080096, p90 0.201663 and median CI cost 1.749 times the control. The
more-measurements alternative also had zero LOW_PRECISION rows and a better
median relative error, but cost 1.936 times the control with p90 0.241444.
This choice prioritizes zero observed LOW_PRECISION with lower CI cost and p90;
it is an explicit engineering choice, not an automatic winner of the study.
See [the retained study outcome](jmh-precision-study-v2-outcome.md).

## Migration boundary

`config/quality/jmh-regression-policy-more-warmup-v1.json` is the execution
source for `:app:jmh`. Forks, iteration counts and both durations come from that record. Its `executionRevision` is
`regelsuche.jmh-latency-execution/more-warmup-v1`. The existing v2 threshold
schema and v3 decision algorithm are reused in separately named policy
instances; no new statistical decision algorithm is introduced.

Every benchmark, unit, family, baseline score/error, multiplier and maximum
is copied unchanged. `baselineExecution` explicitly retains the two-warmup
protocol that produced those historical reference measurements. They are
**historical ceiling references, not newly measured six-warmup baselines**.
The separately named v3 decision policy binds the current threshold bytes by
Git blob SHA-1. INCONCLUSIVE still exits nonzero, as does a precise regression.
No retries, filtering of unfavourable results or threshold relaxation is added.

The publication task explicitly passes `jmh-baseline-more-warmup-v1.json`.
Its older publication ceilings also stay unchanged; `baselineMeasurementPolicy`
preserves their original measurement context. Publication continues to check
both iteration counts and durations. `verifyJmhRegression` depends on that publication
check, so plain `check` also rejects duration drift. The byte-bound policies are
LF-normalized in `.gitattributes`, including `core.autocrlf=true` checkouts.
The default standalone publication
verifier and the historical v2/v3 regression policy files are unchanged.

Allocation profiling and SymPy use their existing, separate protocols.
Historical charts continue to read the frozen historical policy and snapshots;
new measurements are not inserted into that two-warmup history. Quality
acceptance collection retains both old and current policy instances.

## Verification

```bash
mvn -pl regelsuche-quality -Dtest=JmhWarmupMigrationTest,JmhRegressionV3VerifierTest,JmhRegressionV3CliParityTest,JmhPublicationTest,JmhAllocationReportMainTest,SympyFactorizationReportTest verify
mvn --fail-at-end -Pjmh-qualification -pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify
```

The migration controls use synthetic measurements. They check unchanged
ceilings, correct content binding, six-warmup acceptance, two-warmup rejection
by the current contract, historical replay, wrong-unit/duration rejection,
precise regression failure and fail-closed INCONCLUSIVE. Synthetic controls do
not demonstrate actual precision or performance. Current-head CI must execute
and retain the complete benchmark inventory before this migration is accepted.

## Maven measurement and raw replay

The full Maven reactor compiles the application benchmark sources with the JMH 1.36 annotation processor. Failsafe starts separate, uninstrumented JDK 25 forks for the 29 latency measurements and six allocation measurements. The two latency decisions apply the frozen publication baseline and the v3 regression policy, respectively. A failed or inconclusive decision fails verify and retains the original inputs under `regelsuche-jmh/target/reports/jmh/`. To run this part of the reactor on a dedicated runner:

```bash
mvn -Pfull -pl regelsuche-jmh -am verify
```

Ordinary `mvn verify` also replays the two [original CI captures](../regelsuche-quality/src/test/resources/jmh-ci/README.md), including their respective six- and two-warmup policies and the recorded INCONCLUSIVE result. This replay runs without Git metadata, Docker, host Python or new timings. Both independent producers passed in [CI run 44814506351](https://github.com/carstenartur/Regelsuche/actions/runs/44814506351) with the same 29 latency, six allocation and 42 factorization contracts. The required isolated job now runs Maven. Its artifact retains the complete native outputs and the ten established files consumed by the quality index and Pages.

The full reactor also builds the two original factorization benchmark classes and stages their resolved JAR dependencies. The `regelsuche-sympy-jmh` Failsafe test runs JMH 1.37 inside one Testcontainers worker. Its JDK and CPython base images are pinned by digest, its SymPy and mpmath wheels by SHA-256, and its native patchelf package by version. It keeps raw JMH JSON, stdout, stderr and the verified v2 report in `regelsuche-sympy-jmh/target/reports/jmh/`. This separate 42-row factorization matrix is diagnostic and has no historical elapsed-time ceiling. A missing runtime or incomplete matrix fails verification.

The parent POM manages both JMH versions. `jmh.version` supplies the current diagnostic runtime and annotation processor. Only `regelsuche-jmh` overrides that property with the central `jmh.regression.version` pin, which remains 1.36 and must match the frozen application execution policy. Runtime and annotation processor therefore resolve to the same version within each module. Updating the diagnostic matrix does not alter the application policy, historical baseline, thresholds or retained measurements. Changing the application runtime requires a separately versioned execution-policy migration and its benchmark qualification.

```bash
mvn -Pfull -pl regelsuche-sympy-jmh -am verify
```
