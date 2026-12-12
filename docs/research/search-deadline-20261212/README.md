# Cooperative equation-search deadline

## Cause and scope

The completed [ERBench follow-up](../erbench/native-author-followup-20261212/RESULTS.md)
retains sixteen hard fit timeouts, including
seven formerly successful cases. Their historical results remain unchanged.
Those observations do not establish which individual JVM startup, family,
host-load event or memory pressure caused each timeout.

Code inspection identified a separate, reproducible integration gap:
`EquationSearchBudget` intentionally bounds only optional adaptive work after
the ordinary portfolio. `EquationFitCli` previously had no cooperative limit
for that ordinary portfolio and emitted its selected formula only after the
whole search. The external Python process timeout could therefore discard
all already completed candidates. Increasing that hard limit would change the
experimental protocol; it would not repair the missing runtime contract.

`EquationSearchDeadline` now supplies an **explicit opt-in runtime allowance**
separate from deterministic search settings. The legacy full-portfolio and
adaptive-budget contracts remain unchanged when it is absent.

## Resulting behavior

- Candidate families check the shared allowance before starting. Completed
  families stay available, and their candidates retain the original independent
  interior and edge holdout checks. No external evaluation target is used.
- Expiry before the first family returns a fitting-fold mean, validated by
  both holdouts. It is an available baseline, not a claim of useful accuracy.
- The optional formula-fit ledger checks the same allowance between providers,
  candidates and fitting evaluations. Adaptive refinements share it too.
- Configured searches expose the control through Discovery and the central
  SDK. Cross-validation shares **one** control across all six folds and the
  final search; it does not restart the clock for each fold. Later folds can
  consequently receive only the validated baseline.
- The CLI accepts `--search-millis`. Python's `RegelsucheRegressor` and the
  SRBF worker accept `search_time` in seconds. The requested allowance and
  `COMPLETED`, `TIME_LIMIT` or `CANCELLED` outcome remain visible. Missing or
  unexpected CLI deadline receipts are rejected, and failed refits clear them.
- Python's existing end-to-end `max_time` check and subprocess timeout stay
  active. Its preparation time reduces the requested inner allowance while
  preserving the caller's reserved startup/export margin.

This is **cooperative**, not a hard real-time guarantee. An already running
family or caller callback finishes before the next checkpoint. Input handling,
final validation, model selection, serialization and symbolic parsing also
need time. Callers must reserve margin and retain an external hard guard.
The control does not preempt arbitrary callbacks and does not salvage a
historically killed process. A deadline-truncated portfolio can miss a good
formula that the unrestricted search would discover later.

## Verification

The new Java contract tests initially failed because the invocation-deadline
API was absent. The focused Maven reactor then passed **34 tests**, with no
failures, errors or skips: deadline and cancellation controls, original
adaptive-budget behavior, common provider fitting, actual SDK/CLI output,
all seven configured CV searches and the existing CLI controls. Deterministic
clocks cover expiry after the first family, retained accurate affine models,
a costly simulated provider that prevents a later provider from starting,
and `nanoTime` wraparound. Strict compilation includes the scientific sources
and tests.

The Python adapter/worker run passed **63 tests and 22 subtests**. These include
actual Java invocation, default modes, an explicit zero allowance, complete
candidate export, unchanged hard-timeout handling, invalid limits, stale-state
removal and refusal to silently accept an older SDK. The first Python attempt
stopped at collection because the two installation aliases were missing.
After reproducing the `install.sh` aliases against the current source, all
tests ran. An initial Maven 3.9 offline attempt similarly stopped at plugin
resolution because the shared cache was produced by Maven 3.10; Maven 3.10.2
used that cache normally. Neither attempt is counted as a passing test.

## Synthetic runtime observations

The standalone [probe](SyntheticSearchProbe.java) uses generated training data
and a fixed seed, the existing translated profile, one cold Java process,
one active processor and a 768 MiB heap. It never loads an ERBench case.
[Measurements](measurements.json) retain the source baseline, dimensions,
formulas, portfolio fingerprints and all five post-change observations.

Across three controls, unrestricted before/after runs have the same candidate
counts, selected expressions and fingerprints of every ranked expression and
training prediction. Their counts are 589, 323 and 363. This is a regression
check; three single runs do not establish a general full-work speedup.

| Generated problem | Full search / process | 1,000 ms allowance: search / process | Selected-model result |
| --- | ---: | ---: | --- |
| Eight inputs, 1,024 rows, sine plus quadratic | 3.796 / 3.930 s | 1.138 / 1.268 s | Same approximate selected formula; maximum scaled training error 0.08320 |
| Eight inputs, 1,024 rows, rational expression | 4.108 / 4.240 s | 1.261 / 1.426 s | Exact prediction of the generated training values in both modes |

The bounded runs report `TIME_LIMIT` and retain 187 and 205 candidates. They
perform less work; this is not faster evaluation of the same complete search.
Their 138/261 ms allowance overruns demonstrate the atomic-family boundary.
The full baseline cases finish near four seconds and do **not** reproduce the
historical 45-second tail. No additional historical competition hit, reclaimed
timeout or new external qualification is claimed.

## Use and reproduction

For example, `RegelsucheRegressor(max_time=45, search_time=30)` reserves fifteen
seconds outside the requested inner allowance. This is an explicit example,
not an optimized default or a promise that fifteen seconds always suffices.
SRBF accepts the same additional option. Existing configurations omit it.

Java callers create `EquationSearchDeadline.afterMillis(...)` and pass it to
`RegelsucheDiscovery.discoverConfiguredEquations` or
`validateConfiguredEquations`. Reuse the same object only for the sequential
searches intended to share one invocation budget; it is thread-confined.

The focused Java verification is locally executable with Java 25 and Maven:

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=EquationSearchDeadlineTest,EquationSearchDiagnosticsIntegrationTest,SearchControlTest,EquationCandidatePipelineTest,EquationDeadlineCliTest,EquationFitCliTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

After compiling the reactor, compile the standalone probe with
`javac -Xlint:all -Werror`, using the reactor's `target/classes` directories on its classpath.
Run the compiled class with `java -Xmx768m -XX:ActiveProcessorCount=1` and
arguments `8 1024 2` for full mode, or `8 1024 2 1000` for the one-second
cooperative mode. The reported search interval excludes Java startup; the
parent process duration in the retained measurements includes it.

Future qualification must freeze the explicit allowance, all overhead budgets,
the actual compiled source and the evaluation protocol before a new dataset
is opened. The historical `NOT_QUALIFIED` decision remains in force.
