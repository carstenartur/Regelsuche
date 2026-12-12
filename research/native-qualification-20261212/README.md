# Native qualification after the accepted-main reference

The complete native lifecycle and both current repository gates **pass** on
`974749eec91437444c5b0c5850c83da4bddc1033`, tree
`fa1f8eded6219ca36d1e355da385a19cdd27d36d`. This is research integration
`c46046ea` with the separately qualified
[accepted-main reference](../../../ai-knowledge/baseline-history/2026-12-12-main-31094538/README.md).

| Check | Result |
| --- | --- |
| Original complete `AiKnowledgeRunner.verify` | Exit 0; absolute, trend, claim, knowledge and native artifact checks passed |
| Current Java artifact and semantic-coverage verifier | Exit 0 |
| Current Java hotspot gate | Exit 0; 17 retained hotspots, zero violations, zero exceptions |
| Context units | 1,225,005 against accepted 1,211,445 |
| Context increase | **13,560**, within the unchanged **15,000** allowance |
| Concept radius / normalized context debt | 159 / 12.67 |
| Measured methods / maximum cognitive and cyclomatic complexity | 37,185 / 64 and 33 |

The extractor is the unchanged **0.1.10**, commit
`b409bed957c31d63ce7b6ef37205890f0f0ebd9a`. All 37 original core sources and
19 runtime dependencies were hash-verified and freshly compiled. Five current
repository gate sources were freshly compiled with Java 25, `-Xlint:all`,
`-Werror` and `-proc:none`. The original scanner's scope, exclusions and
nested-type limitations are preserved. No selector, threshold or policy changed.

The source inventory binds all **10,216 tracked blobs**: 10,214 byte-exact and
two explicitly verified `.bat` CRLF conversions. The measured source remained
clean and unchanged throughout execution. All JVM steps ran serially; no new
broad product test matrix was run.

[Qualification](qualification.json), [exact commands](commands.json),
[tool bindings](tool-verification.json), [policy bindings](policy-verification.json)
and [complete source inventory](source-verification.json.gz) record the scope.
[The full native package](native-complete.zip) retains every original generated
report and context pack, compiled runtime, logs, launcher and orchestration.
[Its manifest](native-complete-manifest.json) verifies every retained member.
The original [check](check.json), [trend](trend.json), [snapshot](metrics-snapshot.json),
[complexity](complexity.json.gz) and [hotspot decision](hotspots.json) are also
available separately.

The later root commit `15099e86` changes only two graph-receipt metadata files
and arrived after this execution started. It was not measured here; its exact
[source boundary](later-metadata-boundary.json) is retained. The green result
belongs to the tree named above. Subsequent metadata, this report and later
benchmark documentation remain subject to the final hosted gates. This local
native qualification does not replace those gates or assert a benchmark gain.
