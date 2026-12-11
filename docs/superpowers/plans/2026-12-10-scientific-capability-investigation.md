# Scientific capability investigation implementation plan

> **For agentic workers:** Use superpowers:subagent-driven-development. Execute
> the authorized investigation continuously; do not ask for plan approval again.

**Goal:** Research unresolved formula classes, measure general improvements and
integrate only supported capabilities through the shared mathematical core.

**Architecture:** Reuse typed formulas, fitting-only candidate providers, common
fitting and independent holdouts. The SDK remains a facade. Large changes with
unproved benefit remain research experiments with their negative results.

**Tech Stack:** Java 25, local Maven, JUnit 5, Python standard-library reporting.

**Spec:** `docs/superpowers/specs/2026-12-10-scientific-capability-investigation-design.md`

## Global Constraints

- Java 25 and local Maven; reuse the current dependency cache.
- Mathematical implementation in `regelsuche-math-algorithms`; SDK delegation only.
- Fit-only proposals; no target expressions, held-out labels or family IDs in search.
- Existing defaults and constructors remain compatible.
- Strict changed-scope production and test compilation with `-Xlint:all -Werror`.
- Freeze confirmation protocol/source; preserve all negative cases and full costs.
- Do not overwrite or duplicate the independently published calculus/transfer work.

## Review Focus

- Log/root/division starts and extrapolation: finite training fit is not a domain certificate.
- Irregular/repeated coordinates and grouped input: preserve the declared input contract.
- Nonsmooth operators: preserve Java numerical and conservative interval semantics.
- Cancellation/low budgets: bounded preprocessing as well as common AST fitting.
- Noisy or overlapping components: retain failures and prevent ground-truth leakage.

## Task 1: Literature and coverage matrix

**Files:** `docs/research/scientific-capabilities/{README,LITERATURE,COVERAGE}.md`.
**Interfaces:** Reads existing strategy/source evidence; produces a per-proposal
status, primary source, applicability assumptions and executable next experiment.

- [ ] Inspect each existing implementation and the published measured limits.
- [ ] Open primary literature for each unresolved class and record exact URLs.
- [ ] Separate implemented, experimentally rejected and researched-only outcomes.
- [ ] Review the matrix for omissions and source/claim mismatches.

## Task 2: Portable unary closure

**Files:** ScientificFormula, FormulaDomain, SparseAdditiveSearch and focused tests
in the existing `scientific` package; associated archive/compiled evaluation tests.
**Interfaces:** `ScientificFormula.atan()` and `ScientificFormula.sign()` preserve
the existing builder/portable-tree contract; no new module or SDK algorithm.

- [ ] Write regression tests for direct/round-trip/compiled values and conservative
  ranges, including signed zero, nonfinite arguments and sign crossings.
- [ ] Implement portable operators and replace opaque legacy terms where equivalent.
- [ ] Verify preservation of existing predictions and reuse by typed providers.
- [ ] Commit and obtain independent task review; document this as architecture
  improvement unless a separate experiment establishes discovery gain.

## Task 3: Bounded compositional-search experiment

**Files:** New bounded search policy/helpers/tests in `scientific`; isolated study
under `docs/research/scientific-capabilities/composition/`; SDK factory only if adopted.
**Interfaces:** `EquationCandidateProvider` / `EquationCandidateContext` / existing
`ScientificFormulaFit`. Exact new names are fixed in the task brief before coding.

- [ ] Pin old scheduling/parameter-loss reproductions and freeze comparative protocol.
- [ ] Explore operator/subtree-balanced scheduling, fitted-parameter inheritance
  and fit-only domain-aware starts without benchmark templates.
- [ ] Run paired bounded development then frozen confirmation and regressions;
  record chosen/oracle recovery, costs, selection losses and failure categories.
- [ ] Adopt only the supported option; otherwise preserve a research-only result.
- [ ] Independently review implementation, information boundary and claims.

## Task 4: General modulation experiment

**Files:** `PolynomialModulationCandidates` and small numerical helpers/tests in
`scientific`; study under `docs/research/scientific-capabilities/modulation/`.
**Interfaces:** Existing fit-only provider, portable formulas and common fitter.
Limits govern local frequency seeds, polynomial phase/envelope and joint fits.

- [ ] Freeze polynomial-degree/mode limits, work counters and confirmation families.
- [ ] Fit local frequency ridges on real coordinates; integrate frequency laws;
  fit envelope and multiple modes jointly using existing QR/VarPro building blocks.
- [ ] Compare against current broad signal search with matched common caps and
  explicit preprocessing cost. Test cubic/quartic phase, mixed modulation,
  multiple modes, irregular coordinates, near/crossing modes and nonpolynomial limits.
- [ ] Add SDK delegation only for successful bounded capabilities; verify grouped
  rejection, portability, cancellation and limit enforcement.
- [ ] Independently review numerical behavior, architecture and measured claims.

## Task 5: Diagnostic and broader capability evaluation

**Files:** Frozen study runner/protocol/raw results/analysis under the research
folder; existing scientific tests where a concrete production defect is repaired.
**Interfaces:** Uses public discovery APIs, plus separate diagnostic-only known
structures. No production dependency on benchmark fixtures or target identities.

- [ ] Record representability, generated-candidate success, known-structure-fit
  success and final-selection success as distinct columns.
- [ ] Exercise remaining piecewise/transient/special/implicit/dynamic/active-data
  proposals according to applicable existing contracts and primary literature.
- [ ] Identify what is solved already, what warrants a bounded prototype, and what
  remains unsupported or cannot be concluded from this scalar experiment.
- [ ] Repeat deterministic results on frozen source; keep cost and negative evidence.

## Task 6: Integrated qualification, documentation and publication

**Files:** Central SDK facade and tests; strategy index; shared architecture docs;
research review and reproduction records; thematic PR descriptions.

- [ ] Integrate reviewed changes with current main and preserve independent PR work.
- [ ] Run focused combined Maven qualification and strict compilation; verify
  SDK/core parity, normal artifact boundaries and current strategy code anchors.
- [ ] Conduct independent whole-branch review and fix material findings.
- [ ] Publish small thematic branches/PRs with exact source and evidence; report
  actual CI/merge state without treating queued or absent checks as success.

## Initial baseline

Main `53abf8c` passed 31 targeted existing tests on Java 25/local offline Maven,
zero failures/errors/skips. The test selection covers the common fitter,
recursive search, provider pipeline, configured proposals and existing harmonic
search. This is a scoped clean baseline, not a claim that the complete CI passed.
