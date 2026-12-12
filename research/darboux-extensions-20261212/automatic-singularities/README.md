# Automatic rational points for bounded planar fields

## Hypothesis and implementation

Requiring callers to supply singularities prevents otherwise supported C1
queries from running directly from the exact vector field. A bounded algebraic
front end can remove this input burden for reusable field classes without
claiming a general multivariate algebraic solver.

The follow-up builds on the initially qualified integral/C1 implementation at
`1a1c8bef`. Its [source hashes](source-sha256.txt) bind the updated implementation
and tests; [qualification.json](qualification.json) records the focused Maven
qualification. The earlier mechanism results remain historical and unchanged.

`DarbouxRationalSingularities` handles two explicit classes:

1. Separated quadratics `x'=P(x), y'=Q(y)`, including lower degrees. It computes
   the complete rational root lists and forms their Cartesian product.
2. Bilinear fields with support contained in `{1,x,y,xy}`. Write the two
   equations as `A(x)+B(x)y=0` and `C(x)+E(x)y=0`, with affine coefficients.
   Every singular point satisfies the degree-at-most-two eliminant
   `A(x)E(x)-C(x)B(x)=0`. For each rational root, a nonzero coefficient determines
   `y` exactly. Substitution into both original components removes any extraneous
   candidates before retention.

Quadratic roots are rational precisely when the reduced rational discriminant
has square numerator and denominator. Exact integer square roots and a square
check implement this decision. Repeated roots are deduplicated. A zero equation
or elimination polynomial, nonisolated sets, unsupported supports and bit,
storage, time or work stops remain explicit inconclusive results. Completeness
is about rational points; absence of rational points is not absence of irrational
or complex singularities. The algorithm invokes no external CAS and no unbounded
factorization or Gröbner computation.

## Composition and evidence

`DarbouxSpectralSearch.searchAutomatically` charges point discovery and C1 to one
allowance. `AUTOMATIC_SPECTRAL_COFACTORS` and
`AUTOMATIC_SPECTRAL_FIRST_INTEGRALS` expose this through the same analysis
request, SDK and catalog. The request explicitly selects automatic discovery
and must have an empty caller point list. The resulting evidence retains the
actual interpolation points and mathematical work. No singularity completeness
claim is needed to justify C1 once a verified subset supplies full rank.

For `x'=(3/7)x(1-x), y'=(5/11)y(1-y)`, the automatic path finds the four rational
points, reaches C1 rank three and returns the same four linear factors with
zero caller-supplied points and 11,977 total work units ([retained result](results.csv)). A composed workflow also constructs and replays its
first integrals. Arbitrary rational translations and scalings of both supported
classes, affine systems, repeated roots and irrational root exclusion are
separate controls. The original predator-prey system's two points are found
automatically, but its C1 interpolation rank remains two rather than three.
That case correctly stays inconclusive for spectral closure.

The same follow-up reserves retained polynomial inputs and intermediate copies
before derivative verification and accumulated derivative images before RREF.
A restricted 20-cell replay now stops with `TERM_LIMIT`; the same identity
passes with adequate storage. This tightens resource accounting without
weakening or bypassing any mathematical check.

## Reproduction and limits

```bash
mvn -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=DarbouxAnalysisCliTest,DarbouxAnalysisWorkflowTest,DarbouxDomainCliTest,DarbouxWorkflowTest,DarbouxIntegralsTest,DarbouxSpectralSearchTest,DarbouxRationalSingularitiesTest,DarbouxPolynomialsTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Java 25.0.5.1 and Maven 3.10.2 execute 54 tests in eight suites, without failures,
errors or skips, including strict production/test compilation. These constructed
functional and exact-arithmetic controls establish the declared capability and
composition; they are not a broad ODE benchmark or a runtime superiority claim.
Higher-degree coupled fields, algebraic irrational point solving, SCoPe face
families and unrestricted bilinear algebraic closure remain outside this bounded
front end. Raising the degree limit would not supply those missing algorithms.
