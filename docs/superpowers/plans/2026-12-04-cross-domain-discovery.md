# Cross-domain discovery Implementation Plan

> **For agentic workers:** Use independent worktrees with task-scoped implementation
> and independent review. Track completed work here and in the task reports.

**Goal:** Implement the promising general discovery methods from the approved assessment.

**Architecture:** Four independent Java algorithm/SDK additions reuse exact arithmetic
and source-bound certificate checking. Shared documentation and compiler includes
are integrated centrally; the resulting branches are verified together and separately.

**Tech Stack:** Java 25, Maven 3.9.9 or newer in the 3.x line, JUnit 6, existing exact core.

**Spec:** ../specs/2026-12-04-cross-domain-discovery-design.md

## Global Constraints

- Java 25; no new runtime dependency.
- Maven-local reproducibility and strict compiler warnings for production and tests.
- Independent checkers receive the caller's expected original source.
- Work, cells, candidates, time, bit length and cancellation apply to nested work too.
- No hardcoded example solutions; no completion claim after incomplete search.
- Each published PR stays below 10,000 added lines.

## Review Focus

- Source substitutions and forged witnesses must be rejected.
- Partial enumeration, interrupted randomness and unresolved bounds must remain open.
- Caller-owned lists and nested arrays cannot mutate a verified computation later.
- Claimed global bounds must cover continuous domains or all family members explicitly.
- Costs include failed candidates and nested verifiers; retained buffers count together.

## Task 1: Observation and information synthesis

- [x] Implement polynomial jump-generator observation discovery with an independent checker.
- [x] Implement bounded Boolean truth-table observation synthesis with certified information bounds.
- [x] Add SDK entry points, independent reference tests and a reproducible study.
- [x] Review the task diff and resolve important findings.

## Task 2: Signal and approximation design

- [x] Implement generic binary-sequence search with exact autocorrelation and continuous spectral certificates.
- [x] Implement error-budgeted polynomial approximation with original operator/domain binding.
- [x] Add SDK entry points, independent reference tests and a reproducible study.
- [x] Review the task diff and resolve important findings.

## Task 3: Sampling and network synthesis

- [x] Implement conditional-count sampling and independent rank/trace checks and an explicit uncensored target-law theorem.
- [x] Implement selection-aware rule tests under an explicitly declared finite null law.
- [x] Implement constrained graph-topology search with exact spectral certificates.
- [x] Add SDK entry points, independent reference tests and a reproducible study.
- [x] Review the task diff and resolve important findings.

## Task 4: Families, materials, compressed states and operator structure

- [x] Implement recursive tree-flow synthesis and exact infinite-tail certificates.
- [x] Implement positive-potential class recognition and certified infinite lattice-energy comparisons.
- [x] Implement local-projector chain gap certificates valid for all declared lengths.
- [x] Implement compressed-state energy/norm certificates and ground-space error bounds.
- [x] Extend source-derived operator-structure search using reusable structured plans.
- [x] Add SDK entry points, independent reference tests and runnable examples.
- [x] Review the task diff and resolve important findings.

## Integration and delivery

- [x] Update strategy index, capability map and strict compiler coverage per branch.
- [x] Run affected Maven reactor suites and external consumers on the integrated code.
- [x] Record measured benefits, failed comparisons and precise remaining limits.
- [x] Publish reviewable PRs and inspect the resulting required checks.

## Work ledger

- Started from main c8f7559244d6e78f9f4d6350fbcc4f3797e8fe5c.
- Existing source clone restored; separate worktrees created for tasks 1–3.
- Initial offline Maven check blocked before compilation by uncached netty-bom 4.2.21.Final.

- Implemented all four scoped packages with typed SDK consumers and independent mathematical checkers.
- Fresh family review: 414 adversarial assertions, no blocking finding.
- Fresh signal/approximation review: 2,424 adversarial assertions; corrected the retained difference/residual storage finding and independently replayed both 50,000-coefficient regressions with sufficient-budget controls.
- Native pinned JDT complexity replay and the repository hotspot gate passed for the completed packages; no gate or exemption was relaxed.
- Individual affected Maven suites passed with strict Java 25 production/test compilation and coverage checks. The final combined reactor and standalone SDK consumers also passed; detailed totals are recorded below.

- Fresh observation review: 2,835 independent assertions; corrected unpaid certificate-row and source-shape traversal, with independent early-stop replay.
- Fresh sampling/network review: all 538 positive ranks across 48 factor laws, 36 exact null comparisons, 32 table sources, 9,536 degree assignments and 1,320 graph feasibility checks; no blocking finding.
- Combined native complexity/hotspot gate passed, 17 existing hotspots and no new entry.
- The standalone consumer qualification inventory now requires every added test: 16 on each package branch, 19 in the combined integration checkout.

## Delivery and final verification

- [Family, materials, quantum and operator structure PR #1474](https://github.com/carstenartur/Regelsuche/pull/1474).
- [Observation and information synthesis PR #1475](https://github.com/carstenartur/Regelsuche/pull/1475).
- [Signal and operator approximation PR #1476](https://github.com/carstenartur/Regelsuche/pull/1476).
- [Sampling, null comparisons and graph design PR #1477](https://github.com/carstenartur/Regelsuche/pull/1477).
- Each PR contains fewer than 3,100 added lines. They remain open for review; no main-branch merge or release was performed.
- The complete combined checkout is branch `integration/cross-domain-discovery`, including merged documentation, all nineteen external consumer tests and the matching qualification inventory. When integrating the separate PRs, preserve that combined inventory and every runner entry.
- Final affected Maven `install` passed on the combined code: core 1,234; e-graph 181; search 811; validation 45; math 1,124; SDK 399. All have zero failures/errors; math has one existing skipped test.
- The current `main` change `d8204e00` was merged into the combined checkout and all 245 build contracts passed (eight conditional skips).
- The final independent SDK Maven `clean verify` passed all nineteen tests and executed every program against the installed combined artifacts.
- In total: 4,058 tests, zero failures/errors, nine existing/conditional skips. Math coverage is 93.662% lines and 79.146% branches; SDK is 93.038% and 77.263%.
- GitHub CI started for all four PRs. The initial fast-contract jobs passed for all four PRs. Full archive qualification then detected native/Python README byte drift; the shared wording fix and a new unconditional release/snapshot parity regression are now on all branches, and the renewed remote authorities are still running or queued. Local verification does not imply a green complete remote run.

- The README parity regression reproduced the original 690-versus-673-byte mismatch. After the fix, full fixture archive data and metadata match for release and snapshot; an independent review found no issue. The Python packaging suite passed ten tests, and its opt-in full parity check was executed separately.

## Integration follow-up, 4 December 2026

- PR #1474 passed its complete head CI and was merged as `c275ac770cf99e8b9c01d6f3d0bf16987181c412`.
- The remaining PRs now accumulate the preceding reviewed packages. Their SDK consumer inventories require 17, 18 and 19 tests respectively; every executable example and archive entry is preserved.
- All combined production and test sources match the previously verified integration checkout. The targeted Maven packaging and workflow contracts passed on each staged tree: 22 tests, no failures or errors, and three explicitly opt-in skips.
- The 17-, 18- and 19-test consumers passed with freshly compiled examples and the unchanged locally installed SDK artifacts. The final consumer ran all 19 tests without failures, errors or skips and executed every example. This checks integration and inventory; complete CI must qualify the exact newly published source trees before their merges.
- Published SDK availability is checked against the actual `v0.5.4` source tag. The source consumer's historical default remains 0.5.3, so the current-release instructions explicitly select 0.5.4 without relabelling historical qualification data.
