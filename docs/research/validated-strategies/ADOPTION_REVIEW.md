# Task review: production calculus adoption and derivative corrections

## Verdicts

**Specification compliance: PASS.** The scoped adoption implements the bounded shared-core primitive and focused logarithmic-integral provider, exposes them through the central SDK, retains the fitting-only and independent-holdout boundary, rejects explicit grouped use of single-series providers, and keeps arbitrary derivative/general-integral implementations in the optional research source set.

**Task quality: APPROVED.** No Critical, Important, or new Minor issue was found in the reviewed scope. The four correction items named in the brief are **ADDRESSED**. There is no blocker from this task review.

This is the missing extraction/SDK task review and scoped derivative correction review. It does not replace the final whole-branch review of FAIR scheduling, comparative study design, result interpretation, or publication readiness.

## Reviewed material and evidence boundary

- Requirements were read first from `adoption-review-brief.md`, followed by the plan/spec and the recovered adoption report.
- Reviewed package: `adoption-review.diff`, complete range `e5b452111e1ed0d8057cc34e811ac760b6825235..0a0b73ea47caf9ccc98cb7e5ef338e8ff0b94d96`. Review used the actual recovered Java sources, their tests, SDK/POM changes, and a direct source comparison of the production provider with the independent all-mode reference.
- Working head during review: `7f79aaa547ecbf6856e95d6ccbc0961de11fd44e`. A read-only comparison from the package head confirmed that the scoped implementation/tests/POM had not changed; the later Java additions in these directories were the three study/data files outside this task review.
- Historical derivative report/review: `/workspace/scratch/d2add24f6e2d-recovery/derivative-files/.superpowers/sdd/2026-12-10-validated-strategies/task-1-report.md` and `task-1-review.md`. Their pre-reset status was respected. Historical passing results were not substituted for the recovered-tree evidence.
- Fresh evidence: `/workspace/scratch/d2add24f6e2d-recovery/production-qualification.log`, `research-qualification.log`, and the committed `docs/research/validated-strategies/qualification` receipts. A read-only SHA-256 comparison confirmed that the 14 directly selected adoption/numerical source and test files match the native source manifest for `06d2e85387b64d3931f26bfa404f732ba954d0fa`, including the recovered estimator and provider.
- No suite, benchmark panel, compiler, artifact package, or native gate was rerun. No code was changed. No subagent was dispatched. Only this review report was written.

## Specification assessment

### Shared mathematical authority and public access

`ScientificAntiderivatives` remains in the mathematical module. Its public result distinguishes supported, unsupported, invalid, bounded-out, and cancelled work; unsupported results contain no primitive. Orders are restricted to one/two. Portable input, finite literals, the single `x0` axis, node/depth/work ceilings, and final output are validated in the core (`regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificAntiderivatives.java:25,64,81,105,249`).

The elementary first/second-order identities are consistent, including the exceptional reciprocal powers, negative real reciprocal branch through `log(abs(u))`, and the two independent freedoms `[1, x0]`. Selective denominator guards retain source poles/restrictions that a power rule could otherwise erase. The documentation correctly limits the analytic identity to connected intervals and binary64 arithmetic, and explicitly says that subsequent unconstrained fitting is not a differential certificate (`ScientificAntiderivatives.java:35,52,187,211,226`). The seven primitive tests cover these mechanisms, portability/natural-log semantics, output bounds, unsupported input and coefficient underflow (`regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificAntiderivativesTest.java:12,29,44,59,66,81,89`).

The central facade delegates to this core and constructs the focused core provider through four added overloads; it introduces no competing mathematical implementation (`regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java:55`). All four SDK tests are substantive: both constants/negative reciprocal branch, original-graph discovery with independent prediction points, grouped rejection before invocation, and unchanged ordinary ranked expressions when the inner search is disabled (`regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/LogIntegralDiscoveryTest.java:17,28,44,55`).

### Fitting-only boundary and single-series compatibility

The shared search derives `fitX` and `fitY` from the fitting fold, preserves fitting-only generation evidence, passes only those arrays into the candidate pipeline, and validates returned models through the existing holdout path (`regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificEquationSearch.java:141,171,187,192,199`). The immutable `EquationCandidateContext` contains no validation labels, series IDs, task names, or target formula (`EquationCandidateContext.java:7,10,24`). The common fitter still refits proposals against original values, and provider feedback remains before holdout validation (`EquationCandidatePipeline.java:115,125,148,162`).

