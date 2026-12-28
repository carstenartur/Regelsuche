# Formal Taylor inversion for Hipparchus #423

This experiment targets [the reported Taylor map inversion](https://github.com/Hipparchus-Math/hipparchus/issues/423). The [reporter's example](https://github.com/afvym/swiftt/blob/dev/examples/kepler_map_inversion.py) specifies the Kepler equation and parameters. The Java fixture builds those equations with Hipparchus automatic differentiation and computes the starting eccentric anomaly by Newton iteration. There is also a deterministic dense map (seed 423).

## Algorithm and interface

For a square centred map F(x) = A x + H(x), all terms of H have degree at least two. Write G as a sum of homogeneous polynomials. Set G₁ = A⁻¹ x. For each d from 2 through the requested order, set

    G_d = −A⁻¹ [H(G₁ + … + G_{d−1})]_d .

A factor containing G_d in any nonlinear product would bring its degree to at least d+1, so it cannot change the degree-d equation. By induction the result is unique and F(G) is the identity modulo terms of order d+1. The same uniqueness gives the left inverse. This argument assumes an invertible linear part and exact arithmetic. It gives no conditioning or convergence guarantee for floating-point evaluation at a finite displacement.

The plan enumerates every multi-index once. For each monomial it considers splits of its degree into two positive degrees, counting admissible coefficient products after truncation. All lower monomials already have a slot. The plan selects a minimum-count split, breaks ties deterministically, and shares the product across output rows. Each coefficient of a given degree is computed once. This local cost model makes no global optimality claim. The approach uses quadratic scratch memory in the number of columns and limits dense plans to 2,048 columns, 32 variables and order 64. One workspace belongs to one caller. A new input overwrites all reachable scratch coefficients.

```java
var plan = new TaylorPlan(2, 2);
// Columns are 1, x, y, x², xy, y². Read arbitrary indices with exponents(j).
double[][] f = {{0, 0, 2, 0, 0, 0}, {0, 0.5, 0, 0, 1, 0}};
var workspace = plan.workspace();
double[][] g = workspace.invert(f);
double[][] check = plan.compose(f, g);
```

The public numerical class only needs the JDK. It uses partial pivoting, rejects zero pivots and non-finite results, and does not estimate a condition number. The separate ExactTaylorReference uses Regelsuche's ExactRational and ExactRrefSolver and full substitution. It is restricted to 256 columns and intended for small rational checks. It is excluded from timed code.

## Reproduction

Use Regelsuche 98e9647e79019532073290a47e04a91c96c6c86a with the patch applied. Run from the repository root with JDK 25 on Linux. Pick CPUs available to the process.

```sh
mvn -pl regelsuche-math-algorithms -am -Dtest=TaylorPlanTest test
CPU=3 SETUP_CPU=7 SIZE_CPU=5 bash research/benchmarks/hipparchus423/reproduce.sh
```

The script uses a new temporary directory and prints its path. It downloads the two pinned source trees and checks the JMH dependency hashes. It requires curl, tar, sha256sum, taskset, Python 3 and JDK tools. It runs the suites sequentially. Run summarize.py in the supplied results package to regenerate the CSV without rerunning Java. The archive contains raw data separately from the patch.

- Hipparchus develop — 774838889ecd00afb812c400ead761df77a6acf1
- Hipparchus issue-423 — c97d8553a0ceba45d9cb40b129e9b37dd94ade23
- OpenJDK 25.0.2+10, JMH 1.37, AMD EPYC 9V74 guest, one pinned logical CPU, one benchmark thread, ActiveProcessorCount=1, Serial GC, three fresh forks per cell. All variants use the same resource settings within each comparison.
- Setup only uses single-shot timing with zero warmups. Factory creation and reflective method lookup happen outside the timer. The reference invokes private getRebaser once. The candidate builds its plan, workspace and derivative permutations. Reflective invocation is included. This is specific to the pinned implementations.
- First inversion uses one single shot after preparing the same input TaylorMap. Both single-shot suites use 512 MiB initial and 2 GiB maximum heap. Candidate time includes plan creation and converting both ways. It returns a TaylorMap just like the baseline.
- Warm inversion uses 128 MiB initial and 512 MiB maximum heap for each variant, three one-second warmup iterations and five one-second measurements per fork. JMH completes any in-flight call, so long first calls overrun the nominal warmup. This equalizes configured resources and timed windows, not total elapsed CPU seconds. The candidate reuses scratch and plan. Hipparchus reuses its compiler cache. Both process the same prepared input on each call.
- Footprint uses getObjectSize and an identity set in separate JVMs. The compared roots are the top-level rebaser array and the candidate adapter including the workspace. Other cached lower orders, static roots and JVM overhead are excluded. This is reachable object size, not peak RSS. The JMH GC profiler reports allocation, which can include harness startup in single-shot mode.
- Reference validation exports the raw derivatives. check.py reconstructs normalized coefficients from the exact binary floats with decimal precision 70, then independently expands both composition orders. The coefficient difference uses max(1, absolute reference coefficient) as denominator. kepler.py evaluates the inverse at 125 grid samples per radius and compares with a scalar Newton solve. The three grids overlap.
- This is an exploratory benchmark on a shared VM. Setup and inversion suites used different processor affinities and partly overlapped. Some compilation and validation also ran during benchmarking. The develop cold run completed all three Kepler forks before the optional dense group hit memory pressure (exit 137). The log is preserved. No dense cold value is reported. The warm series was then run with the same smaller heap on every implementation. Use the sequential script for replication on idle hardware.

## Scope

This is a numerical alternative for centred square double maps with an independently testable rational reference. Translation of origins is handled by the benchmark adapter. The measurements do not cover the generic field API, every derivative structure operation, near-singular systems or production Orekit workloads. Re-evaluate those before proposing a default replacement upstream.

## Prior art and scope of the contribution

The order recurrence is classical. See M. Berz, *Modern Map Methods in Particle Beam Physics* (1999), section 2.3.1, also cited by [TaylorSeries.jl](https://juliadiff.org/TaylorSeries.jl/dev/api/). Efficient indexing, multiplication and composition of multivariate truncated series precede this work, including [GTPSA, IPAC 2015](https://doi.org/10.18429/JACoW-IPAC2015-MOPJE039). Hipparchus itself already increases the correct order at each iteration. Here we retain the homogeneous products across iterations to avoid its expanded derivative table. We claim an implementation comparison only.

For n variables, let h(i) = binomial(n+i−1,i). A dense split a+b=d costs the sum of h(i)h(j) over i≥a, j≥b, i+j≤N. Moving from (a−1,b+1) to (a,b) adds the row j=b and removes i=a−1. Pair the added and removed terms at offsets t=0,...,N−d. Their difference is h(a+t)h(b)−h(a−1)h(b+1+t), nonnegative for a≤b because h(k+1)/h(k)=(n+k)/(k+1) is nonincreasing. Thus peeling one variable is already optimal in this dense cost model. The search in TaylorPlan enumerates only degree splits and chooses the first optimum. It cannot explain the speedup over Hipparchus. Sparse support or different costs would require a new analysis.

[Recorded JMH means and fork ranges](baseline.csv) accompany the main experiment. For an exploratory size sweep, scaling.sh runs two fresh forks with two 300 ms warmups and four 300 ms measurement iterations on the same dense inputs. The shape parameter gives variables x order. Compare only within that sweep. Its standalone coefficient check runs in a separate JVM.
