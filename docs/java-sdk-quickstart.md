# Java SDK: install a release and run a complete workflow

This path uses **Regelsuche 0.5.5 from Maven Central**. The project is developing
**0.5.6-SNAPSHOT** separately. See the [current overview](discovery-status.md)
for release and research status; use the [published release sources](https://github.com/carstenartur/Regelsuche/tree/v0.5.5)
when inspecting the APIs behind these examples.

## Find a counterexample with one Java file

Can you rewrite `(x + 1)^2` as `x^2 + 1`? Ask Regelsuche to try to refute
the rule before adding it to a simplifier.

With **JDK 25**, download and unzip
[`regelsuche-0.5.5.zip`](https://github.com/carstenartur/Regelsuche/releases/download/v0.5.5/regelsuche-0.5.5.zip).
Save [FindCounterexample.java](../examples/external-consumers/FindCounterexample.java)
next to the extracted `regelsuche-0.5.5` directory. From that parent directory,
run this command; no Maven, Docker, or running Regelsuche service is needed:

```bash
java --class-path "regelsuche-0.5.5/lib/*" FindCounterexample.java "(x + 1)^2" "x^2 + 1"
```

Expected output:

```text
rule=(x + 1)^2 -> x^2 + 1
status=COUNTEREXAMPLE_FOUND
assignment=x=1
left=4
right=2
```

The assignment refutes the rule: the left side is `4` and the right side is `2`.
Replace the two quoted expressions to check your own scalar arithmetic rewrite
without assumptions. Try `"x^2 + 2*x + 1"` as the right side: the program
reports `NO_COUNTEREXAMPLE_FOUND`, which is not a proof. The example uses a
bounded search over scalar boundary and rational samples; unsupported input
can yield `INCONCLUSIVE`.

## Requirements

Install **JDK 25**, **Maven 3.9.9 or later in the 3.x line**, and Git. Confirm
that Maven uses the same JDK:

```bash
java --version
mvn --version
```

The first build needs access to Maven Central for plugins and dependencies.
No Docker, database, web server or source build of the Regelsuche reactor is
needed. Download and setup time vary; no measured first-time-user completion
time is claimed. [Human evaluation protocol](java-sdk-human-dx.md).

## Run the three released-library examples

Fetch only the small consumer directory with Git's sparse checkout:

```bash
git clone --depth 1 --filter=blob:none --sparse https://github.com/carstenartur/Regelsuche.git regelsuche-first-use
cd regelsuche-first-use
git sparse-checkout set reproduction/software
mvn --batch-mode --no-transfer-progress -f reproduction/software/pom.xml verify
```

These tutorial sources are maintained on `main`; their independent POM fixes the
**library version to 0.5.5**, regardless of the development version in the root
POM. The consumer has no Regelsuche parent or reactor dependency. You may instead
copy the complete [reproduction/software directory](../reproduction/software/README.md)
outside any checkout and run `mvn --batch-mode --no-transfer-progress verify`
there. Include `src/main/resources/`: it registers the example plugin with
Java's ServiceLoader.

`verify` compiles and executes all three programs. Each program checks its
result before printing success. A failed assertion fails the Maven build.

| Program | Expected observation | Guided explanation |
| --- | --- | --- |
| `example.HelloRule` | `after=x`, `replay=VERIFIED`, `negative=REJECTED` | [Symbolic exploration](tutorials/symbolic-exploration.md) |
| `example.EquationDiscovery` | `equation=FOUND`, `features=3`, `rows=160`, `unseen-points=VERIFIED_3` | [Equation discovery](tutorials/equation-discovery.md) |
| `example.CheckedPairReduction` | `pair=VERIFIED_ONE_PASS_54`, `pair-counterexample=REJECTED`, `pair-direct-comparisons=364` | [Checked Java plans](tutorials/checked-java-plans.md) |

These are installation and behavior controls. They do not rerun a benchmark or
establish independent external reproduction. The package's
[receipt instructions](../reproduction/software/README.md#retain-a-machine-readable-run-receipt)
record the actual command, source hashes and outcome when you need a shareable
execution record.

## Add the SDK to your own Maven project

Choose the dependency that matches your workflow. For equation discovery:

```xml
<dependency>
  <groupId>io.github.carstenartur</groupId>
  <artifactId>regelsuche-discovery-sdk</artifactId>
  <version>0.5.5</version>
</dependency>
```

Use `regelsuche-optimization-sdk` for checked computation plans or
`regelsuche-plugin-api` for the application rule API. Java imports start with
`de.regelsuche`. For several modules, import
`io.github.carstenartur:regelsuche-bom:0.5.5` with `type` `pom` and `scope`
`import` inside `dependencyManagement`, as the
[complete consumer POM](../reproduction/software/pom.xml) does.
Set the compiler release to 25 and use the explicit plugin versions from that
working POM. An SDK certificate covers its declared mathematical contract;
source transformations need their own numeric and effect checks.

## Reuse the original released rule example

The existing [hello-rule-java25 at v0.5.5](https://github.com/carstenartur/Regelsuche/tree/v0.5.5/examples/external-consumers/hello-rule-java25)
is another complete independent Maven consumer. Copy that whole directory,
then run these commands inside it:

```bash
mvn --batch-mode --no-transfer-progress -Dregelsuche.version=0.5.5 clean package
java -cp "target/classes:target/dependency/*" example.HelloRule
```

Under Windows use `;` instead of `:` in the classpath. The source POM retains an
older default version; the explicit parameter selects 0.5.5 and its BOM. The
first tutorial package above already pins 0.5.5 and needs no override.

<a id="mit-einem-vollständigen-sdk-archiv"></a>
## Use an SDK archive

Keep an SDK archive's `repository/` and `examples/` directories together.
Its generated POMs select the archive's version, as identified in
`sdk-compatibility.json`. Do not replace that version with the current source
version. Plugins and third-party libraries can still need network access; an
SDK archive is not a complete offline Maven cache. The
[API and distribution policy](java-sdk-api-policy.md) describes the contract.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| `release version 25 not supported`, or the Java version rule fails | `mvn --version` must report JDK 25. Set `JAVA_HOME` to that JDK, then reopen the shell. |
| Maven version rule fails | Use Maven 3.9.9 or newer in the 3.x line. |
| An artifact or plugin cannot be downloaded | Check Central access and your Maven proxy/trust settings. Retry a failed download with `-U`; offline mode works only after all dependencies are cached. |
| `example.HelloRule` cannot find a rule | Preserve `src/main/resources/META-INF/services/` and run the complete POM. A source file copied alone omits plugin registration. |
| A class or method is missing | Keep the tutorial POM's 0.5.5 coordinates. Do not mix release JARs with newer `main` examples or old archive namespaces. |
| Discovery returns no selected candidate for your own data | Check dimensions, finite values and enough observations. A failed or exhausted search is a reported outcome, not a formula or a refutation. |

## Historical qualification

The retained [released-SDK Maven qualification](released-sdk-maven-qualification.md)
contains its own 0.5.2 and 0.5.3 artifact bindings and outcomes. Those receipts do
not become 0.5.5 qualification. The
[earlier quickstart](https://github.com/carstenartur/Regelsuche/blob/4faea4f290b0d957e1b8fbeab8b09eb1dde7d996/docs/java-sdk-quickstart.md)
preserves the 0.5.2 archive hashes, old namespace, standalone packaging caveat
and derived Primachsenraum consumer configuration in full. Published archives
and historical receipts remain unchanged.

[English start](start-here.md) · [API availability](mathematical-capabilities.md)
· [Documentation index](README.md).
