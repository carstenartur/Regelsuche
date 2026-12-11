# Independent final whole-branch review — validated scientific strategies

## Assessment

**Ready: YES for technical publication as the proposed separate, stacked PRs.**

**Specification compliance: PASS. Code and evidence quality: APPROVED. No Critical, Important, or Minor finding requires a change in the reviewed implementation.**

This verdict covers the frozen integration package and transfer follow-up identified below. It also covers the inspected FAIR and production-calculus publication assemblies to the extent that their executable sources are identical to the qualified integration sources. It is not a statement that hosted CI, branch protections, remote PR review, or merges have completed. Those remain the ordinary publication gates; none should be bypassed or inferred from this local review.

Carsten's request to check discussed suggestions and adopt those with demonstrated utility is handled appropriately. The implementation adopts useful bounded primitives and two explicit options, preserves negative experiments, and leaves defaults and the production selector unchanged. The coverage matrix identifies the remaining full-method and resource gaps instead of counting an available interface as a completed competitor implementation.

## Scope and review method

I read the supplied final review package first, then the plan, specification, ledger and earlier scoped adoption review. I reviewed the implementation independently in three passes: contracts and mathematical/software correctness; experiment design and the conclusions drawn from its evidence; and qualification, recovery provenance and publication boundaries.

Reviewed identities:

| Package | Reviewed identity |
| --- | --- |
| Whole integration package | Base `e5b452111e1ed0d8057cc34e811ac760b6825235`, frozen head `fb3782a5a4e82a0e69ff6c59bfc2ea7789b84205` |
| Fresh qualification and calculus/FAIR execution source | `06d2e85387b64d3931f26bfa404f732ba954d0fa` |
| Separate transfer follow-up | Supplied `fragment-transfer-v3-vs-b4a3545.diff`, head `f6a70a3ceb24be844ef071a4f0a905b77124fa11`; reconstruction source `85627a13e3378e721143e763b5157950e2e8f56b` |
| FAIR publication assembly | Head `14235068914c985fefde1d470e942b632023f14d`, tree `1894c2b06a109dc4a196555a3bd6a03809cbbd0d` |
| Production-calculus publication assembly | Head `01fbffe360ecfd1da2d3398cc8aadd7e343d6d70`, tree `6755cb536c46bc84b412c69024b333baa93ebc25` |

The review read all changed production algorithms, their surrounding pipeline/context/fitter contracts, the research algorithms, study runners, analysis and restoration scripts, protocols, coverage/adoption decisions, qualification receipts and relevant test cases. The earlier task review was supporting evidence, not a substitute for inspecting the sources.

Read-only checks confirmed:

- All **28 changed Java files** occur in the native source manifest and match its SHA-256 values. There are no Java/POM changes between the execution source and frozen integration head.
- The calculus archive's **11 restored members** and qualification archive's **28 restored members** match their manifests; both encoded archive hashes also match.
- The complete portfolio archive verifies at the encoded, compressed, tar and all **25 member** levels. Its five historical non-time tables match their recorded historical hashes in both runs, using only the explicitly declared CRLF representation where applicable.
- The two A files each contain **420 rows**; the two B files each contain **120 rows**. No field outside time and the diagnostic text differs. All A diagnostic changes are exactly the documented **46 rejection-map ordering differences**; canonicalizing only those map entries retains every key/count and establishes equality. B has no diagnostic difference.
- The transfer files contain the expected **80 case/arm rows** each, and all **880 non-time fields** match. Calibration statistics also match. All signal errors, oracle errors and selected expressions are unchanged from the no-provider arm. The transfer protocol is byte-identical to the integration package's protocol, and the transfer follow-up changes no production source.
- The FAIR publication assembly's five Java files, including its study runner, and the production-calculus assembly's ten Java files are byte-identical to their qualified integration counterparts. The product POM's only addition at that stage is the strict SDK test include; the optional research profile is appropriately left to the research layer.

No suite, benchmark panel, compiler, artifact package or native gate was rerun. No implementation, policy, build output or Git metadata was changed. Only this review report was written.

## Strengths

### 1. Conditional adoption matches the measured benefit

The key comparison is against the already existing inverse-response path, not merely the standard profile. Panel B's combined path improves the two noisy exponential-cubic draws by approximately 41 and 343 times in the worse external NMSE, while explicitly retaining the unchanged **7/12 clean recoveries** and **1/12 selected noisy threshold hits**. Both improved noisy cases still miss `1e-3`. The report also preserves losses inherited from the existing outer-function option and the new option's additional cost (`docs/research/validated-strategies/RESULTS.md:179`, `:188`, `:197`, `:300`). This supports the narrow opt-in provider, not a default switch or a broad recovery claim.