The log provider itself computes `log(abs(y))` only from its fitting snapshot. It rejects zero/mixed-sign responses, duplicate abscissae, nonscalar graphs and unrepresentable spans (`LogIntegralEquationCandidates.java:176`). The regression that alters both holdout label sets verifies unchanged proposal expressions and all provider counters (`LogIntegralEquationCandidatesTest.java:213`). No dataset-name routing or supplied target expression was introduced in production generation.

`requiresSingleSeries()` defaults to false, so existing providers keep their contract. Explicit grouped search rejects any provider that requires one series before its callback runs; ungrouped callers retain responsibility for supplying one graph (`EquationCandidateProvider.java:16`, `ScientificEquationSearch.java:217`). The two shared contract tests prove both rejection and continued availability of ordinary grouped providers/ungrouped paths (`EquationCandidateSeriesContractTest.java:12,24`). The log provider and SDK also test the rejection directly. No automatic activation or default allocation switch is introduced by this adoption.

### Connected domains, bounded work and diagnostics

`ScalarIntegralDomain` conservatively checks the entire observed interval rather than only testing reciprocal/logarithmic source values at sampled points. Outward bounds reject intervals containing denominator zero, forbidden fractional-power domains, or nonfinite intermediate ranges. Conservative rejection of valid but unproved forms is explicitly documented (`regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScalarIntegralDomain.java:7,17,35,42,62,73`). The production test includes a hidden pole between observations and a valid negative reciprocal branch (`LogIntegralEquationCandidatesTest.java:83`).

The provider caps rows, structures, retained proposals, preprocessing, primitive visits, predictor-node evaluations and linear-algebra reservations; outer candidate/evaluation allowances further reduce the relevant inner limits. It checks interruption before work and at charged operations, propagates primitive cancellation explicitly, and retains completed candidates when a later cap stops the search (`LogIntegralEquationCandidates.java:38,142,150,235,291,337,375,411`). Its documentation separates inner generation costs from outer fitting costs and does not mislabel QR reservations as measured floating-point operations. Cap, zero-work, cancellation, partial-result, immutability and portable replay coverage is present (`LogIntegralEquationCandidatesTest.java:112,120,141,157,169,184`).

### Exact reference parity

Directly comparing `ScalarIntegralSearch.java` with `LogIntegralEquationCandidates.java` shows a specialization of `LOGARITHMIC_INTEGRAL` with order one. The deleted paths are direct/weak modes, second-order freedoms and their unused settings/diagnostic fields. The retained path preserves source grammar, seed prefix, pair enumeration, primitive arithmetic, QR columns, graph/law construction, score arithmetic, shape deduplication, ordering and every work charge. The provider ID is preserved. The reference does not delegate to the production provider.

`LogIntegralPrototypeEquivalenceTest.java:73` compares ordered candidate counts, exact portable trees (including literal coefficient encodings), expression text, both error doubles without tolerance, and the complete diagnostics record after restoring the fixed mode/order/zero-weak-row fields. Eleven independent fixtures plus individual limits, disabled controls, outer budgets, invalid input and interruption cover successful and stopped paths (`:22,27,101`). The third test checks both study log arms use the product implementation and that the reference helper retains identical proposal/work-detail serialization (`:58`). `CalculusStudyArms.java:84,89,96` limits the reference-record conversion to research reporting.

### Production/research separation

The production API contains neither arbitrary derivative modes nor general direct/weak integral modes. Their implementations/tests and study helpers are under `docs/research/validated-strategies/src/test/java`. The `calculus-research` profile adds that path only to test compilation and applies `-Xlint:all -Werror` in its strict execution; it adds no dependency/plugin version and no main source root (`regelsuche-discovery-sdk/pom.xml:60`). Ordinary math strict globs include the new core classes/tests, and SDK strict includes cover the facade and four SDK tests (`regelsuche-math-algorithms/pom.xml:72,87,118,135`; SDK POM `:31,37,53,55`).

The actual Maven packaging receipt reports **11 product JARs, 4,504 classes and zero research implementations**, with both adopted public core classes present in the math JAR. I also read the artifact verifier: it obtains JARs from the real Maven log, compares every class entry with ordinary `target/classes`, and checks all four research class families including nested classes. This supports artifact isolation rather than merely source-path intent (`docs/research/validated-strategies/qualification/maven-production-artifacts.json:1`; `/workspace/scratch/d2add24f6e2d-recovery/artifact-qualification/verify-maven-artifacts.py:20`).

