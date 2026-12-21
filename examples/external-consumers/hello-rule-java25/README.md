# hello-rule-java25

## Current Maven Central release

For this Central route, copy the complete project from an unchanged source
checkout, for example [the v0.5.3 sources](https://github.com/carstenartur/Regelsuche/tree/v0.5.3/examples/external-consumers/hello-rule-java25).
With JDK 25 and Maven 3.9.9+ from the 3.x line, that source POM resolves the
published SDK 0.5.3. Run inside the copied source directory:

```bash
mvn --batch-mode --no-transfer-progress clean package
java -cp "target/classes:target/dependency/*" example.HelloRule
```

The BOM and Plugin API use group `io.github.carstenartur`; Java imports use
`de.regelsuche`. The command runs both tests and prints the rule, the result `x`,
`replay=VERIFIED`, `negative=REJECTED` and `proof=AUTHOR_SUPPLIED_IDENTITY`.
Windows uses `;` in the classpath. Maven needs network access on the first run.
No Regelsuche source build, server or database is required.

The [qualification](../../../docs/released-sdk-maven-qualification.md)
checks the current Central default separately from the historical archive below.

## From a complete SDK archive

Keep the complete extracted SDK tree, including its `repository/` directory,
and run the commands above inside `examples/external-consumers/hello-rule-java25/`.
The packaged POM uses that archive's SDK version and finds its artifacts at
`../../../repository`. To move the example elsewhere, retain the extracted
repository and pass its absolute `file:` URI as `-Dregelsuche.repository=...`,
as shown in the [archive quickstart](../../../docs/java-sdk-quickstart.md#mit-einem-vollständigen-sdk-archiv).

## Archived 0.5.2 reproduction

To consume the **released 0.5.2 SDK**, copy the complete source directory linked
above anywhere; its build has no dependency on a Regelsuche source checkout.
Download and unpack [regelsuche-sdk-0.5.2.zip](https://github.com/carstenartur/Regelsuche/releases/download/v0.5.2/regelsuche-sdk-0.5.2.zip),
then verify its outer hash and internal `SHA256SUMS.txt` as described in the
[quickstart](../../../docs/java-sdk-quickstart.md).

With JDK 25 and Maven 3.9.9 or newer from the 3.x line, run in this directory:

```bash
mvn --batch-mode --no-transfer-progress \
  -Dregelsuche.version=0.5.2 -Dregelsuche.groupId=de.regelsuche \
  -Dregelsuche.repository=file:///absolute/path/regelsuche-sdk-0.5.2/repository \
  clean package
java -cp "target/classes:target/dependency/*" example.HelloRule
```

Windows uses `;` instead of `:` in the Java classpath. Use an absolute `file:` URI
for `regelsuche.repository`. The default points at the repository directory when
this example is inside an extracted SDK bundle. Maven downloads its plugins,
JUnit and transitive third-party dependencies from Central; the ZIP alone is not
a fully offline Maven installation. The imported BOM is
`de.regelsuche:regelsuche-bom:0.5.2`; the direct dependency is
`de.regelsuche:regelsuche-plugin-api:0.5.2`.

`package` runs the two JUnit tests, compiles the plugin and copies runtime JARs.
The ServiceLoader descriptor is required and is included in `src/main/resources`.
Expected CLI output:

```text
rule=hello-add-zero
before=x + 0
after=x
replay=VERIFIED
negative=REJECTED
proof=AUTHOR_SUPPLIED_IDENTITY
```

The CLI also checks the expected result and rejects `x + 1`. A replay reruns
one retained rule/input pair. It does not establish the mathematical validity
of arbitrary executable plugin code. Here the author supplies the identity
`a + 0 = a`; there is no external proof-backend claim.

For the historical Gradle consumer contract, invoke the wrapper from the extracted
**0.5.2 SDK** root (the old `../../gradlew` path from this directory was one level short):

```bash
./gradlew --project-dir examples/external-consumers/hello-rule-java25 clean test run \
  -PregelsucheRepository=/absolute/path/regelsuche-sdk-0.5.2/repository \
  -PregelsucheVersion=0.5.2
```

The current staged SDK qualification uses Maven with the two exact test
identities, the same four expected Regelsuche runtime modules, and a byte
comparison of the resolved SDK JARs with the packaged repository. The
historical Gradle route is available in that historical ZIP and retained source checkout;
newly built SDK archives omit this example's Gradle manifests. For a
checkout-built snapshot, explicitly pass `-Dregelsuche.snapshots.enabled=true`. This new Maven POM is maintained in source after 0.5.2; it is not claimed
to have been present in the immutable 0.5.2 ZIP. Use the source example linked
above for the Maven route; the released SDK binaries remain 0.5.2.

The checkout's [released Maven qualification](../../../docs/released-sdk-maven-qualification.md)
builds this complete example outside the reactor with an empty Maven cache,
requires its real JUnit cases, checks the four-module runtime closure and runs
the CLI against the actual published ZIP. Its receipt is separate from the
recorded direct-Java smoke execution.
