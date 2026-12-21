# Independent Java optimization consumer

Requires JDK 25 and Maven 3.9.9+ from the 3.x line. From the complete extracted
SDK archive, run inside this example:

```bash
mvn --batch-mode --no-transfer-progress clean verify
java -cp "target/classes:target/dependency/*" example.JavaOptimization
```

The source POM defaults to
`io.github.carstenartur:regelsuche-optimization-sdk:0.5.5`; packaging binds the
version carried by the archive. For a moved example, specify its SDK repository
as an absolute file URI with `-Dregelsuche.repository=file:///absolute/repository`
and the matching `-Dregelsuche.version=...`. Checkout-built snapshots require
`-Dregelsuche.snapshots.enabled=true`. Windows uses `;` in the Java classpath.

Maven executes the original self-checking program as a JUnit test. Archive
qualification additionally checks the exact seven SDK runtime modules and their
packaged JAR bytes, then invokes the original CLI and checks its outcomes. The
Gradle manifests remain in the checkout for historical compatibility, not in newly built SDK archives.

The program independently reverifies Java int wraparound, then demonstrates
that CHECKED_THROW still checks an overflow in an eliminated source operation.
The standalone qualified archive also builds this program using only its
`*-all.jar`, a fresh directory and an empty dependency cache.
