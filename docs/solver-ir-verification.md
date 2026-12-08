# Solver IR verification

Run the Solver IR module with JDK 25 and Maven 3.9.9 or newer in the 3.x series.

```sh
mvn -B -ntp -pl regelsuche-solver-ir -am verify
```

Surefire validates two obligations and three backend results, their translations
and execution receipts against four local Draft 2020-12 schemas. It checks the
hashes that bind each result to its obligation, goal and assumptions. Search
and polynomial normal form confirm the same supported obligation. The
assumption-bound case must be rejected before backend execution. Negative
controls cover invalid schemas, changes to raw records, a different source
obligation and promotion of an unsupported outcome.

Failsafe publishes the twelve canonical JSON files under
`regelsuche-solver-ir/target/reports/solver-ir/`. It checks the complete
filename set and compares every byte against a fresh independent generation.
A repeated run checks the existing bundle. For a fresh publication after a
change to the format or to the expected results, run `mvn clean verify` with
the same module selection.

To verify a retained bundle in place, pass its absolute directory.

```sh
mvn -B -ntp -pl regelsuche-solver-ir -am \
  -Dregelsuche.solverIr.compareArchive=/absolute/path/to/solver-ir verify
```

The reader opens the supplied files read-only. Missing, additional, changed
or symbolic-link entries fail the check. The regular CI artifacts
`maven-product-verification` and `git-free-maven-verification` retain the Maven
output and the Surefire/Failsafe XML.

`bash scripts/run-solver-ir-verification.sh` is a compatibility entry point.
It invokes Maven, writes the historical `regelsuche-solver-ir/build/reports/solver-ir/`
directory and logs the result to `build/logs/solver-ir-validation.log`.
The Gradle task `verifySolverIrEvidence` generates that same historical
directory and runs the JUnit contracts against its contents.
