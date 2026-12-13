# Product readiness implementation plan

> **For agentic workers:** Use the subagent-driven-development workflow for the independent work packages, with isolated branches and a fresh review before integration. Steps use checkbox syntax for tracking.

**Goal:** Repair the public entry and documentation drift, consolidate the
application and solver contracts, and supply usable scientific materials.

**Architecture:** Keep mathematics in the existing inner modules. Adapt web,
CLI and SDK at their existing boundaries. Current product documentation links
to immutable experiments; experimental results never inherit a new source
version merely because a document was edited.

**Tech Stack:** Java 25, Maven 3.x, Python research adapters, static HTML/CSS and
Markdown documentation.

**Spec:** `docs/superpowers/specs/2026-12-13-product-readiness.md`

## Global Constraints

- Java 25; Maven 3.9.9 or newer in the 3.x line.
- No changes to historical experiment outputs or published release tags.
- No changes to scientific pass thresholds, failure denominators or test splits.
- No claim of independent external review from automated project checks.
- The active Maven migration is PR #1704; reconcile with it before integration.
- Separate local verification, CI qualification, merge and public deployment.

## Review Focus

- A first-time visitor using the Pages root or a small screen can reach a demo
  and a complete installation path without guessing a URL.
- Release users do not receive APIs or commands available only on main.
- Moving application classes preserves external serialization, authorization,
  service-provider discovery and cancellation behavior.
- A timeout keeps completed, independently checked candidates and an explicit
  termination reason; it never silently relabels a fallback as the original fit.
- A formula exported to another evaluator does not acquire a different model
  through simplification, guard removal or hidden nonfinite-value replacement.

## Task 1: Public entry and current documentation

**Files:** README.md, docs/index.html, docs/README.md, docs/start-here.md,
docs/discovery-status.md, docs/mathematical-capabilities.md,
docs/java-sdk-quickstart.md, docs/tutorials/, docs/research/strategies.md.

**Interfaces:** The existing Pages job copies docs into the published root.
Use the existing released Java examples and recorded demo. The current overview
must identify release 0.5.5 and development 0.5.6-SNAPSHOT separately.

- [x] Inspect existing documentation contracts and release examples.
- [x] Add the homepage and curate the README and documentation navigation.
- [x] Correct current versions and the Silverbox submission status; retain
  historical experiment sources and results unchanged.
- [x] Complete English tutorials for all three main workflows.
- [x] Check local targets/anchors; execute supported first-use
  commands against released artifacts and record actual results.
- [x] Complete the new homepage browser-layout check in the full Git-free
  Maven lifecycle for the public entry: all three viewport runs passed.
- [x] Commit and obtain a fresh review of usability, facts and release binding.

## Task 2: Application boundaries

**Files:** app/src/main/java/de/regelsuche/{api,export,graph,mining,web}/,
the corresponding app tests, architecture tests and docs/architecture.md.

**Interfaces:** Preserve existing endpoint request/response semantics and the
inner-module dependency direction. Move shared DTOs or ports to their owning
domain; use application services from web adapters.

- [x] Enumerate exact import cycles and public consumers before refactoring.
- [x] Add a focused architectural regression for the cycles being removed and
  preserve meaningful endpoint tests for extracted handlers.
- [x] Remove cycles and split server responsibilities by application use case.
- [x] Verify that generic extension and domain entry points already share the
  SDK discovery campaign; document their distinct admission contracts and
  the separate PluginRuntime contract.
- [x] Run affected unit/integration tests and verify no new dependency cycle.
- [x] Commit and obtain a fresh behavior-preservation review.

## Task 3: Solver execution and result reliability

**Files:** regelsuche-math-algorithms scientific execution classes,
regelsuche-discovery execution services, discovery SDK/CLI/Python adapter tests,
and the corresponding strategy-index sections.

**Interfaces:** Keep source/model/export contracts explicit. Use the existing
shared configured search session and deadline rather than a second mechanism.

- [x] Reproduce concrete cancellation, deadline and export boundary defects on
  small source-bound controls; distinguish research failures from infrastructure.
