# Maven verification and current-source reproduction

The authoritative routine build is `mvn -Pfull verify`. Its host needs JDK 25,
Maven and a reachable Docker daemon. Python, OpenSSL and Z3 used by the remaining
independent validators run inside `Dockerfile.maven-verification`; they are not
additional host installations. A missing Docker daemon or missing evidence is a
failure, not a skipped qualification.

The ordinary Maven reactor owns the product tests. The final aggregate module
owns checks that need products from several earlier modules. A Gradle task name
is retained below only to identify the assertion being migrated.

## Coverage of the remaining Gradle-only assertions

| Former entry point | Maven owner | Preserved assertion and evidence |
| --- | --- | --- |
| `verifyDomainLifecycleHandoffEvidence` | `MavenScriptEvidenceIT` | Existing schema/hash/linkage verifier consumes the current Discovery and Autopilot lifecycle exports. Every input file must have been produced after this reactor started. |
| `verifyDomainGenericQualificationEvidence` | `MavenScriptEvidenceIT` | The existing Java `DomainGenericQualificationMain` runs in two separate JVMs to produce complete qualification trees with three clean domain runs each. The Maven test verifies both retained product trees and requires identical path inventories, types and bytes, and rejects shared physical files (including cross-name hard links). The existing independent Python verifier checks schemas, source linkage and rejection controls on both trees. The no-argument domain qualification shell wrapper delegates to the full Maven lifecycle. |
| `generateCapabilityStatusForVerification`, `verifyCapabilityStatus` | `MavenScriptEvidenceIT` | The checked-in capability JSON, Markdown and linked claim text must still equal regeneration from the current qualified release report and newly generated domain evidence. `--check --check-docs` is retained. |
| `verifyWorkbenchCertificateApi` | `MavenScriptEvidenceIT` | The original OpenAPI certificate schema controls run unchanged in the verifier container. |
| Plugin index, artifact trust and trust-store revision validators | `MavenScriptEvidenceIT` | The existing Python validators still inspect schemas, canonical hashes, signatures and negative controls over current App output. |
| Plugin index and trust-store revision determinism tasks | `PluginEvidenceDeterminismTest` in App | The exact existing Java evidence producers run twice. The output is cleared between runs; the complete JSON file set and every byte must match. A missing second output cannot reuse a first-run file. |
| `verifyDiscoveryChallengeDevelopmentPilots` | `MavenScriptEvidenceIT` | The same three pilots and required methods are checked in fresh Maven JUnit XML. The rational-assumption pilot uses the existing checked-proof container's actual Z3 report; the other two use Surefire. Method names must belong to the registered class. Missing, skipped, failed or errored methods fail; no nested tests are scheduled. |
| JMH precision study v1, v2 and JAR identity controls | `MavenScriptEvidenceIT` | The original finite Python process, policy and ZIP controls remain. These controls start no benchmark campaign. Actual Maven JMH authorities remain separate. |
| Four completed one-time JMH precision workflow jobs | `.github/historical-workflows/ci-jmh-precision-v1-v2.yml` plus Maven protocol contracts | The original job definitions are retained unchanged outside active workflows. Their protocol tests read that archive and also require that active CI does not contain those completed jobs. This preserves historical instructions without an active Gradle setup or invocation. |
| `verifyComparativeBenchmarks` | `MavenPublicReproductionIT` | Two independently packaged source copies and a separately built container reproduce the public bundle. Existing Python validation and complete file/byte comparisons remain. Hidden-rule comparison, shared rewrite fragment and all three preparation panels retain their additional byte checks. The public bundle still has its original historical-evidence meaning. |
| `scripts/verify-python-client.sh` | `MavenPythonClientDistributionIT` | The no-argument wrapper runs `mvn -B -ntp -Pfull verify` from the checkout root. The worker uses `Dockerfile.external-python` to build one fresh wheel and install it in a clean environment. It checks the unit suite, the offline proof, the live client against the packaged Java launcher and the external Java example. Reports remain in `build/reports/python-client/`. |
| `verifySolverPortfolioEvidence` | `MavenPublicReproductionIT` | The existing portfolio Java producer executes real SymPy/Z3 in the offline worker. Z3 4.8.12 and the original schema, outcome and hash controls are required. |
| `verifyReleaseReadinessDockerReproduction` | `MavenPublicReproductionIT` | Qualified release readiness is generated from current App hidden-rule output in the source builds and independent container. The existing Java evidence verifier and full file/byte comparison remain. The main reactor's own qualified release readiness gate also remains. |
| SAFE runtime input verification, product qualification, forgery control and reproduction | `MavenPublicReproductionIT` | The original fixed input writer, independent leaf/program verification, CLI/HTTP observations, fresh replay, expiry controls and self-consistent forgery rejection are retained. The complete canonical artifact trees from two independent host Maven builds and a container Maven build must match. Python orchestration executes the actual distributed Maven product in offline workers. |
| `verifyIndependentReproductionArtifact`, `independentReproductionContainerTest` | `MavenPublicReproductionIT`, reproduction format v5 | Two complete bundles and their archives must be identical. The distributed v5 source artifact is actually built with Maven in its own pinned image and replays the walkthrough offline. The original security/receipt controls remain, including historical v1–v4 dispatch, wrong-environment substitution, output ownership, missing inputs, corrupted manifests and extra observations. |
| `authorizedShowcaseTrainFreeze` | Maven-produced App, followed by its existing Java authority command | The complete Maven verification finishes first. Only the reserved branch-creation event invokes the command; its existing committed authority, exact commit, run identity and single-attempt checks remain. |

