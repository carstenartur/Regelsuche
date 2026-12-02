# Cross-domain exact certificates

## Goal

Turn the practically reusable ideas from the openai/math discussion into
general, source-bound Regelsuche methods: reaction-network realization,
finite multi-marginal transport, information comparisons, and finite spectral
gap certificates. Expose them through the optimization SDK and reproducible
Java 25 examples. Reuse the existing operator-repair and noncommutative
engines rather than add equivalent implementations.

## Contracts

- Use `ExactRational`, `IterationLimits` and `CertificateWork`; no new runtime
  dependency and no floating-point authorization of a mathematical claim.
- Evidence is immutable and checked against the caller's original source by
  a separate verifier. A modified source, witness, margin, or channel must
  not inherit an earlier verification.
- Budget, cancellation, time and bit limits yield an unavailable result, not
  a theorem of impossibility. Nested searches/checks share the remaining
  work, time and retained-cell budget.
- Search produces candidates; independent checking authorizes claims.
- Tests exercise independently derived examples, a different problem family,
  malformed or tampered witnesses, source changes, and resource boundaries.
- Java 25, Maven 3.9.9 through 3.x; new code compiles with all warnings treated
  as errors. Existing unrelated source warnings are reported separately.
- No project-wide version changes, new build systems, external benchmark
  suites, release, or modification of the concurrent Maven-cache PR.

## Implemented domains

### Reactions

Represent complexes by nonnegative integer vectors and rates by rational
affine forms over a closed rational parameter box. Verify coefficientwise
equality of the mass-action polynomial vector field and a positive rate
margin throughout the box. Check weak reversibility by actual directed
return paths and compare stoichiometric spans before claiming that the
compatibility classes agree. Bounded discovery over supplied complexes and
supports may use the existing exact LP engine. The two-species example
`2A -> A+B (k), A+B -> 2A (a), A+B -> 2B (b)` must recover a valid reversible
realization when the domain guarantees `a-b > 0`. A fixed or exhausted
complex/support policy is not a universal nonexistence proof.

### Finite transport

Input is a list of rational probability marginals and an explicitly listed
set of allowed tuples with rational costs. Find a nonnegative plan and
per-marginal dual potentials using the existing LP engine. Independently
check all marginals, all allowed-tuple inequalities, and equality of primal
and dual objectives. A deterministic-map test concerns this finite source
only; do not imply a continuous Monge theorem or exact Coulomb geometry
from rounded costs.

### Information

Input is a finite rational source distribution, stochastic channel and
deterministic Boolean observation. Form the exact joint distribution and
compute enclosing rational intervals for mutual information in bits using
a proven logarithm remainder. Compare two observations and enumerate a
bounded family when useful. A comparison must stay undecided if intervals
overlap. Any optimality claim requires complete enumeration and adequate
separation; source correlations are part of the input, not implicit IID
assumptions. Exercise independent and correlated three-bit sources.

### Spectral gap

For a finite real symmetric rational matrix H, provide source-bound exact
factorization evidence for `H >= 0` and `H^2 - gamma H >= 0`, gamma > 0.
This proves that every positive eigenvalue is at least gamma. Explicitly
state the zero-spectrum/vacuous case; neither a zero ground state nor a
thermodynamic-limit theorem follows without extra evidence. Search a
caller-supplied finite list of rational gamma candidates and return only
verified certificates.

## Boundaries

The infinite-tree capacity theorem, Gaussian tail estimates, global lattice
optimality, full fermionic Fock-space algebra and asymptotic Fourier bounds
need additional representations and proofs. A finite demonstration of those
statements would be misleading, so this change documents those boundaries
instead of presenting a numerical proxy as an implementation of the theorem.

