# Cross-domain certificates implementation plan

> **For agentic workers:** Use superpowers:subagent-driven-development for independently owned tasks, followed by an integration review.

**Goal:** Add four reusable exact certificate workflows and a runnable SDK entry point for the cross-domain research proposals.

**Architecture:** Each domain has immutable inputs/evidence, bounded construction or search, a separate verifier, and a thin SDK facade. Shared exact arithmetic and budgets come from the existing core. Existing operator-repair methods remain the transformation implementation.

**Tech Stack:** Java 25, Maven 3.9.9 through 3.x, JUnit 6, existing Regelsuche dependencies only.

**Spec:** `docs/superpowers/specs/2026-12-02-cross-domain-certificates.md`

## Global Constraints

- Use `ExactRational`, `IterationLimits` and `CertificateWork`; no new runtime dependency and no floating-point authorization of a mathematical claim.
- Evidence is immutable and checked against the caller's original source by a separate verifier.
- Budget, cancellation, time and bit limits yield an unavailable result, not a theorem of impossibility. Nested operations share work, time and retained-cell limits.
- Java 25, Maven 3.9.9 through 3.x; new code compiles with `-Xlint:all -Werror`.
- No version changes, external benchmark suites, release, or modification of the concurrent Maven-cache PR.

## Review Focus

- A witness rebound to a changed source must be rejected by each verifier.
- Zero weights, repeated tuples/complexes, degenerate matrices and malformed dimensions must have an explicit contract.
- Interval overlap must never become a strict information ordering.
- Retained input and child work must remain within the parent's budget.
- A finite or restricted search must not authorize an infinite or universal claim.

## Task 1: Parametric reaction-network realization

**Files:** New `reactions/MassActionNetwork.java`, `MassActionRealization.java`, `MassActionVerifier.java` under the math-algorithms package, corresponding core tests, and SDK `reactions/MassActionSdk.java` plus its test. A package-private helper is allowed if needed; no shared files are owned by this task.

**Interfaces:** Immutable complex, affine-rate, box, network and evidence types in `MassActionNetwork`. Public `MassActionRealization.search(...)` and `MassActionVerifier.verify(...)` accept `IterationLimits` and cancellation. SDK delegates using `OptimizationBudget` and `CancellationToken`.

- [x] Write and run a failing independent test of the two-species reversible realization on `k in [1,2], a in [3,4], b in [1,2]` with positive margin, and coefficientwise cancellation of the original vector field.
- [x] Implement bounded support/LP discovery plus independent coefficient, domain positivity, graph and stoichiometric-span checking. Rates are affine in the supplied parameters; topology is fixed throughout the closed box.
- [x] Add held-out three-species or cycle topology, zero field, changed rates/domain, malformed dimensions, broken return paths, changed stoichiometric spans, budget/cancellation and witness tampering tests.
- [x] Run strict targeted compilation/tests; report the exact public API and evidence of RED/GREEN. Do not edit shared docs or POMs.

## Task 2: Finite multi-marginal transport

**Files:** New `transport/FiniteTransport.java`, `FiniteTransportVerifier.java`, tests and SDK `transport/FiniteTransportSdk.java` plus its test.

**Interfaces:** `FiniteTransport.Problem` contains rational marginals and allowed tuples/costs; `Certificate` contains the source, plan and dual potentials. `search` and `verify` accept standard limits and cancellation; SDK delegates.

- [x] Write/run failing tests with hand-derived two-marginal and genuinely stochastic three-marginal optima.
- [x] Reduce to the existing LP search, translate its primal/dual evidence and independently recompute feasibility, dual inequalities and equal objectives on the original transport input.
- [x] Cover forbidden tuples, duplicate tuples, zero masses, source changes, invalid potentials, unbalanced probabilities, cancellation, exhausted budgets and an independent small exhaustive vertex or combinatorial oracle.
- [x] Add a bounded deterministic-plan comparison only if it yields a useful independently checked finite result. A plan merely splitting a source atom does not prove no deterministic optimizer exists.
- [x] Run strict targeted compilation/tests and report API and RED/GREEN evidence. Do not edit shared docs or POMs.

## Task 3: Certified finite information comparison