Already native Maven product tests, browser/proof integrations, released SDK
consumers, JMH executions and frozen polynomial studies are reused. The native AI,
dependency graph and CycloneDX producers have their own aggregate executions.
None of these is replaced by the adapters in this document.

## Remaining legacy build inputs

Maven POMs define the current reactor and its dependency boundaries. The App
architecture tests inspect their declared production dependencies, including
profile declarations, while excluding test dependencies and dependency-management
defaults. They reject unresolved coordinates rather than silently missing an
internal dependency. The source import restrictions and permitted module edges
are unchanged. Repository-root discovery in product tests uses
`product-version.properties`, so those tests do not need a Gradle settings file
merely to find source or evidence files. The standalone Playwright host bootstrap
uses only `playwright-bootstrap/pom.xml`; its unused Gradle manifests have been
removed.

The root wrapper and remaining Gradle manifests still have concrete consumers:

| Remaining input | Consumer and required migration |
| --- | --- |
| Retained external-consumer Gradle recipes | `scripts/create-student-discovery-domain.py` emits an independent Maven starter with manifest v2. Its actual consumer check and the maintained geometric-sequence consumer use Maven, each with nine required tests, the exact runtime-module boundary and packaged JAR-byte checks. The maintained finite-difference consumer also uses Maven with its three original test identities, exact ten-module runtime boundary, packaged SDK JAR-byte checks and original CLI. The hello-rule consumer uses its existing Maven POM, retaining its two exact test identities, four-module runtime boundary, packaged SDK byte checks and original CLI. The maintained solver-adapter consumer uses Maven with the two original positive/refuted test identities, exact ten-module runtime boundary, packaged SDK JAR-byte checks and original CLI. The extension-runtime consumer uses its existing Maven POM with the original reload test, exact three-module runtime boundary, packaged SDK JAR-byte checks and original CLI/catalogue validation. The Java-optimization consumer uses Maven, runs its original self-checking program through JUnit and the CLI, and retains the exact seven-module runtime boundary and packaged JAR-byte checks. The pinned Primachsenraum consumer now uses a generated Maven POM with the five unchanged upstream tests, the ten-module Discovery boundary, packaged JAR-byte checks and original CLI. Its upstream inventory remains byte-verified; `SDK-ADAPTATION.json` binds the generated POM, Maven guide and archive version separately from `SOURCE.json`. All eight consumers in `verify-student-java-sdk-consumer.py` now run through Maven. The verifier no longer generates a Gradle init script or offers a Gradle execution fallback; the current archive qualification does not supply a Gradle executable. Its pre-cleanup inventory check requires a Maven specification for every progressive consumer. All delivered examples have Maven POMs. The current native and Python SDK archive producers exclude the root `build.gradle` and `settings.gradle` of maintained (non-pinned) examples; their checkout files remain historical compatibility inputs. The current archive producers also omit the four root Gradle wrapper files; the checkout files remain unchanged for versioned historical reproduction. The pinned Primachsenraum adaptation and upstream source identity remain unchanged. The retained pinned Gradle recipe and any remaining checkout consumers require separate retirement. |
| Root wrapper bytes bound by reproduction format v4 | `MavenFrozenReproductionEnvironmentContractTest` separately checks the four exact historical Git blobs in `reproduction/environments/v4/wrapper-fixture/` (from the v5 descriptor’s v4 predecessor `7d3a70465f40c8dfd4dcb0e25d8c7d5f20b0db6d`) and retains the current-root properties/JAR pin check while legacy consumers remain. The fixture is verification input only, not a build entry point; its batch-file blob is LF, not the CRLF checkout representation. Keep the v1–v4 descriptors, Dockerfiles and independent historical verification intact; removing current-root inputs still requires retiring the remaining active consumers. Current-source reproduction already uses format v5 and Maven. |
| Optional legacy container builds | `Dockerfile.autopilot` builds the existing campaign CLI and its runtime dependencies with Maven; the explicit `autopilot-container` Maven profile runs the original checkout-local byte-for-byte regression and is enabled in the product/Docker authority (not in the separate Git-free lifecycle). Maven `BrowserSuiteContainerIT` runs the visual regression suite directly in the pinned Playwright runtime. The isolated browser worker receives the central `config/quality/container-image-policy.json` and requires its exact single visual-image pin to match the visual policy; it no longer reads or copies a Dockerfile. `Dockerfile.visual-regression` remains a host-side image-pin descriptor for policy, Dependabot and quality evidence. The host image-policy contract still checks all three declarations. Current visual quality retention additionally captures the central image policy with its schema and nonempty file/pin inventory and the two executable test-source authorities. The original host descriptor and frozen historical retention fixture remain intact; the remaining descriptor retirement is not yet complete. The frozen SAFE-runtime and held-out reproduction Dockerfiles remain historical protocol inputs. |
| Legacy protocol and ownership declarations | The JMH CLI and warmup checks use their native Maven owners; the isolated replay includes the frozen Java CLI cases before fresh measurement. Several `MavenParallel*OwnershipContractTest` classes still read Gradle task definitions. The student-consumer cleanup contract now checks the Maven archive qualification caller. Move their assertions to the existing Maven owners or versioned protocols before removing the referenced definitions. Independent Python validators remain in their Maven verifier container. |

