# finite-difference-domain-java25

Requires JDK 25 and Maven 3.9.9+ from the 3.x line. From the complete
extracted SDK bundle, run inside this example:

```bash
mvn --batch-mode --no-transfer-progress clean verify
java -cp "target/classes:target/dependency/*" example.FiniteDifferenceDomain
```

The packaged POM resolves the bundle's version from its `repository/`.
For a moved example, specify an absolute file URI with
`-Dregelsuche.repository=file:///absolute/path/to/regelsuche-sdk/repository`
and the version from `sdk-compatibility.json` with `-Dregelsuche.version=...`.
For a checkout-built snapshot, explicitly add `-Dregelsuche.snapshots.enabled=true`.
Windows uses `;` in the Java classpath.

The standalone Maven build consumes SDK coordinates only. The three tests
cover degree discovery, rejected seeds and exhausted budgets, and measurement
rate prediction. The archive qualification also checks the exact ten SDK
runtime modules and the resolved JAR bytes against the packaged repository,
then runs the example's original main class and verifies its evidence output.
The retained checkout Gradle manifests are historical compatibility inputs;
newly built SDK archives omit them. Current archive qualification uses Maven.
