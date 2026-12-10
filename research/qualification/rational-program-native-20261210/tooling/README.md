# Native Regelsuche hotspot qualification

This directory invokes the released native extractor through its documented
`AiKnowledgeRunner.analyze(ExtractionOptions)` facade, then compiles and executes
the unchanged `ComplexityHotspotReportMain` from the requested Regelsuche worktree.
It is a local invocation of the same native measurement and hotspot decision used
by `gradle/ai-knowledge-verification.gradle`; it does not claim that Gradle or the
complete AI-knowledge lifecycle passed.

## Pinned implementation

- Regelsuche pins `aiKnowledgeExtractorVersion=0.1.10` in `gradle.properties`.
- Extractor release tag: `v0.1.10`; commit:
  `b409bed957c31d63ce7b6ef37205890f0f0ebd9a`; source tree:
  `0cb8e41b91c831705f9c86633580181372da6e14`.
- The 37 core Java sources and service-provider resource are unchanged copies
  whose Git blob identities were checked against that release. Exact identities
  are in `source-manifest.json`.
- The release's exact JDT pin is `org.eclipse.jdt.core:3.41.0`; its resolved ECJ
  version is also `3.41.0`. No installed newer JDT was substituted.
- Java: `/workspace/scratch/946b115cffd4/runtime/jdk25-qualified`.
- Dependencies were resolved through the established Maven helper and cache
  `m2-gf8`. The resolved classpath is `native-extractor/classpath.txt`; all 22
  dependency JAR SHA-256 values are in `classpath-manifest.json`.
- Jackson 2.23.0 is the target Regelsuche version, needed only by the unchanged
  hotspot report main. It is not a replacement metrics implementation.

`NativeComplexityMain` is a thin two-argument wrapper around the public native
facade. It passes the worktree and a fresh output directory to
`ExtractionOptions.defaults`. Default Java provider selection remains `basic`;
the native complexity enrichment uses JDT ASTs, as in the released extractor.
The requested worktree's own seed/model files are used. This command does not
evaluate the extractor's global debt/quality thresholds; the downstream hotspot
decision reads the worktree's unchanged `config/quality/complexity-hotspots.json`.
Its measurement comes only from this fresh native extraction, never a historical
complexity JSON or a rewritten parser.

## Exact reusable invocation

Run only while holding the coordinated JVM slot. The output path must not exist.

```bash
timeout --signal=TERM --kill-after=10s 300s bash \
  /workspace/scratch/54920f47b396/program-ci-complexity/run-native-hotspots \
  /absolute/path/to/regelsuche-worktree \
  /absolute/path/to/fresh-output-directory
```

The script runs the native extractor, compiles the worktree's report main, then
runs that report main, sequentially. Every JVM is limited to 768 MiB. It writes
`ai-knowledge/complexity.json` and the report JSON/Markdown in `reports/` below
the selected output directory. A failing hotspot decision returns nonzero after
writing both reports.

The native classes were built with:

```bash
timeout --signal=TERM --kill-after=10s 120s env \
  BC_M2_REPO=/workspace/scratch/946b115cffd4/runtime/m2-gf8 \
  JAVA_TOOL_OPTIONS=-Djava.io.tmpdir=/workspace/scratch/946b115cffd4/runtime/generality-tmp \
  MAVEN_OPTS=-Xmx768m \
  /workspace/scratch/946b115cffd4/runtime/mvn-task -f pom.xml \
  compiler:compile dependency:build-classpath -Dmdep.outputFile=classpath.txt
```

Working directory: this directory's `native-extractor` subdirectory. That build
completed successfully in 19.015 s. It compiled the unmodified released sources
plus the thin invocation wrapper; this is not a full upstream test claim.

## First measured result

`bb2bb21-native/` and `bb2bb21-native.log` retain the first measurement of
Regelsuche product code at `bb2bb21e1d2d13b236ab17638475481bc8a0b395`.
The worktree additionally had one uncommitted strategy-index link to
`ProgramPlanTransport`; no product source differed from that commit.

The previous transport hotspot is absent. The native hotspot gate instead
reported one violation:

```text
NEW_HOTSPOT: ProgramPlanCosts.java
static Cost cost(Region source, Target target, CertificateWork work)
cognitive=34, cyclomatic=19
```

There were 17 current hotspot identities. This result is a failing native gate,
not an infrastructure failure. The known ranking transition exposed the cost
dispatcher once the larger transport dispatcher had been split.

## Final qualified result

The final clean checkout is `6fd80e9f64e872ace66c9c78ab50fb6c5c8833fb`, tree
`8154c33449460b091444082194c9ba01eb3608d4`. It retains the remote transport fix,
the separate cost refactoring, main through `7f5020e3`, and an eight-line test
helper extraction that keeps the same test and assertions.

| Source | Selected product tests | Native hotspot decision |
| --- | --- | --- |
| `bb2bb21` | 38 passed, 56.933 s | Failed: cost dispatcher, cognitive 34 / cyclomatic 19 |
| `00e74b22` | 38 passed, 55.668 s | Failed: combined scalar/scratch test, cognitive 34 / cyclomatic 13 |
| `6fd80e9f` | 38 passed, 32.304 s | Passed: 17 current hotspot identities, no violations |

Each product run had 21 successful reactor modules, no test failures, errors or
skips. The final strategy-code-reference check also exited successfully. Final
native measurements are 2/3 for `ProgramPlanTransport.check`, 4/5 for
`ProgramPlanCosts.cost`, and 0/1 for the combined test entry; its two unchanged
execution bodies are measured separately at 22/8 and 12/6.

The publishable `qualification-evidence` subdirectory contains the original
logs, reports and compiler input lists as lossless gzip files, plus exact source,
runtime-classpath and run manifests. It is separate from the 1,465-line D slice.

## Restoring the native source set

For a fresh checkout, retrieve `carstenartur/ai-knowledge-extractor` at commit
`b409bed957c31d63ce7b6ef37205890f0f0ebd9a`. Copy its `core/src/main/java` and
`core/src/main/resources` into `native-extractor/src/main/`, keeping the supplied
`NativeComplexityMain.java` and POM. Verify every copied file with `git hash-object`
against `source-manifest.json`, then use the exact Maven build command above.
The runner's absolute runtime/cache paths document this qualification host;
relocating it requires explicit path updates and a newly recorded classpath.
The full source set and compiled native classes remain in the original working
directory for immediate reuse by the coordinated E/F qualification.
