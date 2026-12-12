# Stable evaluation through additional formula candidates

The new mathematical-core component proposes a second formula when an explicit exponential or
square can be removed without changing the domain of the underlying real expression. The
original predictor remains available. The proposal is checked on every fitting observation and
then belongs in the ordinary comparison on both internal validation folds.

This changes candidate generation. It does not change `ScientificFormula` execution or the
verified binary64 identities used by `ScientificEvaluationPlan`.

## Why a separate candidate is necessary

The existing predictor has an executable typed tree whose binary64 evaluation is also the
portable contract. For example, `log(exp(x))` overflows for sufficiently large positive `x` and
underflows for sufficiently negative `x`. Replacing it by `x` silently in the plan optimizer
would violate that contract. A new hypothesis can instead expose its actual expression, be
tested against observations and remain distinguishable from the original.

The concrete known failure is

```text
log(exp(v) * sin(u)) / v
```

It can be proposed as `(v + log(sin(u))) / v`, with a positive-zero normalization of the rewritten
logarithm. The new tree retains `sin(u) > 0` and `v != 0`. Its explicit exponential no longer
overflows at `v = 800` or underflows at `v = -800`. The earlier
[nested-formula report](../nested-recovery/README.md#diagnostics-on-known-data) documents the
same failure pattern on two known ERBench draws. Those examples motivate the regression checks;
they do not establish an independent benchmark improvement.

## Rules and boundaries

Only an explicit exponential factor justifies splitting the corresponding logarithm. A general
`log(a*b)` is left alone because two negative factors can have a positive product. Likewise,
`exp(log(a))` is not replaced by `a`, because that would discard the original positivity condition.

The root rules use absolute values. In particular,

```text
sqrt(log(u) / (v*v))  ->  sqrt(log(u)) / abs(v)
```

does not become `sqrt(log(u))/v`. These functions disagree for negative `v`. A zero denominator
remains in the expression. No common factors, poles or zero products are cancelled, and no
exponent subtree is rewritten.

Before descending into a generic square root or logarithm, the traversal keeps its complete
numerical argument unchanged. It likewise keeps ordinary denominators and bases of noninteger
powers unchanged. A local `log(exp(...))` or square-root identity is recognized against the
original operand, without first reassociating expressions inside it. Positive integer powers
and independent arithmetic branches can still contain proposals.

This also protects finite domain boundaries. In
`sqrt(log(exp(x)*exp(c)) - x - z)`, reassociating the inner logarithm can turn a negative real
radicand into a positive rounded value. The controls reproduce this both near one, with a true
radicand of `-2.7755575615628914e-17`, and at `x = 9007199254740994`, with a true radicand of
`-0.5`. Neither formula now receives a variant. The same restriction protects generic logarithms
and noninteger powers. Checking only the propagation of already nonfinite values was insufficient.

The complete output must propagate invalid operations to a nonfinite prediction for finite
inputs. Consequently a variant is skipped if its output still contains `exp`, `tanh`, a general
power, or a denominator whose finiteness is not established by its syntax. Only finite constants,
inputs and their compositions with `abs`, `sin` and `cos` are admitted as denominators. Remaining
powers need a positive finite literal exponent. This conservative restriction also applies to
branches that were not rewritten. It excludes some valid stable formulas rather than assuming
that a finite fitting observation proves their domain.

This restriction is necessary because an outer function can hide an invalid intermediate.
For example, `tanh(log(exp(x)/y))` at `x=0, y=-0.0` produces NaN, while a naive transformed
candidate produces `+1`. An unrelated denominator can do the same: replacing an overflowing
numerator by a finite one above `1/y` would produce zero at `y=0`. Both kinds of proposal are
now rejected; the motivating outer division by the finite input `v` remains eligible.

The code creates at most 64 additional distinct models. Both source and output must pass the
actual portable decoder's depth-64 and 1,024-total-node limits, including leaves. Cached bounds
are checked before recursive hashing or traversal of a source. Opaque predictors and models
carrying separate signal metadata are skipped. The fitted parameter count is retained;
complexity is computed from the new typed tree.

## Acceptance and evidence

Every fitting row must yield a finite revised prediction and residual. A finite source residual
may worsen only by the smaller of 64 ulps and `1e-12 * abs(response)`. This relative cap avoids a
large relative worsening on subnormal targets; a zero target has no rounding allowance. A large
intermediate does not enlarge the allowance. If the source is already nonfinite, the new
prediction must agree closely with the observed value. All original models remain available,
and both normal validation folds must still score the proposals.

The [protocol](protocol.md) fixes the regression controls and distinguishes this mathematical
check from a later benchmark comparison. The tests cover the actual log/exp pattern, both signs
of squared denominators, poles, negative logarithm arguments, underflow, overflow, cancellation
at zero, portable round trips and the prepared evaluator. Independent review identified the
composition failure, output bounds, deep-tree hashing and subnormal allowance described above.
Six added regression groups reproduced five failures and one stack overflow before the first fix.
A further review identified finite sign changes inside domain predicates. Five more test groups
included the exact counterexamples, checks for logarithms, powers and denominators, and positive
controls; four groups failed before the final context refinement. All 20 component tests and ten
existing domain checks then passed on Java 25.0.5 using the existing Maven cache in offline mode.
The successful reactor run took 16.873 seconds; this is
build/test time, not a discovery-performance measurement. Benchmark recovery and runtime remain
to be measured on a frozen independent panel; no leaderboard gain is claimed here.

## Reproduction

Use the project's Java 25 runtime and the existing Maven repository cache. From the repository:

```bash
mvn -o -B -ntp -Dmaven.repo.local=/absolute/path/to/existing/m2 \
  -pl regelsuche-math-algorithms -am \
  -Dtest=StableFormulaCandidatesTest,FormulaDomainTest,ComposedCoordinateDomainTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Implementation: `StableFormulaCandidates.java` in the scientific mathematical core. The component
accepts only candidate models and the fitting matrices; it has no access to the benchmark scorer.

## Subsequent isolated diagnostic

The [2026-12-12 frozen 2×2 comparison](../translated-stability/README.md) isolates the existing
stable option from a separate forward-exp underflow repair. On an enriched 96-draw development
panel, stable candidates alone increase strict numerical successes from 27 to 30 and reduce
nonfinite cases from 24 to 21, without a lost success. The three gains are seeds of the known
log/exp family, not three unrelated discoveries. Combining the option with the underflow
repair yields 32 successes and 15 nonfinite cases; 33 extreme cases remain.

On twelve newly generated, prespecified discovery draws, stable candidates improve three
root-quotient cases, bringing successes from six to nine and nonfinite cases from three to
zero. Affine and independent-noise controls do not change. Separate supplied-formula checks
cover 6,144 stress points and 104 genuine domain violations. The study retains the original
scores and native models, checks baseline reproduction, and makes no full-panel or leaderboard
claim. The SDK composition remains optional and does not change standard profiles.
