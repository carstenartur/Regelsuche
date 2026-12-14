# Release Readiness verification

## Current Maven authority

From a clean, committed checkout with JDK 25 on Linux amd64, Maven 3.9.9+ in the
3.x line and a reachable Docker daemon:

```bash
mvn -B -ntp -Pfull verify
```

The ordinary `mvn verify` lifecycle already runs
`MavenQualifiedReleaseReadinessIT` with the current App hidden-rule output and
the existing Java verifier. Its qualified evidence is retained under
`regelsuche-quality-aggregate/target/reports/release-readiness-qualified/`.
The full profile additionally runs `MavenPublicReproductionIT`, which builds two
independent Maven products and a pinned container, verifies their qualified
release evidence and compares the complete result trees byte for byte. Its
reports are retained under
`regelsuche-quality-aggregate/target/reports/maven-public-reproduction/`.

The [Maven verification inventory](maven-verification-migration.md) and
[Testing](testing.md) describe the current producers and prerequisites. CI uses
these Maven/JUnit decisions in the central workflow; there is no separate
active `Release Readiness` workflow or additional required Gradle job.

## Retained standalone script

The earlier shell/Gradle reproduction remains independently executable with its
own inputs and output paths. It is not the current Maven CI entry point:

```bash
bash scripts/run-release-readiness-verification.sh
```

The command requires Java 25 on Linux AMD64 and a reachable Docker daemon. Set
`JAVA_HOME` or `REGELSUCHE_RELEASE_VERIFIER_JAVA` to the Java-25 installation or
launcher respectively; the script checks the selected JVM and enables native
access explicitly. GitHub Actions is not required.

The runner performs the complete contract:

1. executes the hidden-rule pilot JUnit test;
2. generates the qualified Release Readiness evidence and builds `:regelsuche-release:installDist` through Gradle;
3. validates the local evidence root with `de.regelsuche.release.ReleaseReadinessEvidenceVerifier` from that distribution;
4. builds `Dockerfile.release-readiness`;
5. reproduces the same qualified evidence in the runtime container;
6. validates the container-produced evidence independently;
7. compares local and container evidence byte-for-byte.

The evidence verifier checks:

- every mandatory release, campaign and qualification artifact;
- absence of the obsolete `proof-obligation.json` path;
- sixteen Draft 2020-12 schema/artifact pairs;
- solver obligation/result/proof/lifecycle hash binding;
- `CONFIRMED` and `LOSSLESS` solver status;
- `READY` Hidden Rule, Open Target and Autonomous Campaign profiles;
- blocked External Novelty Review;
- the complete 20-case/four-family hidden-rule result and its negative holdouts;
- held-out split isolation;
- complete 12/12 positive and negative qualification execution;
- no refutations, counterexamples or correctness regressions;
- beneficial paired held-out utility;
- exact hidden-rule and qualification evidence bindings;
- explicit non-evaluation of Promotion and Public Evidence.

Local evidence is retained under:

```text
regelsuche-release/build/reports/release-readiness-qualified/
```

Container evidence is retained under:

```text
build/release-readiness-docker-output/
```

This retained script owns its original Gradle build and Docker lifecycle.
Its assertions and output paths remain unchanged; current Maven qualification
does not consume these older `build/` outputs.

Issue #749's [Java retained-evidence verifier](release-readiness-java-verification.md)
remains the shared decision for the local and container roots. The original
parity work retired four obsolete Python verifier/control/helper files after
review; its historical receipts retain their original scope. The standalone
shell orchestration remains separate from the current Maven lifecycle above.
