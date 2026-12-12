# Post-panel pipeline diagnosis

This diagnostic was specified after inspecting the frozen comparison's null
selected-model gain. It is not a second independent qualification. It changes
neither the frozen panel nor its implementation, budgets, data or selector.

Replay all 36 cases for the fixed and dynamic single-provider arms. A transparent
wrapper retains the actual generated proposals and actual common-fitter feedback
without changing either. After the search returns, score the raw proposals,
common-fitted models, retained provider models, all retained models and the
already-selected winner on the same external samples. Retain the best formula
and NMSE at each stage, fit statuses and counts. All these best-case intermediate
scores are oracle diagnostics, never proposed production selectors.

This distinguishes a missing generated representation from loss during common
fitting, finite population retention/validation, and final selection. The
diagnostic does not refit with a larger allowance, search extra seeds or retune
the grammar after external scoring. Any concrete generic defect would require
a separately documented implementation revision and new evidence; the first
panel results must remain present.

```sh
mvn -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=DynamicSparsePipelineDiagnosisTest \
  -Dregelsuche.dynamic.diagnosis.output=/absolute/path/diagnosis.tsv \
  -Dsurefire.failIfNoSpecifiedTests=false test
```
