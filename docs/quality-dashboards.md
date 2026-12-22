# Performance, tests and coverage dashboards

**Maintained against the Maven publication workflow on 14 December 2026.**
Regelsuche generates its quality reports from retained Maven test and benchmark
outputs. The [CI workflow](../.github/workflows/gradle.yml) still has the historical
filename `gradle.yml`; its current producers and verification commands use Maven.

## Read the status of the right revision

The [CI run](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml)
records checks for a particular commit. Use its commit SHA and job results to
assess the current change. The workflow badge for `main` summarizes the latest
workflow status on that branch.

The report badges below read JSON from GitHub Pages. They describe the **last
successfully published main revision**. A newer commit can be waiting for checks
or have failed checks while these badges still show the previous successful
publication. The `publish-pages` job and the
[gh-pages commit history](https://github.com/carstenartur/Regelsuche/commits/gh-pages/)
identify the publication; its commit message records the verified source SHA.
Check that SHA before treating a report as evidence for the current source.

## Published reports and badge endpoints

The publisher stages the report files under `public/` before assembling the site.

| Report | Public report | Badge JSON | Current producer |
| --- | --- | --- | --- |
| Test counts and suites | [maven-tests/](https://carstenartur.github.io/Regelsuche/maven-tests/) | [maven-tests/badge.json](https://carstenartur.github.io/Regelsuche/maven-tests/badge.json) | `CiPagesMavenEvidenceIT` replays the retained Surefire and Failsafe XML through `CiPagesMain` |
| Standard JaCoCo coverage | [coverage/](https://carstenartur.github.io/Regelsuche/coverage/) | [coverage/badge.json](https://carstenartur.github.io/Regelsuche/coverage/badge.json) | `MavenCoverageIT` and the retained-evidence replay `MavenCoverageEvidenceIT`, using `CoveragePages.publishMaven` |
| JMH latency comparison | [dev/bench/](https://carstenartur.github.io/Regelsuche/dev/bench/) | [dev/bench/badge.json](https://carstenartur.github.io/Regelsuche/dev/bench/badge.json) | `ApplicationBenchmarksIT`, `JmhPublicationMain` and `JmhPublishedFiles.LATENCY` |
| JMH allocation measurements | [dev/bench/allocation.json](https://carstenartur.github.io/Regelsuche/dev/bench/allocation.json) | No separate badge | `ApplicationBenchmarksIT` and `JmhPublishedFiles.ALLOCATION` |
| SymPy factorization comparison | [dev/bench/sympy-factorization.html](https://carstenartur.github.io/Regelsuche/dev/bench/sympy-factorization.html), [JSON](https://carstenartur.github.io/Regelsuche/dev/bench/sympy-factorization.json) | No separate badge | `SympyFactorizationContainerIT` and `JmhPublishedFiles.FACTORIZATION` |

The former `tests/` path belongs to the Gradle report layout. The active Maven
publisher uses **`maven-tests/`**; README badges and report links must follow that
path. Each badge is a Shields endpoint image whose `url` parameter points to the
corresponding JSON file in the table.

### Test report

The workflow snapshots `**/target/surefire-reports/TEST-*.xml` and
`**/target/failsafe-reports/TEST-*.xml` after the full reactor has completed. It
passes that snapshot to the
[`render-maven-test-pages` profile](../regelsuche-quality/pom.xml), activated by
`-Dregelsuche.tests.mavenPages=true`. The renderer lists module, suite, executed
counts, failures and skipped tests. The badge reports passed tests, or the failed
count if its supplied reports contain failures.

[`CiPagesMain`](../regelsuche-quality/src/main/java/de/regelsuche/quality/coverage/CiPagesMain.java)
rejects malformed or inconsistent XML, an empty Maven report set, and zero
reported test cases. It writes the badge after processing all inputs. Replaying
a subset of reports does not establish that the full reactor ran; CI binds this
page to the retained reports from its completed reactor. Maven suite summaries
do not include the copied per-task Gradle HTML reports used by the former layout.

## Complete standard JaCoCo report

The coverage page uses JaCoCo's standard HTML formatter. It contains every module
named in [the coverage policy](../config/quality/coverage-policy.json), including
the full reactor's actual `regelsuche-math-sympy` container measurement. The
separate isolated SymPy job retains its own qualification; it does not replace
a missing full-reactor measurement. Instructions, branches, lines, complexity,
methods and classes are visible at aggregate and module level, with package,
class and highlighted-source navigation. The same published tree retains
`coverage/jacoco.xml`.

[`MavenCoverageIT`](../regelsuche-quality-aggregate/src/test/java/de/regelsuche/quality/aggregate/MavenCoverageIT.java)
requires each module's `target/site/jacoco/jacoco.xml` to come from the current
reactor. It checks the policy and retains the measured execution data, classes
and sources under each module's `target/site/jacoco/inputs/`. The report adapter
uses a separate JaCoCo execution-data store per module: tests of an application
must not silently change a dependency module's canonical coverage. JaCoCo owns
the analysis and HTML/XML rendering.

The convergence job downloads the complete measured Maven reactor to
`build/authority-evidence/maven`. The
[`verify-maven-coverage` profile](../regelsuche-quality/pom.xml) checks the retained
policy and measurements again, then renders `public/coverage/`. It writes the
coverage decision under
`regelsuche-quality-aggregate/target/reports/coverage/coverage-report.json` and
`coverage-report.md`. This replay consumes the recorded measurements; it does
not repeat the original product tests. Its own compilation cannot overwrite
the separate input snapshot.

The decision requires one top-level line counter and one branch counter in
each unnamespaced JaCoCo `report`, with explicit nonnegative counts. Invalid
inputs invalidate the canonical gate reports. A completed decision that finds
coverage violations writes a fresh `FAILED` report for diagnosis.

[`CoveragePages`](../regelsuche-quality/src/main/java/de/regelsuche/quality/coverage/CoveragePages.java)
checks all six rendered counters against each canonical module report, and the
line and branch counts against the successful coverage decision. Missing,
duplicate or inconsistent modules prevent publication. The badge reports
**line coverage**, rounded to two decimal places from those same covered and
missed counts. Its green colour means the declared aggregate and module
coverage thresholds passed for those measurements; no floor is lowered.

Convergence retains the complete site in the `coverage-verification` artifact,
including `jacoco.xml`. Pages restores that complete site rather than publishing
a producer's subset. Native GitHub coverage upload is not part of this report
path or `ciCheck`. A future PR annotation integration would remain a separate
publication, without making local verification or this standard report depend
on an external coverage service's availability.

## What the performance badge means

The latency producer is
[`ApplicationBenchmarksIT`](../regelsuche-jmh/src/test/java/de/regelsuche/benchmark/ApplicationBenchmarksIT.java).
It runs fresh, uninstrumented JMH forks under the
[`jmh-qualification` profile](../pom.xml). The active execution contract uses
six warmup iterations and the exact benchmark inventory, units and measurement
settings in the versioned policies. The native outputs live under
`regelsuche-jmh/target/reports/jmh/`; factorization outputs live under
`regelsuche-sympy-jmh/target/reports/jmh/`.

The producer applies two checks to the same latency measurements before
[`JmhPublishedFiles`](../regelsuche-quality/src/main/java/de/regelsuche/quality/jmh/JmhPublishedFiles.java)
copies the report and badge into `public/dev/bench/`:

- The [publication contract](../config/quality/jmh-baseline-more-warmup-v1.json)
  validates execution settings, every benchmark identity and unit, and finite
  scores and uncertainty. It rejects a measurement when
  `max(0, score - scoreError)` exceeds its baseline score multiplied by the
  declared material-regression ratio.
- The separate [v3 regression decision](../config/quality/jmh-regression-decision-policy-more-warmup-v1.json)
  applies the [per-benchmark thresholds](../config/quality/jmh-regression-policy-more-warmup-v1.json).
  A point estimate over its threshold with overlapping uncertainty is
  `INCONCLUSIVE` and fails the gate; a lower uncertainty bound over the threshold
  is `FAILED`. Low precision remains visible even when the point estimate passes.

The badge text “benchmarks stable” means the declared publication contract
passed for the listed measurements. The complete CI publication additionally
requires the regression decision and the other verification jobs to pass.
**It does not establish a general speedup**, unchanged performance on every
workload, or superiority over an unrelated system. Compare the individual rows,
units, baseline revision and uncertainty. Acquisition and validation costs for
learned reuse need the separate study that measures those costs.

Compatibility copies of the native outputs still appear under
`app/build/reports/jmh/`, `app/build/reports/jmh-allocation/`,
`regelsuche-math-sympy/build/reports/jmh/`, and `build/reports/quality/`.
Those paths are retained publication contracts; they do not make Gradle the
measurement authority. [Performance history](performance-history.md) explains
the retained historical captures, comparison charts and decision boundaries.

## Maven commands and prerequisites

Run these commands from the repository root with JDK 25 and Maven 3.9.9 or later
in the 3.x line. [Testing](testing.md) and the
[verification profile guide](maven-verification-migration.md) describe Docker,
runtime and dependency prerequisites.

For fresh product verification on Linux AMD64 with Docker, including SDK release
checks, the Web Workbench image and the complete coverage inputs:

```bash
mvn --batch-mode --no-transfer-progress -Pfull,sdk-release,web-workbench-image verify
```

For the [isolated JMH qualification](testing.md#isolierte-jmh-qualifikation),
first run the policy controls and retained-decision replay:

```bash
mvn --batch-mode --no-transfer-progress -pl regelsuche-quality \
  -Dtest=JmhWarmupMigrationTest,JmhRegressionV3VerifierTest,JmhRegressionV3CliParityTest,JmhPublicationTest,JmhAllocationReportMainTest,SympyFactorizationReportTest verify
```

After that succeeds, run the fresh measurements, including factorization:

```bash
mvn --batch-mode --no-transfer-progress --fail-at-end -Pjmh-qualification \
  -pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify
```

Here `-DskipTests` skips ordinary unit tests; the qualification modules explicitly
run their required integration measurements. Both commands are required for
qualification. Run the measurements without other intensive workloads on the
same machine. Validated outputs include:

```text
regelsuche-jmh/target/reports/jmh/latency/result.json
regelsuche-jmh/target/reports/jmh/jmh-regression-report.json
public/dev/bench/badge.json
public/dev/bench/index.html
```

To render a **previously retained, successful reactor report snapshot**, set its
root explicitly. Preserve the module directories and the Surefire/Failsafe
report paths within that snapshot:

```bash
mvn --batch-mode --no-transfer-progress -pl regelsuche-quality \
  -Dregelsuche.tests.mavenPages=true \
  -Dregelsuche.tests.mavenReportRoot=/absolute/path/to/retained-report-root verify
```

The workflow's snapshot step records the exact copying procedure. Rendering
these retained reports does not constitute a fresh execution of their tests.

To replay complete retained coverage, first place the downloaded Maven reactor
evidence at `build/authority-evidence/maven`, as CI does; see
[Testing](testing.md#coverage-aus-tatsächlichen-maven-messungen). Then run:

```bash
mvn --batch-mode --no-transfer-progress -pl regelsuche-quality \
  -Pverify-maven-coverage -DskipTests verify
```

The coverage replay requires the isolated retained tree inside the checkout,
including every policy module's XML and `target/site/jacoco/inputs/`. The profile
keeps its own evidence check mandatory despite `-DskipTests`. Missing measured
inputs fail; an empty checkout cannot stand in for the retained reactor.

For the two decisions on existing latency JSON, use the property-activated
`verify-jmh-publication-result` and `verify-jmh-regression-v3-result` profiles:

```bash
mvn --batch-mode --no-transfer-progress -pl regelsuche-quality \
  -Dregelsuche.jmh.publicationResult=/absolute/path/to/result.json \
  -Dregelsuche.jmh.regressionResult=/absolute/path/to/result.json verify
```

These replays write `badge.json` and `index.html` under
`regelsuche-quality/target/reports/quality/jmh-publication/` and the regression
decision under `regelsuche-quality/target/reports/quality/jmh-regression-v3/`.
They use the same Java verifiers as the live Maven producer. A publication replay
alone does not replace the content-bound v3 decision or the complete CI run;
`INCONCLUSIVE` is not a successful qualification. These commands do not start a
fresh JMH campaign or deploy a site.

## Verification and publication boundary

The [workflow](../.github/workflows/gradle.yml) keeps measurement, decision and
publication in separate jobs:

1. The declared Maven producers execute isolated JMH and SymPy, the complete
   product/Docker contract, the Git-free rebuild, and the registered proof,
   reproduction, SDK and comparison checks. They retain their original reports
   and measurements. Their exact scope is documented in [Testing](testing.md).
2. The required `verification` job, displayed as **Checkout-local ciCheck** on
   ordinary runs, rejects failed or incomplete required jobs. It restores the
   complete measured Maven reactor, rechecks coverage, renders the complete
   JaCoCo site, and collects the
   [quality acceptance evidence](quality-acceptance-evidence.md).
3. On a successful push to `main`, `publish-pages` restores the verified product,
   JMH and complete coverage outputs. It combines `docs/` and `public/`, adds
   `.nojekyll`, and checks that its source SHA is still current main before
   replacing the `gh-pages` site. Pull requests do not publish these reports.
   The corresponding GitHub Pages build and deployment then publish that
   website revision.

The publication job uses the already decided outputs; it has no test selection,
assertions or benchmark interpretation. A failed gate does not update the site
with a new passing badge; the previous published report remains available.
There is no additional benchmark workflow. A successful report-production job,
a successful `gh-pages` publication and the actual Pages deployment are distinct
receipts. The historical workflow filename does not create a Gradle build
requirement.

The renderer contracts are covered by `CiPagesMainTest`,
`CoveragePagesContractTest`, `JacocoAggregateReportTest`, `JmhPublicationTest`
and `JmhPublishedFilesTest`. `JmhRegressionV3VerifierTest` tests the regression
decision, and `JmhRetainedCiReplayIT` replays retained CI decisions under their
original policies. The publication workflow and artifact paths also have Maven
build-contract tests.

Complexity and source-analysis diagnostics are retained in the CI artifacts,
including `target/ai-knowledge/` and
`regelsuche-quality-aggregate/target/reports/quality/`. The current publisher has
no separate CPD, source-count or complexity badge, and no `reports/badge.json`
producer. Use the retained diagnostics and their
[acceptance contracts](quality-acceptance-evidence.md) when examining those
properties.
