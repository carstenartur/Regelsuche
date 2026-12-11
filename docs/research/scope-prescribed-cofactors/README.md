# Prescribed-cofactor Darboux discovery

## Hypothesis and source

Prescribing the cofactor in `D(p) = q p` makes the unknown polynomial
coefficients linear. Necessary geometric and local spectral conditions can
remove impossible cofactors before exact elimination.

The primary source is L. G. S. Duarte, I. M. Fagundes, S. Martins and
L. A. C. P. da Mota,
[*Prescribing the Cofactor: Computing Darboux Polynomials of Planar Polynomial
Vector Fields from Local Data at the Singularities*](https://arxiv.org/abs/2612.09890),
submitted 6 December 2026. The [full text](https://arxiv.org/html/2612.09890v1)
states the shifted Newton-polytope bound in Theorem 2.1, the singular-point
spectral condition in Theorem 4.1 and the inverse-integrating-factor prescription
in §5.4, Proposition 5.6. Equation (2) fixes `D(p)=q p`; §5.1 describes the
prescribed-cofactor solve. The original Newton-support source is Guillaume
Chèze, [*Darboux theory of integrability in the sparse case*](https://doi.org/10.1016/j.jde.2014.04.012),
*Journal of Differential Equations* 257(2), 601–609 (2014), Proposition 6,
§2.1 ([primary preprint, pp. 7–8](https://www.math.univ-toulouse.fr/~cheze/cheze_darboux-jouanolou-sparse-web.pdf),
also arXiv:1210.7780v1). SCoPe also constructs cofactor face families and closes
remaining unknowns. This implementation uses a caller-declared rational grid
instead of those full stages; it is a bounded adaptation of these ideas.

## Implemented capability

`DarbouxPolynomials` in the mathematical algorithms module operates on the
existing `SparsePolynomial<ExactRational>` representation. Its `Field` fixes
the ordered two-variable rational ring and the vector field components.

The public operations are:

| Entry | Meaning |
| --- | --- |
| `solve(Prescription, limits, cancellation)` | Complete nullspace basis for one cofactor and a polynomial degree bound, modulo constants when `q=0`. |
| `firstIntegrals(field, degree, limits, cancellation)` | The prescription `q=0`, omitting trivial constant directions. |
| `inverseIntegratingFactors(field, degree, limits, cancellation)` | The prescription `q=div(D)`; constant directions are retained when valid. The result is `V`, not its reciprocal integrating factor. |
| `search(Search, limits, cancellation)` | Enumerate the declared cofactor grid, optionally applying exact support and spectral restrictions. |
| `DarbouxVerifier.verify(field, certificate, limits, cancellation)` | Independently expand the identity and reject a different source field, ring, zero polynomial or nonzero residual. |

The [typed platform adapter](../../discovery/darboux-planar.md) now exposes
these operations as the opt-in `darboux-planar@v1` catalog domain, with canonical
whole-run evidence for complete, empty and partial output. This adapter does
not alter the measured comparison below. Its request includes the exact field,
operation, degree/grid, pruning and mathematical limits.

`DarbouxDiscovery` in the discovery SDK delegates to these operations. It
contains no polynomial arithmetic, search or verification logic. The common
`ExactRrefSolver` computes each homogeneous kernel. Its new work-observer
overload lets the enclosing budget interrupt elimination, including cancellation
or deadline checks, without double-counting nested work.

The search uses the following exact restrictions:

1. Shift exponents of the first component by `(-1,0)` and of the second by
   `(0,-1)`, take their convex hull and retain its nonnegative integer points.
   This gives the allowed cofactor monomials. Negative vertices, segments,
   singletons and empty hulls are handled explicitly.
2. Verify each supplied rational singular point by substituting it into both
   field components. Incorrect points are rejected as invalid input.
3. Use the Jacobian trace `t` and discriminant `Δ=t²−4det(J)`. A possible
   cofactor value `v` must satisfy `(2v−mt)²=r²Δ` for some `0≤m≤n` and
   `r=2k−m`, `0≤k≤m`. Both signs occur, so this exact rational comparison also
   handles nonrational and complex eigenvalues without a floating-point root.
4. Compile `D(p)−q p` coefficient by coefficient, solve the exact homogeneous
   system, normalize each nonzero basis polynomial and verify its original
   identity before retaining it.

The supplied singularities need not be exhaustive. Missing points reduce
pruning, while every used point is checked exactly. A zero value always has
the admissible order-zero alternative. The verifier accepts valid constant
identities; the discovery operations decide whether trivial directions belong
in their output.

## Declared finite domain and limits

Polynomial and vector-field total degrees are at most eight. Input field, grid
and singular-point rational numerators and denominators have at most 256 bits.
A prescribed cofactor allows 520 bits (`2*256+8`): each divergence coefficient
adds at most two differentiated field coefficients, whose rational denominators
can multiply. Degree-eight differentiation and the addition need at most four
extra numerator bits beyond that doubled width; the declared cap conservatively
allows eight. The runtime arithmetic bit limit still applies. The grid contains
at most 33 distinct rationals and must contain zero. At most 32 distinct rational
singular points may be supplied.

`IterationLimits` bounds charged work, retained table sizes and elapsed time;
cancellation is checked throughout and inside RREF. Before elimination, the
table limit reserves matrix copies and a quadratic nullspace capacity, including
construction and canonical-certificate copies. This reservation remains in force
while the independent verifier runs. Output is immutable and
previously verified certificates may survive a later resource stop. Such a run
returns `INCONCLUSIVE`, never a global absence claim. A completed grid run
returns `COMPLETE_FOR_GRID`; this means the declared finite grid and degree
bound, not all rational cofactors. A prescribed solve is complete for that
cofactor and degree bound only. Nullspace bases represent all linear
combinations for a fixed cofactor; ordinary `q=0` discovery represents the kernel
modulo constant polynomials. Inverse-factor discovery includes those constant
directions when valid. The API does not claim irreducible factors.

## Paired qualification

The [retained results](results.csv), measured in the original implementation
and bound to [commit ac764857](https://github.com/carstenartur/Regelsuche/blob/ac764857d0144f09f69492a1dbadd8c612c30c1c/docs/research/scope-prescribed-cofactors/results.csv),
use the same degree bound `n=2`, the same
coefficient grid `{-2,-1,0,1,2}` and the same exact linear solver. The reference
enumerates every cofactor coefficient on the usual total-degree basis.
The structured variant removes impossible support coefficients and uses the
verified singularities. Requiring zero in the grid ensures that every
structured candidate has the same dense-grid interpretation. Both runs must
complete and return equal sets of normalized certificates.

| Field | Verified singularities | Linear solves, reference → structured | Charged work, reference → structured | Exact certificates |
| --- | --- | ---: | ---: | ---: |
| `x'=x²`, `y'=y` | `(0,0)` | 125 → 15 | 126,720 → 11,641 | Same 5 |
| `x'=x−xy`, `y'=xy−y` | `(0,0)`, `(1,1)` | 125 → 19 | 130,201 → 35,158 | Same 5 |

For the first field the allowed support falls from `{1,x,y}` to `{1,x}`;
ten of the remaining 25 proposals fail the spectral condition. For the
predator-prey field the support is unchanged, and 106 of 125 proposals fail
the exact spectral condition. Its Jacobian at `(1,1)` has complex eigenvalues,
which are handled by the rational discriminant test.

These are two deterministic mechanism checks, selected to exercise the two
restrictions. They demonstrate reduced elimination work on these fields and
preservation of the finite-grid result. They are not a broad ODE benchmark,
wall-clock speedup claim, completeness statement for SCoPe, or comparison
against the authors' Maple implementation. Charged work is the declared
algorithmic ledger, not machine instructions or asymptotic complexity.

Additional tests establish the full prescribed eigenspace for
`x'=x`, `y'=2y`; the harmonic oscillator first integrals
`x²+y²` and `(x²+y²)²`; the predator-prey inverse integrating factor `xy`;
exact rational coefficients; valid constant inverse factors; zero and constant
fields; 256-bit input coefficients and rational-denominator growth in divergence;
quadratic nullspace storage limits; invalid singularities; manipulated
certificates; and incomplete/cancelled runs.
An independent dual-number evaluator checks returned identities on a rational
tensor grid large enough for their total-degree bound, without calling the
production residual builder or verifier.

## Reproduction

Use Java 25 and the normal Maven dependency cache from the repository root:

```bash
mvn -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=DarbouxPolynomialsTest,DarbouxDiscoveryTest,ExactRrefObserverTest,ExactRrefSolverTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

The two `DARBOUX_PANEL` lines in the Maven test output reproduce `results.csv`.
Both new mathematical source/test files and the SDK facade/test are included
in the existing `-Xlint:all -Werror` compilation gates. The implementation is
based on main commit `a8e5c76dda156efc530580a981d3a97019b64188`; the branch
changes and their tests travel together in the same commit.

## Consequence

The bounded exact capability is reusable by callers that have polynomial
vector fields, rather than only by the two example systems. It does not
automatically turn raw trajectories into an exact field or prove that a
numerically inferred field describes a physical system. Full face-factor
enumeration, automatic algebraic singularity solving, rational/algebraic
integrating factors, irreducible factorization and unbounded-degree search
remain outside this implementation.
