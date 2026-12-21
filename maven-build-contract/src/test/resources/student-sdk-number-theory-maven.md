# Primachsenraum with the current Maven SDK

This derived distribution adds an independent Java 25 Maven POM to the pinned
Primachsenraum consumer. `SOURCE.json` continues to identify upstream commit
`9917424453fd4382e8ce088c969902cbced64302`; all Java sources, tests, service
registration, licence and the original README retain their upstream bytes.
`SDK-ADAPTATION.json` binds the generated POM and this guide by SHA-256 and records
the exact SDK version. The original build is retained as `upstream-build.gradle`.
The adapted Gradle recipe is retained as compatibility evidence, but the current
SDK archive contains no Gradle wrapper. Use the Maven POM below for current builds;
upstream instructions remain unchanged as part of the pinned source snapshot.

From this directory inside the extracted SDK archive:

```sh
mvn --batch-mode --no-transfer-progress clean verify
java -cp 'target/classes:target/dependency/*' \
  org.primachsenraum.regelsuche.BoundedWitnessPlanExample
```

The POM resolves the version shipped in the archive from its relative
`repository/` directory. JUnit and build plugins use Maven Central. A snapshot
archive enables snapshots only for that SDK repository. On Windows, separate
the two classpath entries with `;`.

The unchanged five JUnit tests cover the selected bases 2 and 3, independent
finite rechecking, prime inputs equal to a base, budget exhaustion and external
ServiceLoader discovery. The CLI retains the concrete base-2 counterexample
2047 and independently checks the finite interval through 100,000. Its result
is `EXHAUSTIVE_FINITE_RANGE_VALIDATION_NOT_UNBOUNDED_PROOF`.

The SDK consumer qualifier additionally requires all five exact test identities
without failures or skips, the ten-module Discovery runtime, equality between
every resolved SDK JAR and the archived repository, and the original CLI output.
An ordinary standalone `mvn verify` runs the original tests; the qualification
receipt records the additional dependency and artifact checks.
