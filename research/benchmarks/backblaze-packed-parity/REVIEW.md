# Reviewing PR #1785

[Technical overview](OVERVIEW.md) · [Full PR](https://github.com/carstenartur/Regelsuche/pull/1785)

## Review the Implementation Without Data

The following two commits on `review/1785-java-e327a7f4` reproduce only the Java module changes from [e327a7f4](https://github.com/carstenartur/Regelsuche/commit/e327a7f4f88ae58934dbe6f62aada8984e46b74e). They are review snapshots. Submit changes to the draft PR on `research/parity-break-even`. The snapshots stay fixed as that branch evolves.

1. [Parity algorithm, SDK and tests · six files](https://github.com/carstenartur/Regelsuche/commit/a3f135318ee3ee12f83201ff1956c9d55f68f5db). Check the default builder, the explicit search path, cache validation and the optional calibration decision. Both builders should produce identical parity. Invalid output windows must leave buffers untouched.
2. [Benchmark timing and tests · four files](https://github.com/carstenartur/Regelsuche/commit/e072a366599c168918272d3827b65aede2e7f6a0). Check how elapsed time and thread CPU measurements are distinguished and how unavailable readings are handled.

[All ten Java files in one diff](https://github.com/carstenartur/Regelsuche/compare/79524738f532db08a6bf70f497f49d40646e1780...e072a366599c168918272d3827b65aede2e7f6a0). These views exclude the experiment harnesses, workflows, generated measurements and baseline history.

## Review the Current Branch

Run from the root of a full checkout. Each command selects a separate scope. Git resolves the common ancestor against the current base, so the commands also work after subsequent changes.

```sh
git fetch origin main research/parity-break-even
base=$(git merge-base origin/main origin/research/parity-break-even)
tip=origin/research/parity-break-even
git diff "$base" "$tip" -- regelsuche-math-algorithms/src regelsuche-optimization-sdk/src
git diff "$base" "$tip" -- regelsuche-benchmarks/src
git diff "$base" "$tip" -- 'research/benchmarks/*.java' 'research/benchmarks/*.py' 'research/benchmarks/*.sh' 'research/benchmarks/*.c'
git diff "$base" "$tip" -- .github/workflows .gitattributes
```

With JDK 25 and Maven on the checked-out PR branch, run the focused module tests independently of the measurement runs.

```sh
mvn -B -ntp -pl regelsuche-optimization-sdk,regelsuche-benchmarks -am \
  -Dtest=SharedByteXorTest,PackedParityPlanTest,TableXorReductionSdkTest,BenchmarkTimingTest,NativeScalarDiagnosticsTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

## Audit the Measurements Separately

- [Builder study](amortization/factors/phases/variants/direct/README.md) and [input to both figures](amortization/factors/phases/variants/direct/data/summary.csv)
- [Generated code and vector execution](amortization/factors/phases/variants/execution/README.md) and [repeated break-even runs](amortization/factors/phases/variants/execution/payback/repeat/README.md)
- [Thread clock probes](amortization/thread-clocks/README.md) and [standalone regex experiment](../regex/README.md)

Recorded outputs remain at their original paths for replay. GitHub can collapse files marked as generated. Plain Git still shows the data. Use `git diff --stat "$base" "$tip" -- research/benchmarks` to inventory the entire experiment.
