# Maven build and migration status

Maven owns the current product build and its required CI decisions. The default
reactor runs the product's Java/JUnit tests; `full` adds the complete module set,
container integrations, native quality producers and independent reproduction.
JDK 25 and Maven 3.9.9 or a newer Maven 3.x release are required. The full profile
also needs Docker for the pinned external runtimes.

## Current commands

```sh
mvn --batch-mode --no-transfer-progress test
mvn --batch-mode --no-transfer-progress -Pfull verify
mvn --batch-mode --no-transfer-progress -Pfull,sdk-release,web-workbench-image verify
```

The third command is the current CI product invocation. Required JMH, isolated
SymPy, Git-free verification and specialized scientific studies remain separate
Maven authorities. Their commands and selection boundaries are documented in
[Testing](testing.md). The protected check retains its established
`Checkout-local ciCheck` name and workflow filename for branch protection.
There is no active Gradle product job or Gradle setup in that workflow.

The four completed JMH precision-study workflow jobs are preserved verbatim in
`.github/historical-workflows/ci-jmh-precision-v1-v2.yml`. This directory is not
executed by GitHub Actions. Their original protocol/negative-control tests still
run, and additionally verify their absence from active CI. Historical v1–v4
reproduction environments and scientific evidence retain their original meaning.
The current independently packaged Maven reproduction uses format v5.

## Required producers and actual Maven inputs

| Decision | Current producer and inputs |
| --- | --- |
| AI extraction and context/complexity policy | The pinned original AI Knowledge Extractor core runs under Maven. Its verified release JAR is cached once in the Maven repository; current outputs and its bound execution receipt live in `target/ai-knowledge/`. |
| Dependency inventory and CycloneDX | Maven Dependency Plugin 3.8.1 emits each module's complete JSON dependency graph. The aggregate validates every POM, coordinate and graph, then writes the native inventory and BOM. |
| Vulnerabilities | The existing pinned OSV scanner consumes that fresh Maven inventory. Missing, stale or failed scans cannot reuse an older passing decision. |
| Coverage | Every declared module contributes its current `target/site/jacoco` report and matching class/source/execution inputs. The complete Maven measurements include the SymPy container measurements. |
| Final collection | The collector retains native reports, original graph/POM inputs, AI receipts and policies. Hashes and the complete module set are checked; Gradle report paths cannot satisfy the live collection. |
| Cross-module script and reproduction checks | Maven/JUnit owns their lifecycle, inputs and decisions. Remaining independent Python validators run in a pinned verifier container. The full assertion mapping is in the migration inventory below. |

The [remaining-assertion migration inventory](maven-verification-migration.md)
records each former task, its actual Maven owner and preserved criterion.
The aggregate checks qualified readiness, script inputs, AI/supply chain,
coverage and the installed Python client before starting the long independent
package/reproduction runs. Each early Failsafe decision completes immediately;
a missing input no longer waits for those later builds before failing.

The final CI job re-evaluates retained Maven coverage in an isolated artifact
root so its own compilation cannot overwrite the measured class files:

```sh
mvn --batch-mode --no-transfer-progress -pl regelsuche-quality \
  -Pverify-maven-coverage -DskipTests verify
```

That profile deliberately requires its Failsafe verification even though ordinary
unit tests are skipped for this replay. Missing input is a failure, not a skipped
test. It renders standard JaCoCo pages using the measured inputs and the same
coverage policy. It does not execute another product test suite.

## Release and version ownership

The Root POM owns the version. Apache Maven Release Plugin prepares all reactor
POMs, the six supplementary metadata files and both version commits: release,
then the next development snapshot. The protected preparation PR must retain and
merge both commits before the prepared tag is published. `perform` builds from
that exact tag. It packages the application and SDK dependency closure without
rerunning the already qualified complete product suite.

