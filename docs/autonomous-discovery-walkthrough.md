# Autonomous Discovery Result Card

The autonomous-discovery walkthrough turns the supported qualified production
run into a compact JSON and Markdown result card plus generated SVG views. The
presentation is derived from retained canonical evidence and does not contain a
hand-maintained success value.

> **NO EXTERNAL NOVELTY CLAIM**
>
> The walkthrough demonstrates target-free candidate formation, project-local
> novelty checks, symbolic proof evidence, independent qualification and paired
> held-out reuse. External mathematical novelty, promotion and Public Evidence
> remain separate `NOT_EVALUATED` states.

## Current Maven reproduction

From a clean, committed checkout with JDK 25, Maven and a reachable Docker daemon:

```bash
mvn -B -ntp -Pfull verify
```

`MavenPublicReproductionIT` builds two independent Maven source copies and the
pinned format-v5 reproduction image. Each executes
`AutonomousDiscoveryWalkthroughMain`; the complete output trees must agree byte
for byte. The results are retained under
`regelsuche-quality-aggregate/target/reports/maven-public-reproduction/walkthrough/`
in `first`, `second` and `container` directories.

The Java entry point executes the supported qualified release run, verifies the
required claim boundaries in memory, writes the complete raw evidence bundle,
derives the card and exits non-zero if the autonomous-campaign claim is not
qualified. A failure leaves `walkthrough-failure.txt` and any evidence already
written in the output directory.

## Output contract

- `result-card.json` — canonical
  `regelsuche.autonomous-discovery-result-card/v1` with a self-verifiable
  content hash;
- `result-card.md` — human-readable result card generated from the same object;
- `walkthrough.md` — the result card plus a guided artifact inspection path;
- `figures/sequence.svg` — the complete evidence sequence;
- `figures/candidate-lineage.svg` — exact supporting observations and retained
  lineage root;
- `figures/paired-utility.svg` — all paired baseline/candidate explored-state
  measurements;
- `figures/representative-search.svg` — one evidence-selected held-out case;
- `evidence/` — the authoritative campaign, lifecycle, qualification and
  release-readiness artifacts.

Every result-card artifact reference carries both the semantic evidence hash
and the SHA-256 of the exact retained file bytes. Displayed counts and statuses
also name their authoritative artifact role.

## Independent verification

```bash
python3 -m pip install jsonschema==4.25.1
python3 scripts/verify-autonomous-discovery-walkthrough.py \
  --root regelsuche-quality-aggregate/target/reports/maven-public-reproduction/walkthrough/first \
  --schema docs/schemas/regelsuche-autonomous-discovery-result-card-v1.schema.json
```

The verifier rejects duplicate JSON fields, schema violations, path traversal,
missing artifacts, file-hash drift, broken semantic links, inconsistent
candidate identities, copied rather than recomputed utility summaries and any
stronger-than-authorized novelty, promotion or Public Evidence status.

## Container and gallery verification

The Maven gate above builds and runs the distributed format-v5 artifact offline,
using its source-identity and receipt checks. It compares all files with both
independent host builds and retains the independent Python schema, hash and
linkage checks. `AutonomousDiscoveryWalkthroughTest` separately checks the
current gallery SVGs and their declared hashes.

The old `Dockerfile.walkthrough` and its Gradle image test were retired on
15 December 2026. Their execution role is owned by
[MavenPublicReproductionIT](../regelsuche-quality-aggregate/src/test/java/de/regelsuche/release/MavenPublicReproductionIT.java).
The [Maven verification inventory](maven-verification-migration.md) describes the
current outputs and requirements. Historical figures, receipts and reproduction
formats v1–v4 retain their original bytes.

## Versioned gallery references

The current [exact-state v4 gallery reference](generated/autonomous-discovery-walkthrough-exact-state-v4-reference.json)
is bound to published source `eae0ce5be4e4db34a595b3947519c6fabff72ce2`.
Two fresh JVMs from that clean source produce 54 byte-identical output files;
the [complete file receipt](generated/autonomous-discovery-walkthrough-exact-state-v4-generation.json)
records every digest. Ordinary candidate qualification uses `exact-state/v1`.
The twelve baseline searches now visit 456 states in total; the corresponding
searches with the retained rule visit 32. Both versions still reach all twelve
targets, and the representative affine case remains 26 versus 3 visits.
These changed counters reflect the corrected search identity and retained
continuations; they are not evidence of a new learning gain or a speedup.
The sequence, lineage and representative figures retain their v3 bytes;
only the paired-utility figure changes. All historical v1/v2/v3 figures
and reference files remain unchanged.

The earlier [shared-core v3 gallery reference](generated/autonomous-discovery-walkthrough-shared-core-v3-reference.json)
is bound to source revision `9d046a0a113c92a8f77a3e751d1c1007ab012db4`,
which registers signed-additive normalization in the ordinary core inventory.
Its four SVGs live in `docs/generated/autonomous-discovery-walkthrough-shared-core-v3/`.
Two fresh JVMs produce54 byte-identical walkthrough files. Against exact-v2,
lineage, paired utility and representative search change; the evidence-sequence
SVG remains identical. These are public development cases under a changed shared
basis, not new held-out evidence or a lifecycle learning advantage.

The [exact-v2 reference](generated/autonomous-discovery-walkthrough-exact-v2-reference.json)
and all four SVGs in `docs/generated/autonomous-discovery-walkthrough-exact-v2/`
retain their original bytes. Their source revision
`3942c345edb1996dddfc32d4797d5ab9cdc1e4d6` introduced exact numeric AST identity.

The prior SVGs in `docs/generated/autonomous-discovery-walkthrough/` retain
all their original bytes; revision `d7b477c51aa75834596c63e8dc9a503aa928c6fa`
is the reproducible pre-migration reference. They are historical output,
not a required hash identity for the new scalar representation.

For that earlier exact-v2 migration, two separate JVM executions produced54 byte-identical output
files. Compared with the historical figures, only the candidate-lineage root
hash changes. The evidence sequence, paired utility and representative search
figures are byte-identical. No retained historical qualification is rewritten,
and these unchanged utility values establish no additional search advantage.
The container/local byte comparison and full current-gallery comparison remain
required CI checks against the current exact-state v4 reference. A standard JUnit
test additionally checks current figures and their declared hashes without Docker;
it does not replace container/local reproduction.

## Evidence sequence

```text
Research Brief
  -> Seed families
  -> Untargeted observations
  -> Aggregate candidate formation
  -> Validation and counterexample search
  -> Project novelty and proof evidence
  -> Qualification
  -> Paired held-out reuse
```

The result card is a presentation of qualified project evidence. It is not a
substitute for an external novelty review, candidate promotion or Public
Evidence review.
