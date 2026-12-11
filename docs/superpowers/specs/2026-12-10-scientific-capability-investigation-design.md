# Scientific capability investigation

## Intent and authority

Carsten asked to investigate all proposals from the discussion, research published
solutions for unresolved gaps, and integrate successful approaches using sound
architecture. This authorizes research, reversible experiments, implementation,
tests and review. It does not establish a performance improvement in advance.
The initial integration base is main `53abf8c`; earlier calculus, fair allocation
and transfer PRs remain separate. Their published evidence is not rerun or
silently treated as part of this main baseline.

## Scope

Account for all of these topics in the research matrix: candidate generation;
compositional search and fitted-parameter inheritance; parameter/domain starts;
portable expression closure; amplitude/frequency modulation and multiple modes;
piecewise regimes; transient wave packets; special functions; implicit and
dynamic equations; derivative/integral proposals; selection/blocked validation;
active measurement and full-cost budgeting. Distinguish an existing solution,
a bounded extension, a negative experiment and a researched but unimplemented
capability. A paper is evidence for an approach, not evidence that our code works.

## Approaches and decisions

1. Extend existing typed formulas, fitting-only providers, shared numerical
   fitting and validation. This is the chosen engineering approach: it preserves
   reuse, explicit budgets and existing consumers and permits small comparisons.
2. Replace the search by a new neural symbolic/GP or SST system. Literature is
   examined, but a wholesale replacement needs evidence that its additional
   cost addresses the observed bottleneck; it is not the first implementation.
3. Add task-specific target templates. This does not meet the requested general
   discovery goal. Known target structures are used only in separately labelled
   diagnostic controls, never passed to discovery or counted as discoveries.

The first experiments address concrete code bottlenecks in recursive search,
portable atan/sign support and higher-order modulation. Investigation may reject
an attempted improvement; rejected search modes remain research-only. More
special functions or a new data contract are not added solely to fill a checklist.

## Architecture

- Mathematical expressions, algorithms, numerical domains and bounds belong in
  `regelsuche-math-algorithms`. Existing core AST types remain shared.
- Discovery orchestrates experiments; the SDK delegates through its current
  central facade. No mathematical implementation or reverse SDK dependency.
- New discovery methods use `ScientificFormula` and the fitting-only provider
  interface where its contract applies. Group-dependent or implicit dynamics
  require their own explicit data contract; they must not impersonate a scalar
  row predictor. Existing defaults and constructors remain compatible.
- Single-series algorithms reject grouped observations before numerical work.
- Each run has immutable results/diagnostics and explicit deterministic work
  bounds and cancellation. Callback preprocessing is counted/reported separately
  from common AST fitting; no equal-cost claim based only on equal AST caps.
- New portable operators must agree across direct evaluation, AST round-trip,
  compiled execution and conservative domain analysis. Nonsmooth sign has no
  fictitious ordinary derivative at zero.
- New search policies are opt-in until comparative evidence supports adoption.
  Narrow but useful capabilities can be exposed with their measured scope.

## Validation and adoption

Java 25 and local Maven are mandatory. Reuse the existing dependency cache.
Changed production code and tests compile under `-Xlint:all -Werror` through the
existing strict executions. No suppression or reduction of CI gates.

Freeze experiment protocol and source before confirmation. Separate development,
historical regression and confirmation cases. The fitting code receives neither
target expressions, external labels, family identifiers nor held-out scores.
Compare identical observations, seeds, candidate limits, AST limits and parameter
limits; record the entire provider cost and actual evaluations. Report chosen and
available successful candidates separately, losses, nonfinite predictions and
termination. Repeating seeds is not independent structural coverage.

Primary recovery is max(interpolation NMSE, extrapolation NMSE) <= 1e-3.
Also retain the continuous errors, formula complexity and full wall times.
Diagnostic known-structure fits only localize failure (structure, fitting,
selection or contract); they cannot improve discovery scores.

Adopt a new discovery method only after a reproduced useful gain on more than one
constructed structural family, or a separately justified narrowly scoped fix.
Keep negative families, cost and losses visible. Defaults do not change in this
work. This is not a new official competitor benchmark or a claim of superiority.

## Review focus

Undefined log/root/division domains; huge/small axis scales and offsets; duplicate
or irregular sampling; sign changes and nonsmooth boundaries; multi-series input;
noise-only false successes; near/crossing frequencies; cancellation and exhausted
budgets; finite observed fit with invalid extrapolation; preservation of fitted
parameter semantics across tree edits. Independent review precedes publication.