FAIR likewise has a concrete mechanism benefit and a concrete counterexample. It changes clean recovery from 0/6 to 4/6 when useful proposals are starved, and from 6/6 to 4/6 in the favorable sequential order. The alternative selectors retain their losses, and the existing parsimonious rule's seven wins are correctly identified as repetitions of two datasets (`docs/research/validated-strategies/portfolio/README.md:116`, `:137`, `:205`). Keeping scheduling and selection defaults unchanged is justified.

Derivative, general direct-integral and weak-integral paths remain available for reproducing the research but do not enter ordinary artifacts. Increased oracle coverage is not presented as an increase in the selected output's accuracy (`docs/research/validated-strategies/COVERAGE.md:34`; `RESULTS.md:125`, `:209`). The reusable primitive has a separate, directly demonstrated mathematical purpose, so its adoption does not require inventing a discovery gain for every calculus arm (`RESULTS.md:537`).

### 2. Mathematical scope and failure contracts are explicit

`ScientificAntiderivatives` implements a deliberately bounded scalar rule set with correct first/second integration freedoms. The affine power rules, exceptional reciprocal powers, natural logarithm, negative reciprocal branch, elementary affine arguments and constant/linearity rules are consistent. The implementation preserves source restrictions where a power rule would otherwise erase them, validates portable input and output, rejects nonrepresentable coefficients, and exposes unsupported, invalid, limited and cancelled outcomes (`regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificAntiderivatives.java:35`, `:81`, `:105`, `:187`, `:211`, `:226`).

The contract properly limits identities to suitable connected intervals and binary64 coefficient arithmetic. A subsequent unconstrained common fit is explicitly described as a new empirical proposal, not a continuing differential certificate. The scalar domain helper checks a whole observed interval conservatively, including hidden denominator zeros and fractional-power restrictions (`regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScalarIntegralDomain.java:17`, `:35`, `:62`). Its conservative rejection of unproved valid expressions is documented rather than disguised as completeness.

The focused log provider obtains its proposals without differentiating measured responses. It checks scalar shape, distinct abscissae, finite span and a common nonzero response sign, fits the natural-log target, reconstructs the signed graph and returns bounded portable candidates to the existing original-value fitter (`regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LogIntegralEquationCandidates.java:176`, `:291`, `:315`). Separate counters and ceilings cover preprocessing, symbolic visits, graph evaluations and QR reservations. The documentation does not call those reservations measured FLOPs or pretend that the outer counter meters arbitrary callback work.

The research corrections are sound on inspection: local-window response scaling and explicit loss detection, exponent-safe derivative restoration, meaningful estimator helper boundaries, and cancellation propagation from the inner search and symbolic primitive (`docs/research/validated-strategies/src/test/java/de/regelsuche/math/algorithms/scientific/LocalPolynomialDerivatives.java:116`, `:148`, `:168`; `DerivativeEquationCandidates.java:149`, `:160`). The old findings are addressed, not parked. The first-order weak moment uses the stated piecewise-linear integration-by-parts identity; second-order research screening reuses the established weak position balance.

### 3. Shared-core architecture and compatibility remain coherent

Mathematical authority stays in the math module. The central SDK adds delegation/factories rather than a second implementation (`regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java:55`). The production provider is a specialization of the retained independent research reference, and the equivalence tests compare exact portable trees, coefficients, ordering, errors and full work diagnostics, including capped and stopped cases (`docs/research/validated-strategies/src/test/java/de/regelsuche/sdk/discovery/LogIntegralPrototypeEquivalenceTest.java:73`).

The common pipeline still creates fitting-only contexts and validates candidates afterward. The new single-series capability defaults to false for existing providers; explicit grouped use of a scalar provider is rejected before invocation (`regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationCandidateProvider.java:16`; `ScientificEquationSearch.java:217`). Snapshot validation and copies preserve the fit-data boundary. The log-provider and FAIR tests change both holdout label sets and check that generation/feedback remain unchanged.

FAIR reserves disjoint candidate and evaluation shares before execution, assigns integer remainders by stable identifiers and charges both the local and shared ledger. Local exhaustion does not exhaust another reservation. Invalid/duplicate attempts still consume their own slots; zero shares, callback failure and interruption have explicit behavior (`regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationCandidatePipeline.java:85`, `:101`, `:125`; `FormulaSearchWork.java:24`, `:47`, `:54`). The old nine-argument constructor and `standard()` remain sequential. The separate optional recursive stage and an explicit recursive provider keep their existing distinction. The documented FAIR `COMPLETED` status describes completion of reserved passes, not proof that every offered formula ran (`docs/research/validated-strategies/portfolio/README.md:79`).