`product-version.properties` is a derived compatibility input. The name
`release.properties` is reserved for Maven Release Plugin's transient state.
See [release operations](release-operations.md) for the actual prepare/perform
commands, source-bound CI qualification and recovery rules.

## Historical migration stages

The earlier phase-one, phase-two and phase-three implementations explain how the
reactor was introduced. Their limited scopes are historical descriptions; they
do not define today's CI coverage. Gradle sources that describe historical
protocols remain available for those comparisons, while current dependency and
plugin maintenance follows Maven's parent and module POMs. Reproducible frozen
research inputs are not deleted or relabelled as new measurements.

## Build storage and cache boundaries

Use one working tree per active change. A clean obsolete worktree can be removed
with `git worktree remove` after preserving any untracked scientific results;
its retained branch or merged commit can recreate it later. Ordinary compiled
`target` files and old build logs do not need a permanent copy in every checkout.
Deleting a tracked file on the current branch does not erase its earlier Git
versions, but a full Git clone still contains reachable historical objects.

External dependency caches are shared across builds. Project output and prior
quality verdicts are excluded from cache seeding. The separate Git-free
qualification uses fresh source/output directories and reuses only permitted
external dependency bytes. The measured cache-origin problem and the qualified
managed-reader cache are documented below.

<a id="managed-maven-dependency-submission-cache"></a>
## Historical managed Maven dependency-submission cache

