# Conditional-count sampling, selection-aware null tests, and regular graph synthesis

## Scope and public entry points

These are source-driven finite methods. No example names, stored answers or graph
catalogues participate in production search. The existing Boolean factor counter,
its independent verifier, exact rational arithmetic and shared certificate budgets
remain the foundation.

| Capability | Mathematical API | Typed SDK |
|---|---|---|
| Conditional rank intervals and random-rank traces | `sampling.ConditionalCountSampler`, `ConditionalCountVerifier` | `sampling.ConditionalCountSdk` |
| Graph degree and bounded margin encodings | `sampling.ConstraintAdapters`, `ConstraintAdapterVerifier` | `sampling.ConditionalCountSdk` |
| Exact selected-maximum null tail | `sampling.SelectionAwareNullTest`, `SelectionAwareNullVerifier` | `sampling.SelectionAwareNullSdk` |
| Allowed regular graph synthesis and exact spectral evidence | `networks.RegularGraphSearch`, `RegularGraphVerifier` | `networks.RegularGraphSdk` |

The mathematical package prefix is `de.regelsuche.math.algorithms`; the SDK prefix
is `de.regelsuche.sdk.optimization`. [The executable consumer](../../examples/external-consumers/checked-math-java25/src/main/java/example/ConstrainedSamplingAndNetworks.java)
uses only public types.

## 1. Conditional-count intervals and target laws

A source is an immutable `FiniteConstraintCounter.Problem`, together with an
explicit `Weighting`. For a Boolean assignment `x` consistent with the fixed
coordinates, let

\[
w(x)=\prod_f f(x|_{\operatorname{scope}(f)}),\qquad
Z=\sum_x w(x).
\]

An assignment inconsistent with a fixed coordinate has mass zero. The supported
laws are:

* `UNIFORM_FEASIBLE`: every factor entry must be zero or one. Every feasible
  assignment therefore has probability `1/Z` in the declared target law.
* `INTEGER_PRODUCT`: nonnegative integer factor entries are multiplicities. The
  target probability is `w(x)/Z`, which generally is not uniform over feasible
  assignments.

Rational factor tables are not accepted by this API. A user who constructs an
integer representation of another law must justify that representation; changing
or deleting zero entries, bounds, or fixed coordinates changes the law.

### Rank and unrank

Assignments are ordered lexicographically by variable ID, with false before true.
At a free coordinate, the sampler counts both conditioned children with
`FiniteConstraintCounter`. The supplied count certificates must independently
verify under the exact prefix source. Their sum must equal the parent mass.

If the parent interval starts at `a`, the false branch has interval
`[a,a+Z_false)`, and the true branch has interval
`[a+Z_false,a+Z_false+Z_true)`. Zero-mass branches are empty intervals. Recursion
ends at the single assignment's interval of width `w(x)`. In uniform mode that
width is one. In integer-product mode `rank` returns the interval's first rank;
all ranks in the interval map to the same assignment.

This is a partition argument for the algorithm: exact child sums partition every
parent interval, and the final independently evaluated product equals the final
interval width. A uniform rank in `[0,Z)` therefore maps to the stated target
law when the mapping is completed. This theorem does not follow from seeing one
feasible sample.

`ConditionalCountVerifier` separately reconstructs the prefix problems, calls the
independent count verifier on every supplied count, checks all interval boundaries,
checks the selected assignment against the original factors, and checks its mass.
Changing a factor, fixed coordinate, law label, rank, child source, branch order or
interval invalidates the corresponding evidence.

### Random bits, completion and censorship

The random-rank routine asks for `ceil(log2 Z)` bits per attempt and rejects ranks
outside `[0,Z)`. It never uses remainder reduction. Every requested bit is charged
before the caller's bit supplier runs. A singleton law needs no entropy; an empty
law never asks for a random bit. The recorded attempts prove that rejected ranks
were outside the range and the final rank was inside it.

**A `VERIFIED` sample result means checked feasibility and trace consistency. It
does not certify the distribution of successful bounded calls.** Fair independent
bits are an external assumption. In addition, conditional counting and checking
after the draw can have rank-dependent work or memory requirements. Timeouts,
bit limits, cancellations or other failures can consequently remove some ranks
more often than others. Keeping only successful returns, or silently retrying
failed calls, can bias a sample collection. The exact target-law theorem requires
fair independent bits and uncensored completion; it is not a theorem of uniformity
conditional on successful return.

For a finite study needing an exact null distribution, use complete null
enumeration below. For sampling studies, preserve failure information, justify the
absence of rank-dependent censorship, and do not infer a null p-value from a few
checked traces. A fully prepared complete mapping before entropy, with separately
reserved post-draw work, is a possible future stronger sampling interface; this
implementation deliberately does not pretend to provide that guarantee.

### Work and size

`rank` and `unrank` make `1+2f` counter invocations for `f` free coordinates, unless
stopped. The SDK's `maximumCandidates` bounds these invocations. Each counter's
planning, construction and independent check is charged back to the enclosing
call; the final sample check is charged too. Arithmetic checks the shared runtime
bit limit. Retained count certificates, their sources, live prefix state and
random attempts reserve cells before further allocation or nested work.

