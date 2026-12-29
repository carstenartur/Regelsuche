# Reproducing the Backblaze encoder study

[Technical overview](OVERVIEW.md) · [Study history and discussion](https://github.com/carstenartur/Regelsuche/pull/1785)

## Review the Implementation Without Data

The two snapshots below isolate the Java module changes from [e327a7f4](https://github.com/carstenartur/Regelsuche/commit/e327a7f4f88ae58934dbe6f62aada8984e46b74e). Use the pinned revisions to check the code associated with the measurements.

1. [Parity algorithm, SDK and tests · six files](https://github.com/carstenartur/Regelsuche/commit/a3f135318ee3ee12f83201ff1956c9d55f68f5db). Check the default builder, the explicit search path, cache validation and the optional calibration decision. Both builders should produce identical parity. Invalid output windows must leave buffers untouched.
2. [Benchmark timing and tests · four files](https://github.com/carstenartur/Regelsuche/commit/e072a366599c168918272d3827b65aede2e7f6a0). Check how elapsed time and thread CPU measurements are distinguished and how unavailable readings are handled.

[All ten Java files in one diff](https://github.com/carstenartur/Regelsuche/compare/79524738f532db08a6bf70f497f49d40646e1780...e072a366599c168918272d3827b65aede2e7f6a0). These views exclude the experiment harnesses, workflows, generated measurements and baseline history.

## Inspect the Recorded Study

The commands below show the changes between the last shared base and the recorded study. A full checkout with access to GitHub is required. The commands leave the working tree unchanged.

```sh
base=9086fb24dbb9a84e219016994504ef32c49fe4f9
tip=c871424f96b3b0b71d8ab1e4887a56a6c844d405
git fetch origin "$tip"
git diff "$base" "$tip" -- regelsuche-math-algorithms/src regelsuche-optimization-sdk/src
git diff "$base" "$tip" -- regelsuche-benchmarks/src
git diff "$base" "$tip" -- 'research/benchmarks/*.java' 'research/benchmarks/*.py' 'research/benchmarks/*.sh' 'research/benchmarks/*.c'
git diff "$base" "$tip" -- .github/workflows .gitattributes
```

With JDK 25 and Maven at the root of the repository, run the focused module tests independently of the measurement runs.

```sh
mvn -B -ntp -pl regelsuche-optimization-sdk,regelsuche-benchmarks -am \
  -Dtest=SharedByteXorTest,PackedParityPlanTest,TableXorReductionSdkTest,BenchmarkTimingTest,NativeScalarDiagnosticsTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

## Audit the Measurements Separately

- [Builder study](amortization/factors/phases/variants/direct/README.md) and [input to both figures](amortization/factors/phases/variants/direct/data/summary.csv)
- [Generated code and vector execution](amortization/factors/phases/variants/execution/README.md) and [repeated break-even runs](amortization/factors/phases/variants/execution/payback/repeat/README.md)
- [Thread clock probes](amortization/thread-clocks/README.md) and [standalone regex experiment](../regex/README.md)
- [Encoder selection on JDK 25](discovery/tune/README.md), [startup and steady state](discovery/tune/lifetime/README.md) and [fresh workers on JDK 27 and 28 EA](discovery/tune/lifetime/field/README.md)

To check the recorded forecasts without starting any JVMs, run the following in a fresh checkout. The report regenerates `forecasts.csv` from the saved observations.

```sh
cd research/benchmarks/backblaze-packed-parity/discovery/tune/lifetime/field
python3 report.py
git diff --exit-code -- forecasts.csv
```

Recorded outputs remain at their original paths for replay. GitHub can collapse files marked as generated. Plain Git still shows the data. From the repository root, use `git diff --stat "$base" "$tip" -- research/benchmarks` to inventory the entire experiment.
