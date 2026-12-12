# Exact Darboux integral construction and spectral interpolation

## Hypotheses and scope

Two missing capabilities are investigated separately. First, verified Darboux
factors can yield nonpolynomial first integrals by solving for a polynomial
part and logarithmic coefficients together. Second, verified singularities
can determine cofactors without a caller-chosen coefficient grid when their
evaluation matrix has full column rank on the shifted Newton support.

The implementation starts from main `fd37516` and uses the existing exact
rational polynomial representation, `CertificateWork` and `ExactRrefSolver`.
The [original source-file hashes at commit 1a1c8bef](https://github.com/carstenartur/Regelsuche/blob/1a1c8bef/docs/research/darboux-extensions-20261212/source-sha256.txt) bind the
initial qualified implementation and tests. The mathematical panel is
[results.csv](results.csv). These are constructed mechanism checks, not a
competition evaluation or independent external replication.

## Mathematical contract

`DarbouxIntegrals` first re-verifies every supplied identity `D(p_i)=q_i p_i`.
For `H=P+sum(lambda_i log|p_i|)` it solves
`D(P)+sum(lambda_i q_i)=0` in exact arithmetic. The declared polynomial degree
and supplied factor list define the finite ansatz. A separate verifier computes
both gradients after clearing the product of the original factors, checks
the original vector field, and rejects locally constant outputs. It does not
trust the proposed cofactors or the search nullspace. Pure logarithmic relations
also produce factored rational products after clearing exponent denominators.
The two forms are alternative representations and are not counted as independent
conservation laws. Every output explicitly applies on each connected real
component where all its listed factors are nonzero. No claim is made at a pole
or across a deleted curve.

`DarbouxSpectralSearch` implements the rational instance of Corollary 4.4 and
closure C1 in Duarte et al. It selects independent evaluation rows, computes
the interpolation map using the existing exact RREF, enumerates the finite
admissible rational spectral values and delegates each surviving cofactor to
the existing prescribed solver and independent verifier. Irrational or nonreal
conjugate eigenvalues permit rational values only at equal multiplicities;
this is handled exactly without floating-point square roots. Completeness is
claimed only after full-rank enumeration finishes, for rational coefficients
and the declared polynomial degree. Missing singularities do not invalidate
that statement when the supplied verified subset already has full rank.
Rank deficiency, cancellation and work/storage/bit limits remain inconclusive.

## Results

For `x'=x-xy, y'=xy-y`, the existing polynomial first-integral solver at degree
three returns no nonconstant polynomial. The new degree-one polynomial-plus-log
ansatz, supplied with the independently checked factors `x` and `y`, returns
exactly `x+y-log|x|-log|y|`. A separate elementary rational gradient calculation
checks its derivative on 25 points, including negative coordinates.

For `x'=x, y'=2y`, pure cofactor cancellation constructs the rational invariant
`x^2/y`; the test independently differentiates its quotient representation.
The dependent pair `log|x|` and `log|x^2|` does not generate a false nonconstant
integral. Changed fields, fabricated cofactors, changed formula coefficients,
constant outputs and fractional powers falsely labelled rational are rejected.

For `x'=(3/7)x(1-x), y'=(5/11)y(1-y)`, the old degree-one grid
`{-2,-1,0,1,2}` finds no certificate; spectral interpolation finds the four
linear factors `x`, `x-1`, `y`, `y-1`, using rank three and 27 spectral assignments.
Three additional rational scalings reproduce the same four factors without
changing the algorithm or a coefficient grid. Irrational, nonreal and repeated
eigenvalues, empty Newton support and incomplete runs have separate controls.
The original predator-prey field remains an explicit negative C1 control:
its two finite rational singularities provide rank two for three cofactor
monomials. C1 alone cannot close that case; this does not assert absence of
Darboux polynomials.

The original two grid panels remain unchanged: 125→15 and 125→19 linear solves,
with the same five certificates. The new work counts are algorithmic ledger
units, not machine instructions, measured speedup or a benchmark ranking.

## Platform and reproduction

The optional `darboux-analysis@v1` domain is registered by the existing
`DarbouxDomainProvider`. It offers declared-factor integral construction,
spectral cofactor discovery, and the composed spectral-to-integral path. All
nested kernels share one declared work allowance. Portable evidence retains
the request, field, exact factors, singularities, original limits, termination,
full and partial output, the real-domain condition and actual work. Hashes
establish transport integrity only. Explicit identity replay also shares one
allowance and does not prove producer attribution or search completeness.
The prior `darboux-planar@v1` wire format is unchanged.

```bash
mvn -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=DarbouxAnalysisCliTest,DarbouxAnalysisWorkflowTest,DarbouxDomainCliTest,DarbouxWorkflowTest,DarbouxIntegralsTest,DarbouxSpectralSearchTest,DarbouxPolynomialsTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

The qualification used Java 25.0.5.1 and Maven 3.10.2. All 46 tests in seven
suites passed, with no failures, errors or skips; the existing strict
`-Xlint:all -Werror` executions include the new production and test sources.
CLI tests execute the ordinary registered provider path and preserve cancelled
whole-run evidence. Transport controls reject malformed exact rationals,
unknown fields, changed bounds and changed domain statements; correctly hashed
false mathematics still fails explicit replay. These checks are locally
reproducible through Maven and require no hosted workflow.

## Remaining SCoPe stages, investigated explicitly

The paper's complete face-family traversal and all algebraic closures remain
outside this rational C1 implementation. They require quasi-homogeneous face
factorization with exact algebraic coefficients, compatible boundary constraints,
and exact closure of rank-deficient or bilinear parameter families. A rational
grid, an unverified numerical root or a larger work limit cannot replace these
steps. The repository has native univariate factorization and Gröbner machinery,
but its general ideal preparation currently does not share this API's
cooperative cancellation, rational bit checks and retained-cell ledger.
Consequently this change does not dispatch an unbounded algebraic solver or
claim full SCoPe completeness. The [bounded automatic rational-singularity follow-up](automatic-singularities/README.md)
adds separated quadratic and bilinear fields with an explicit rational-point
contract; arbitrary algebraic singularities remain unsupported.

## Attribution

Duarte, Fagundes, Martins and da Mota,
[*Prescribing the Cofactor*](https://arxiv.org/abs/2612.09890v1),
6 December 2026: equation (2), section 1.1/equation (3), Corollary 4.4 and
closure C1 in section 5.3. The bounded polynomial-plus-log ansatz and portable
composition are adaptations, not a reproduction of the complete Maple solver.
Chèze, [*Darboux theory of integrability in the sparse case*](https://doi.org/10.1016/j.jde.2014.04.012),
JDE 257(2), 601–609 (2014), Proposition 6, supplies the original Newton bound.
