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

## Retired standalone entry points

On 15 December 2026, `Dockerfile.release-readiness`,
`scripts/run-release-readiness-verification.sh` and
`scripts/verify-release-readiness-docker-reproduction.sh` were retired. They
repeated the qualified producer, Java verifier and host/container byte comparison
now owned by the Maven executions above. The existing Java verifier and its
positive and rejection controls remain in the ordinary reactor.

The earlier shell-process tests exercised those retired launchers with simulated
Gradle and Docker processes. They are no longer an active qualification gate.
The real independent Maven products, pinned container, complete evidence-tree
comparisons and Java verification remain required by `mvn -Pfull verify`.
`MavenPublicReproductionAdmissionTest` retains controls for changed bytes of the
same length, extra empty directories and special files on either side.
`ReleaseReadinessEvidenceVerifierTest`, `ReleaseReadinessJavaBindingsTest` and
`OwnedReleaseEvidenceFilesTest` retain symbolic-link rejection and forged or
rehashed identity controls. Identical forged host and container trees still
have to pass the Java verifier; byte equality alone is insufficient.
Historical verifier parity and retained fixtures are described in
[the Java migration report](release-readiness-java-verification.md).
