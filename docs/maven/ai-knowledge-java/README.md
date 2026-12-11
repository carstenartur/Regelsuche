# Java verification of native AI knowledge artifacts

The required structural and semantic verifier now runs in Java/Maven. The
native extractor still produces the files, applies its measured schema-v3
policy and owns the existing trend decision. The separate method-hotspot
gate and all numeric policy values remain unchanged.

## Recorded qualification

[qualification.json](qualification.json) binds the exact tested source
tree and individual input bytes.
[qualification.zip](qualification.zip) retains the original Maven log,
JUnit XML, negative Maven control and full native decision reports.

| Check | Recorded result |
| --- | --- |
| Complete quality-module Surefire suite | 317 cases: 315 passed, 2 existing optional cases skipped |
| Failsafe replays | Both original JMH decisions and one real native artifact replay passed |
| Frozen historical verifier observations | 97 cases: 95 preserved decisions, 2 explicit corrections |
| Actual Java CLI with no host tools in PATH | 11 artifact cases and 3 argument cases passed |
| Explicit Maven profile without its input | One executed failure, zero skipped cases |
| Strict Java 25 compilation | All 36 module main sources and all 4 changed test sources passed |
| Full native extraction against accepted e5b reference | 1,148,700 context tokens; increase 9,290 within unchanged 15,000 limit |
| Method-hotspot gate | 17 current hotspots, zero violations |
| Same native output through historical and Java verifiers | Both passed |

The two corrected decisions concern literal JSON `null` in `evidence.json`
and `complexity.json`. The old verifier skipped their required checks.
The new verifier rejects them explicitly. The historical source file is
unchanged and SHA-256-bound by the frozen fixture.

The parser also preserves the historical non-finite token set exactly:
`NaN`, `Infinity` and `-Infinity`. The measured debt check still rejects
non-finite debt. Jackson's additional `+INF`, `-INF` and `+Infinity`
spellings are rejected at every nesting depth. Quoted strings remain strings.
Expected outcomes come from the frozen original Python observations; no
Python interpreter runs as part of the required Maven tests or Java CLI.

## Reproduction and boundaries

Run the normal affected-module lifecycle on Java 25:

```text
mvn --batch-mode --no-transfer-progress -Pproduct-reactor -pl regelsuche-quality verify
```

The existing supply-chain tests independently require their pinned scanner.
The recorded offline run reused the already provisioned executable and
verified its unchanged pin; it did not replace the scanner or its database.

After an actual native extraction, add
`-Dregelsuche.aiKnowledge.artifactRoot=/absolute/path/to/ai-knowledge`
to activate the read-only Maven replay. Explicitly selecting
`-Pverify-ai-knowledge-artifacts` without this input fails.
Input artifacts and the coverage contract remain byte-for-byte unchanged.

The Gradle compatibility task graph was reviewed, but no local Gradle
execution is claimed. The normal CI still qualifies that adapter and the
remaining producer lifecycle. [The broader Maven migration](../../maven-migration.md#ai-knowledge-artifact-verification-issue-749)
remains open. Accepted reference updates are qualified separately; this
verifier does not derive or relax them.

## Integration with the current main branch

[The separate integration receipt](main-integration/qualification.json) and
[original reports](main-integration/qualification.zip) record the repeated
complete Maven quality suite after incorporating main `f77e2390` and the
independently accepted main reference in PR #1651. The verifier sources,
tests and frozen observations remain byte-identical. PR #1643 and #1651
are explicit merge dependencies. The earlier measurements above retain
their original source and reference bindings.