The optional `calculus-research` profile adds only test sources. The actual Maven artifact receipt, supported by the archived package log and class inventories, reports **11 product JARs / 4,504 classes** with none of the four research implementations. This is stronger evidence than merely placing prototypes under a research directory (`regelsuche-discovery-sdk/pom.xml:60`; `docs/research/validated-strategies/qualification/maven-production-artifacts.json`).

### 4. Study and recovery evidence support the claims actually made

The runners keep source grammars and search settings independent of task identities and external labels. They use external labels only after discovery returns. Oracle scoring minimizes the worse external score of one retained candidate; it does not combine favorable scores from different candidates (`docs/research/validated-strategies/src/test/java/de/regelsuche/sdk/discovery/CalculusStrategyStudyTest.java:74`, `:129`). The selector experiment writes its internal-only choices before opening external scores (`docs/research/validated-strategies/portfolio/select.py:33`, `:71`). Shared nonfinite outcomes are not counted as wins (`docs/research/validated-strategies/analyse.py:26`).

Denominators, repeated datasets, controls, failed predictions, caps and negative outcomes are retained. The transfer follow-up freezes memory and preserves calibration as an additional cost; both replay and its negative signal result are auditable. It makes no claim that its reconstructed source is the lost original (in the separate transfer worktree: `regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificLearningStudyTest.java:40`; `docs/research/competitive-discovery/FRAGMENT_TRANSFER_V3_RECOVERED.md:133`, `:190`).

Recovery is described candidly: the missing B generator and transfer edits are reconstructions fixed before new measurements; repeated reconstructed runs are not new independent family evidence; lost timing rows remain lost. Original, normalized-representation and fresh-output hashes are distinguished. The standard-library restorers validate archive boundaries, members, sizes and hashes before writing and refuse to overwrite a destination (`docs/research/validated-strategies/calculus-results/restore_raw.py:43`, `:67`, `:101`).

Fresh logs substantiate **58 production tests and 32 research tests**, with no failures/errors/skips. The report accurately scopes the native result to the original hotspot subcheck, with **17 hotspots, zero violations and zero active exceptions**, rather than inflating it into a full lifecycle or hosted-CI success (`docs/research/validated-strategies/qualification/README.md:36`; `qualification-receipt.json`).

## Issues by severity

| Severity | Finding | Required fix |
| --- | --- | --- |
| Critical | None found. | None. |
| Important | None found. | None. |
| Minor | None found that warrants a requested change. | None. |

There are no deferred or parked review findings. The limited scope and pending publication gates below are assessment boundaries, not hidden findings.

## Declined to judge

- **Complete competitor reproduction or a new competitive ranking.** The branch contains bounded components and synthetic studies. It does not contain executed full MOSAIC-SR/GenSR/ReGAL/Weak-SINDy or other external workflows, their frozen model/training artifacts, or a common resource-normalized comparison. The coverage matrix explicitly records this absence.
- **Current literature, remote sibling-PR release/merge state or the full implementation quality of sibling projects.** The source coverage matrix attributes these claims to dated repository audits and separately identified branches/PRs. The present package is not a new web audit or a review of every referenced project, including the underlying learning PR #1632.
- **Identity with lost historical B/transfer source and raw files, or recovery of original timing rows.** Those bytes are unavailable. I judged the preserved protocols, disclosed reconstruction and current replay, not an impossible historical identity claim.
- **Universal accuracy, default superiority, statistical significance or portable latency.** Two sample seeds per family and replay of the same panel do not establish these. The observed selection losses and timing variability are preserved, and no such general claim is needed for the limited options.
- **A general CAS, multivariate integration, arbitrary trajectory/ODE inference or a post-refit differential certificate.** These lie outside the explicit scalar and empirical-fit contracts. Likewise, FAIR is not a callback/process/time sandbox and does not promise order-invariant discoveries for stateful providers.
- **A correction to the pre-existing absolute-control selection failure or other baseline selection behavior.** The shared failure is exposed in every A arm and no new regression is attributed to the adopted code. Changing the general selector would require separate evidence and is explicitly not adopted here.
- **Full repository CI/lifecycle success.** The supplied evidence proves the targeted tests, real Maven package boundary and native hotspot subcheck. It does not prove a full Gradle/AI-knowledge lifecycle or hosted CI; the reports explicitly preserve that distinction.
- **Final remote commit identities, PR creation/protection status and merge readiness after any later changes.** I inspected the frozen integration and the two named local publication assemblies. Remote publication receipts, the final research-layer assembly and any later documentation/status edits must be checked against their actual outcomes. The intended exact-source split is coherent and introduces no technical blocker in the assemblies inspected here.

## Final disposition

**Approved. Technically ready for the proposed reviewable publication, with normal hosted checks and repository protections still to be satisfied.** No additional code fix or repeat of the already qualified study panels is required by this review. A later source change would need its own impact assessment; documentation may update review, PR and CI status only when the corresponding outcome actually exists.
