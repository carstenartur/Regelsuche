# Complete target-free production campaign

Issue [#348](https://github.com/carstenartur/Regelsuche/issues/348) is implemented as one pinned, unattended production campaign that starts from a versioned Research Brief and ends with a deterministic feedback decision and next plan.

## Complete chain

```text
AutonomousResearchBriefV2
→ two target-free seed-generator families
→ 12 immutable UNTARGETED observation branches
→ OpenTargetConjectureMiner
→ one cross-family candidate plus one explicit zero-output rejection batch
→ fresh positive and negative holdouts
→ deterministic counterexample search
→ project-internal novelty
→ target-free proof obligation
→ symbolic equivalence result
→ conservative lifecycle handoff
→ factual feedback/reallocation
→ deterministic empty next plan
→ complete campaign manifest
```

The retained candidate is:

```text
(A + 2)*x + A*x → (2*A + 2)*x
```

It is supported by all twelve observations from both configured generator families. A predeclared pair with identical parameters and only an alpha rename is retained as `alpha-distinct-support<2` rejection evidence and creates no candidate branch.

## Feedback semantics

The feedback decision consumes only hashes and receipts already produced by earlier stages.

The next plan contains zero decisions because:

- the candidate branch completed every configured Autopilot stage;
- the alpha-equivalent cluster was rejected;
- no eligible incomplete Autopilot branch remains.

Unused budget remains visible as `remaining`. It is not silently converted into executed or skipped work. An empty next plan therefore means `CAMPAIGN_COMPLETE`, not missing execution.

Promotion, Public Evidence, external novelty and formal proof remain `NOT_EVALUATED` and outside Autopilot completion.

## Complete resource ledger

`regelsuche.autonomous-campaign-resource-ledger/v2` combines the factual receipts for every configured non-time resource:

- generated states, explored states and observations;
- mining batches and candidates;
- validation checks;
- counterexample attempts;
- project-novelty comparisons;
- proof attempts;
- lifecycle handoffs.

Every entry satisfies:

```text
configured = executed + skipped + remaining
```

Each entry references the exact source receipt hash.

## Gradle reproduction

```bash
./gradlew :regelsuche-autopilot:runProductionCampaign
```

The complete evidence set is written to:

```text
regelsuche-autopilot/build/reports/autopilot-production-campaign/
```

A custom output directory can be selected with:

```bash
./gradlew :regelsuche-autopilot:runProductionCampaign \
  -PautopilotOutputDir=/absolute/output/path
```

## Docker reproduction

Build the dedicated Java 25 runtime image:

```bash
docker build -f Dockerfile.autopilot -t regelsuche-autopilot-campaign .
```

Run it with an output directory mounted at `/output`:

```bash
mkdir -p build/autopilot-docker-output
chmod 0777 build/autopilot-docker-output
docker run --rm \
  -v "$PWD/build/autopilot-docker-output:/output" \
  regelsuche-autopilot-campaign
```

The image contains the Maven-packaged Autopilot JAR and runtime dependencies.
Its entry point forwards the campaign arguments to
`AutonomousProductionCampaignMain`, including `--compare-controllers`.

## Maven verification

Run the following command in a Git checkout with JDK 25, Maven and Docker.

```bash
mvn -B -ntp -Pfull,autopilot-container -pl regelsuche-autopilot -am verify
```

The product CI enables this profile. The Git-free archive lifecycle omits it
because the image context requires the tracked source inventory. The Failsafe
test compares local and container outputs byte for byte, including a separate
controller comparison.

`CampaignSchemaControls` copies the already compared local campaign to an
offline worker built from `Dockerfile.maven-verification`. It runs
`scripts/verify-autopilot-production-campaign.py` with jsonschema 4.25.1
against five schemas. It requires the success marker, 37 required files
and 36 manifest artifact roots. Three negative controls must fail for their
specific reasons. They introduce an invalid solver status, a validly formatted
but mismatched obligation hash and the obsolete `proof-obligation.json` file.
Only disposable copies change. The checks reuse the same campaign outputs.

## Verifying retained Gradle output

```bash
./gradlew :regelsuche-autopilot:verifyAutopilotProductionCampaign \
  -PautopilotOutputDir=/absolute/output/path
```

Omit the property for the default output. Relative paths resolve from the
Autopilot module. This task runs `runProductionCampaign` and the same Docker
JUnit test as Maven. Schema validation runs once in the offline worker. Once
all checks pass, the Gradle test exports its verified local tree to a new
per-build directory under `regelsuche-autopilot/build/tmp/autopilot-verified-campaign`.
Gradle compares every retained file name and byte against that fresh export.
Missing, additional, symbolically linked or differing files fail verification.
Use a dedicated flat output directory with no symbolic links in its path.

The two producers cannot reuse cached results. A build-scoped identifier
prevents an older export from satisfying verification when the parity test
is excluded or filtered out. Maven receives no custom output path and leaves
no retained export.

## Final artifacts

The last campaign layer adds:

- `next-plan-v2.json`;
- `campaign-round-v2.json`;
- `feedback-reallocation.json`;
- `campaign-resource-ledger.json`;
- `production-campaign-manifest.json`.

`production-campaign-manifest.json` references more than thirty upstream semantic artifacts by type and canonical hash, including generation, observations, mining, rejection, lineage, validation, counterexample, novelty, proof, lifecycle, feedback and budget evidence.