This simple implementation recounts each conditioned source. Its cost still
depends on induced factor width, and retained evidence can be considerably larger
than one ordinary count certificate. It makes no asymptotic sampling speedup claim.

## 2. Adapters define explicit finite laws

### Simple graphs with prescribed degrees

`DegreeSource` contains labeled vertices, distinct permitted undirected edges and
the required degree at every vertex. One Boolean variable represents each
permitted edge. Each vertex receives a zero/one factor that accepts exactly the
incident assignments with its required degree. The independent adapter checker
reconstructs every incidence list and checks every factor-table entry.

Every accepted Boolean assignment represents exactly one permitted simple graph.
There are no loops or parallel-edge multiplicities, and an absent permitted edge
cannot be sampled. This adapter also supports nonregular degree sequences; it is
not specialized to the topology examples below.

### Integer tables with fixed margins

`TableSource` includes row totals, column totals and explicit inclusive lower and
upper bounds for every cell. A structural zero is `[0,0]`. Each cell uses the
canonical binary representation from zero through its upper bound. Cell factors
reject values outside the declared interval, and row and column factors enforce
the supplied sums. Factors for cell bounds are retained even when a bound appears
redundant.

The independent checker reconstructs each cell's bits, all factor scopes, every
cell bound and every marginal truth table. Each integer table has exactly one
Boolean representation. Consequently the declared Boolean uniform law corresponds
to the uniform law on these *bounded integer tables*. It is not the multinomial
or hypergeometric law for randomly labeled observations.

`decodeTable` checks the encoding and sample independently, decodes the integer
cells, and checks original cell bounds and margins again. Zero-width cells
represent zero. A truth-table scope larger than twenty is `WIDTH_LIMIT`, not
evidence that the requested table family is empty.

## 3. Exact null comparison after rule selection

The source contains the complete null law, observed assignment and fixed ordered
rule family. A rule is a finite sum of signed integer multiples of Boolean
monomials. Empty monomials are constants; the rule family must be nonempty. The
family is a declared finite search class, not an unrestricted polynomial search.

For the same full family `R` at every configuration, define

\[
T(x)=\max_{r\in R} r(x),\qquad
p=\frac{\sum_{x:T(x)\ge T(x_{\rm obs})}w(x)}{\sum_x w(x)}.
\]

The observation must have positive mass under the declared law. All maximizers
of its score are retained, and the tail includes equality. Every free Boolean
configuration is visited, including zero-mass configurations. For every positive
mass configuration, all rules are scored again. `maximumCandidates` bounds the
configuration traversal, not only the number of positive-mass outcomes.

The independent checker binds the full observation, rule list, coefficients,
monomial scopes and null law. It enumerates in the opposite order and evaluates
monomials independently of the producer's scoring routine. It recomputes both
masses, all observed ties, the rational quotient and the complete traversal count.
Only complete, independently checked traversal produces an `EXACT` certificate.
An interrupted traversal has no exact p-value, partial quotient or zero-tail claim.

The family must be fixed as the intended search class. If a caller selected that
family using the observation through additional unmodeled searches, this API has
not accounted for those searches. The result remains the exact tail for the
supplied class; it is not automatic correction for an undisclosed discovery process.

### Why the selected maximum matters

Take four independent fair bits and the two rules `x0*x1` and `x2*x3`. The
observation `(1,1,0,0)` selects the first rule with maximum score one. Testing that
one rule against its fixed-rule null tail yields `1/4`. Repeating the selection
over both rules at every null assignment gives

\[
\Pr(T\ge1)=\Pr(x_0x_1=1\ \text{or}\ x_2x_3=1)=7/16.
\]

The tests also use tied observations, negative coefficients, fixed coordinates,
zero weights and nonuniform product masses. None of these calculations estimates
the complete null law from hand-picked examples.

### Using sampler output

`summarizeSamples` accepts the same declared problem and a list of sample
certificates. It independently checks every certificate against the exact null
law, runs the same rule-family maximum, and reports a `tailFrequency`. Its result
is explicitly `EMPIRICAL_FREQUENCY_ONLY`, even if the sample certificates contain
random-rank traces. It supplies neither an exact null p-value nor an unearned
Monte Carlo guarantee. Dependence, cherry-picking and completion bias remain
possible in caller-supplied collections.

## 4. Constrained regular graph topology synthesis

The graph source declares `n`, degree `d>=3`, distinct permitted edges with exact
rational costs, a nonnegative rational squared bound `s`, and either a
semidefinite or definite spectral condition. The optimization class is **all
labeled simple `d`-regular subgraphs of precisely those permitted edges satisfying
the declared spectral condition**. Negative edge costs are allowed.

Let `A` be the adjacency matrix and `B=[e0-e_last,...,e_(n-2)-e_last]`. The
certificate asserts

\[
Q=B^T(sI-A^2)B=LDL^T.
\]

