# Integration with scientific SDK revision 2

## Scope and source identity

This is an integration check, not another capability-panel run or competition
evaluation. The base is `1f5c7186f99dd7e6abafccbd01812f785250957a`, which contains
the unified `EquationSearchConfiguration`, active-experiment contracts, native
predictor access and the current HybridSR API documentation correction.

The five original interaction commits were applied in their existing order:

| Original commit | Integrated commit |
| --- | --- |
| `c60d1ef` | `b80a430` |
| `64457e2` | `78f626c` |
| `10c9ff4` | `093efda` |
| `aae8a1d` | `47ada6d` |
| `615e93b` | `e6bb57e` |

Two conflicts affected generated strategy-index line references. They were
resolved and regenerated against this checkout. `KnotInteractionProviderTest`
now passes an `EquationSearchConfiguration`, constructs the unified report
`Snapshot` and calls the unified `decode` method. No new mathematical change
was needed for SDK revision 2.

The provider, its mathematical unit test, the frozen panel driver and every
previous file in the interaction study directory remain byte-identical to
`615e93b`. The original worktree is unchanged. The source and evidence bindings
in [manifest.json](manifest.json) record these comparisons explicitly. The
qualified capability result remains **18/48 to 24/48**, with eight gains and
two losses under the previously documented equal ceilings. This check neither
updates that result nor qualifies an additional competition score.

## Combined verification

The fresh worktree was built through the application with JDK 25. The selected
Maven reactor tests passed: **69 tests, zero failures, zero errors and zero
skips**. These include the knot generator and strict work accounting, typed
provider registration and codec, SDK delegation, cumulative active budgets,
fresh CV budgets, confirmation without refit, both domain CLI routes,
equation-fit transport, native predictor metadata/traces and strategy links.
The ordinary strict production and test compiler gates ran as part of this
build. See [java.log](java.log).

The first invocation selected the application while the workspace wrapper
disabled the product reactor, so Maven could not find `app`. It failed before
compilation or testing. The rerun explicitly enabled the `full` profile and
selected only `app` and its dependencies. The first invocation is retained in
[java-reactor-selection-failure.log](java-reactor-selection-failure.log).

The real Python adapter launched Java from this new worktree's compiled
classes. **13 tests passed**, with 32 tests outside the chosen focus deselected:

- All six explicit provider/portfolio choices survive estimator cloning and
  retain the Java-confirmed canonical provider identity.
- The knot interaction case actually selects `provider_knot_interactions`;
  the exported selected formula predicts 192 separate synthetic inputs within
  the established test tolerance.
- All four configured CV selectors export their complete final pools and
  preserve their seven search-evidence records.
- Canonical configuration replay, stale-evidence clearing on refit and the
  SRBF worker's reference-pool transport remain valid.

See [python.log](python.log) and [python-command.json](python-command.json).
The single warning concerns the host-provided AnyIO pytest plugin's use of a
deprecated pytest type alias. It does not concern the adapter or Java code.
The runtime Python aliases are byte copies of the checked-in equation evaluator
and regressor; no older installed Regelsuche package was substituted.

The active/monitor tests exercise the common typed-plan path. The Python knot
test supplies the concrete new-provider prediction check. These tests establish
integration and transport; their finite synthetic cases are not a new quality
or runtime benchmark.

## Reproduction

Use JDK 25 and the repository's ordinary Maven dependency setup. The exact
workspace invocation is retained in [java-command.json](java-command.json).
Its equivalent reactor selection is:

```sh
mvn -B '-Pfull,!product-reactor' -pl app -am \
  -Dtest=StrategyCodeReferencesTest,KnotInteractionCandidatesTest,KnotInteractionProviderTest,KnotInteractionDiscoveryTest,EquationProviderPortfolioTest,ConfiguredEquationSearchTest,ConfiguredEquationValidationTest,ConfiguredProviderIntegrationTest,ActiveProviderPortfolioTest,ActiveExperimentServiceTest,ActiveEquationExperimentsTest,ActiveExperimentParityTest,ActiveExperimentCommandTest,ScientificMonitorCommandTest,EquationFitProviderCliTest,EquationFitCliTest,NativePredictorDiscoveryTest,PreparedEquationTest,ScientificNativeProgramCodecTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

For Python, put `research/srbench/experiment` on `PYTHONPATH`, alongside copies
of `scripts/erbench/equations.py` named `regelsuche_srbench_equations.py` and
`research/srbench/experiment/methods/regelsuche/regressor.py` named
`regelsuche_srbench_regressor.py`. Set `REGELSUCHE_CLASSPATH` to this checkout's
compiled `*/target/classes` directories and place JDK 25 first on `PATH`.
Then run the pytest command and selection recorded in `python-command.json`
with the SRBench Python dependencies installed. No official benchmark data
are needed for these tests.
