# Checked Java plans: derive and verify an exact pair reduction

This tutorial uses **Regelsuche Optimization SDK 0.5.5 from Maven Central**
to find a plan for the sum of squared differences over all unordered pairs.
It independently checks the plan and compares its result with a direct loop.
You need JDK 25, Maven 3.9.9 or later in the 3.x line, Git and network access for
the first build. [Setup and troubleshooting](../java-sdk-quickstart.md).

## 1. Run the complete Java example

If you already fetched the tutorial package, reuse it. Otherwise:

```bash
git clone --depth 1 --filter=blob:none --sparse https://github.com/carstenartur/Regelsuche.git regelsuche-first-use
cd regelsuche-first-use
git sparse-checkout set reproduction/software
```

From that checkout's root:

```bash
mvn --batch-mode --no-transfer-progress -f reproduction/software/pom.xml \
  compile exec:java -Dexec.mainClass=example.CheckedPairReduction
```

The [independent POM](../../reproduction/software/pom.xml) fixes the SDK at
0.5.5. The tutorial sources are maintained on `main`; they do not compile or
install the Regelsuche reactor. The complete
[CheckedPairReduction source](../../reproduction/software/src/main/java/example/CheckedPairReduction.java)
uses the released pair-reduction API also exercised by the
[original Java optimization consumer](https://github.com/carstenartur/Regelsuche/blob/v0.5.5/examples/external-consumers/java-optimization-java25/src/main/java/example/JavaOptimization.java).

Expected program output, apart from Maven's log:

```text
pair=VERIFIED_ONE_PASS_54
pair-counterexample=REJECTED
pair-direct-comparisons=364
pair-large-integers=EXACT
```

## 2. Describe the source calculation

For values \(a_0,\ldots,a_{n-1}\), the source calculation is

\[
\sum_{0\le i<j<n}(a_i-a_j)^2.
\]

The Java input declares the two positions of a pair and parses their term in
the same symbol scope:

```java
var scope = new SymbolScope();
var columns = List.of(new PairReduction.Column(
    scope.declare("left"), scope.declare("right")));
var source = new PairReduction(columns,
    SymbolicExpression.parse("(left-right)^2", scope).expression());
```

The synthesis path can replace the nested pair calculation by a one-pass
moment calculation. The mathematical identity is
\(n\sum_i a_i^2-(\sum_i a_i)^2\). The program asks the SDK to search for its
plan; it does not install this formula as the answer.

## 3. Independently check the returned plan

```java
var search = PairReductionSdk.search(source, budget, token);
var checked = search.verified().orElseThrow();
var recheck = PairReductionSdk.verify(source, checked.plan(), budget, token);
```

The complete program requires a nonempty search witness and a successful
independent recheck. It then changes the original term to `(left-right)^2+1`
and requires the same plan to be rejected against that different source.
A certificate is bound to the source calculation; it is not permission to reuse
the plan for any expression that looks similar.

For the rows `[2, -1, 5]`, the direct calculation is
\(3^2+(-3)^2+(-6)^2=54\). `PairReductionSdk.evaluate` must produce that exact
integer. The program additionally compares all 364 sequences of lengths zero
through five over `{-2, 0, 3}` against a separate nested-loop implementation.
Empty input, repeated values and negative values therefore remain in the
checked sample. A final case uses values larger than primitive integer ranges.

These direct-loop controls complement the plan verifier; they do not replace
its mathematical contract. A failed search or exhausted budget provides no
verified plan. The complete source checks for a plan before evaluation and
fails visibly if it is absent.

## Numeric meaning and Java integration

The example uses `BigInteger` for exact integer values. It makes no claim that
an arbitrary Java `int`, `long` or floating-point loop can be rewritten with
the same behavior. Overflow, exceptions, evaluation order, aliasing and side
effects require checks by the source adapter. The
[Java optimization SDK](../../regelsuche-optimization-sdk/README.md) distinguishes
numeric safety profiles and retained source obligations.

The reduction changes the mathematical work from pair enumeration to a bounded
number of operations per row. This tutorial does not measure a runtime speedup;
allocation and operand size can affect real execution costs.

## Next step

Use [finite sums and iterations](../../regelsuche-optimization-sdk/FINITE_SERIES.md)
for related reduction contracts, or [equation discovery](equation-discovery.md)
for empirical models. Run
`mvn --batch-mode --no-transfer-progress -f reproduction/software/pom.xml verify`
to execute all three release workflows and their checks.
