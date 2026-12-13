# Lean-inspired rule DSL implementation plan

> **For agentic workers:** Use superpowers:executing-plans or
> superpowers:subagent-driven-development. Record progress and decisions.

**Goal:** Make typed, conditional mathematical rule declarations executable,
explainable and exportable through the existing Regelsuche architecture.

**Architecture:** Compile DSL declarations to existing expression/assumption
contracts. Use a separate conditional rule class so unconditional fast paths
cannot discard guards. Reuse shared solver IR and rewrite trace models.

**Tech Stack:** Java 25, Maven, existing JUnit and Lean backend.

**Spec:** ../specs/2026-12-13-lean-rule-dsl-design.md

**Integration status:** Implemented on the 0.5.6-SNAPSHOT line, including the
current main revision `ad768b6`. Independent review corrections cover exact
negative powers, macro guard propagation, import identities and package reloads,
and lossless export of Java conditional rules. The checked examples use guarded
cancellation and `[0, 1/3)` to demonstrate both domain assumptions and an exact
open boundary. They do not require a separate square-root evaluator.

The full core/egraph gate passed 1,545 tests. The affected plugin/runtime/CLI
integration gate passed without failures (one existing optional test skipped),
and the final CLI gate passed all 56 tests, including the documented imported
example package. The separately assembled language/runtime branch passed 177
tests, and the calculation/Lean workflow branch passed 81 tests. All 10 quality
controls, including the current-checkout hotspot gate, passed after refactoring
the parser; no existing complexity ceiling or baseline was raised.

Publication is split into core API, executable rule language, and calculation/
Lean workflows. The core is [PR #1715](https://github.com/carstenartur/Regelsuche/pull/1715),
and the language/runtime is [PR #1716](https://github.com/carstenartur/Regelsuche/pull/1716).
The workflow PR depends on #1716. GitHub CI and review status remain authoritative
on the corresponding PRs; publication does not imply a merge or release.

## Global constraints

* Work from main 220f3e6442026c65bf7e1650c7e4771dd283e4e8 on a feature branch.
* Keep 0.5.6-SNAPSHOT; add no runtime dependencies.
* Use StandardCharsets.UTF_8 for new text I/O.
* Real/ℝ binders only; unsupported arithmetic domains are diagnosed.
* Unknown guards never become unconditional transformations or formal proofs.
* Preserve the same semantics in Java, DSL, runtime and proof export.
* Follow AGENTS.md and update referenced strategy-code anchors when applicable.

## Review focus

* Guard loss in exact-class AST/egraph/cursor fast paths.
* Invalid constants and direct apply calls bypassing matches.
* Reversed rules, repeated variables and unbound hypothesis parameters.
* Imports, duplicate identities, partial loading and export round trips.
* Declared equations or generated scripts acquiring unearned proof authority.

### Task 1: Conditional core rule

Files: new core transform/ConditionalPatternRewriteRule.java; existing
RewriteApplicabilitySchema.java and knowledge/RuleInventoryFingerprint.java;
core and egraph regression tests.

Interface: construct with id, source, target, requirements and explicit
execution metadata; expose source(), target(), requiredAssumptions(),
recognitionProfile(); implement RewriteApplicabilitySchemaProvider and
RetainedGraph.View. Ordinary metadata includes an explicit equivalence flag.

- [x] Write and run failures for false numeric guards, retained symbolic guards,
  direct apply, denominator inference and condition-sensitive fingerprints.
- [x] Implement with existing structural matching and exact canonicalization.
- [x] Exercise AST/prepared/egraph consumers and native cursor rejection.
- [x] Run affected Maven suites and commit this independently reviewable unit.

### Task 2: Typed declaration compiler and syntax

Files: plugin-api RuleFileParser.java, new RuleFileCompiler.java and focused
syntax/model helpers; parser/compiler tests.

Interfaces: RuleDefinition gains parameters and hypotheses while retaining the
legacy constructor; RuleParameter(name, type), RuleHypothesis(name, predicate).
RuleFileCompiler.compile(RuleDefinition) returns ordered List<RewriteRule>.

- [x] Pin valid Real declarations and invalid scopes/types/predicates with tests.
- [x] Add typed headers, equation bodies, namespaces and role attributes.
- [x] Compile patterns and hypotheses using core expressions and templates.
- [x] Reject unknown legacy conditions and unsupported proof-authority metadata.
- [x] Verify and commit.

### Task 2a: Typed Java value ranges

Files: core transform/RuleValueRange.java and its independent tests.

Interface: immutable exact-rational interval factories closed, open,
closedOpen, openClosed, atLeast, greaterThan, atMost, lessThan, unbounded;
contains(ExactRational); requirements(PatternExpr) returning existing
RequiredAssumptionTemplate values. Provide integral convenience overloads.

- [x] Pin boundary, singleton, invalid interval and rational cases with tests.
- [x] Implement interval validation and lowering to typed assumption templates.
- [x] Verify concrete and symbolic use with the conditional rule after Task 1.
- [x] Document a Java consumer example without parsing DSL strings.

### Task 3: Runtime, imports and round-trip export

Files: plugin-api package resolver/writer, app PluginRuntime.java,
app CliRouter.java and loader/CLI tests.

Interfaces: parse(Path) resolves relative rule-file imports; loaded
registrations retain their declaration for faithful export.

- [x] Test import cycles/duplicates and conditional runtime propagation.
- [x] Precompile a complete file before mutating registries.
- [x] Route runtime loading and validation through RuleFileCompiler.
- [x] Preserve declaration parameters, hypotheses and directed uses on export.
- [x] Verify legacy examples and new round trips; commit.

### Task 4: Calculations and Lean exchange

Files: focused derivation renderer and CLI/proof adapter classes with tests.

Interfaces: consume actual structured transformations for calc output; compile
typed rule equations through SolverObligationFactory and LeanSolverBackend.

- [x] Test chained transformation output and invalid-chain diagnostics.
- [x] Add CLI access to calculation output and targeted Lean export.
- [x] Test preservation of all hypotheses and explicit unsupported exports.
- [x] Keep declaration, generated artifact and checked proof states separate.
- [x] Verify and commit.

### Task 5: Documentation and integration review

Files: docs/rule-files.md, docs/README.md, examples and applicable architecture
references; targeted Maven and CLI reproduction.

- [x] Document grammar, Real scope, operational conditions and proof boundaries.
- [x] Add executable examples for guarded cancellation and exact bounded domains.
- [x] Run affected complete module suites and product integration checks.
- [x] Obtain independent code review and fix material findings with regressions.
- [x] Publish small reviewable PRs with actual verification and limitations.
