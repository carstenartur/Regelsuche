# Regelsuche Discovery and Optimization SDK preview 3

This directory documents a prepared Maven repository for `0.5.5-preview.3`, built from
[`carstenartur/Regelsuche` commit `e7e4c9290e29f85a254eea6948124c87cdccc4f5`](https://github.com/carstenartur/Regelsuche/commit/e7e4c9290e29f85a254eea6948124c87cdccc4f5).
It is a preview artifact set, not a release tag or a claim about a newer `main`.

## Contents

The repository-root `maven/` directory contains the Discovery SDK, Optimization SDK, their ten
additional Maven coordinates (including the parent POM), and no snapshot
dependencies on other Regelsuche artifacts. Each of the eleven JAR coordinates
has a binary, source JAR, Javadoc JAR, and POM. There are 45 primary files; every
file has SHA-1 and SHA-256 sidecars. `artifact-manifest.json` records their sizes
and SHA-256 hashes. The total primary artifact size is 35,357,505 bytes.

`regelsuche-solver-portfolio` was built because the source reactor needs it for
tests. It is not a consumer dependency and is not included in this repository.

The two direct SDK binary hashes are:

| Artifact | SHA-256 |
| --- | --- |
| `regelsuche-discovery-sdk-0.5.5-preview.3.jar` | `79872bf24f8e06c02632a8efc1e55f76dbc121cd7281d4ff8a03d2ce9a4a9d8a` |
| `regelsuche-optimization-sdk-0.5.5-preview.3.jar` | `550fbde5e03faee943dcc81dba73291024195e31ff79cfc89d414272a09c2ae6` |

## Provenance and checks

The source commit has successful upstream qualification in
[CI run 48960248392](https://github.com/carstenartur/Regelsuche/actions/runs/48960248392),
including the full Maven product, Git-free lifecycle, and fresh Maven SDK archive
jobs. The local preview build is a narrower artifact build and consumer check;
it does not replace that full upstream qualification.

Only exact Maven `<version>0.5.5-SNAPSHOT</version>` elements were relabeled as
`0.5.5-preview.3` in an isolated source export. No implementation, test, gate,
strategy, or original checkout was edited. The 2,569 selected non-POM source
files were compared with the source commit's Git blobs and all matched.
`evidence/source-provenance.json` records the selected module closure, export
paths, POM before/after hashes, and source reference.
`evidence/source-integrity.json` records the source-file comparisons.

The source build used Java 25.0.5.1, Maven 3.10.2, the existing `sdk-release`
profile, and `project.build.outputTimestamp=2026-12-12T09:54:41Z` (the source
commit timestamp). The selected waveform, spectrum, measurement, and sampling
tests plus the existing solver IR publication integration tests ran 58 tests:
zero failures, zero errors, and one existing opt-in measurement replay skip.
The XML reports and aggregate result are under `evidence/`.

An initial build was stopped by the environment's memory limit after several
modules had completed. The retained build was resumed at `regelsuche-solver-ir`
with smaller JVM heaps, and all remaining modules completed successfully. The
cache-miss attempt and both build logs are retained; they are not presented as
one uninterrupted successful command.

The independent Java 25 consumer under `consumer/` fetched the preview binaries
from this Maven layout into a separate Maven cache, compiled with `-Xlint:all`
and `-Werror`, and passed three tests:

- fitting a known tone using `RegelsucheDiscovery.fitWaveform`, including its
  frequency, amplitude, offset, and a reconstructed sample;
- rejecting a constant input as a tone;
- selecting a measurement column with the Optimization SDK and checking that
  the loaded SDK/math classes came from the preview 3 JARs.

`evidence/consumer-dependency-tree.txt` confirms that all eleven resolved
Regelsuche JARs use `0.5.5-preview.3`. The consumer check covers this integration
surface; it does not assert real-time performance.

## Consume and verify

Use the immutable commit URL assigned when publishing this directory's `maven/`
tree, for example
`https://raw.githubusercontent.com/carstenartur/Regelsuche/<publication-commit>/maven`.
The source commit and publication commit are distinct. Pin the publication
commit in the audio application's Maven repository URL and pin both direct SDK
dependencies to `0.5.5-preview.3`.

From this `preview/0.5.5-preview.3/` directory, before publishing or after checking out the artifacts:

```sh
python3 verify-artifacts.py
```

With Java 25 and Maven available, check the local repository layout:

```sh
mvn -B -f consumer/pom.xml test
```

After publication, verify the remote URL with a fresh Maven cache so existing
local Regelsuche artifacts cannot satisfy the check:

```sh
mvn -B -f consumer/pom.xml \
  -Dmaven.repo.local=/path/to/new-consumer-cache \
  -Dpreview.repository=https://raw.githubusercontent.com/carstenartur/Regelsuche/PUBLICATION_COMMIT/maven \
  test
```

For source reproduction, export `evidence/source-provenance.json`'s `archivePaths`
from the pinned source commit into an empty directory, preserving relative paths.
Apply only the exact POM version replacement described above. Then run:

```sh
mvn -B -P'!product-reactor,sdk-release' \
  -pl regelsuche-discovery-sdk,regelsuche-optimization-sdk -am \
  '-Dtest=*Waveform*Test,*Spectrum*Test,*Measurement*Test,*Sampling*Test' \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Dproject.build.outputTimestamp=2026-12-12T09:54:41Z \
  clean install
```

The build requires the ordinary third-party dependencies and Maven plugins. In
the constrained preparation environment they came from the existing SDK CI
cache. The successful resumed invocation used `MAVEN_OPTS='-Xmx192m
-XX:ActiveProcessorCount=2'` and `JAVA_TOOL_OPTIONS='-Xmx128m
-XX:ActiveProcessorCount=2'`. Use sufficient memory for a single uninterrupted
rebuild. A byte-for-byte second rebuild has not been performed; the recorded
hashes identify the exact prepared artifacts.

This staging directory has not itself created a release tag or changed source
branches. Publication is a separate step, followed by verification of the pinned
remote Maven URL and the audio application's full quality gate.
