# Prepared thematic pull requests

These prepared descriptions were published after explicit authorization as draft PRs [#1682](https://github.com/carstenartur/Regelsuche/pull/1682), [#1683](https://github.com/carstenartur/Regelsuche/pull/1683), [#1684](https://github.com/carstenartur/Regelsuche/pull/1684) and [#1685](https://github.com/carstenartur/Regelsuche/pull/1685). Source identity and the final follow-up are recorded in the publication receipt.

## 1. Add bounded interactive and dynamic sparse equation search

Head: `feat/hybridsr-research-stack-20261212`

Base: `feat/stable-symbolic-dynamics-20261212`

Status: published draft [#1682](https://github.com/carstenartur/Regelsuche/pull/1682)

## Problem and behavior
Later equation providers could not reuse earlier fitted formulas, and unused fair-stage allowances were stranded. Add explicit INTERACTIVE allocation, an immutable fitting-only formula archive, actual-remaining-budget recycling and a bounded dynamic sparse provider. Optional QR marginal selection and a small support beam evaluate correlated supports using the existing QR implementation. Mathematical work stays in the shared core; the typed portfolio and CLI expose the same configuration.

## Evidence and limits
The frozen 252-search comparison and 192-search support comparison do not improve the selected overall models over the strong native baseline. The beam improves best-provider error in 24 of 48 configurations, ties in 15 and worsens in nine. Selected recovery and threshold coverage remain unchanged. The new strategy stays opt-in; holdout data never steer its archive or support search. All original negative rows, protocols and budgets are retained.

47 focused tests in nine suites pass with strict Java 25 compilation. An independent review checks fitting-only information, both work ledgers and all 512 legal canonical configuration round trips. Evidence: docs/research/hybridsr-interaction-20261212/, dynamic-sparse-20261212/ and dynamic-sparse-beam-20261212/.

## Integration status
First of four thematic drafts, based on the pending #1681 branch. The final stack contains the shared SDK composition and broader qualification. The unchanged combined context-trend gate is not green; no thresholds or baseline were changed. This PR claims neither full hosted qualification nor a new competition result.

## 2. Add verified Darboux integrals and rational spectral closure

Head: `feat/scope-research-stack-20261212`

Base: `feat/hybridsr-research-stack-20261212`

Status: published draft [#1683](https://github.com/carstenartur/Regelsuche/pull/1683)

## Problem and behavior
Polynomial-only integral synthesis and small cofactor grids miss valid logarithmic/rational conservation laws and fractional cofactors. Add bounded exact polynomial-plus-log synthesis, rational products, an independent cleared-derivative verifier, full-rank rational spectral interpolation and automatic singularity discovery for declared elementary field classes. Canonical analysis requests, retained evidence, CLI/catalog support and thin SDK methods use the same mathematics.

## Demonstrated capability
The predator-prey field now yields x+y-log|x|-log|y| with an independent exact identity check. Rational logistic rates 3/7 and 5/11 yield four verified linear factors; automatic rational singularity discovery supplies four points and completes in 11,977 work units. Rank-deficient, unsupported and nonisolated cases remain explicit. This is not a claim of complete SCoPe algebraic closure.

The initial extension passed 54 tests in eight suites. Subsequent targeted checks cover evidence-budget overflow and the final singularity decomposition. The latter passes 21 tests and reproduces the four-point result byte for byte. The independent evidence verifier rejects overflowed or over-budget nested counts. No quality limit was weakened.

Evidence: docs/research/darboux-extensions-20261212/ and docs/discovery/darboux-analysis.md.

## Integration status
Second thematic draft, stacked on the interactive-search PR while retaining original feature ancestry. Full hosted qualification and the combined unchanged context-trend gate remain outstanding. No merge or release readiness is asserted.

## 3. Design coupled inverse schedules with checked rate constraints

Head: `feat/inverse-research-stack-20261212`

Base: `feat/scope-research-stack-20261212`

Status: published draft [#1684](https://github.com/carstenartur/Regelsuche/pull/1684)

## Problem and behavior
Independent control choices at successive knots can track a target while violating physical rate limits. Add a reusable coupled box/affine/rate projection, whole-chain PAVA and bounded active-face proposals using the existing QR core. Original-unit primal and numerical-duality checks still decide acceptance. A shared portable-formula derivative adapter supplies consistent analytic targets, while versioned requests bind rate limits and bounded forward-grid refinement.

## Measured result and cost
On eight analytic pairs frozen before the final active-face implementation, coupled design satisfies both the declared rates and independent accuracy threshold in 6/8, versus 0/8 for independent-knot construction. The baseline tracks all eight accurately but violates the new rate requirement. Two coupled cases exhaust unchanged budgets. Construction costs increase substantially; heterogeneous work counts are not CPU ratios.

The original negative stages remain. Raw noisy differences fail at both tested noise levels, 5% forcing mismatch misses nominal thresholds, and the variable acoustic-scale pilot still reaches RESOURCE_LIMIT. No robust-feedback or hardware claim follows.

44 focused tests in seven suites and four separate study tests pass. A fresh replay matches all non-timing fields in 74 comparison rows and 19 feasible-plan witnesses. Tests include 24 independently enumerated small QPs, 80 PAVA KKT checks and the actual 65-knot SDK catalog path. Independent SLSQP review is retained with the final integration evidence.

Evidence: docs/research/inverse-slew-20261212/ and docs/research/inverse-control-design/PLATFORM.md.

## Integration status
Third thematic draft. The unchanged combined context-trend gate and full hosted qualification remain outstanding. Limits and policies are unchanged; resource exhaustion is not relabelled infeasibility.

## 4. Connect selected laws to exact analysis and inverse design through the SDK

Head: `feat/research-sdk-integration-stack-20261212`

Base: `feat/inverse-research-stack-20261212`

Status: published draft [#1685](https://github.com/carstenartur/Regelsuche/pull/1685)

## Problem and behavior
A selected native polynomial exposed an opaque optimized callback, so its known formula could not be archived and symbolically differentiated. Add a typed Horner constructor that preserves coordinate sharing and the original multiply/add order while exposing portable syntax. Arbitrary callbacks remain opaque. Thin central SDK delegates connect discovery, exact Darboux analysis, consistent derivatives and inverse design.

The composition test uses the actual selected law, archive round trip, derivative preparation, request transport, coupled inverse construction and independent forward rollout. Separate transported exact evidence is independently replayed. Two Horner controls cover 7,860 finite/nonfinite inputs with unchanged arithmetic behavior.

## Qualification
The broad affected scientific/discovery/SDK Maven run reports 808 tests in 189 suites: 764 executed successfully, 44 conditional research tests skipped, zero failures/errors. The source-bound 516-search Horner confirmation preserves every selected formula and NMSE while retaining changes to intermediate work and two worse provider errors.

Fresh unchanged native checks pass artifact/semantic coverage and the hotspot policy with zero violations. The context trend fails: 1,221,605 versus accepted 1,197,815, increase 23,790 against allowance 15,000. The pending #1681 is not treated as an accepted baseline. Full hosted qualification is not replaced by local tests.

## Project transfer and review
The audit records exact inspected revisions of Audio Analyzer, Fresnel, Photographer, Sandbox and Taxonomy. Existing measurement planning and Java-semantics proof paths are distinguished from the new dynamical capabilities. Photographer's earlier migration claim is corrected. No unvalidated hardware consumer is invented.

Evidence: docs/research/three-approach-integration-20261212.md and docs/research/three-approach-qualification-20261212/. The final build-contract, Darboux and composition preflight also passes: 307 tests, 306 executed successfully, one expected later-stage image-report skip, zero failures/errors. Both initially failed environment setups and their repairs are retained. This fourth draft contains the complete reviewed stack; no release or external benchmark submission is included.
