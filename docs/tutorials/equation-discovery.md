# Equation discovery: fit observations and test unused points

This tutorial uses **Regelsuche Discovery SDK 0.5.5 from Maven Central** to
search for a numerical relationship among three inputs and one output. It
keeps the final check points outside fitting and model selection. You need
JDK 25, Maven 3.9.9 or later in the 3.x line, Git and network access for the first
build. [Setup and troubleshooting](../java-sdk-quickstart.md).

## 1. Run the complete released-library example

If you already fetched the tutorial package, reuse it. Otherwise:

```bash
git clone --depth 1 --filter=blob:none --sparse https://github.com/carstenartur/Regelsuche.git regelsuche-first-use
cd regelsuche-first-use
git sparse-checkout set reproduction/software
```

From that checkout's root:

```bash
mvn --batch-mode --no-transfer-progress -f reproduction/software/pom.xml \
  compile exec:java -Dexec.mainClass=example.EquationDiscovery
```

The independent [POM](../../reproduction/software/pom.xml) fixes the published
SDK version at 0.5.5. These consumer sources are maintained on `main`; no
snapshot library or application reactor is built. The complete
[EquationDiscovery class](../../reproduction/software/src/main/java/example/EquationDiscovery.java)
is adapted from the [release's SDK test](https://github.com/carstenartur/Regelsuche/blob/v0.5.5/regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificEquationDiscoveryTest.java).

The local Java 25 release-artifact execution on 13 December 2026 printed:

```text
equation=FOUND
features=3
rows=160
formula=(-7.249999999999995)*(sqrt(x0)*(x2/x1))
interior-nmse=1.11693e-30
edge-nmse=8.36264e-31
unseen-points=VERIFIED_3
```

Formula spelling and the last floating-point digits are diagnostic output. The
program's success criterion is its assertions, including finite errors and the
three independent prediction checks. This constructed example is not an
ERBench or Silverbox benchmark.

## 2. Separate observations, selection and final checks

The program creates 160 rows using `new Random(791)`. Each input is positive,
between 0.2 and 4.2. The synthetic target generator is

\[
y=-7.25\,x_2\sqrt{x_0}/x_1.
\]

Only the input rows and target values go to the search:

```java
var result = RegelsucheDiscovery.discoverEquations(inputs, targets);
var selected = result.best().orElseThrow();
System.out.println(selected.model().expression());
```

The SDK separates fitting rows from interior and edge validation rows. The
example checks that these counts sum to 160 and that both selected validation
NMSE values are finite and below `1e-20`, as in the released test. NMSE is a
normalized squared-error measure; these extremely small values reflect a
noise-free constructed example.

After selection, the program predicts at `[9, 4, 2.5]`, `[0.04, 5.5, 1.2]` and
`[2.3, 0.1, 12]`. Those points never enter fitting or model choice. Each prediction
must be finite and differ from the separately evaluated generator by at most
`1e-10` in absolute value. The final `VERIFIED_3` label is printed only after
all three comparisons pass.

## 3. Replace the constructed data

Represent one observation as one row of `double[][] inputs`, with the same
number and meaning of columns in every row. `double[] targets` must have one
entry per row. Use finite values and enough observations for the model's
fitting and validation split. Preserve units and column order when predicting.
The SDK rejects malformed dimensions, nonfinite observations and insufficient
data with an exception; keep that error visible instead of inventing a model.

For your own data, set aside a final test set **before** fitting. Do not pass its
targets into the search or use it repeatedly to choose providers or options.
Internal validation helps selection but does not replace a final independent
test. If rows belong to correlated experimental series, inspect the released
whole-series overload and its requirement for at least three distinct series
in the [SDK reference](../java-discovery-sdk.md#wissenschaftliche-gleichungen-aus-messreihen-suchen).

Inspect `result.ranked()` and the validation errors as well as `result.best()`.
No selected candidate, an exhausted budget or a cancellation is a distinct
outcome. The released configuration and termination contracts are described in
the [SDK reference](../java-discovery-sdk.md); a timeout is not evidence that a
relationship does not exist.

## Interpret and reuse the result

A fitted equation is a numerical hypothesis. Passing three unused points is a
finite check, not a proof of the identity or of safe extrapolation. New inputs
can trigger a domain error or large error. Native prediction, printed formulas
and transport to another evaluator have separate limits; preserve guards and
check the actual exported model before relying on it elsewhere.

[Current benchmark and submission status](../discovery-status.md) links the
retained comparisons, including `NOT_QUALIFIED` outcomes. Continue with
[checked Java plans](checked-java-plans.md) to see a mathematical certificate,
or run `mvn --batch-mode --no-transfer-progress -f reproduction/software/pom.xml verify`
for the complete first-use package.
