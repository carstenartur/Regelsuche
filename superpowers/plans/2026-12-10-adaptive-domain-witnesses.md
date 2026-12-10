# Adaptive domain witnesses implementation plan

> **For agentic workers:** Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task by task. Progress is also recorded in the accompanying research protocol and commit history.

**Goal:** Detect narrow regions of undefined predictions missed by the extrapolation selector's fixed probes, without rejecting models solely because interval arithmetic is inconclusive.

**Architecture:** Add a bounded interval-guided witness search in the mathematical core. Connect it only to the existing optional extrapolation selector's inconclusive-interval fallback. Keep supplied-box certification and formula ranking separate.

**Tech Stack:** Java 25, local Maven, JUnit 5, existing typed scientific formulas and interval arithmetic.

**Spec:** `docs/superpowers/specs/2026-12-10-competitive-discovery-design.md`

## Global Constraints

- Java 25; mathematical algorithms remain in `regelsuche-math-algorithms`, with discovery/SDK orchestration above them.
- No task identifiers, reference formulas, hidden targets or future sequence terms may guide discovery.
- Keep benchmark results, synthetic mechanism tests, and untested hypotheses distinct.
- Preserve existing defaults where broad comparison is absent or results are mixed.
- Update the relevant strategy entry with hypothesis, implementation, evidence and consequence.

## Review Focus

- Narrow invalid islands between all fixed probes: a returned witness must actually evaluate nonfinite.
- Dependent variables and over-wide intervals: unresolved alone must retain the previous fallback behavior.
- Valid large growth and genuine physical boundaries: retain the existing near-exact and validation-quality protections.
- Extremely wide finite input ranges and zero-width axes: subdivision must remain finite and terminate.
- Opaque/custom evaluators: do not infer their behavior from a displayed formula tree.

### Task 1: bounded mathematical witness search

**Files:** create `regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaDomainWitness.java`; create the matching test class.

**Interface:** `static Optional<double[]> find(ScientificFormula formula, double[] lower, double[] upper)` returns one actual finite input with a nonfinite prediction, or empty when no witness is found within the budget. Empty is not a certificate. Limits: 256 examined boxes, depth 64, at most 128 formula depth and 1024 operations, and only portable typed formulas.

- [x] Add failing tests for a narrow square-root hole, an exact rational pole, valid dependent expressions, extreme finite endpoints, fixed axes and custom evaluators.
- [x] Use outward interval enclosures to prune certified finite boxes; evaluate midpoint and boundary witnesses; subdivide unresolved boxes with overflow-safe midpoints and deterministic axis order.
- [x] Run the new tests and existing formula-domain tests under Java 25 with strict compilation.

### Task 2: selector integration and mechanism comparison

**Files:** modify `ExtrapolationSelection.java`, `EquationSearchResult.java`; extend `GuardedDomainTest.java`; create `docs/research/adaptive-domain-witnesses/` with frozen protocol and results.

**Interface:** the existing `selectForExtrapolation(double[][], double[])` remains the user entry point; no new default search mode is introduced.

- [x] Add a regression whose bad candidate passes all previous fixed probes but has an actual undefined point; retain its safe alternative and existing ranking.
- [x] Require both fixed-probe success and absence of an adaptive witness in the inconclusive-interval fallback.
- [x] Verify near-exact models, quality protections and supplied-box behavior are unchanged.
- [x] Run a predeclared generated panel, retain every row and record detections, controls and elapsed time. Describe it as mechanism evidence, not an external competition score.
- [x] Update documentation and strategy links, obtain independent review, then commit the tested change.

## Completion evidence

Java-25/Maven targeted suite: 20 tests, zero failures or skips. Independent review approved specification and correctness for the optional heuristic. The frozen generated panel detects128/128 invalid cases and retains128/128 valid controls; the frozen historical ERBench diagnostic retains34/34 identical models and establishes no predictive gain. Protocol/source/diagnostic were committed sequentially before their respective execution.
