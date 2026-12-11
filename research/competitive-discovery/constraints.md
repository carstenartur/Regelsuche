# Exact constraints for fitted scientific formulas

## Hypothesis

The existing Bernstein certificate implementation can check explicit domain and shape requirements of rational scientific candidates more precisely than a coarse numerical interval alone. This is a reliability capability; this experiment does not assert an improvement on an external leaderboard.

## Implementation

`ScientificFormulaConstraints.check` converts a portable expression over one or two axes to exact rational polynomials. A finite binary64 literal is interpreted as its exact rational value, not its short displayed decimal. Supported operators are addition, subtraction, multiplication, division and literal integer powers from -16 through 16. The conversion retains every original denominator condition, even when subsequent algebra cancels that factor.

For a supplied closed rational box it checks:

- Every original denominator is strictly nonzero, by proving one sign throughout the box.
- Optional nonnegativity: for `p/q`, the polynomial `p*q` is nonnegative once all denominator conditions hold.
- Optional nondecreasing axes: `p' q - p q'` is nonnegative; the omitted denominator is the positive square `q²`.

The existing `BernsteinPositivity` constructor and independent checker provide the witnesses. `verify` reconstructs the obligations from the caller's original formula, box and requirements; it does not trust a submitted polynomial as the original source. Endpoint/midpoint counterexamples are exact rational points. A signed Bernstein coefficient alone is never reported as a counterexample.

The complete operation shares work, term and time limits across conversion, construction and checking. Expression depth, polynomial degree, retained terms, division conditions and subdivision are additionally bounded. Results distinguish `CERTIFIED`, `VIOLATED`, `INCONCLUSIVE`, `UNSUPPORTED` and `UNAVAILABLE`. Incomplete results carry no overall certificate.

## Qualification

The five focused tests cover a positive denominator requiring subdivision, supplied monotonicity of `x/(x+1)`, the original pole of `x/x`, a negative-function witness, binding certificates to their source/box/property, unsupported transcendental structure, exhausted resources and bivariate derivatives with exact binary64 coefficient interpretation. All five pass alongside the eight existing Bernstein tests under the normal mathematical-module Maven strict production/test compiler executions.

```bash
mvn -B -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=ScientificFormulaConstraintsTest,BernsteinPositivityTest test
```

## Limits and consumer integration

These are statements about the exact real rational expression on the explicit box. They are not a proof of floating-point finiteness, correct rounding, statistical generalization or discovery of a true physical law. Existing finite prediction checks remain necessary. A lack of a certificate does not prove a violation. Properties must be supplied by the caller; they are not silently inferred as mandatory laws from training samples.

The post-fit discovery eligibility adapter is added during the shared candidate-provider integration, so parameter refinement cannot invalidate an earlier proposal-only check.


`ScientificConstraintSelection` connects these certificates to final fitted predictors. Its caller supplies the explicit box, required properties and a shared work/time/retained-cell allowance. Candidate proof order uses the actual `archiveFormula().portableTree()` structure, including every literal's raw binary64 bits; display expressions, family labels and validation scores cannot allocate proof effort. It runs after the ordinary fitting and all coefficient refinement; only fully certified models can become the constrained prediction. Unsupported, incomplete and untested models remain visible in accounting and cannot win. No proof outcome is fed back into proposal generation or learned memory. The original numerical search remains separately accessible for diagnostics.

The model allowance counts distinct portable trees. All models with identical trees share one constraint result under the same policy, while each original ranked model retains its own `Checked` entry. Those aliases are admitted together; `untestedModels` counts original ranked entries without a completed check. Opaque predictors form one final unsupported group and cannot be evaluated or expanded to obtain a sort key. Canonical key preparation charges work and bounds retained keys/index entries under the shared allowance, with a maximum traversal depth of 64. The maximum temporary key size stays reserved until preparation finishes, so duplicate-key timing cannot decide whether the index fits. If preparation exhausts a limit, no partial ranking prefix receives proofs. A completed equivalence group consumes proof work only once; per-model result entries remain charged separately.

The SDK provides `certifyEquation`, `selectConstrainedEquations` and `discoverConstrainedEquations`, including whole-series validation. Four additional core tests establish that a positive prototype fitted to a negative response is rejected on its final coefficients; a numerically winning pole cannot win the constrained selection; validation ordering does not change proof-budget allocation; and unsupported/exhausted checks never become accepted predictions. Two SDK integration tests include independent replay of every selected witness.

Review regressions additionally cover equal display/family labels with opposite literal predictors, adjacent binary64 values and signed zero, different operators, identical trees with different metadata, opaque evaluators with deep named trees, bounded preparation of manually constructed deep trees, and duplicate-key scratch under a tight cell allowance. The fragment candidate order, fit logic, numerical benchmark panels and caller-specified proof limits are unchanged by this correction.
