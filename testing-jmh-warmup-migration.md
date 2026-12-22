# Maven authority for the JMH warmup migration controls

This bounded part of [#749](https://github.com/carstenartur/Regelsuche/issues/749)
moves the fourteen existing warmup-policy controls into
[`JmhWarmupMigrationTest`](../regelsuche-quality/src/test/java/de/regelsuche/quality/jmh/JmhWarmupMigrationTest.java).
The named Gradle compatibility task `testJmhMoreWarmupPolicy` historically delegated to the
same Java/JUnit suite. As of 2026-12-21, the two active ownership controls check the
native Maven measurement and replay path. The original Python test remains available
for read-only historical parity comparison.

The migration does not start a JMH benchmark, access a protected study, change a
policy or alter an acceptance threshold. The ordinary regression decision
continues to use `JmhRegressionV3Main`. The complete Maven-only migration remains
open because other Gradle and host-runtime producers are still required.

## Control matrix

The original migration retained every assertion from the corresponding method in
[`scripts/test-jmh-more-warmup-policy.py`](../scripts/test-jmh-more-warmup-policy.py).
The two earlier Java checks are preserved: their policy assertions are split
among rows 1–3, and their five explicit LF declarations remain in row 10.
The proof-image ignore check also corrects the historical literal `\\n` check:
actual line boundaries, including the first line and CRLF, are now checked.
The old literal guard remains, and positive/negative line controls cover the fix.
This is a transfer of the fourteen contracts, not a claim of byte-identical
reports or complete Docker/parser equivalence. The COPY reader covers the
repository's declared shell-form COPY instructions.

| Original Python method (`test_` prefix) | Java method | Preserved acceptance |
| --- | --- | --- |
| `preserves_every_historical_ceiling_and_reference` | `preservesEveryHistoricalCeilingAndReference` | Same 29 benchmark ceilings, baseline revision/digest, historical execution, declared six-warmup revision; only the declared warmup and duration fields differ. |
| `decision_semantics_unchanged_and_current_policy_content_bound` | `decisionSemanticsStayUnchangedAndCurrentPolicyIsContentBound` | All seven decision fields unchanged; exact threshold path and Git-blob SHA-1 match. |
| `publication_policy_preserves_its_own_ceiling` | `publicationPolicyPreservesItsOwnCeiling` | Publication inventory, baseline, historical measurement policy and six-warmup change match. |
| `six_warmup_inventory_passes` | `sixWarmupInventoryPasses` | The actual Java entrypoint succeeds, retains `PASSED`, all 29 rows and the exact threshold path. |
| `old_warmup_count_is_rejected_by_current_contract` | `oldWarmupCountIsRejectedByCurrentContract` | The same two-warmup rows fail the current contract and retain the warmup violation. |
| `historical_contract_still_accepts_two_warmups` | `historicalContractStillAcceptsTwoWarmups` | The historical policy accepts those two-warmup rows. |
| `precise_regression_remains_failure` | `preciseRegressionRemainsFailure` | A point at 1.2 times the ceiling with error 0.01 times the ceiling remains `FAILED` and throws. |
| `overlap_still_fails_closed_without_retry` | `overlapStillFailsClosedWithoutRetry` | A point at 1.1 times the ceiling with error 0.2 times the ceiling remains `INCONCLUSIVE`, count one, and throws after one invocation. |
| `wrong_unit_is_rejected` | `wrongUnitIsRejected` | Changing the first metric to `ns/op` remains `FAILED` and throws. |
| `autocrlf_checkout_preserves_content_bound_policy_bytes` | `autocrlfCheckoutPreservesContentBoundPolicyBytes` | A real temporary Git index and checkout with `core.autocrlf=true` restore all three policy files byte for byte; the five existing LF guards also remain. |
| `duration_contract_matches_publication_and_execution` | `durationContractMatchesPublicationAndExecution` | Publication/execution durations agree; the Maven measurement binds all five execution settings to the current policy and rejects a different section or hard-coded warmup. |
| `docker_build_stages_include_configuration_time_policies` | `dockerBuildStagesIncludeConfigurationTimePolicies` | The walkthrough Docker COPY context contains all three required policy files before the historical build boundary. |
| `maven_proof_image_retains_the_tracked_policy_context` | `mavenProofImageRetainsTheTrackedPolicyContext` | The pinned Maven proof builder copies the source, uses the full app reactor, does not call Gradle, and does not ignore policy/source directories. |
| `gradle_uses_one_execution_source_and_current_verifiers` | `mavenUsesOneExecutionSourceAndCurrentJavaVerifiers` | The Maven Failsafe owner executes both native decisions using the same fresh measurement and policies; isolated CI runs policy replay first. Negative controls reject missing decisions, verify goal, or warmup replay. |

## Runtime and reproduction

The temporary checkout in row 10 uses the repository's existing pinned JGit
version as a test-only dependency in Maven and Gradle. It needs no Git executable
and no metadata from the source checkout. The six synthetic decision scenarios
call the same Java entrypoint that writes the active JSON/Markdown reports.
Only `PASSED` returns normally; `FAILED` and `INCONCLUSIVE` must retain their
reports and throw. No retry or fallback is used.

Run the controls from a checkout or source archive with Java 25 and Maven:

```bash
mvn --batch-mode --no-transfer-progress -pl regelsuche-quality -am \
  -Dtest=JmhWarmupMigrationTest,JmhRegressionV3VerifierTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

For the migration comparison only, the unchanged historical Python suite may
be run separately with `python3 -B scripts/test-jmh-more-warmup-policy.py`.
That comparison is not part of the Maven lifecycle or the delegated Gradle task.
Neither of the migrated ownership controls reads legacy Gradle build definitions.
Other JMH CLI and parallel ownership contracts, and historical reproduction inputs,
remain separate migration work. Numeric policies and the historical comparison are unchanged.

## Local qualification on 2026-12-10

The delegated suite and the existing V3 decision/history suites passed **30/30**
Maven tests, with no skipped cases. The unchanged historical Python comparison
passed **14/14**. The same thirty Java tests also passed offline from an isolated
source subset containing no `.git` metadata or `scripts` directory. This is a
qualification of the affected module; complete repository CI remains separate.

Strict Java 25 compilation (`-Xlint:all -Werror`) exposed two pre-existing
production warnings in the history renderer. A separate commit supplies the
exception's `serialVersionUID` and uses the supported `JsonMapper` builder with
the same sorting options. All **32 production and 27 test sources** then compiled
strictly. The historical JSON, Markdown and **29 SVG charts** were generated
before and after that change and all **31 files** compared byte for byte.
No warning suppression or threshold change was introduced.

The first hosted Gradle run found a new complexity hotspot in the bounded COPY
reader (cognitive 48, cyclomatic 19). Its quote, escape and word-boundary state
now lives in a small dedicated tokenizer. The same fourteen controls pass, with
additional positive quoted/escaped-token examples and negative unfinished-input
controls in the existing Docker test. Strict compilation covers the actual
tracked source inventory: **32 production and 27 test files**.

A separate local native check verified all **37 pinned extractor sources** and
**19 dependency digests**, then materialized all **4,594 original Java files**.
The unchanged native scanner selected **4,522** of them; its 72 exclusions were
identical before and after. The complete original method metric reproduced the
hosted CI report exactly. The unchanged repository hotspot policy rejects the
old tokenizer and accepts the revised source. This checks the concrete method
complexity failure; the final integration still requires complete hosted CI.