The following dated records describe the earlier GitHub-managed reader and its
cache repairs. Current submission uses the explicit Maven workflow and the
separately verified setting described in
[Maven dependency submission](maven-verification-migration.md#maven-dependency-submission-and-the-github-setting).
The old cache namespace is not the current workflow's build or submission authority.

GitHub's automatic submission runs outside the checked-in CI workflow and uses
a different cache namespace. On 9 December 2026 the regular
[main preflight](https://github.com/carstenartur/Regelsuche/actions/runs/48295346205/job/148273175725)
restored `setup-java-Linux-x64-maven-c2951273…`, while the managed
[main submission](https://github.com/carstenartur/Regelsuche/actions/runs/48295345987/job/148273169664)
missed `Linux-jdk21-temurin-maven-c2951273…`. The POM hash was identical.
That successful submission then reported `cache write denied: token has no
writable scopes`; its `dynamic` default-branch event had read-only cache access.
A cache saved on a sibling branch cannot supply the missing main cache.
The later [failed submission](https://github.com/carstenartur/Regelsuche/actions/runs/48297340114/job/148280130944)
therefore downloaded the imported BOMs again and received Maven Central HTTP 429.

The existing fast preflight maintains the managed cache on successful
`push` events to `main`. A lookup captures `hashFiles('**/pom.xml')` immediately
after checkout, before tests can create generated POMs. The regular setup-java
restore and contract tests run as before.

On 10 December 2026 the managed reader restored a 29,088,601-byte fallback
cache, but [its first attempt](https://github.com/carstenartur/Regelsuche/actions/runs/48546040217/job/149150358068)
failed while revalidating the imported JUnit, Testcontainers and Netty BOMs
against repository ID `central`. Even the
[successful retry](https://github.com/carstenartur/Regelsuche/actions/runs/48546040217/job/149199783205)
reported 528 occurrences of unavailable repository-origin IDs (not 528
distinct dependencies). The preflight had performed an exact-key lookup,
not an offline check of those bytes. The retry also revealed the managed
reader's Ubuntu 26.04 image, whereas the producer uses Ubuntu 22.04; a matching
cache namespace alone is not proof of matching Maven repository context.

On a cache miss the revised producer stages external dependencies in a fresh
repository using the existing `StudentSdkStageCache` helper. It preserves
Maven's origin metadata rather than rewriting repository IDs. Using explicit
global and user settings with the default external HTTP blocker and the
unaliased HTTPS Central repository, it runs strict Java 25 Maven validation
and the observed managed dependency-graph goal
(`com.github.ferstl:depgraph-maven-plugin:4.0.3:graph`, JSON output), then repeats
both commands in Maven offline mode. Only a successful sequence authorizes
placement at the literal managed cache path and publication from main. The
ordinary preflight repository is restored after the save. Pull requests
qualify missing keys without publishing the managed cache. No dependency
submission or release is performed by these new provisioning commands.

The root POM comment intentionally rotates the immutable POM-hash cache once
for the changed producer contract, without changing dependencies, versions or
build policy. A new key may initially fall back to an older cache until the
trusted main save succeeds. The qualification is a Java 25 Central-context
replay, not a claim that the actual external Java 21 reader has already passed.
Its subsequent real restore and graph logs remain necessary evidence.

### 10 December 2026: exact-key reader counterexample and resolver-specific seed

The [actual managed reader retry](https://github.com/carstenartur/Regelsuche/actions/runs/48647166380/job/149538186086)
used Java 21 and Maven 3.9.15, restored the exact primary cache key
`3f57c510…` (35,251,683 bytes), and completed validate and graph generation.
Nevertheless it emitted 780 occurrences of the repository-origin warning.
The preceding fallback restore emitted the same count. Cache hit and Maven
success are therefore not sufficient evidence for provenance compatibility.

Apache Maven Resolver [issue #2251](https://github.com/apache/maven-resolver/issues/2251)
documents the incompatibility between URL-qualified tracking keys written by
Resolver 2 and the bare repository IDs read by Maven 3.9.x. The observed
failure is consistent with that upstream problem; the original producer
did not record its Maven version or individual tracking entries.

The producer now uses Maven 3.9.15 for the isolated reader cache, while
the existing Java 25 product/build-contract checks are unchanged. The
installed Maven is reused only when its version matches exactly. Otherwise
the Apache distribution is verified against its
[published SHA-512](https://archive.apache.org/dist/maven/maven-3/3.9.15/binaries/apache-maven-3.9.15-bin.tar.gz.sha512)
before extraction. Its dedicated reusable seed is not the ordinary
Maven cache, cannot be written by a pull request, and is created only
from successfully qualified main bytes. The fixed seed key avoids a
second copy for each POM revision. No origin metadata is edited or
synthesized; the first seed resolves dependencies genuinely over HTTPS
with strict checksums. The existing external HTTP blocker remains in force.

Online and offline validate/graph runs use the same Maven binary; any
repository-origin warning or failed command prevents publication. This
qualifies a reader-compatible cache under the unchanged strict Java 25
producer. It is not a substitute for the actual managed Java 21 job,
whose exact-key restore and absence of origin warnings must still be
verified. The root POM comment rotates the previously populated key.


The reader contract is explicitly the observed Linux / `JAVA_VERSION=21` /
`JAVA_DISTRIB=temurin` namespace. These labels describe the managed reader;
the project build still uses Java 25. There is no verified public Java,
distribution or cache-key override input for the managed outer workflow.
GitHub documents `GH_DEPENDENCY_SUBMISSION_SKIP_CACHE`, which disables caching
and does not connect the two namespaces. If GitHub changes its reader key or
path, this maintenance binding must be updated from the new original log.

GitHub's [cache policy](https://docs.github.com/en/actions/reference/workflows-and-actions/dependency-caching#cache-access-for-low-trust-workflow-triggers)
explicitly recommends a trusted push workflow to maintain caches consumed by
read-only default-branch events. Cache sharing requires matching key, version
and branch scope; the identical path and Linux compression preserve that
binding. The [automatic-submission documentation](https://docs.github.com/en/code-security/reference/supply-chain-security/automatic-dependency-submission)
describes caching as best effort. A new dependency or an evicted entry can
still require a download; the existing bounded HTTP retry policy remains
applicable. The first successful main save and a subsequent managed restore
must be observed in hosted logs; local workflow-contract tests cannot establish
that service-side result.