On 15 December 2026 the optional comparative, release-readiness and walkthrough
Gradle images were retired. `MavenPublicReproductionIT` already owns their
current-source producers, independent container execution, original verifiers
and complete byte comparisons. The obsolete release shell launchers and
image-specific tests were removed; substantive Java verifier, gallery and
reproduction checks remain. Old Gradle gate names stop with a Maven command
instead of reporting a reduced verification as successful.

The scalar script's former `--with-container` mode also depended on the retired
comparative image. Use its existing Maven owner instead:

```sh
mvn -B -ntp -Pnative-scalar-reproduction -pl regelsuche-release -am verify
```

`NativeScalarReproductionIT` builds two independent source copies and the pinned
`Dockerfile.native-scalar` worker, runs the actual SymPy reference and compares
the complete canonical file set. Reports remain under
`regelsuche-release/target/reports/native-scalar-reproduction/`.
The script's `--host-only` mode remains available for its narrower comparison.


Pinned external-consumer source snapshots and retained research protocols keep
their original build files and commands. The table concerns current dependencies
on legacy inputs; it does not authorize rewriting the source identity of those
historical artifacts. Completing the routine Maven build alone does not establish
that the wrapper and every legacy entry point can already be deleted.

## Maven dependency submission and the GitHub setting

The explicit [Maven dependency submission workflow](../.github/workflows/maven-dependency-submission.yml)
runs on pushes to `main` and by manual dispatch on `main` in
`carstenartur/Regelsuche`. It checks out the triggering commit, uses Temurin JDK 25
and the Maven dependency cache, and invokes the official
[Maven submission action at the pinned v6.0.1 commit](https://github.com/advanced-security/maven-dependency-submission-action/tree/a64327a7329c9939cf675e458452febe1894a70c)
with `-Pfull`. Its `depgraph-maven-plugin:4.0.3:graph` invocation collects the
reactor's dependency POMs; it adds no compile, test, package, install or verify
phase. Dependency or submission failures fail the job. A required internal
snapshot build would be an integration failure to investigate, not permission to
add another full build. The existing managed-submission settings preserve the
HTTPS Central repository identity and external HTTP blocker.

When enabled, GitHub's separate **Automatic dependency submission** service
recognizes the retained Gradle manifests and creates Maven and Gradle runs under
one managed workflow. Adding the explicit Maven workflow does not disable that
service. The switch therefore requires this order:

1. Let this workflow successfully submit the full Maven snapshot for a `main`
   commit. Check the submission action's successful snapshot message and the
   repository's dependency graph for that commit.
2. In repository **Settings → Advanced Security → Dependency graph**, set only
   **Automatic dependency submission** to **Disabled**. Leave **Dependency graph**,
   Dependabot alerts and Dependabot security updates enabled. The explicit Maven
   workflow continues to submit through the dependency submission API.

Observed completion on **13 December 2026**: the explicit workflow successfully
submitted the full Maven snapshot for main `220f3e6442026c65bf7e1650c7e4771dd283e4e8`
in [run 49123801697](https://github.com/carstenartur/Regelsuche/actions/runs/49123801697).
At 15:23 UTC, the separately authorized settings change was made and the live
settings page showed **Automatic dependency submission: Disabled**. Dependency
graph, Dependabot alerts and security updates remained enabled. The later
[main submission for `ad768b64`](https://github.com/carstenartur/Regelsuche/actions/runs/49140511928)
also succeeded. These are dated observations, not a guarantee of future mutable
repository settings.

A workflow commit does not change this setting. GitHub documents the
[automatic service's repository-wide setting](https://docs.github.com/en/code-security/how-tos/secure-your-supply-chain/secure-your-dependencies/submit-dependencies-automatically)
and the [explicit dependency submission API](https://docs.github.com/en/code-security/how-tos/secure-your-supply-chain/secure-your-dependencies/use-dependency-submission-api).

## Reproduction builds are deliberately smaller than product verification

For each of two independently admitted source copies, the reproduction gate runs:

```sh
mvn --batch-mode --no-transfer-progress \
  -pl app,regelsuche-benchmarks,regelsuche-release -am -DskipTests package \
  org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies \
  -DincludeScope=test -Dmaven.repo.local=/the/current/maven/cache
```

There is no `full`, `verify`, `install` or aggregate module in these nested builds.
Test classes are compiled because a small number contain the established evidence
writers; no Surefire or Failsafe suite is scheduled. The source launcher
`reproduction/maven/EvidenceReplay.java` calls exactly seven no-argument methods:
three App hidden-rule/report/source-boundary producers, three preparation-panel
producers, and the existing Track F qualification replay. These are the same
scientific producers used by the original reproduction contract. Their assertions
remain active and an exception fails the enclosing Maven integration test.

The standalone v5 image first packages only the Release dependency closure. The
public reproduction image extends that independently built source environment
with the App and Benchmarks closure. Its two base-image arguments come directly
from inspected immutable local `sha256:` image IDs, checked before Docker receives
them. They cannot select arbitrary tags or a different remote image. This lets
the walkthrough, comparative bundle, release readiness and SAFE runtime checks
share the resulting compiled artifacts and dependency cache.

The ordinary full reactor and its separate Git-free verification each still own
one actual product suite. Scientific reproduction does not grant permission to
run that whole suite again in each source copy.

Qualified release readiness completes before the additional script checks; both
finish their Failsafe result verification before the independent package builds
start. The long public reproduction execution is last, so a missing input,
invalid report or failed script stops the lifecycle before those builds.

## Source identity and format v5

`reproduction/environments/v5/environment.json` binds the new Maven environment,
schemas, Dockerfile, JDK image and Maven 3.10.2 distribution checksum. It records
v4 as its predecessor. The existing v1–v4 Dockerfiles, descriptors and schemas
are unchanged. Their format, substitution and damaged-receipt controls continue
to run; routine verification does not rebuild a current product with their old
Gradle environments.

The current source is bound to the Git commit bytes and a complete tree witness.
The existing Java source admission and archive helpers verify this before any
source build. The independent Python verifier reconstructs the Git tree and
checks every source-archive member, blob and executable mode against the same
commit witness. It permits only the explicitly witnessed archive substitutions;
a changed file, mismatched revision, omitted member, symlink or traversal fails.
This also works for a Git-free source archive without inventing a new revision.

All three runs retain the existing qualification criteria. Their new build
environment and source identity do not relabel old measurements or authorize
external novelty, promotion, public evidence, or broader SAFE-runtime coverage.

The distributed artifact retains the existing `reproduce.sh` verification and
receipt protocol. That download's standalone launcher still declares Python and
Docker in its manifest; the Maven lifecycle exercises it inside the verifier
container. Those artifact-consumer requirements are separate from the Maven host
contract above.

## Retained results and failure behavior

The aggregate module writes current-run output below:

```text
regelsuche-quality-aggregate/target/reports/maven-script-verification/
regelsuche-quality-aggregate/target/reports/maven-public-reproduction/
```

Each directory has `verification.json` with `RUNNING`, `FAILED` or `PASSED`.
The script receipt also records input SHA-256 values, the reactor start time,
every command and its exit code. The reproduction receipt records the exact
source revision/tree and inspected image IDs. Logs contain stdout/stderr for the
individual stages, so a failed producer is distinguishable from a failed byte
comparison. Earlier files cannot satisfy freshness checks.

The public reproduction directory contains `comparative`, `shared`,
`preparation`, `release-readiness`, `walkthrough`, `safe-runtime`,
`solver-portfolio`, `independent-controls`, and the one distributed
`independent-artifact-v5.tar.gz`. The two independent source copies, extracted
products and transport archives are temporary test workspaces. They are removed
by the test lifecycle; they are not new tracked evidence archives or permanent
checkouts.

The domain, source-witness, image-ID, stale-input, XML and exact-tree negative
controls have ordinary focused tests. The full Docker reproduction is required
in CI and cannot be inferred from those small tests alone.

## Reserved showcase event

After the full Maven verification succeeds, the reserved create-event job uses
the App's recorded Maven runtime classpath:

```sh
java --enable-native-access=ALL-UNNAMED \
  -cp "app/target/classes:$(cat app/target/runtime-classpath.txt)" \
  de.regelsuche.evolution.ProofCarryingShowcaseTrainFreezeAuthorityCommand
```

The command runs from the repository root with the already existing GitHub
authority environment. It is not attached ahead of Failsafe's final result check,
and it is not part of an ordinary pull-request build. Its output remains under
`build/proof-carrying-showcase/` and its own authority code rejects an already
consumed execution.
