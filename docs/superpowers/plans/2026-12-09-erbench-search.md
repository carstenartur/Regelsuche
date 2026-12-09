# Diagnosed adaptive equation discovery implementation plan

> **For agentic workers:** Use the subagent-driven-development workflow with isolated worktrees, an integration review and independently verified numerical outcomes. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Improve reusable equation discovery by diagnosing rejected candidates, progressively searching coupled intermediate expressions, retaining mathematically valid stable alternatives and evaluating one frozen integrated profile.

**Architecture:** Numerical algorithms and immutable reports live in `regelsuche-math-algorithms`. The existing discovery SDK exposes the same options and results. Additional search observes the fitting fold only; both existing validation folds remain reserved for ranking and selection.

**Tech Stack:** Java 25, Maven 3.9.9, existing typed scientific formulas and rank-revealing least squares; pinned ERBench public data and scorer for separate research evaluation.

**Spec:** The user's 2026-12-09 instruction “Bitte umsetzen” accepts the preceding ERBench assessment and its four priorities and integrated evaluation proposal. This plan records the implementation boundaries of that instruction.

## Global constraints

- Java 25; reuse the existing Maven dependency cache and locally executable Maven commands.
- Preserve existing constructors and ordinary search behavior unless the new option is enabled.
- Keep numerical search algorithms in the mathematical core and expose one SDK entry point.
- No task names, reference equations or external scoring targets enter candidate generation, screening, fitting, adaptive stopping or selection.
- Preserve original candidates, real domain restrictions and valid signed behavior. Do not silently change the binary64 contract of the prepared evaluator.
- Record actual work and wall time; deadline checks are cooperative and the ordinary baseline completes before optional adaptive work can be omitted.
- Maintain small thematic commits, the strategy index, reproducible evidence and negative outcomes. Do not claim a new private leaderboard score from public experiments.

## Review focus

- Deadline expiry and thread interruption must retain completed baseline results and preserve interrupt status.
- One misleading fitting row omitted from screening must reject an otherwise attractive candidate during full fitting validation.
- Joint intermediate expressions must remain discoverable when one alone is a poor predictor; input permutation must not turn a fixed prefix into a single-axis search.
- Stable alternatives must preserve denominator zeroes and negative-input restrictions; no `sqrt(x*x)` to signed `x` rewrite.
- Identical exported expressions must share one external score, and the final 17 public families must stay unopened until solver and harness freeze.

## Task 1: Diagnostic and budget interfaces

**Files:** New `EquationSearchBudget`, `EquationSearchDiagnostics`, `SearchControl`, `SearchDiagnostics` and focused tests in the scientific package.

**Interfaces:** `EquationSearchBudget(long maxMillis, int maxRefits, int maxCoordinates, int maxLevels)`; `SearchControl(EquationSearchBudget)` with `stopped()`, `tryRefit()`, `maxCoordinates()`, `maxLevels()`; `SearchDiagnostics.stage(String,int)` returns a recorder with `proposed`, `screenRejected`, `nonfiniteRejected`, `refit`, `fitFailed`, `fitRejected`, `accepted`, `validationRejected`, `duplicate`. Reports are immutable snapshots.

- [x] Tests: fake-clock expiry, zero budget, exact fit-attempt limit, interruption without clearing, immutable snapshot and independent per-search counters.
- [x] Implement the interfaces with no global mutable state. Default additional budget: 2,000 ms, 128 refits, 192 coordinate proposals, three levels.
- [x] Verify with Maven's focused test selection; commit interfaces before workers consume them.

## Task 2: Coupled intermediate search

**Files:** New `MultiCoordinateSearch`, optional reusable fitting helper, and corresponding mathematical-core tests.

**Interfaces:** `fit(double[][] x, double[] y, int level, SearchControl control, SearchDiagnostics.Recorder trace)` returns additional typed `EquationModel`s. Levels expand a deterministic interleaved candidate prefix; all refit attempts share the controller.

