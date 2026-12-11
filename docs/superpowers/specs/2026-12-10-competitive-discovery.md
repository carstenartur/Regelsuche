# Competitive scientific discovery

## User goal

Implement the recommendations accepted on 2026-12-10: general recursive scientific formula search with one candidate/fitting contract, noise-aware dynamics, systems of exact relations and algebraic modular sequences, reusable learned formula fragments and search procedures, optional proposals through a user-configured OpenAI-compatible endpoint, and stronger mathematical checks in the scientific pipeline. The goal is reusable capabilities with honest comparative evidence, not benchmark-specific solutions or an unmeasured claim of superiority.

## Binding constraints

- Java 25; Maven 3.9.9+ from the 3.x line; all qualification runnable locally through Maven.
- Mathematical algorithms live in `regelsuche-math-algorithms`; orchestration in Discovery; public access through the existing SDK. Do not duplicate mathematics in adapters.
- Existing default profiles and public constructors remain compatible. New search capabilities are explicit options until independent evidence justifies changing defaults.
- Candidate generation, parameter fitting and learned control receive fitting data only. Selection holdouts and external evaluation data must not enter proposal or memory updates.
- Use general typed expressions and mathematical contracts, never benchmark names, known task identifiers or target formula strings as routing rules.
- Bound work, expression size, memory, numerical iterations and external proposals. Report exhaustion and numerical failures rather than manufacturing successful results.
- No dependency downloads or remote model calls by default. Reuse the qualified Java/Maven toolchain and local dependency cache. Network proposal providers are opt-in and accept a caller-supplied endpoint and authentication without recording secrets.
- Preserve existing numerical and exact semantics. Distinguish finite-data agreement, supported prediction and proof under explicit assumptions.
- Strict compiler warnings apply to production and tests. Update the strategy index, source references and reproducible evidence in each relevant change.
- Never modify unrelated branches, active worktrees, repository protection or other open PRs as part of this implementation.

## Deliverables

1. A fitting-only candidate-provider contract, bounded recursive mutation/recombination over portable formula trees, shared nonlinear refinement with separable outer coefficients, diversity-preserving archives and SDK opt-in.
2. Errors-in-variables covariance-aware weak dynamics, spectral test functions, sparse source selection, trajectory rollout validation and a reusable multiple-shooting/state-space fitting path. Compare each component independently and combined.
3. Multiple exact polynomial relations with adaptive bounded monomial search and unique joint continuation; algebraic generating-series modular evaluation/automaton construction with prerequisites, work bounds and reconstruction limits explicit.
4. An archive that extracts parameterized formula fragments across prior independent tasks, proposes them on new tasks, records training-only search action utility and supports deterministic control plus an optional OpenAI-compatible proposal provider.
5. Candidate mathematical checks reusing existing positivity/constraint algorithms where applicable, plus public SDK examples and reproducible matched-budget ablations. Existing exact operator optimizers are reused where applicable; no full asymptotic SAT/LP/FFT port is promised.

## Acceptance

Each capability needs real production code, a public consumer path, meaningful positive and adverse tests, and an independently reviewable commit. Frozen synthetic transfer/control panels establish mechanism, not official leaderboard rank. Public competition reruns, when feasible from cached data, report every task and both wins and regressions. All new experimental choices remain opt-in.
