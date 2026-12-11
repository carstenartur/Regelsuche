# Competitive Discovery Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the accepted general scientific discovery improvements and qualify their behavior through the central SDK.

**Architecture:** Mathematical implementations remain in the common Java core. Fitting-only candidate providers share parameter refinement, validation and budgets; independent dynamics and exact-sequence algorithms expose existing-style SDK facades. Learned fragments and optional language-model proposals use the same candidate contract.

**Tech Stack:** Java 25, Maven 3.9.16, JUnit 5, existing exact arithmetic and portable expression AST.

**Spec:** `docs/superpowers/specs/2026-12-10-competitive-discovery.md`

## Global Constraints

- Java 25; Maven 3.9.9+ from the 3.x line; all qualification runnable locally through Maven.
- Mathematical algorithms live in `regelsuche-math-algorithms`; orchestration in Discovery; public access through the existing SDK. Do not duplicate mathematics in adapters.
- Existing default profiles and public constructors remain compatible. New search capabilities are explicit options until independent evidence justifies changing defaults.
- Candidate generation, parameter fitting and learned control receive fitting data only. Selection holdouts and external evaluation data must not enter proposal or memory updates.
- Use general typed expressions and mathematical contracts, never benchmark names, known task identifiers or target formula strings as routing rules.
- Bound work, expression size, memory, numerical iterations and external proposals. Report exhaustion and numerical failures rather than manufacturing successful results.
- Strict compiler warnings apply to production and tests. Update the strategy index, source references and reproducible evidence in each relevant change.

## Review Focus

- Invalid or partial-domain expressions must not displace finite valid models because failures disappeared from an average.
- Fitting-only inputs and held-out selection data remain separated even with provider callbacks and persistent learned memory.
- Correlated noise, zero noise, singular covariance and insufficient trajectories return meaningful outcomes without an unstable covariance inverse.
- Multiple polynomial roots, singular generating equations and insufficient CRT bounds cause explicit ambiguity/unsupported results.
- Empty budgets, hostile/oversized provider output and unavailable endpoints remain bounded and leave existing default discovery operational.

## Task 1: Recursive scientific candidates and shared fitting

**Files:** Add `EquationCandidateProvider.java`, `EquationCandidateContext.java`, `ScientificFormulaFit.java`, `RecursiveFormulaSearch.java` and focused tests under the mathematical `scientific` package. Modify `ScientificEquationSearch.java`, `EquationSearchOptions.java`, Discovery/SDK entry points and add a focused research report/strategy entry.

**Interfaces:** Candidate providers return typed `ScientificFormula` proposals from a context containing fitting observations, seed formulas and explicit budget only. Prefer `String id()` and `List<ScientificFormula> propose(EquationCandidateContext context)`. Publish exact final signatures to the controller before implementation of dependent Task 4. The common fitter produces executable `EquationModel` instances; a public discovery overload consumes providers and routes all outputs through the normal holdout validator.

- [ ] Pin tests for a nested formula outside the current two-coordinate templates, joint constant fitting, immutable fitting-only provider context, domain failure and deterministic work exhaustion.
- [ ] Run the focused tests to establish the missing behavior.
- [ ] Implement bounded recursive tree changes, diverse survivor selection, shared parameter refinement and separable affine outer fitting, preserving existing options.
- [ ] Add SDK integration and a reproducible equal-budget positive/control panel with counts and timings.
- [ ] Run local Maven qualification, update the research index and commit the reviewed unit.

## Task 2: Noise-aware dynamical identification

**Files:** Add focused weak-form covariance, spectral window and trajectory-fitting classes under mathematical `scientific`; extend `ParticleDynamics.java` and tests; add distinct SDK facade/overloads and a report.

**Interfaces:** Consume existing `ParticleDynamics.Trajectory`, `Options` and typed laws where possible. New fit options must preserve all existing constructors. Expose covariance diagnostics and resource limits in result records. Own these files independently from Task 1's equation search options.