`L` is unit lower triangular; `D` is nonnegative for PSD mode and strictly positive
for PD mode. The independent checker validates symmetry, zero diagonal, zero/one
adjacency, permitted edges, every degree and the rational cost. It reconstructs
`Q` directly from dot products of differences of adjacency columns, and separately
multiplies the supplied factorization. It does not trust numerical eigenvalues.

The columns of `B` span the entire space perpendicular to the constant vector.
Regularity makes this space invariant under `A`. Hence PSD gives
`|lambda|<=sqrt(s)` on that space and PD gives strict inequality. With
`s=4(d-1)<d^2`, both modes exclude a second eigenvalue `d` and any eigenvalue `-d`:
the graph is connected and nonbipartite. `Problem.strictRamanujan` uses PD at that
bound, proving a strict sufficient Ramanujan condition. It deliberately searches a
strict class; the general PSD mode includes equality cases. No claim concerns
arbitrary graph sizes or a preexisting infinite expander family.

### Complete positivity decisions

The producer uses exact rational LDL elimination. A negative pivot rejects the
matrix. In PSD mode a zero pivot is allowed only if its remaining row vanishes;
otherwise a two-coordinate quadratic form is indefinite. In PD mode a zero pivot
rejects the strict condition. These are complete exact decisions for symmetric
matrices, including singular matrices; there is no floating gap threshold.

The optimality checker has a different decision implementation: it searches for a
positive diagonal pivot, symmetrically permutes it into position and takes its
Schur complement. Negative diagonals reject; a remaining all-zero diagonal block
is PSD exactly when the entire block vanishes. It does not reuse the producer's
LDL factors to decide whether another topology is admissible.

### Feasibility, optimality and interrupted searches

The producer explores permitted-edge choices using an explicit stack and prunes
only impossible degree prefixes: an already excessive degree, or insufficient
remaining incident edges. Every prefix is charged. The candidate limit counts
regular graph attempts, including those rejected by the spectral condition.

A proposed graph is independently verified before it can become the incumbent.
After complete production traversal, the optimality checker independently visits
all edge subsets of cardinality `nd/2`, tests regularity, decides exact spectral
admissibility and checks that none costs less than the claimed optimum. It also
checks both candidate totals. This extra complete traversal is charged to the
same overall search budget.

`OPTIMAL` therefore carries verified finite-class exhaustion. `EMPTY` carries
verified emptiness of that same declared class. A resource interruption during
search **or during the final optimality check** returns `FEASIBLE` with the already
verified incumbent, without enumeration evidence, or `UNAVAILABLE` if none exists.
There is no global optimality claim for an interrupted search.

The independent fixed-size-subset check can be more expensive than the producer's
degree pruning. That is a deliberate transparent limitation of the current small
finite implementation, not a scalable network-design claim.

## Reproducible checks and measured model costs

The following values come from the runnable consumer above. They are charged
model work, not wall-clock or allocation measurements.

| Experiment | Exact result | Charged work |
|---|---|---:|
| 2×2 integer table, all margins two, all cells `[0,2]` | Three tables; seed 131 draws rank 2 using two bits, giving all ones | Encoding 1,394; sampling including internal checks 107,141; separate decoding/checks 40,001 |
| Two-monomial selected maximum on four fair bits | Tail `7/16`, sixteen configurations | 969, including independent traversal |
| Fixed-rule control on the same law | Tail `1/4`, sixteen configurations | 641, including independent traversal |
| Six labeled vertices, degree three, all fifteen permitted edges, costs `(((u+2)*(v+3)) mod 7-2)/3` | 70 regular candidates; 60 strict spectral candidates at `s=8`; minimum cost `-1` | Search and internal checks 304,678; separate optimum replay 151,241 |

Tests additionally cover all ranks and both conditional partitions across eighteen
generated factor systems, empty and singleton laws, nonuniform masses, zero
branches, forced rejection, altered sources and traces, integer-bit limits, real
timeout and cancellation checks, and candidate/work/term exhaustion. Graph tests
use a separate all-subset oracle with determinant-based strict positivity, a
forbidden-edge variant, degrees three and four, disconnected and bipartite controls,
inclusive spectral boundaries, and a positive slack of `10^-18`.

```bash
# Java 25; affected reactor, strict source/test compilation and coverage checks
mvn -B -ntp -pl regelsuche-optimization-sdk -am verify

# Build the existing external consumer after installing the affected reactor
mvn -B -ntp -pl regelsuche-optimization-sdk,regelsuche-bom -am install
mvn -B -ntp -f examples/external-consumers/checked-math-java25/pom.xml package
cd examples/external-consumers/checked-math-java25
java -cp 'target/classes:target/dependency/*' example.ConstrainedSamplingAndNetworks
```

Focused tests are `ConditionalCountSamplerTest`, `ConstraintAdaptersTest`,
`SelectionAwareNullTestTest`, `RegularGraphSearchTest`, `ConditionalCountSdkTest`
and `RegularGraphSdkTest`. The SDK passes work, retained-state, candidate and time
limits and cancellation to the mathematical implementations; it introduces no
second solver or hidden fallback.
