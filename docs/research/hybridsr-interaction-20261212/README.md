# Fitting-only interaction between equation providers

## Mechanism and scope

The optional `EquationCandidateBudget.Allocation.INTERACTIVE` executes each
provider once in caller order. After every provider, portable formulas fitted
on the fitting rows enter an invocation-local archive. Subsequent providers
receive this archive through the existing immutable candidate context. No
validation labels or validation scores enter the archive or scheduling.

For the newly fitted candidates, the archive retains up to three distinct
expression trees per operation count. The size/error front comes first, then
the remaining alternatives. If the front exceeds the archive capacity, evenly
spaced points preserve the smallest and lowest-error endpoints; a one-slot
archive keeps the lowest-error endpoint. Native and recursive fitting-only seeds fill the
remaining slots without an invented comparable score. The archive is capped
at twice the configured population, at most 256 trees. Distinct syntax is not
a proof of distinct mathematical meaning. Both original downstream holdouts
still decide acceptance.

At each stage, candidate, fitting-node and instrumented generation allowances
are the ceiling of actual remaining work divided by the remaining stages.
Unused work can therefore reach later stages, while every actual debit reaches
one shared global ledger. A locally exhausted grant cannot exhaust a later
stage's grant. The allocation does not restart providers or estimate their
future benefit. It is an ordered interacting pipeline, not an adaptive LLM
orchestrator or a CPU-time sandbox. Legacy callbacks remain cooperatively
bounded and explicitly unmetered in the generation ledger.

Existing `SEQUENTIAL` and `FAIR` behavior remains available. In particular,
`FAIR` keeps its fixed reservations and does not share results between ordinary
providers before their final output collection. The new policy is opt-in.

The mathematical idea of sharing an equation archive is credited to Voigt,
Wenig, Habeck and Giesen, *HybridSR: Efficiently Guiding Search-based Symbolic
Regression*, [arXiv:2612.12051v1, sections 3.1–3.2](https://arxiv.org/abs/2612.12051v1).
The finite archive, ledger policy and Java contracts are this implementation.

## Verification

The original Maven output is retained byte-for-byte in [tests.log.gz](tests.log.gz).
[The log manifest](tests.log.manifest.json) records original and compressed
SHA256 values, sizes and the original Git blob. `gzip -dc tests.log.gz`
reproduces the complete original text, including Maven INFO-line whitespace.

On 12 December 2026, 23 Maven tests in `InteractiveProviderPipelineTest`,
`FairProviderBudgetTest` and `EquationCandidatePipelineTest` passed without
failures, errors or skips under Java 25 with the existing strict main/test
compiler gates. Six new controls verify actual provider handoff, immutable
contexts, transfer of all three unused allowances, global debits, reservation
mode separation, holdout independence, callback failure and cancellation.
The original FAIR and SEQUENTIAL regression suites pass unchanged.

A subsequent review added a seventh archive control: an eight-point Pareto
front reduced to three slots preserves both endpoints and a deterministic
interior point, one slot retains the lowest error, and zero/negative limits
are checked. This control passed with the six original interaction tests in
the subsequent combined core run.

These are contract checks. They do not establish an external recovery or speed
gain. A paired development panel must retain adverse transfer and search order
effects before drawing a quality conclusion.

```sh
mvn -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=InteractiveProviderPipelineTest,FairProviderBudgetTest,EquationCandidatePipelineTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```
