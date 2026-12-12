# Feedback, RMSE and SDK revision 2 integration

## Scope

This check combines the already qualified feedback-selection and RMSE changes
with the unified SDK and the opt-in knot interaction provider. It does not
repeat the Silverbox training study or evaluate official test data. Frozen
studies, model files, predictions, reports and their original source snapshots
remain unchanged.

The base is the clean knot/SDK integration commit
`01abb5acf3b1c706aafb28ce60ec1d0b9ac5c2bb`. The requested commits were applied
in order:

| Original commit | Integrated commit | Scope |
| --- | --- | --- |
| `582be52` | `6923046` | Frozen training-only protocol |
| `bed4f9a` | `7030cbd` | Validation-bound feedback selection and SDK delegation |
| `715b6ef` | `64152db` | Training/validation evidence |
| `9a5a329` | `4e50207` | Frozen-model evaluation driver and protocol |
| `ce2446d` | `3a269ae` | Existing official evaluation evidence and report drafts |
| `41b8ba2` | `21f990a` | Scale-safe RMSE and unchanged independent review evidence |

The only manual integration conflict concerned generated strategy-index line
references around an added strategy entry. Both entries were retained and the
references regenerated. The API and POM additions merged directly.
`discoverRefinedFeedbackLaw` remains a thin call to
`PolynomialFeedbackSelection.select`; no mathematical policy was added to the
SDK facade. `EquationFitCli` is unchanged by this integration; its separate
complexity refactor is not included in this verification record.

## Verification

The fresh worktree was built through the application with JDK 25 and the
existing strict production/test compiler gates. **100 selected tests passed,
with zero failures, zero errors and zero skips.** The source-bound command and
the complete result are retained in [command.json](command.json),
[java.log](java.log) and [manifest.json](manifest.json).

The focus includes the eight RMSE tests, ten feedback-refiner tests, seven
selection tests, two scale regressions, two SDK feedback-delegation tests and
two existing dynamics tests, together with the previously combined provider,
active-experiment, CV, knot, native-predictor and CLI checks. The SDK comparison
asserts equality of the selected model, validation error and work evidence
against the mathematical core.

The Silverbox research drivers are compiled by their ordinary strict gates,
but neither study nor frozen official evaluation is in the executed test
selection. No benchmark-specific enabling property or data path is supplied.
The result is an integration check and adds no competition score.

The RMSE helper is byte-identical to the independently reviewed source with
SHA-256 `515d93d0c0fa2491d9226c97ee4693c40d2c17c8d715a9130110a3243ba7cb74`.
Its preserved independent 84-case review has eight finite one-ULP differences;
this integration makes no general correct-rounding claim.

## Preservation checks

[historical-identity.json](historical-identity.json) records **123 byte-identical
files** against their original source commits:

- 58 Silverbox source, protocol, model, evidence and report files against
  `ce2446d`.
- 31 RMSE source and review-evidence files against `41b8ba2`.
- 34 knot source and evidence files against `01abb5a`.

The original knot integration worktree and its `01abb5a` head were not modified.
No historical Java study driver was migrated or fitted again. The earlier
13-test real Python/Java transport check remains bound to that knot integration
record; this follow-up does not relabel it as a new Python test run.

## Reproduction

Use JDK 25 and the usual Maven dependency setup. The workspace wrapper disables
`product-reactor`; enabling `full` and selecting `app` with dependencies gives
the same bounded reactor used here. The exact invocation is in `command.json`.

```sh
mvn -B '-Pfull,!product-reactor' -pl app -am \
  -Dtest=StrategyCodeReferencesTest,RootMeanSquareErrorTest,PolynomialFeedbackRefinementTest,PolynomialFeedbackSelectionTest,FeedbackValidationScaleTest,FeedbackRefinementDiscoveryTest,DynamicsDiscoveryTest,KnotInteractionCandidatesTest,KnotInteractionProviderTest,KnotInteractionDiscoveryTest,EquationProviderPortfolioTest,ConfiguredEquationSearchTest,ConfiguredEquationValidationTest,ConfiguredProviderIntegrationTest,ActiveProviderPortfolioTest,ActiveExperimentServiceTest,ActiveEquationExperimentsTest,ActiveExperimentParityTest,ActiveExperimentCommandTest,ScientificMonitorCommandTest,EquationFitProviderCliTest,EquationFitCliTest,NativePredictorDiscoveryTest,PreparedEquationTest,ScientificNativeProgramCodecTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```
