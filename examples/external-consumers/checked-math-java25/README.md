# Checked mathematical calculations

This independent Maven project runs typed SDK examples. It needs
**JDK 25** and **Maven 3.9.9 or newer in the 3.x line**. The full example
suite on `main` uses `0.5.5-SNAPSHOT`. For the examples that match the released
0.5.4 SDK, use the [project at tag v0.5.4](https://github.com/carstenartur/Regelsuche/tree/v0.5.4/examples/external-consumers/checked-math-java25).

## From an SDK archive containing this project

Unpack the complete archive, keep its `repository/` beside `examples/`, and run
this command from the archive root:

```sh
mvn -f examples/external-consumers/checked-math-java25/pom.xml clean verify
```

The packager binds the example POM to the archive's own SDK version. No version
override or manually assembled classpath is needed. Maven compiles the programs,
runs the result checks, and then executes all calculations. Third-party
dependencies and Maven plugins need Central access on first use.

## From the current source checkout

First install the source SDK and its BOM into the local Maven repository. Then
run the independent project; it does not inherit the Regelsuche reactor parent:

```sh
mvn -pl regelsuche-optimization-sdk,regelsuche-bom -am install
mvn -f examples/external-consumers/checked-math-java25/pom.xml clean verify
```

This is a local source build, not a claim that this SDK version is published.
The complete example directory can be copied elsewhere after the source SDK
has been installed. To run a single program after `verify`:

```sh
java -cp 'target/classes:target/dependency/*' example.FiniteConstraintCount
```

Run that Java command inside this project. Windows uses `;` instead of `:`.

| Program | Result checked by the example tests |
| --- | --- |
| `FiniteConstraintCount` | Counts `5`, `1`, `4` for all, true-conditioned and false-conditioned assignments. On a 20-leaf star, minimum degree verifies `1,048,577` within the same budget at which ascending order hits the table limit. |
| `ConstrainedSamplingAndNetworks` | Replays a sample from three bounded 2×2 tables, compares the selection-aware tail 7/16 with the fixed-rule tail 1/4, and proves the constrained six-vertex graph minimum −1. |
| `EnergyCredits` | Credits `(2,0)` and selected Max edge `0` |
| `SosPotential` | `V=x²`, minimum decrease `1` on the supplied active domain `x>=1` |
| `SignalDesign` | Finds a length-seven binary signal with exact correlation energy 3 and a power bound over every real frequency. |
| `BilinearSearch` | Search with supplied forms and discovery from coefficients alone. Joint replay of the lower and upper bounds proves three rational bilinear products suffice and are necessary. Evaluating the discovered plan gives `[8,22,15]`. The example also selects and executes integer schedules for operands bounded by 8 and 2,048 magnitude bits. Each schedule reports predicted limb work, allocated words and objects. The bounded portfolios select four and three variable products respectively. Both executions agree with direct `BigInteger` convolution, including a signed 2,048-bit input. |
| `RationalMatrixFormula` | Original inverse remains undefined on singular `X`; defined value `[2,1,0,3]` |
| `DynamicQuotient` | Undefined modulo `T-1`, value `2` modulo `T+1`, with checked factor coverage |
| `BoundedPlanning` | Compact 62-variable OR count `4,611,686,018,427,387,903`; explicit fixed Min-Fill; rational simplification with original-domain replay, missing-assumption and extra-hole controls; matching rational rank bounds of three for complex multiplication. |
| `MatrixCenterIdentity` | An inverse commutator has no scalar center; a matrix center proves its product with the commutator equals one, and a coincident but different function receives a checked witness. |
| `SpectralRepair` | Frequency supports `{0}`, `{1}`, `{2}` use two forward and two inverse check rows; exact outputs agree. Repair costs 158 operations versus direct 18, so discovery retains direct. |
| `ComposedBilinearPlans` | Generically optimized U/V/W stages compute the centered componentwise product in 40 arithmetic operations. The direct stages also reuse scaled inputs and require 152 operations. The example checks all eight outputs and replays the certificate. |
| `OperatorApproximation` | Discovers 12A−16I as an exact implementation of A³ for the supplied nonnormal matrix; verifies a cheaper polynomial over an entire independent-entry matrix box. |
| `ReactionRealization` | Discovers a reciprocal reaction support from three supplied complexes, with affine rates k and a−b and a uniform margin of one on the supplied box. Replays vector-field, rate, graph and span checks. |
| `ObservationDiscovery` | Discovers A² as a stochastic observation when drift alone cannot separate two jump models; exhaustively synthesizes Boolean observations with certified information intervals for three source/channel models. |
| `StochasticTransport` | Three binary marginals have exact mixed optimum zero and best deterministic-map cost 1/2; all 16 tuple assignments are checked. |
| `InformationComparison` | With bit-flip probability 1/10, the coordinate beats majority for the uniform source and majority beats the coordinate for a correlated source. Displayed intervals are rounded outwards from rigorous rational bounds. |
| `FiniteGap` | The four-cycle Laplacian has verified gap bound two, three positive eigenvalues and one zero eigenvalue; a finite candidate search rejects the excessive bound three. |
| [`FiniteDiscoveryDesigns`](../../../docs/research/finite-discovery-designs.md) | Synthesizes a one-mask optical readout and a three-measurement resistance diagnosis, searches deletion-channel codebooks, uses a certified edit-distance index, and selects six local checks on a five-sensor network. |
| `FamilyCertificates` | Recursive critical tree flow with capacity bound 1/2 for all depths; a certified infinite lattice-energy comparison; a million-spin GHZ norm of 2 and zero energy; and a discovered tensor operator plan costing 78 operations versus direct 120. |

The SDK verifies each source-bound certificate within its explicit budgets.
These finite results have the assumptions in the supplied requests. A stopped
search is not a mathematical refutation. The programs do not rewrite Java source. The [cross-domain contract](../../../docs/research/cross-domain-certificates.md) explains the source assumptions, proof arguments and boundaries of the initial cross-domain examples.

### Integer bilinear schedules

The public `BilinearProgramSdk.selectInteger` call takes the tensor, an upper bound on products, a bound on examined subsets, explicit left and right operand magnitude limits and a search budget. In the example the product cap is four, so the direct coordinate product plan can compete with plans using fewer products. The selected straight-line schedule carries a static estimate for the supplied profile. The example executes that schedule through `BilinearProgramSdk.evaluateInteger` and checks all three coefficients against their independent, direct formulas. A client can reuse the returned plan with other inputs satisfying the same bounds. Product-count optimality over the rationals, the cheapest integer schedule encountered under one profile, and measured JVM performance are separate results.
