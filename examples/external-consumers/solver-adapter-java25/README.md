# solver-adapter-java25

Requires JDK 25 and Maven 3.9.9+ from the 3.x line. From the complete
extracted SDK bundle, run inside this example:

```bash
mvn --batch-mode --no-transfer-progress clean verify
java -cp "target/classes:target/dependency/*" example.FactorProposalDomain
```

For a moved example specify an absolute file URI with
`-Dregelsuche.repository=file:///absolute/path/to/regelsuche-sdk/repository`
and the version from `sdk-compatibility.json` with `-Dregelsuche.version=...`.
For a checkout-built snapshot add `-Dregelsuche.snapshots.enabled=true`.
Windows uses `;` in the Java classpath.

The two original JUnit tests verify a concrete factor and reject incorrect
solver output even when no counterexample was found. Archive qualification
checks the exact ten SDK runtime modules and packaged JAR bytes, then runs the
original CLI and checks both outcomes and provider evidence. Gradle manifests
remain in the checkout for historical compatibility, not in newly built SDK archives.
