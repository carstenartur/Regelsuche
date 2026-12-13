# Independent autonomous-discovery reproduction

Regelsuche packages the qualified autonomous-discovery walkthrough as a frozen,
independently executable artifact. The repository verifies deterministic
packaging, artifact integrity, fail-closed receipts and isolated container
execution. External mathematical novelty and independent third-party
attestation remain separate claims.

## Authoritative checkout commands

The current contract is owned by Maven, JUnit/Testcontainers and checked-in
independent verifiers. It runs from an ordinary clean Git checkout or the
registered Git-free source archive:

```bash
mvn -Pfull verify
```

`MavenPublicReproductionIT` generates the qualified walkthrough, builds the v5
artifact twice into isolated output directories and verifies the complete
lifecycle. It builds the distributed `independent-reproduction` Docker target
from that actual artifact and runs it with the evaluated network disabled.
The source builds package only the required modules; they do not rerun the
product suite. Each host-built comparison classpath runs separately inside the
pinned verifier, which supplies the external SymPy and Z3 baselines; no host
Python installation is needed. The third comparison still uses the independently
container-built classpath, and all three result trees must match. See the
[complete migration and coverage map](maven-verification-migration.md).

GitHub Actions is only a provisioning and artifact-retention adapter. It does
not define expected files, hashes, negative cases, receipt semantics or Docker
execution policy.

## Generated outputs

The current lifecycle writes below
`regelsuche-quality-aggregate/target/reports/maven-public-reproduction/`:

- `independent-artifact-v5.tar.gz` — the verified distributed bundle;
- `independent-controls/controls/lifecycle-verification.json` — machine-readable lifecycle result;
- `independent-controls/controls/lifecycle-summary.md` — verification summary;
- `walkthrough/first`, `second` and `container` — independently reproduced walkthroughs;
- retained positive and negative reproduction receipts.

The two temporary artifact trees and archives must be byte-identical before the
one distributed copy is retained. The archive uses the
single canonical top-level directory
`regelsuche-independent-reproduction/`. Absolute paths, traversal entries,
duplicate members and symbolic or hard links are rejected.

## Frozen input identities

The artifact manifest binds:

- the exact Git commit, development or published release label and deterministic
  source archive;
- the digest-pinned Eclipse Temurin 25.0.5.1_2 image definition;
- the Maven 3.10.2 distribution URL and SHA-512;
- a complete Git commit/tree witness and source-archive membership;
- operating system, architecture, runtime user and network policies;
- proof-backend identity, version, invocation and retained result;
- Research Brief, inventory, model, candidate lineage, qualification suite and
  split identities;
- expected semantic roots and all portable exact-byte paths;
- schemas, public commands, license, citation and CodeMeta metadata.

The current Maven gate creates a
`DEVELOPMENT_READY_FOR_INDEPENDENT_EXECUTION` artifact named
`development-<commit>`. It does not infer a published-release claim from a version
or tag. Historical formats retain their own original release-status rules.

Current builds use the [v5 environment descriptor](../reproduction/environments/v5/environment.json).
It binds Maven 3.10.2, the pinned Temurin base digest, the v5 Dockerfile and both
v5 schema hashes. Its predecessor entry identifies the frozen v4 contracts.
Retained v4, v3, v2 and v1 artifacts carry Gradle 9.9.3, 9.9.2,
9.9.1 and 9.7.1 respectively; all retain their original schema and Dockerfile
bytes. Verification selects the environment by artifact version, including the
original receipt schema when a missing or corrupt manifest requires a negative
receipt. See [reproduction environment maintenance](reproduction-environment-maintenance.md).

## Determinism and source-state guarantees

The builder fails closed unless:

- the requested revision matches the registered raw Git commit;
- the registered file set reconstructs that commit's complete tree and the source bytes match;
- the Maven distribution URL and digest match the frozen contract;
- the container base image and index digest match the frozen contract;
- the walkthrough and every required source, schema and launcher file exist as
  regular non-symbolic files.

The checkout-owned verifier repeats these checks independently. Negative
controls change the revision, a blob, membership, executable mode and archive
path. It also temporarily changes a registered source file and restores its
bytes, proving that current source changes cannot be hidden behind the receipt.

## Output ownership and marker safety

`reproduce.sh` treats an output directory as owned only when it is empty or
contains the exact regular marker
`.regelsuche-independent-reproduction-output`. A wrong marker, a symbolic
marker or an unrelated populated directory is rejected. Negative tests retain
unrelated sentinel files, so a failed run cannot silently erase user data.

The Maven adapter transfers container output through Docker's archive API and
rejects links, duplicate members and escaping paths before accepting the files.
Temporary source and product workspaces are removed by the test lifecycle.

## Container and network boundary

The Testcontainers contract builds the real artifact Dockerfile and target,
not a test-only substitute. The evaluated run:

- executes as the image's non-root `reproducer` user (UID 10001);
- executes the already packaged Java product without invoking a build tool;
- has Docker network mode `none`;
- drops every declared Linux capability;
- enables `no-new-privileges`;
- retains the declared PID limit;
- writes the declared output tree; no source checkout is mounted writable.

Dependency resolution is confined to the image build and is explicitly distinct
from the evaluated campaign. The evaluated run has no undeclared repository,
database, service or network dependency.

## Independent execution from the artifact

The extracted artifact requires Bash, Python 3.11 or newer,
`jsonschema==4.25.1` and Docker 24 or newer. Install the pinned validator, then
run the public launcher:

```bash
python3 -m pip install jsonschema==4.25.1
./reproduce.sh --output /path/to/reproduction-output \
  --environment-id anonymous-independent-run
```

The launcher verifies the immutable input before building or executing the
container. The complete observed evidence, logs and
`reproduction-receipt.json` remain under the selected output directory on both
success and failure.

## Receipt semantics

The v1–v5 receipt schemas each bind the corresponding artifact manifest.
Receipts retain the following fields.

- semantic and complete hashes of the artifact manifest;
- expected and observed exact-byte roots;
- every missing, differing and unexpected path;
- expected and observed semantic roots and required statuses;
- input-verification failures and execution exit code;
- non-semantic environment diagnostics;
- `EXACT_BYTE_REPRODUCED`, `SEMANTICALLY_REPRODUCED` or `NOT_REPRODUCED`;
- semantic, reproducer-attestation and complete receipt hashes.

Timestamps, platform diagnostics, Docker version and the locally resolved image
ID are retained but excluded from semantic identity. The lifecycle verifier
proves that changing only those fields preserves `semanticReceiptHash` and
`reproducerAttestationHash` while changing the complete receipt hash.

Missing artifact input, an unreadable manifest and unexpected observed paths
all produce explicit machine-readable receipts. They are never normalized away
or converted into an apparent exact reproduction.

## Threat model

The checkout contract is designed to detect accidental drift and deliberate
substitution of the revision, worktree, manifest, expected files, archive
layout, output marker, launcher requirements, receipt roots or retained
statuses. It does not claim protection from a compromised host kernel, Docker
daemon, Git client, dependency registry, signing key or hardware platform.
Those trust anchors must be governed separately by an independent reproducer.

## Claim boundary

A green local or CI run establishes that maintainers can deterministically
package and reproduce the declared result under the frozen contract. It does
**not** establish external mathematical novelty, formal proof beyond the
retained backend evidence, publication acceptance or independent attestation.

Until a person or organization uninvolved in the evaluated implementation runs
a frozen public artifact on separately administered infrastructure and retains
or publishes the first receipt, `externalAttestationStatus` remains
`NOT_COLLECTED` and the independent-execution criterion remains open.
