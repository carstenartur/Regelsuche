# Supply-chain evidence

The versioned v1 inventory contract described here remains unchanged. The
additional required [offline vulnerability gate](supply-chain-vulnerability-evidence.md)
now binds a complete retained Maven advisory snapshot and a pinned scanner in
a separate evidence schema. It does not reinterpret historical v1
`NOT_EVALUATED` reports.

## Current Maven authority

The current full checkout lifecycle is:

```bash
mvn -Pfull verify
```

The parent POM binds `maven-dependency-plugin:tree` to `prepare-package`.
Every reactor project writes an unfiltered JSON dependency tree to its own
`target/reports/quality/supply-chain/dependency-tree.json`, with append and
verbose output disabled. The resolver version is bound by the Maven inventory
policy. The final `regelsuche-quality-aggregate` module runs
`MavenSupplyChainIT` as a mandatory Failsafe integration test, using the
reactor start timestamp. The Java producer refuses missing, stale or
foreign-coordinate graphs and records the source and POM hashes for each
module. The aggregate consumes these files rather than resolving another
project's runtime classpath. It produces under
`regelsuche-quality-aggregate/target/reports/quality/supply-chain/`:

- `bom.json` — the raw aggregate CycloneDX 1.6 document;
- `dependency-inventory.json` — a canonical component and dependency-graph view;
- `supply-chain-evidence.json` — policy, inventory hashes and accounting;
- `supply-chain-evidence.md` — a compact human-readable summary;
- `resolution-inputs.json` — source and POM hashes, module identities and resolver policy binding.

The same current Maven producer is used in the fast preflight. The
`MavenDependencyInventoryTest` verifies deterministic generation and rejection
of stale, missing, foreign, unresolved and symlinked graph inputs.
`MavenParallelSupplyChainEvidenceContractTest` guards the current per-project
producer and final mandatory join, including negative checks for filtered,
shared-output and accumulated graph exports. The real reactor execution remains
the authority, not the structural contract alone.

## Historical Gradle inventory v1

The historical checkout Gradle entry point was
`./gradlew verifySupplyChainInventory`, producing the first four reports
under `build/reports/quality/supply-chain/`. Its original project-lock and
aggregate-file ownership contract is retained at the
[versioned source revision](https://github.com/carstenartur/Regelsuche/blob/73cf3f017788ef5c8b3b02d59ce8f39eccc3166a/maven-build-contract/src/test/java/de/regelsuche/build/MavenParallelSupplyChainEvidenceContractTest.java).
The Gradle-specific assertions describe the historical producer, not the current
Maven ownership model.

The historical raw document was generated directly from Gradle's resolved
component graph. No separate SBOM plugin-resolution path was introduced.
Generated UUID serial numbers, wall-clock timestamps and environment-specific
build-system references were omitted. The Java verifier independently
normalizes component and dependency identities and rejects unknown graph
references. The Maven control replays the original 148-component inventory
from [accepted CI run 44804422507](https://github.com/carstenartur/Regelsuche/actions/runs/44804422507),
checking both canonical report files byte for byte. Historical inventory
bytes, policies and evidence claims are unchanged.

Synthetic verifier tests additionally prove that even an externally supplied raw
CycloneDX timestamp cannot alter the canonical inventory or evidence identity.

## Checkout path trust boundary

The policy file, raw BOM and generated report directory must remain inside the
selected checkout. The verifier checks the lexical checkout-relative path before
canonicalization, rejects symbolic path components for every input and output
directory, and refuses to replace symbolic output files. This prevents a tracked
or locally introduced symlink from redirecting evidence reads or writes outside
the checkout. The synthetic verifier suite covers repository-root, BOM, policy,
output-directory and output-file symlink cases.

## Vulnerability boundary

The v1 inventory alone does **not** claim that the listed dependencies are free
of known vulnerabilities. The separate required
[vulnerability gate](supply-chain-vulnerability-evidence.md) now binds provider,
revision, creation time, SHA-256, licenses and a pinned scanner execution. It
fails closed for unknown/ambiguous severity or scanner failure and permits no
suppressions.

This inventory schema still states `NOT_EVALUATED`; its meaning is not changed
retroactively. Read the separate snapshot-bound decision and its complete
retained run for vulnerability evidence. The
[acceptance collection](quality-acceptance-evidence.md) binds both without
turning SBOM generation into a security assessment.
