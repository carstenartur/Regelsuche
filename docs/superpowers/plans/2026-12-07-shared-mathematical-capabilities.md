# Shared Mathematical Capabilities Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Make the audited SDK algorithms reusable by Regelsuche's internal modules while preserving public SDK compatibility and mathematical contracts.

**Architecture:** Mathematical algorithms live in `regelsuche-math-algorithms`; discovery decisions and experiment lifecycles live in `regelsuche-discovery`. SDKs adapt and delegate. Internal consumers call these shared implementations without reverse dependencies.

**Tech Stack:** Java 25, Maven reactor, JUnit 5, existing exact arithmetic and resource contracts.

**Spec:** `docs/superpowers/specs/2026-12-07-shared-mathematical-capabilities.md`

## Global Constraints

- Java 25; Maven locally executable; reuse installed tools and the existing dependency cache.
- Preserve existing public SDK signatures, output/status semantics, mathematical premises, work/bit limits and cancellation.
- No inner runtime module imports `de.regelsuche.sdk` or depends on an SDK artifact.
- No reverse dependency from Search to Math Algorithms; use inner contracts and outer composition where needed.
- Retain independent verification and caller-controlled observation callbacks; one callback per purchased observation.
- Do not duplicate algorithm implementations or loosen validation/quality thresholds.

## Review Focus

- Exponent zero, invalid DAG references and non-monoid premises preserve identity/verification behavior.
- Failed/partial forecasts and conflicting hypotheses remain explicit; no truncated prefix becomes a successful forecast.
- Missing or unresolved source forecasts do not produce a falsely separating measurement.
- Zero experiment budget, invalid observations and confirmation stop do not buy an extra reading.
- Facade conversion preserves immutability, ordering, status and resource accounting; the core has no SDK dependency.

---

### Task 1: Shared fixed-power mathematics and internal execution

**Files:**
- Create: `regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/` core counterparts of `FixedPowerPlan`, `FixedPowerOptimizer`, `FixedPowerVerifier`, `UnitInverseReusePlan`, `UnitInverseReuseOptimizer`, `UnitInverseReuseVerifier`, and bounded plan execution.
- Modify: existing `regelsuche-optimization-sdk/.../power/FixedPower*`, `UnitInverseReuse*`, `PowerWork` as needed for thin compatible delegation.
- Modify: a suitable existing modular power consumer and `research/benchmarks/bilinear-integer-selection/consumer/public-power/PowerTrial.java` to use shared schedule compilation.
- Test: core power tests and SDK parity/integration tests in the existing modules.

**Interfaces:**
- Core algorithms use `IterationLimits(long maximumWork, int maximumTerms, long timeoutMillis)` and `BooleanSupplier` cancellation; no SDK types.
- Keep public SDK signatures unchanged. Adapters map plans, budgets, cancellation and verification results.
- Internal execution consumes a verified plan and explicit multiplication/identity operations; source-bound mathematical premises remain checked.

- [x] Add failing core tests for fixed exponent zero, sliding windows, invalid references, false premises, work/state/cancel limits, and inverse reuse.
- [x] Move the existing mathematical algorithms to the core and replace SDK bodies with delegation; preserve accounting and error reasons.
- [x] Extract the generic DAG-to-slot compilation from PowerTrial and reuse it in a real core consumer; test values against direct powers and verify the consumer selects/uses the shared plan.
- [x] Run targeted core and SDK Maven tests, including the existing exponent/window matrix and parity cases; record the exact commands.
- [x] Commit the independently testable power slice; report owned files, validation and remaining risks.

### Task 2: Shared sequence portfolio and neutral measurement planner

**Files:**
- Create: `regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/SequenceDiscovery.java` as the shared portfolio service.
- Create: neutral measurement-planning and reference recurrence evaluation classes in `regelsuche-math-algorithms/.../sequence/`.
- Modify: SDK `SequenceDiscovery`, `SequenceMeasurementPlanning`, and `reference/DlmfRecurrenceReference` for delegation and source adaptation.
- Create: a Discovery service using both sequence selection and the neutral measurement planner, with direct tests.
- Test: core planning, discovery portfolio and SDK parity tests.