- [x] Add failing behavioral regression tests for verified defects.
- [x] Correct the shared implementation and expose result capabilities clearly.
- [x] Run focused Java and Python tests, including nonfinite inputs, early
  termination and completed-candidate export.
- [ ] Use a new frozen protocol for any larger comparison. Preserve old evidence
  and report regressions, unknowns and timeouts on the full declared denominator.
- [x] Commit and obtain a fresh numerical-contract review.

The larger comparison remains blocked on its separate frozen-protocol
prerequisites. No fit from that experiment has been started, and the focused
execution-contract fixes do not qualify a new competition score.

## Task 4: Scientific and external-use materials

**Files:** paper/software-paper.md, paper/software-paper.bib,
docs/research/product-readiness.md, docs/external-evaluation.md,
reproduction/software/ and the existing scientific-status entry points.

**Interfaces:** Cite immutable experiment reports, the published release and
real external acceptance evidence. The software paper is distinct from the
unfinished broad methods-paper foundation.

- [x] Write a bounded software paper with need, related work, design, supported
  use cases, evidence and limitations; bind each result to its actual source.
- [x] Provide runnable external reproduction and first-use instructions with
  expected outputs and an unfilled receipt template.
- [x] Execute the reproducible local portion without calling it external
  validation; retain an explicit list of externally outstanding decisions.
- [x] Verify references and package links, commit and review scientific claims.

## Task 5: Integration and publication

**Files:** the independently reviewed branch changes and affected CI contracts.

- [x] Reconcile all branches with the current main and active Maven migration.
- [ ] Run the necessary integrated tests without disabling existing gates.
- [x] Publish scoped PRs with actual verification and remaining limitations.
- [ ] Merge only when required checks and repository permissions allow it.
- [ ] Verify the actual public homepage and status after deployment. An unmerged
  local homepage is not a repaired public website.

## Execution record

The audit baseline is main `4faea4f290b0d957e1b8fbeab8b09eb1dde7d996`.
Implementation packages use separate worktrees to avoid shared-file mutations.
Fresh reviewers examine the diffs and verification evidence. External decisions
remain explicitly open until actual receipts exist.

### Source-review checkpoint, 13 December 2026

The completed implementation steps above describe reviewed source work and
focused checks. Integration and deployment remain separate completion gates.
The current PRs are [Maven authority #1704](https://github.com/carstenartur/Regelsuche/pull/1704),
[public entry #1706](https://github.com/carstenartur/Regelsuche/pull/1706),
[application boundaries #1707](https://github.com/carstenartur/Regelsuche/pull/1707)
and [execution reliability #1708](https://github.com/carstenartur/Regelsuche/pull/1708).
Their current checks and merge records, rather than this source-review snapshot,
record the eventual integration outcome.

At 15:00 UTC, the Maven authority had been merged normally as
`220f3e6442026c65bf7e1650c7e4771dd283e4e8`, with the same tree and ordered
parents as its successfully qualified test merge. The public-entry source
`75d61784ac907abddd0112c8ae72ebe1e716d53c` had also completed
[its full CI](https://github.com/carstenartur/Regelsuche/actions/runs/49113305887).
The original browser XML from its successful Git-free job records 252 tests
with no failures, errors or skips, including all three homepage viewport runs.
The combined architecture and execution changes still require their own final
qualification and deployment; neither earlier success substitutes for that.

The replacement workspace reconstructed the published commits. The additional
HTTP-helper consolidation was newly implemented and reviewed at
`7b0d49aaebcfdee93c374fe362ea6bbd73f2a4dd`; it passed 9 characterization tests
before the production change and 26 focused HTTP checks afterward, without
failures, errors or skipped tests. These new receipts do not substitute for
the lost local receipts from the earlier reconstruction attempt.

No numerical success threshold, failure denominator or historical experimental
result changed. Any future quality-reference checkpoint must come from a fully
qualified, actually accepted main revision, retain the previous reference and
failed reports, and preserve the existing quality policy.