## Scoped derivative correction verdicts

The following paths are under `docs/research/validated-strategies/src/test/java/de/regelsuche/math/algorithms/scientific/`.

| Requested old finding | Verdict | Current implementation and evidence |
| --- | --- | --- |
| Global scaling erased tiny local differences on the 601-row graph `x[i]=2^(i-300)`, `y[i]=x[i]^2`. | **ADDRESSED** | `LocalPolynomialDerivatives.java:116` loads each bounded window and obtains its own response scale. `:148` centers before scaling, uses a finite overflow fallback, and rejects a nonzero difference rounded to zero. `LocalPolynomialDerivativesTest.java:68` checks every row for both derivative orders with relative tolerance `1e-8`, and the original 601-fit/5,409-sample/27,045-cell ledgers. `:102` requires structured failure for a locally unrepresentable difference. All six estimator tests passed in the fresh research log, line 436. |
| Intermediate derivative restoration overflowed even when the final derivative was representable. | **ADDRESSED** | `LocalPolynomialDerivatives.java:168` separates binary mantissas/exponents and restores the combined final scale with `Math.scalb`; nonfinite/nonzero-underflow results become numerical failures. `LocalPolynomialDerivativesTest.java:89` covers nine points with `x=1e160*u`, `y=1.7e308*u^2` and checks the finite second derivative `3.4e-12` at every row. This regression is part of the six passing fresh estimator tests. |
| `estimate(...)` introduced a 43/31 complexity hotspot. | **ADDRESSED** | `LocalPolynomialDerivatives.java:47` now orchestrates meaningful graph preparation, local design, normalization, fitting and restoration helpers with one invocation-local ledger. The fresh native manifest includes this exact research file and its hash matches the reviewed bytes. The unchanged native reporter reports `PASSED`, 17 existing hotspots, zero violations and zero active exceptions (`docs/research/validated-strategies/qualification/hotspot-report/complexity-hotspot-report.json:2,415,443`). No threshold or exception change is used to discharge the finding. |
| Cancellation returned by the final primitive could be counted as unsupported and lost at loop completion. | **ADDRESSED** | `DerivativeEquationCandidates.java:158` records actual visits, then `:160` immediately returns provider `CANCELLED` before the unsupported branch at `:163`. It preserves already-valid partial proposals and does not depend on another loop iteration. This correction was verified directly in control flow. The four provider tests pass in fresh research qualification (line 432), but there is no deterministic regression that injects cancellation specifically inside the final primitive; the report does not claim that such a test exists. |

The old review also noted pre-existing deprecation output. **NOT ADDRESSED, intentionally outside this task:** the fresh ordinary compilation still records informational deprecation notes, including `KnuthBendixCompletionService` (`production-qualification.log:229`). Strict compilation of the changed scope passed. Neither this review nor the qualification should be described as a completely noise-free full build.

## Findings by severity

### Critical

None found in the scoped adoption or four requested corrections.

### Important

None found in the scoped adoption or four requested corrections.

### Minor

No new actionable finding. The explicitly documented limitations—binary64 arithmetic, conservative domain rejection, unconstrained original-graph refitting, and source-level rather than injected-test verification of the final-primitive cancellation branch—do not invalidate this bounded adoption.

## Qualification relied upon

| Evidence | Observed result and precise pointer |
| --- | --- |
| Fresh ordinary production qualification | 52 math tests plus 6 SDK tests = **58**, zero failures/errors/skips; `production-qualification.log:255–271,465–472,490`. Includes 15 log-provider tests, 7 primitive tests, 2 shared series-contract tests and all 4 SDK tests. |
| Fresh optional research qualification | **32**, zero failures/errors/skips; `research-qualification.log:432–444,462`. Includes all 6 fixed-estimator tests, 4 derivative-provider tests and 3 exact extraction-parity tests. Strict research compilation is shown at `:420–422`. |
| Native method hotspot subcheck | **PASSED**, 17 hotspots, zero violations/exceptions; committed hotspot report and source manifest, with the reviewed estimator included. This is the native method subcheck, not the full AI-Knowledge/Gradle lifecycle or hosted CI. |
| Ordinary Maven product artifacts | **PASSED**, 11 JARs / 4,504 classes / zero research implementations; committed Maven artifact receipt. Packaging skipped already-qualified tests. The recorded first offline attempt lacked the declared JAR plugin; the successful ordinary package resolved the unchanged dependency online. No dependency change or publication is implied. |

**Final task disposition: approved; no scoped blockers.**
