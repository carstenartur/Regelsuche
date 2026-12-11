# Maven migration status

Issue [#632](https://github.com/carstenartur/Regelsuche/issues/632) reduces the
required developer toolchain to:

1. JDK 25;
2. Maven 3.9.9 or a newer Maven 3.x release;
3. Docker only for tests that require a real database, browser, solver or other
   external runtime.

Python, Bash, Perl, Node, npm and Gradle are not part of the target host-side
build contract. During the migration Gradle remains temporarily present only so
that the existing protected gate can verify each Maven tranche before the
single authoritative build is switched.

## Phase 1 scope

The first Maven reactor covers a coherent Java/JUnit core slice:

- `regelsuche-core`;
- `regelsuche-egraph`;
- `regelsuche-search`;
- `regelsuche-validation`;
- `regelsuche-math-algorithms`;
- `maven-build-contract`.

It compiles all main sources in these modules and runs their existing JUnit
Jupiter tests with Maven Surefire. The build-contract module additionally checks
that:

- the declared reactor modules and parent relationships are complete;
- Java 25 and the Maven 3.9.x range are fail-closed through Maven Enforcer;
- JUnit is executed through a pinned Surefire version;
- Maven POMs do not activate plugins or executables that introduce host-side
  scripting runtimes.

## Reproduce this tranche

From a source checkout or source archive:

```text
mvn --batch-mode --no-transfer-progress test
```

A focused module run including required upstream modules is:

```text
mvn --batch-mode --no-transfer-progress \
  -pl regelsuche-search -am test
```

The build-contract test can be run alone with:

```text
mvn --batch-mode --no-transfer-progress \
  -pl maven-build-contract -am \
  -Dtest=MavenBuildContractTest test
```

No GitHub API, Git checkout metadata or host-side interpreter is used by these
commands.

The Maven product CI also replays the **five first-slice Maven modules**
(`regelsuche-core`, `regelsuche-egraph`, `regelsuche-search`,
`regelsuche-validation`, `regelsuche-math-algorithms`) plus
`maven-build-contract` with `-am test` in a temporary directory unpacked
from `git archive HEAD`. The Maven/JUnit
`regelsuche.sourceArchiveMode=true` guard checks that `.git` metadata is
absent. Every one of the five modules must produce nonempty Surefire XML with
at least one actually executed test and zero failures or errors. The Java
contract rejects missing, empty, exclusively skipped, invalid or unsafe XML
reports, including an omitted module that was not built in the archive.
`failIfNoTests=true` separately prevents an empty Maven test phase from
passing. The clean archive prevents stale `target` outputs from masquerading
as new test execution. Git is used by the CI adapter to *create* the input
archive, not by the Maven replay. The assertions remain in Java/JUnit,
not in GitHub Actions shell commands.

The same CI source archive is additionally subjected to the Maven `full`
profile for `regelsuche-integration-tests` and its reactor dependencies:

```text
mvn --batch-mode --no-transfer-progress \
  -Pfull -pl regelsuche-integration-tests -am verify
mvn --batch-mode --no-transfer-progress \
  -pl maven-build-contract -Dregelsuche.sourceArchiveContainerMode=true \
  -DfailIfNoTests=true test
```

The second command checks the freshly produced Failsafe XML for an actually
executed Docker availability test and actual pinned PostgreSQL and Neo4j
container-backed suites. Missing reports, skipped-only tests, errors, invalid
counts, and unsafe XML fail the JUnit contract. A reachable Docker daemon
alone is insufficient: both database suites must execute. This qualification
is separate from the initial five-module Surefire replay; it is **not** a
release, a study, or evidence of mathematical validity.

This remains a **limited source-archive replay**, not a demonstration of an
entire independent `mvn -Pfull verify` product lifecycle with all evidence
producers and browser, solver and SymPy boundaries. Gradle/host-authoritative
steps still remain. The broader Maven-only criteria A–E in
[issue #749](https://github.com/carstenartur/Regelsuche/issues/749)
are therefore still open.

## JMH decision-path migration (issue #749)

The active Gradle compatibility gate now invokes the Java/JUnit
`JmhRegressionV3Main` on JDK 25 with the six-warmup v2/v3 policy pair.
Its mandatory `testJmhRegressionVerifier` characterization also delegates
to a native JUnit task. The same Maven test launches the production Java CLI
for all 17 cases captured from the unchanged historical Python command,
with the child `PATH` set to an empty directory to check command discovery.
It verifies
every exit code, complete JSON and Markdown report, and the absence of
reports for invalid policies. A wiring guard rejects restoring the retired
Python `Exec` dependency. The historical scripts and their original input
metadata remain immutable comparison sources; the Java tests consume frozen
expectations instead of requiring that interpreter during verification.
See [CLI parity and reproduction](performance-history.md#required-cli-characterization).

The JMH producer, other quality gates and their host-side harnesses still
require separate migration. Missing, inconclusive and failed data remain
non-green. The ordinary affected-module `verify` lifecycle retains its two
original CI decision replays. This is a bounded step toward Maven ownership;
it does not establish that `mvn verify` has replaced all CI decision paths.

## AI knowledge artifact verification (issue #749)

The required structural and semantic artifact check now runs
`AiKnowledgeArtifactsMain` on Java 25. Its compatibility task delegates to
the same Java/JUnit controls executed by Maven. Twelve required files,
strict JSON field uniqueness, evidence, schema-v3 measurements and actual
capability/context-pack membership retain their existing checks. The native
extractor, its lifecycle, context budget and method-hotspot gate remain in
place.

The frozen fixture records 97 outcomes from the unchanged historical Python
verifier. Java preserves 95 decisions and their normalized diagnostics,
including its exact non-finite number tokens at top level and inside objects.
Two explicit corrections reject `null` in `evidence.json` and
`complexity.json`: those values previously bypassed the respective required
checks. Eleven representative artifact cases run through the real Java CLI
with no executable discoverable through `PATH`; Maven does not invoke Python
to generate its expected results. Changed main and test sources compile with
`-Xlint:all -Werror`.

After a real native extraction, Maven can verify the retained files without
running or replacing their producer:

```text
mvn --batch-mode --no-transfer-progress -pl regelsuche-quality \
  -Pverify-ai-knowledge-artifacts \
  -Dregelsuche.aiKnowledge.artifactRoot=/absolute/path/to/ai-knowledge verify
```

This is a read-only replay against the checkout's coverage contract, not a
new measurement or an accepted complexity baseline. It retires the two
required Python artifact-verification entry points; the remaining
Gradle-owned producer and other host tools still keep #749 open.
The [recorded qualification](maven/ai-knowledge-java/README.md) retains the
source hashes, original test output and native decision reports.

## Split CI coverage decision (issue #749)

The required `verification` job uses the `verify-cross-authority-coverage`
Maven profile and Failsafe to join the isolated SymPy JaCoCo XML and apply the
existing coverage policy to all retained module reports. It writes the
canonical JSON and Markdown consumed by the existing coverage publisher and
evidence collector. The Gradle/SymPy measurements and Pages renderer remain
part of the current CI workflow. See the
[coverage evidence replay command](quality-acceptance-evidence.md#ci-retention-and-remaining-acceptance).

## Transitional verification

The frozen candidate-independent benchmark preregistration is now checked only
by `MavenCandidateIndependentBenchmarkContractTest`. Its former host Python
verifier has been removed. The existing Gradle task is a compatibility alias
to the Maven build-contract slice, so the active transitional CI and a local
Maven run use the same strict JSON, visibility, budget and split-isolation rules.
The retained corpus has the unchanged canonical SHA-256
`b1b37434b731d915a6ea206a22b9a3d7d36a0214f519e9cfa83c24bd0a8f8bca`.
This retires one host interpreter decision path; the other evidence producers
listed below and their Gradle/host bindings still require migration.

Until all modules and evidence gates have moved, the existing Gradle `check`
invokes this Maven reactor as a transition guard. That does not make Gradle part
of the target architecture; it prevents a Maven POM from drifting while the
remaining modules are migrated.

The migration is not complete until:

- every Java module is present in the Maven reactor;
- integration tests run through JUnit Jupiter and Maven Failsafe/Testcontainers;
- existing Python and required shell verifier logic has moved to Java/JUnit;
- CI invokes Maven directly;
- Gradle files and the Gradle wrapper are removed.

## External runtimes

A non-Java implementation such as PostgreSQL, Neo4j, Chromium, SymPy, Z3, cvc5
or Lean may run in a pinned Docker image. JUnit/Testcontainers must own startup,
resource limits, timeout, input/output binding and result classification. The
developer must not install those systems or their implementation languages on
the host.

## Managed Maven dependency-submission cache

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