**Interfaces:**
- Shared sequence service retains the SDK's logical `discover(int firstIndex, List<BigInteger> prefix, PolynomialRecurrences.Limits, SequenceGenerators.Limits)` entry and result operations with inner-owned types.
- Generic planner accepts source-neutral hypotheses/prognoses, priced queries and limits; no OEIS/DLMF/SDK dependency.
- SDK records and enums remain public and unchanged; use explicit conversions and retain stable ordering.

- [x] Add direct service tests for recurrence priority, generator conflict/abstention, radix fallback, partial forecasts and selected-program export.
- [x] Move portfolio/prognosis/export logic to Discovery and delegate from the SDK.
- [x] Move minimax partition selection and rational rollout to the neutral core planner; adapt unresolved DLMF references without changing their meaning or accounting.
- [x] Add a direct Discovery workflow combining portfolio and measurement planning; test identical SDK/service decisions, missing forecasts and limits.
- [x] Run relevant core, discovery and SDK Maven tests, including existing radix/sequence portfolio tests; commit and report.

### Task 3: Shared active-experiment service and mathematical selection

**Files:**
- Create: `regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ActiveEquationExperiments.java`.
- Create: mathematical offer-selection and repeated-noise helpers in `regelsuche-math-algorithms/.../scientific/`.
- Modify: SDK `ActiveEquationExperiments` into a compatible facade.
- Create/modify: one concrete internal application adapter for running a bounded experiment from user-supplied/offline observations, and corresponding tests.
- Test: math selection/noise, direct discovery lifecycle and SDK parity.

**Interfaces:**
- Keep SDK `run` and `runUntilConfirmed` signatures, nested records/enums and observer semantics unchanged.
- Discovery service owns its offer/options/result types and calls `ScientificEquationDiscovery`, never `RegelsucheDiscovery`.
- Shared math helper owns the gain-per-cost choice and pooled within-setting noise; service owns purchases, refits and confirmation stopping.

- [x] Add failing direct service tests for zero budget, one callback per purchase, nonfinite observations, and stop-on-confirmation without refitting on the confirming reading.
- [x] Extract math helpers and move the lifecycle into Discovery; SDK converts immutable values and preserves callback object semantics where observable.
- [x] Add a real internal consumer without SDK imports and a deterministic execution test that checks budget, chosen purchases and forecast provenance.
- [x] Run old active-experiment SDK tests and new direct/parity tests with Maven; commit and report.

### Task 4: Architecture enforcement, combined integration and documentation

**Files:**
- Modify: Maven-executable architecture tests, actual dependency policy and module documentation.
- Modify: `docs/research/strategies.md` and referenced code locations using the existing updater.
- Add: a focused architecture/reproduction note recording actual product entry points and limitations.

**Interfaces:**
- Consume the three implemented shared services and their SDK facades without introducing another public API family.
- Preserve all existing POM runtime dependency directions. Check actual POMs in addition to legacy Gradle checks.

- [x] Add architecture tests against POM runtime edges and inner source imports; verify core/discovery modules build without SDK artifacts.
- [x] Add representative SDK/core parity and actual consumer integration coverage for each extracted capability.
- [x] Integrate the three topic commits and run the combined Java-25 Maven reactor, strict warnings on changed code, source-reference and relevant native quality gates.
- [x] Independently review spec compliance and code quality; fix concrete findings and rerun affected checks.
- [x] Update architecture/strategy documents with real locations, reproducible commands and measured validation evidence.
- [x] Publish the four topic branches and draft PRs after explicit publication approval: [power #1522](https://github.com/carstenartur/Regelsuche/pull/1522), [sequences #1523](https://github.com/carstenartur/Regelsuche/pull/1523), [experiments #1524](https://github.com/carstenartur/Regelsuche/pull/1524), and [architecture #1525](https://github.com/carstenartur/Regelsuche/pull/1525). Remote file trees match the locally reviewed topic trees. Hosted CI and merge qualification remain separate.