- [ ] Pin tests for noise entering both target and force features, covariance correlations, zero/singular noise, sparse sources, spectral windows and segmented state continuity.
- [ ] Run failing tests before implementing the new numerical contracts.
- [ ] Implement iterative parameter-dependent generalized least squares without explicit inverse, bounded weak/spectral rows, sparse source alternatives and held-out rollout selection.
- [ ] Implement a reusable bounded multiple-shooting path with explicit initial/intermediate states and continuity checks, usable independently of a named benchmark.
- [ ] Add SDK use and paired ablations including regressions and cost; run Maven qualification, update research index and commit.

## Task 3: Joint exact relations and algebraic modular sequences

**Files:** Extend `PolynomialSequenceRelations.java` or add focused relation-system classes under mathematical `sequence`; add an algebraic modular-series/automaton class, SDK facade, tests and report.

**Interfaces:** Reuse exact `BigInteger`/rational data and existing polynomial types. A relation-system result distinguishes unique continuation, ambiguity, inconsistency and budget exhaustion. Generating-function consumers accept an explicit polynomial and initial branch, check prerequisites, and never describe a learned finite prefix as a theorem.

- [ ] Pin tests where two relations resolve an ambiguous next value, where they remain ambiguous, and where a later held-out term contradicts the fit.
- [ ] Implement a bounded adaptive monomial frontier, exact independent verification and joint continuation using the existing algebra infrastructure.
- [ ] Pin and implement modular algebraic series construction/evaluation with Cartier/finite-state representation where supported, explicit prime-power and state budgets, and singular-prerequisite rejection.
- [ ] Add SDK entry points, matched-cost comparisons against the existing single-relation provider and unrelated controls.
- [ ] Run Maven qualification, document scope and limits in the strategy index and commit.

## Task 4: Learned fragments and search actions

**Files:** Add focused learned-fragment/provider/control classes under mathematical `scientific`, Discovery optional endpoint adapter, SDK facade and tests; extend no parallel-owned files until Task 1 is integrated.

**Interfaces:** Consume Task 1's `EquationCandidateProvider` and fitting-only context. Extract parameterized fragments from independently supplied prior laws; report provenance and structural diversity. Optional remote providers produce bounded typed formulas, use explicit endpoint/authentication and share validation with deterministic providers.

- [ ] Pin cross-family transfer, irrelevant-memory, no-memory and learning-frozen controls; verify no hidden validation rows reach memory or provider callbacks.
- [ ] Implement fragment extraction, bounded persistent representation, parameter/column binding and deterministic proposal order.
- [ ] Implement training-only action utility and budgeted action selection with complete attempt/cost records.
- [ ] Implement the optional OpenAI-compatible adapter using existing repository clients/JSON facilities, with local mock-server tests, timeouts, response bounds and default network silence.
- [ ] Run paired transfer/ablation tests, document results and commit.

## Task 5: Certified candidate checks, integration and qualification

**Files:** Add an applicability-limited formula constraint/certificate adapter under mathematical `scientific`, SDK examples, aggregate report and strategy links; update only the required shared interfaces after integration.

**Interfaces:** Reuse existing Bernstein/Gram positivity, exact polynomial and LP certificate APIs. Certificates state assumptions and exact coefficient interpretation; unsupported transcendental structures retain their honest existing numerical checks.

- [ ] Test a rational candidate whose denominator is certified nonzero on an explicit box, an actual pole, an undecidable case and supplied monotonic/linear constraints.
- [ ] Integrate appropriate exact checks without turning finite numerical fitting into a universal identity claim.
- [ ] Integrate all reviewed tasks, exercise their public SDK paths and refresh documented code anchors.
- [ ] Run focused strict Java/Maven tests plus frozen equal-budget ablations; retain failures and state public-dataset access limits explicitly.
- [ ] Conduct an independent whole-branch review, address findings, publish separate reviewable feature branches/PRs authorized by the implementation request, and report exact completed scope without claiming unmeasured superiority.
