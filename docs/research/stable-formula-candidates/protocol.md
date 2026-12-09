# Stable formula candidates: validation protocol

## Hypothesis

A formula can represent the intended real function while its explicit exponential or squared
intermediate overflows in binary64. A separate candidate with the same real domain can remove
that intermediate. It must still be checked against the observed responses and both internal
validation folds. This experiment does not authorize an arbitrary extension of the input domain.

## Intervention

The structural proposal reads only the portable typed formula. It does not inspect a source name,
benchmark identifier, ground truth, external test row or display string. It returns at most one
variant per source and at most 64 additional, distinct models. The source models stay available.
Both source and emitted formula must pass the actual portable decoder: depth at most 64 and at
most 1,024 total nodes, including leaves. Cached depth and operation bounds reject excessive
sources before recursive hashing. Models with separate signal metadata or an opaque evaluator
are excluded.

The first rule set is fixed to:

- `log(exp(a))` and logarithms of products or quotients with an explicit positive `exp(a)` factor.
  The logarithm of the remaining factor is retained, including its positivity requirement.
- `sqrt(a*a)` and `sqrt(a**2)` to `abs(a)`.
- `sqrt(b/(a*a))` and `sqrt(b/(a**2))` to `sqrt(b)/abs(a)`. The denominator remains present.

Exponent subtrees are unchanged. There is no general logarithm-of-product rule, no cancellation
of a denominator, no `exp(log(a))` elimination, no clipping and no guessed input interval. A
positive-zero addition preserves the zero sign of the eliminated logarithm. The new candidate
uses the ordinary typed evaluator and portable representation. The existing binary64 plan
optimizer is unchanged.

Domain-sensitive operands are protected before recursion. A generic square root or logarithm
receives its original numerical argument. An ordinary denominator and a noninteger power base
are likewise kept unchanged. The specific local logarithm and root identities above are tried
only against unchanged original operands, so their own positivity and zero conditions remain
available. Positive integer power bases and independent arithmetic branches can still be rewritten.

The complete emitted tree must also preserve nonfinite results from undefined real operations
when its inputs are finite. The current conservative context check rejects remaining `exp` and
`tanh`, permits remaining powers only with a positive finite literal exponent, and permits
denominators only when they are finite constants, inputs, or their compositions with `abs`,
`sin` and `cos`. It checks unchanged branches too. This avoids finite output from a saturating
parent or from division by an infinite composite denominator at a genuine pole. It deliberately
skips other contexts instead of inferring their safety from observed samples.

## Fitting-data acceptance

Each revised prediction and residual must be finite on every fitting row. Its absolute residual
may exceed that of the source by at most
`min(64 * ulp(response), 1e-12 * abs(response))`. This allowance depends on the response, not the
size of cancelling intermediates, and is zero for a zero response. If the source residual is
nonfinite, the new residual must be at most `1e-9 * abs(response)` plus that allowance. Any failed
row rejects the proposal. Ordinary validation on both held-out groups is still required by the caller.

## Frozen regression controls

The controls are numerical correctness checks, not a fresh benchmark sample.

| Control | Required result |
| --- | --- |
| `log(exp(v)*sin(u))/v`, fit at positive sine and moderate positive/negative `v` | Additional candidate accepted; source model and fit metadata retained |
| Same formula at `v = ±800, ±1000` | New prediction agrees with `(v + log(sin(u)))/v`; original remains nonfinite |
| Same formula at `sin(u) <= 0` or `v = ±0` | No finite prediction is manufactured |
| Positive exponential on either side of a product or quotient | Finite reference values reproduced without evaluating the unnecessary exponential |
| Logarithm of two negative factors | No generic product decomposition |
| `sqrt(log(u)/(v*v))` for both signs of `v` | Absolute denominator retained; it does not become the signed competing law |
| Square-root quotient with `abs(v) = 1e±200` | Avoid squared-denominator overflow/underflow; zero denominator remains invalid |
| `sqrt(u*u)` and `sqrt(u**2)` | Absolute values, including positive zero, rather than a signed input |
| `u/u`, `exp(log(u))`, exponent subtrees, opaque or signal evaluators | No unsupported rewrite |
| Cancellation to an observed zero | A nonzero residual introduced by reassociation rejects the proposal |
| One invalid fitting row or unexplained overflow replacement | No accepted candidate |
| Portable round trip and prepared execution | Same bits as the new typed candidate, including zero and nonfinite classifications |
| `tanh` or `exp` around a rewritten logarithm, tested with both signs of zero | Proposal rejected before an invalid intermediate can become a finite answer |
| Unchanged composite denominator `1/y` under a repaired numerator | Proposal rejected; the genuine pole at `y=0` is not hidden |
| Depth 64 and 1,024 total nodes | Outputs at the exact limits restore successfully; a rewrite exceeding either limit is rejected |
| 12,000 nested `abs` nodes followed by an eligible model | Oversized source skipped before hashing; the eligible model is still processed |
| Response `Double.MIN_VALUE`, input `64 * Double.MIN_VALUE` | A variant predicting 64 times the response is rejected |
| `sqrt(log(exp(x)*exp(c))-x-z)`, `c=.75*ulp(1)`, probe `x=1, z=.875*ulp(1)` | No variant; the exact negative radicand must not become a positive rounded predicate input |
| Same shape with `c=1, x=9007199254740994, z=1.5` | No variant; the exact radicand is `-0.5` |
| Generic logarithm and noninteger power applied to that cancellation expression | Their original arguments remain unchanged; no variant |
| Ordinary denominator containing a rewriteable subtree | Denominator is frozen before recursion |
| Independent arithmetic branches and positive integer powers | Eligible local identities still produce candidates |

The initial review controls corresponded to six added test groups. Before that implementation
fix, those groups produced five assertion failures and one `StackOverflowError`.
They are regression evidence, not an independent benchmark sample.

The final five controls were added after a further review of finite predicate inputs. Their five
test groups produced four failures before the final traversal restriction; the positive controls
already passed. The two exact root counterexamples and their mathematical radicands were fixed
before changing production code. No probe points or expected benchmark formulas enter that code.

The motivating known ERBench failures are SynEq 3565 (exponential inside a logarithm) and the
different signed-denominator law in SynEq 2485, recorded in the
[earlier diagnostic archive](../nested-recovery/README.md#diagnostics-on-known-data).
They informed the intervention and therefore cannot be counted as independent confirmation.

## Reporting

Report these controls separately from any benchmark result. An ERBench comparison must freeze
the solver, profiles, family split, budgets and selected predictions before external scoring.
It must keep coverage, final selection, strict numerical recovery, organizer recovery,
nonfinite outputs and runtime separate. No private competition resubmission is part of this
component's validation.
