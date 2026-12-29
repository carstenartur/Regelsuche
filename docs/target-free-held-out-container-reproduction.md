# Target-free held-out container reproduction

## Reproduce the matrix

Use a clean Git checkout, JDK 25, Maven and Docker with Linux AMD64 support.
Run the discovery verification from the repository root.

```bash
mvn --batch-mode --no-transfer-progress -Pweb-workbench-image \
  -pl regelsuche-discovery -am verify
```

The Maven product job activates `web-workbench-image` on a full checkout.
In that profile, `regelsuche-discovery` binds `MavenHeldOutReproductionIT`
to Failsafe's `integration-test` and `verify` goals. Missing tests or a failed
comparison fail verification. The separate Git-free source archive job runs
the verifier unit tests and has no authority to produce a new container
receipt.

For focused verifier and build contract tests without Docker, use the test
phase.

```bash
mvn -pl maven-build-contract,regelsuche-discovery -am \
  -Dtest=MavenParallelHeldOutVerifierOwnershipContractTest,MavenHeldOutReceiptTest,HeldOutRunSeparationTest,TargetFreeHeldOutContainerReproductionVerifierTest \
  test
```

## Evidence

The integration test removes stale evidence from
`regelsuche-discovery/target/reports/held-out-reproduction-v2/`. It starts two
separate checkout JVMs and a third JVM in a network-disabled Linux container.
Each of `host-a/`, `host-b/` and `container/` must contain exactly three files.

- `target-free-held-out-plan.json` records the preregistered matrix.
- `target-free-held-out-candidate-freeze.json` freezes candidates, lineages
  and work before qualification.
- `target-free-held-out-post-freeze-qualification.json` records qualification
  of the frozen candidates.

These artifacts retain their canonical v1 formats. The verifier reconstructs
the plan from the pinned preregistration. It checks row identities, input
hashes, configured work, matched-work groups and the qualification resource.
Each qualification row must refer back to the frozen candidate set, lineage
and work ledger. Copying an invalid, rehashed artifact into all three runs
still fails. The verifier rejects shared files, symlinks, extra files,
non-canonical encodings, premature disclosure and byte drift.

A successful run leaves `container-image-id.txt` and
`reproduction-manifest.json` in the report directory. The manifest binds
the commit, six cases, four policies, six checkpoints, 144 rows, each
artifact's byte length and SHA-256, the common artifact-set hash and both
byte comparisons. Its content hash and the exact
[v2 schema](schemas/regelsuche-target-free-held-out-container-reproduction-v2.schema.json)
are checked alongside the environment and image identities. The verifier
validates the generated document offline and reads back the mandatory
manifest byte for byte.

## Container identity and isolation

The checkout commit must agree with `REGELSUCHE_AUTHORITY_GITHUB_SHA` when
set. The build context contains a Git archive of that commit and the pinned
[v5 Maven Dockerfile](../reproduction/environments/v5/Dockerfile.reproduction).
Its [environment descriptor](../reproduction/environments/v5/environment.json)
pins the Temurin base image digest, Dockerfile digest and Maven 3.10.2
distribution checksum. Only dependency resolution during the image build
requires network access.

The test reads the image ID emitted by `docker build --iidfile` and checks
the actual image ID, platform, user and revision label. It creates a
container by that ID with `--pull never --network none` and UID 10001.
The entry point runs `TargetFreeHeldOutMatrixRunner` directly from the
packaged runtime dependencies. The test inspects the container before
startup, checks the exit code, copies the fresh `/out` files and removes
the container and its volume. The receipt must match the inspected image
ID even after the run.

## Historical receipts

The [v1 receipt](schemas/regelsuche-target-free-held-out-container-reproduction-v1.schema.json)
retains its original Gradle distribution checksum, frozen Dockerfile and
base-image identity. Use the original commit to reproduce historical
evidence. The Maven product job issues a separate
`regelsuche.target-free-held-out-container-reproduction/v2` receipt.

## Claim boundary

A green receipt establishes exact byte reproduction for the frozen matrix, one
repository revision, the checkout JVM environment and the declared
`linux/amd64` container. It does not establish external mathematical novelty,
global optimality, universal policy superiority, equal CPU cost, or
reproducibility on every operating system and architecture.
