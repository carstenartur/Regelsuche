# Symbolic exploration: apply a rule and inspect its replay

This tutorial uses the **released Java SDK 0.5.5** to transform `x + 0` into
`x`, reject a different input and replay the same rule. It then shows where
those ideas appear in the interactive Workbench. You need JDK 25, Maven 3.9.9
or later in the 3.x line, Git and network access for the first dependency download.
[Setup and troubleshooting](../java-sdk-quickstart.md).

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
  compile exec:java -Dexec.mainClass=example.HelloRule
```

The independent [consumer POM](../../reproduction/software/pom.xml) uses
`io.github.carstenartur:regelsuche-plugin-api:0.5.5` through the 0.5.5 BOM. The
consumer sources were added after the release; they consume the published JARs
and do not compile Regelsuche from `main`. The complete
[HelloRule source](../../reproduction/software/src/main/java/example/HelloRule.java)
is the existing external-consumer example, including its ServiceLoader registration.

Expected program output, apart from Maven's log:

```text
rule=hello-add-zero
before=x + 0
after=x
replay=VERIFIED
negative=REJECTED
proof=AUTHOR_SUPPLIED_IDENTITY
```

## 2. Understand the symbolic operation

The example registers a `PatternRewriteRule` with a variable pattern `a`, an
addition node and a literal zero:

```java
var a = PatternExpr.var("a");
rules.register(new PatternRewriteRule("hello-add-zero",
    PatternExpr.op(BinaryOperator.ADD, a, PatternExpr.num(0)), a));
```

The parser turns `x + 0` into an expression tree. Matching binds `a` to `x`;
applying the rule returns that bound expression. The program checks the result
against a separately parsed `x`. The control input `x + 1` must not match.
Finally, the same retained input and rule are executed again and compared with
the earlier result.

`replay=VERIFIED` means this repeated execution agreed. The addition identity
is supplied by the rule author; this consumer does not prove arbitrary plugin
code sound. The [full source](../../reproduction/software/src/main/java/example/HelloRule.java)
contains imports, plugin registration, input construction and each assertion.
Copying only the snippet above is not a complete application.

## Explore a path in the Workbench

For an installation-free view, [open the recorded demo](https://carstenartur.github.io/Regelsuche/demos/recorded-discovery.html)
and inspect its two retained search paths. It is a historical recording, with
its original statuses and [source metadata](../demos/README.md).

For live interaction, use the [published-source Docker quickstart](../../README.md#schnellstart),
then open `http://127.0.0.1:8080/`:

1. In **Workbench**, enter `(x+3)^2` in **Ausdruck**. Choose **Schulweg** under
   **Ziel**, then **Suche starten**. You can also start **Binomische Formel**.
2. While the search runs, wait for a result before opening **Pfade**. Select a
   path and use **Schulbuch** or **Schritte** to inspect its transformations.
3. Expect the expanded polynomial `x^2 + 6*x + 9`. Under **Replay**, follow the
   highlighted change, rule and assumptions one step at a time.
4. Under **Exporte**, download Markdown or LaTeX to retain the derivation.

A stopped search can retain a partial graph without reaching the requested
form. An empty path list does not prove that no derivation exists. For malformed
input, correct the displayed parse error before starting again. The
[Workbench manual](../web-ui-user-guide.md) describes the detailed states.

## Next step

Run `mvn --batch-mode --no-transfer-progress -f reproduction/software/pom.xml verify`
to execute all three examples and their assertions. Continue with
[equation discovery](equation-discovery.md) for numerical hypotheses, or
[checked Java plans](checked-java-plans.md) for an independently verified exact
reduction. To design your own search domain, use the
[domain tutorial](../java-sdk-domain-tutorial.md).
