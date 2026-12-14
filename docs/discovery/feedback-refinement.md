# Validation-gated feedback refinement

`RegelsucheDiscovery.discoverRefinedFeedbackLaw(...)` adds an explicit workflow
for the existing finite-memory scalar feedback models. Mathematical fitting,
free simulation and selection remain in `regelsuche-math-algorithms`; the SDK
only delegates. Existing `discoverFeedbackLaw(...)` and `refineFeedbackLaw(...)`
keep their behavior.

```java
var result = RegelsucheDiscovery.discoverRefinedFeedbackLaw(
        trainingInputs, trainingOutputs, fittingPrefixLength, measuredWarmup,
        allowedShapes, 0.05, PolynomialFeedbackRefinement.Options.defaults());
```

All supplied values belong to the caller's training partition. The chronological
tail selects a structure and whether refinement should be used. External test
observations do not belong in this method. After selecting that arm, the chosen
structure is refitted on the complete supplied training partition.

1. The existing QR selector chooses the smallest structure within the requested
   tolerance of the best finite validation RMSE. Its fitting-prefix model is now
   available through the additive `PolynomialFeedback.selectFitted(...)` method.
2. The selected model is refined once using only the fitting prefix. Both models
   simulate the validation tail freely after the same measured warmup.
3. Refinement is chosen only for a strictly smaller finite validation error.
   Ties and invalid predictions keep the original QR arm. Useful accepted
   progress remains eligible when the local optimizer exhausts its allowance.
4. A new QR fit uses the whole supplied training partition. Only a selected
   refined arm runs a second refinement, starting from that full-data QR model.

## Result and budgets

`PolynomialFeedbackSelection.Result` keeps distinct evidence for each stage:

| Accessor | Meaning |
|---|---|
| `initialSelection()` | Original fitting-only model and its validation RMSE |
| `fittingRefinement()` | Model and work/status/error evidence from fitting-prefix refinement |
| `refinedValidationRmse()` | Refined candidate's validation error, possibly nonfinite |
| `refinementSelected()` | Whether validation selected the refined arm |
| `validationRmse()` | Error of that selected arm before the full-data refit |
| `refittingSeed()` | QR model refitted on all supplied training data |
| `refittingRefinement()` | Optional result of the separate full-data refinement |
| `refitted()` | Actual final model, including an unchanged QR fallback |

A successful validation choice does not guarantee that the full-data refinement
succeeds. The larger final fit may hit a sample or storage limit. Its result then
reports `RESOURCE_LIMIT`, no evaluated objective and the unchanged QR seed. A
later numerical failure can likewise retain the best earlier accepted model.
Consumers should inspect the final result's status and work before claiming that
the final model was refined.

Options are **per refinement**, so a selected refined arm has at most two full
allowances. They do not bound the historical QR menu selection, its validation
simulations, or the final QR initializer. Those costs remain separate. Charged
work counts predicted outputs and scalar recursive-sensitivity entries, including
rejected attempts; QR arithmetic is separately dimension-bounded, not counted as
these work units.

This workflow does not add state encoders, latent-state optimization, global
stability guarantees or a new default search strategy. Reusing the validation
tail for structure and arm choice is developmental model selection. An external
gain requires independent testing after those choices are frozen.

The [Silverbox training-only qualification](../research/silverbox/refinement-20261212/README.md)
records a 6.94% validation-error reduction at the unchanged cubic structure,
with no external-test evaluation during selection. A subsequent, separately
[frozen official evaluation](../research/silverbox/refinement-20261212/official-evaluation/README.md)
improves the cubic model's three test errors by 8.48%, 10.96% and 4.96%.
The linear control worsens the full-arrow error by 0.135%; it is retained.
The original published Silverbox report and scores remain separately documented
by the [v1 DOI](https://doi.org/10.5281/zenodo.25021937). The finalized
[v2 report](../research/silverbox/technical-report-v2.md) describes the refined
method and frozen evaluation. The [version 2 update](../research/silverbox/submission-v2.md)
was submitted on 12 December 2026; the [receipt](../research/silverbox/submission-v2-receipt-20261212.md)
records form receipt. Curator acceptance and leaderboard publication remain pending.
The current [report 2.1](../research/silverbox/technical-report-v2.1.md) preserves
those methods and results and adds the verified current-source reproduction.
Its [complete instructions](../research/silverbox/reproduction-addendum-20261214.md)
identify the tested public source, Python dependencies and explicit refined SDK
entry point. The [audit evidence](../research/silverbox/reproduction-audit-20261214/README.md)
records successful runs and the two scorer corrections.