**Files:** New `information/FiniteInformation.java`, `FiniteInformationVerifier.java`, logarithm helper if needed, tests and SDK `information/FiniteInformationSdk.java` plus its test.

**Interfaces:** Immutable source/channel/Boolean observation types, rational enclosing `Interval`, source-bound evidence; bounded `analyze`, `compare`, and optional explicitly bounded `search` operations. SDK delegates.

- [x] Write/run failing tests for independent and correlated three-bit sources with bit-flip channel probability 1/10: IID coordinate information is greater than majority; correlated latent fair-bit source with private flips 1/10 reverses that ordering.
- [x] Implement exact joint construction and rigorous logarithm intervals (range reduction and a rational series with an explicit remainder); independently reconstruct the source-bound calculation during verification.
- [x] Add deterministic/independent output extremes (1 and 0 bits), zero masses, biased priors, invalid stochastic rows, tampered intervals/observations, overlap, budget and cancellation tests. Do not use `double` for accepting a claim.
- [x] If enumerating Boolean tables, count every candidate and distinguish a best verified candidate from complete global optimality.
- [x] Run strict targeted compilation/tests and report API and RED/GREEN evidence. Do not edit shared docs or POMs.

## Task 4: Finite spectral-gap certificates

**Files:** New `positivity/FiniteSpectralGap.java`, `FiniteSpectralGapVerifier.java`, tests and SDK `positivity/FiniteSpectralGapSdk.java` plus its test.

**Interfaces:** Immutable rational matrix, positive gamma and LDL factorization evidence; `certify`, bounded candidate `search`, and separate `verify`. Standard core/SDK budgets apply.

- [x] Write/run a failing test for a rational path Laplacian and gamma=1, with a known smaller positive eigenvalue rejecting an excessive bound.
- [x] Construct exact LDL witnesses for H and H squared minus gamma H; verifier independently multiplies the supplied factors and checks nonnegative diagonal weights against both original matrices.
- [x] Test kernel/nonzero distinctions, all-zero matrix, non-diagonal matrices, a rational Gram matrix family, nonsymmetric input, forged factors, source changes and budget/cancellation.
- [x] Run strict targeted compilation/tests and report the finite spectral claim precisely.

## Task 5: SDK integration, reproducible examples and review

**Files:** New example classes under `examples/external-consumers/checked-math-java25`, main/test dispatcher updates, example README, `docs/research/cross-domain-certificates.md`, `docs/research/strategies.md`, capability index, and new-class strict Maven includes if needed.

- [x] Run the unchanged baseline core tests before implementation.
- [x] Integrate all public APIs into examples with assertions against independently derived values and one fresh problem for each method.
- [x] Document the paper-to-code mapping, inputs/outputs, search scope, measured work and mathematical limits; update strategy entries and their code links.
- [x] Run affected Maven module suites, strict warnings for all new main/test classes, and the external Java consumer against freshly installed artifacts.
- [x] Review domain diffs and the combined branch independently; fix mathematical, source-binding and budget defects; rerun only checks affected by fixes.
- [x] Commit and open a reviewable PR containing code, tests and documentation, with exact verification evidence and remaining limits.

## Completion evidence

Implemented and published in [PR #1460](https://github.com/carstenartur/Regelsuche/pull/1460).
The published implementation tree is identical to the independently reviewed
and tested local source tree.

- JDK 25 / Maven 3.9.16 SDK dependency reactor: 3,705 tests discovered,
  3,704 passed, zero failures or errors, one optional observation-metrics test skipped.
- The 55 new core/SDK tests passed, with strict `-Xlint:all -Werror` compilation
  for the new main and test classes.
- External Maven consumer against the freshly installed artifacts: 15 tests
  passed and all 14 programs executed, including the four new workflows.
- Targeted Java archive/inventory contracts: 10 passed and three opt-in release
  checks skipped. Python packaging tests: 10 passed and one optional check skipped.
- Independent domain and combined reviews approved the implementation after
  fixes to source snapshots, resource accounting and packaged-consumer qualification.
- Strategy code references and `git diff --check` passed.

The commands, mathematical limits and measured work are recorded in
[`docs/research/cross-domain-certificates.md`](../../research/cross-domain-certificates.md).