- [x] Add independent generated controls with coupled intermediate functions and jointly unknown inner parameters, permuted columns, zero factors, and a contradictory non-screened fitting row.
- [x] Search coordinate pairs jointly using cached probe values and a bounded shortlist; do not require each member's marginal correlation to be high.
- [x] Refit full fitting observations with existing least-squares machinery and joint inner-parameter refinement; retain only directly finite, pointwise-valid expressions.
- [x] Record all rejection stages and budget exits, verify controls and commit.

## Task 3: Stable mathematical candidate alternatives

**Files:** New `StableFormulaCandidates`, tests and `docs/research/stable-formula-candidates/`.

**Interfaces:** `fit(List<EquationModel> candidates, double[][] fitX, double[] fitY)` returns separately validated typed alternatives and leaves original models untouched.

- [x] Demonstrate overflow in `log(exp(v)*sin(u))/v` on external values and the correct stable mathematical expression.
- [x] Test negative factors, preserved poles at zero, underflow, root signs and finite-value compatibility.
- [x] Implement a bounded whitelist of domain-preserving mathematical alternatives; never modify the prepared binary64 evaluator semantics.
- [x] Verify, document actual scope and commit.

## Task 4: Adaptive core/SDK integration

**Files:** `EquationSearchOptions`, `EquationSearchResult`, `ScientificEquationSearch`, focused integration tests, SDK example and strategy index.

**Interfaces:** Options `withSearchDiagnostics()`, `withAdaptiveSearch(EquationSearchBudget)`, `withMultiCoordinateLaws()`, `withStableFormulaCandidates()`; result `diagnostics()`.

- [x] Test old constructors/default results, zero additional budget, interrupted baseline retention and diagnostics observational equivalence.
- [x] Instrument existing coordinate generators to distinguish nonfinite screening, rejected screening, fit failure, full-fit rejection and ranked candidates.
- [x] Determine adaptive continuation only from fitting observations and candidate disagreement on training-derived probes; retain the original candidate sequence.
- [x] Run progressive joint-coordinate search, then stable alternatives and the existing two-fold validation/selection. Preserve existing source-transfer options when adding budgets.
- [x] Verify focused core and SDK tests and update strategy code references.

## Task 5: Frozen integrated comparison

**Files:** `docs/research/adaptive-erbench/`, a reusable public study driver and Maven invocation.

- [x] Commit the protocol before evaluating outcomes. Restore only pinned public source files and retained regression matrices.
- [x] Compare frozen current `joint`, current `shared`, integrated search and explicit additional budgets using the same anonymous matrices; separately report startup and fitting/export time; retain scoring diagnostics and resource conditions.
- [x] Freeze every prediction, ranking, training hash and diagnostic report before external scoring.
- [x] Evaluate retained regression families and, after code/harness freeze, the 17 unused public families (34 draws). Do not tune on that final panel.
- [x] Report recovery, strict identity including timeouts, pointwise numerical success, candidate availability, extremes, invalid predictions, complexity, actual refits and time. Retain losses and null results.
- [x] Integrate, independently review, run relevant full module gates and publish thematic PRs #1593–#1596.
- [ ] Complete the authorized merge workflow after current-head checks and the repository's approving-review requirement are satisfied. PR state is the authoritative integration record.

**Measured outcome:** the integrated profiles add no numerical, recovery, identity
or availability successes versus `shared` in any panel. The primary profile removes
two nonfinite outcomes from one exposed family, adds one on the final unused panel,
and costs 53.6% more fit/export time on that final panel. The source remains frozen;
the result is retained without tuning, and the feature stays opt-in. The complete
[report](../../research/adaptive-erbench/README.md) includes all budgets, costs,
failures, uncertainty, source identities and immutable evidence.

## Execution decisions

- Independent components use separate sibling worktrees. This follows the session's authorization for implementation and avoids changing the user's main checkout.
- The already familiar agents implement their inspected components; reviews use a fresh context. Parallel edits never share a mutable file.
- Private competition participation is not part of this implementation. A public improvement is not reported as a new official score.
