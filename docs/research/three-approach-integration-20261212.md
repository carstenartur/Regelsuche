# HybridSR, SCoPe and inverse dynamics: implementation audit

## Delivery update: 12 December 2026

The research and SDK work was integrated into `main` by
[#1685](https://github.com/carstenartur/Regelsuche/pull/1685) at
19:03:58 UTC, producing commit
[`64850fc5`](https://github.com/carstenartur/Regelsuche/commit/64850fc511e3b611bb6ffa081d3682f42d327e08).
The complete [PR qualification](https://github.com/carstenartur/Regelsuche/actions/runs/49003753193)
passed before the merge. The individual heads #1682–#1684 were incorporated
and closed; they are not outstanding deliveries.

The later combined context check measured 1,225,985 weighted units, an increase
of 14,540 over the independently qualified and merged `31094538` baseline
(1,211,445), within the unchanged 15,000 allowance. All 17 hotspots passed.
The earlier failed check and draft-publication descriptions below remain
historical records of their named source revisions. The
[qualification history](three-approach-qualification-20261212/README.md)
distinguishes those stages from the completed PR integration. Post-merge CI,
release publication and external benchmark acceptance are separate operations.

## Scope and evidence

The audit starts from the combined discovery implementation at
`fd37516cc582c3e89b8ca519ba023bf8f1d61333`, including the pending provider-aware
validation and unified SDK configuration. Those existing changes are not
counted again as improvements from this audit. The original source/SDK baseline
passed 32 focused Maven tests in six suites on Java 25 before these extensions.

The three papers motivate different operations. Numerical formula discovery
produces empirical hypotheses; the exact invariant workflow requires an
explicit rational polynomial field; inverse design constructs controls for an
explicit model and validates a trajectory. No implicit conversion turns a
sampled fit into an exact law, or a continuous invariant into a valid Java
program rewrite.

## Missing steps assessed

| Approach | Identified gap | Implemented operation | Acceptance boundary |
| --- | --- | --- | --- |
| HybridSR | Later providers could not reuse earlier providers' fitted formulas | Explicit `INTERACTIVE` allocation, bounded size/error archive, immutable fitting-only snapshots | No holdout feedback; each stage executes once and actual charges share one invocation ledger |
| HybridSR | Unused fair reservations remained unavailable | Divide actual remaining candidate, fitting and generation allowances over the remaining stages | Old `FAIR` and `SEQUENTIAL` behavior stays explicit; this is not an adaptive LLM orchestrator |
| HybridSR | Sparse dictionaries did not grow from their own useful fitted terms | Bounded dynamic sparse provider using the existing portable formula representation and pivoted QR | Separate generation accounting; common refitting and unchanged validation choose the final predictor |
| HybridSR | Correlation alone missed useful correlated supports | Bounded QR marginal search and support beam | Every trial reserves algebra work; the provider remains optional and does not change validation selection |
| SCoPe | Polynomial-only first integrals missed logarithmic conservation laws | Exact polynomial-plus-log nullspace synthesis and factored rational products | Independently cleared derivative identity, nonconstant result and explicit nonzero-factor domain |
| SCoPe | A small coefficient grid omitted valid cofactors | Full-rank spectral interpolation over the complete shifted Newton support | Rational coefficients, verified rational singularities and declared degree; deficient rank is inconclusive |
| SCoPe | Callers had to supply singularities even for elementary rational fields | Exact rational singularity discovery for separated quadratics and bilinear fields | Substitution into both original components; unsupported or nonisolated cases remain explicit |
| Inverse dynamics | Independent knot choices could not satisfy slew limits jointly | Generic coupled affine schedule projection with box, equality and rate constraints | Original-unit feasibility and numerical primal/dual stopping; nonconvergence does not prove infeasibility |
| Inverse dynamics | Local projections propagated corrections too slowly on long schedules | Whole-chain PAVA projections and bounded active-face proposals using the existing QR implementation | The unchanged primal/dual checks decide acceptance; resource exhaustion remains visible |
| Inverse dynamics | Independently supplied target derivatives could disagree | Portable formula adapter to the existing symbolic differentiator | Supported smooth interval and bounded preparation; derivatives describe the analytic model, not measurement noise |
| Inverse dynamics | A sparse validation grid could miss between-point errors | Explicit bounded refinement of the validation grid and integrator step | Original work limits remain; denser numerical evidence is not a continuous error certificate |
| Shared reuse | A native polynomial winner hid its known formula behind an opaque callback | Typed Horner evaluator with shared coordinate and preserved arithmetic | Exact original operation order; arbitrary callbacks remain opaque |

## Architecture and composition

Mathematics remains in `regelsuche-math-algorithms`. Workflow composition,
canonical requests and retained evidence live in `regelsuche-discovery`.
`regelsuche-discovery-sdk` supplies thin entry points and host-selected domain
providers; CLI and API use the same operations. The central facade exposes
`differentiateEquation`, `analyzeDarboux` and `designAndValidateOscillator`.

`ResearchWorkflowCompositionTest` exercises an actual numerical discovery,
law-archive round trip, derivative preparation, request transport, rate-bounded
inverse construction and independent forward rollout. Its separate exact case
replays a transported logarithmic integral through the independent verifier.
These are composition checks, not external benchmark submissions.

The first composition run exposed a real archive failure for the native
`least-squares-degree-2` winner: its optimized direct evaluator hid the portable
tree even though the same normalized Horner expression was already available.
`ScientificFormula.horner` now constructs the shared evaluator and syntax
together. It evaluates the coordinate once, copies the coefficient array and
preserves the original multiply/add order. Two focused controls cover 7,860
finite and nonfinite inputs across three degrees and five normalizations,
including signed zeros, overflow and opaque coordinates. No generic callback
is declared portable on trust.

For downstream projects the SDK is the reuse boundary. An offline acoustic
scale study can test the inverse mathematics without a hardware controller.
Photographer/Fresnel need calibrated dynamical actuator/observation models before the
same operation can design meaningful physical controls. Sandbox needs its
existing discrete transition and Java-semantics proof boundary before an
invariant can justify a rewrite. Taxonomy, Unfallatlas and Ratsatlas have no
validated direct use of this planar ODE machinery in this audit. Creating
parallel numerical implementations in those projects would not establish a
useful transfer. The [source-bound consumer audit](three-approach-consumer-audit-20261212.md)
records the inspected Audio Analyzer, Fresnel, Photographer, Sandbox and
Taxonomy revisions and corrects an earlier overstatement of Photographer's
SDK migration.

## Remaining research boundaries

HybridSR's full adaptive orchestrator, restart scheduling and per-task strategy
selection remain distinct experiments. The implemented interaction fixes the
missing exchange of candidates and recycling of unused allowances. It does not
establish that every provider combination is beneficial, nor that more search
beats the existing native search under equal elapsed time.

Full SCoPe face families and algebraic closure require a bounded exact
factorization/ideal pipeline over the needed coefficient domain. The existing
unbounded general ideal preparation must not be presented as a bounded complete
solver. Full-rank rational spectral closure and declared logarithmic synthesis
are explicitly narrower, independently checked capabilities.

The inverse model still needs known forcing and a declared second-order
oscillator relation. No result here establishes hardware stability, acoustic
feedback fidelity, continuous-time accuracy or robust performance for all
plant uncertainty. A numerical failure, insufficient budget and provable local
infeasibility remain different outcomes. A denser verification failure must
remain visible even after an earlier grid accepted the schedule.

## Primary sources and detailed qualification

- [Voigt et al., HybridSR, v1](https://arxiv.org/abs/2612.12051v1): shared archive,
  complementary strategies and orchestration. Regelsuche's implementations are
  bounded adaptations; the paper's recovery rates are not Regelsuche results.
- [Duarte et al., Prescribing the Cofactor, v1](https://arxiv.org/abs/2612.09890v1):
  Newton support, singularity spectra and exact closure. See
  [Darboux implementation and qualification](darboux-extensions-20261212/README.md).
- [Paul et al., inverse oscillator design, v1](https://arxiv.org/abs/2612.12898v1):
  inverse affine control relation and acoustic motivation.
- [Birgin and Raydan, robust Dykstra stopping](https://doi.org/10.1137/03060062X):
  why small iterate differences alone do not establish the projection optimum.
- [Interactive-provider qualification](hybridsr-interaction-20261212/README.md).

Fresh combined test and comparison results are recorded in the
[integration qualification](three-approach-qualification-20261212/README.md);
component evidence retains its original source bindings. The
[Horner confirmation](hybridsr-horner-confirmation-20261212/README.md) preserves
the additional 516-search regression check.

## Measured outcomes

### HybridSR: useful provider machinery, no selected-model gain established

The first frozen comparison contains 252 searches across nine families, two
seeds, two noise levels and seven arms. The existing native baseline and all
six extensions select 10/18 numerically exact clean models and 14/36 models
below the fixed external 1% NMSE threshold. The 72-row stage diagnosis locates
the remaining limitation before retention: growth creates more proposals, but
does not provide an additional successful selected formula.

The separately frozen 192-search support comparison improves the provider's
candidate set. Across 48 configurations the beam improves its best provider
error in 24, ties in 15 and worsens in nine. Selected overall models retain the
same 20/48 exact and 28/48 threshold successes in every arm. Marginal QR is
cheaper than the larger beam at the measured success thresholds. These panels
support an optional strategy, not a new default or a competition-rank claim.

The additional source-bound Horner confirmation repeats all 252 + 72 + 192
searches after exposing portable native polynomial seeds. Every selected
formula and selected NMSE is unchanged. Intermediate work changes, and two
beam configurations have worse best-provider error. The original measurements
and the confirmation are distinct records; this is a regression check on
previously used cases, not a new independent generalization sample.

### SCoPe-inspired exact operations: newly representable and checked results

For `x' = x - x*y`, `y' = x*y - y`, polynomial-only synthesis through degree
three found no integral. The new polynomial-plus-log workflow obtains
`x + y - log(abs(x)) - log(abs(y))`. A separate exact verifier clears the
derivative identity on the declared nonzero-factor domain.

For rational logistic rates `3/7` and `5/11`, the old integer cofactor grid
finds no linear factors. The new rational spectral route finds four verified
linear factors with rank three. Automatic singularity discovery supplies all
four rational points and completes the same case in 11,977 declared work
units. The final method decomposition repeats that result byte for byte.
Another exact example obtains the factored rational integral `x^2 / y` for
`x' = x`, `y' = 2*y`. These are bounded new capabilities, not a complete
implementation of every SCoPe closure family.

### Inverse dynamics: six additional schedules satisfy the rate requirement

On eight analytic pairs fixed before the final active-face implementation,
the new coupled solver satisfies both the specified rate constraints and the
independent trajectory threshold in **6/8**, compared with **0/8** for
independent knot construction. The baseline tracks all eight accurately but
violates the new actuator-rate requirement. Two coupled attempts still exhaust
their unchanged four-million-unit construction budgets.

The six successful refined RMS values lie between `8.1690e-7` and `2.9322e-6`,
below the unchanged `1e-4` threshold. Construction is substantially more
expensive; heterogeneous work counts are not a CPU-speed ratio. Raw noisy
second differences remain negative at both tested noise levels, 5% forcing
mismatch remains outside the nominal accuracy thresholds, and the variable
acoustic-scale case still exhausts its budget. All 74 comparison rows and 19
separate feasible-plan witnesses are retained and independently replayed.

## Historical integration qualification and initial delivery boundary

The broad local Java 25 Maven run at `eb030f19` covers 189 suites: 808 reported
tests, **764 executed successfully**, 44 explicitly conditional research tests
skipped, zero failures and zero errors. It covers the scientific mathematics,
discovery and SDK paths, including the actual selected-law composition. The
later singularity-method decomposition has its own focused, source-bound
21-test replay. The final build-contract, Darboux and actual composition
preflight at `c20a8c64` then passes 306 executed tests in 60 suites, with one
expected later-stage image-report skip and zero failures/errors. Two initial
environment-only failures and their repairs remain retained. The full hosted
product, Docker and Git-free authorities are
separate gates and are not represented by these local tests.

Fresh unchanged native verification at `c887e4fe` passes artifact/semantic
coverage and the hotspot policy with **zero hotspot violations**. The context
trend still fails: 1,221,605 units versus 1,197,815 at the accepted `e7e4c929`
reference, an increase of 23,790 against the unchanged allowance of 15,000.
No policy, threshold or baseline has been relaxed. The pending predecessor
PR #1681 is not an accepted reference merely because this work depends on it.

The changes are published as four reviewable drafts: [interactive/sparse search
#1682](https://github.com/carstenartur/Regelsuche/pull/1682), [exact Darboux
analysis #1683](https://github.com/carstenartur/Regelsuche/pull/1683), [coupled
inverse schedules #1684](https://github.com/carstenartur/Regelsuche/pull/1684)
and [central SDK composition #1685](https://github.com/carstenartur/Regelsuche/pull/1685).
Automatic approval review initially blocked publication; the user then gave
explicit authorization. Authenticated API transport preserves the initially
published source trees byte for byte while assigning new commit metadata.
The qualification directory retains the identity mapping and original Git
histories. Full CI qualification and merge readiness remain outstanding.
