# Fair provider budgets and fixed-candidate selection

## Dispositions

**Fair reservations are adopted as an explicit opt-in capability.** They
prevent an earlier provider from consuming the work reserved for a later
provider, including recursive search. The frozen experiment demonstrates
useful recovery under genuine starvation, and also demonstrates losses when
the useful provider needs more than its share. Sequential allocation remains
the default. These results do not support a universal scheduling advantage.

**The production selector is unchanged.** Three research-only alternatives
have measured losses. The existing parsimonious choice improves seven
recorded sets without a measured loss, but those seven sets repeat two noisy
draws. It is an already available capability, not independent evidence for a
new default. Further selector development needs fresh declared families.

The protocol and runner were originally committed before scoring at
`264ede47b4da994cfba9ba53722ff5fa3cf061a7`, following implementation commit
`04758a729`. A runtime replacement later removed the original local commits
and raw files. The complete source was recovered from recorded patches;
its protocol, provider lists and selection rules were not revised.

Two unchanged recovery runs at source
`06d2e85387b64d3931f26bfa404f732ba954d0fa` restore the full deterministic
evidence. **Both match all five historical non-time raw-table hashes**:
candidates, external scores, choices, selection results and paired outcomes.
All deterministic fields also match between the new runs. Original individual
timings are lost; the new timings below are new observations. The
[frozen protocol](PROTOCOL.md), [recorded historical hashes](results/history/original-hashes.json)
and [verification report](results/verification.json) make this distinction
explicit. No method was tuned during recovery.

The current [first run](results/first/runs.tsv) and
[replay](results/replay/runs.tsv) remain directly readable alongside the
paired outcomes and summaries. The complete raw records are preserved in a
lossless [ASCII archive](results/raw-runs.tar.xz.b64), with a
[per-file manifest](results/raw-manifest.json) and standard-library restore
script described below. Negative results are included.

## Public contract

The old nine-argument `EquationCandidateBudget` constructor and `standard()`
use `Allocation.SEQUENTIAL`. Callers opt in through the existing budget
argument; no SDK mathematics or alternate discovery entry point is added:

```java
var budget = EquationCandidateBudget.standard()
        .withAllocation(EquationCandidateBudget.Allocation.FAIR);
var result = RegelsucheDiscovery.discoverEquationsWithOptions(
        measurements, targets, EquationSearchOptions.standard(), providers, budget);
```

FAIR reserves both candidate attempts and expression-node evaluations for
every supplied provider and for an additional optional recursive stage.
It makes all reservations before executing any stage. A callback instance
of `RecursiveFormulaSearch` and the recursive search option are two stages
when both are requested, preserving the existing behavior. The explicit
provider budget remains the global ceiling when an option budget is also
present.

Shares are equal, with integer remainders assigned in lexical order to the
stable identifiers `provider:<id>` and `option:recursive_formula`. Reordering
callbacks does not change their shares. If either share is zero the stage
does not run; a ceiling smaller than the number of stages cannot fund every
stage. The scheduler does not promise order-invariant discoveries: stateful
callbacks and the existing recursive seed flow can still depend on execution
order.

Each reservation has a local ledger, and every accepted core charge also
updates the invocation's shared ledger. Candidate attempts include invalid
and duplicate proposals; each core refit follows a charged attempt. Tree
evaluation costs include profile evaluations and final replay. A rejected
evaluation charge does not exceed either ceiling. A local exhaustion does
not mark the shared ledger exhausted or consume another stage's reservation.
Unused shares remain unused. No provider is resumed, restarted or given a
second callback invocation to reclaim a share.

In FAIR mode the top-level termination reports the shared ledger. Thus
`COMPLETED` can mean that the reserved passes finished with unspent global
capacity while individual fits hit local evaluation limits. It does not
mean that every offered formula was fitted. A local fit's status is available
through fitting-only feedback, and stage diagnostics report its actual work.
The two-run experiment below exhibits exactly this distinction: each search
uses 9,996 of 10,000 evaluations; sequential execution reports its failed
global charge as `EVALUATION_LIMIT`, while fair execution stops its reserved
passes and reports `COMPLETED`. The successful formulas and work counts are
compared separately from these termination labels.

Callbacks receive only copied fitting observations, fitting-only seeds and
their declared budget. Existing baseline models and downstream holdout
validation remain in place. Changes to holdout labels cannot change the
reserved shares, feedback fits or fitting-only seeds. Arbitrary callback
generation, feedback, nested work and I/O remain cooperative caller-owned
work. The core ledger does not meter or sandbox such work. Linear algebra
is bounded by the existing row/parameter/iteration limits but is not counted
as expression nodes. The unchanged standard portfolio is outside these
additional-work counters and inside measured search time.

## Scheduling experiment

There are eighteen case/seed pairs: three fresh nonlinear families, clean
and noisy, each with two seeds, plus affine, cubic and independent-noise
controls. Every case runs the baseline and six provider/allocation arms,
giving 126 recorded candidate sets. The `nested` provider enumerates all
sixteen compositions of four unary operators in a fixed order; the `powers`
provider enumerates integer powers in a fixed order. These provider lists
never depend on family identity or external labels. Early, middle and late
target structures make this a declared scheduling mechanism test, not a
blind general-discovery benchmark.

The primary recovery threshold requires both interpolation and extrapolation
NMSE at most 1e-8. Extrapolation uses points strictly outside the discovery
interval. Noise-free targets are used to score noisy signal observations.

| Portfolio | Allocation | Clean nonlinear recovery | Noisy nonlinear recovery | Affine/cubic recovery | Noise false recovery |
| --- | --- | ---: | ---: | ---: | ---: |
| Baseline | Sequential | 0/6 | 0/6 | 4/4 | 0/2 |
| Nested only | Sequential | 6/6 | 0/6 | 4/4 | 0/2 |
| Nested only | Fair | 6/6 | 0/6 | 4/4 | 0/2 |
| Powers, then nested | Sequential | 0/6 | 0/6 | 4/4 | 0/2 |
| Powers, then nested | Fair | 4/6 | 0/6 | 4/4 | 0/2 |
| Nested, then powers | Sequential | 6/6 | 0/6 | 4/4 | 0/2 |
| Nested, then powers | Fair | 4/6 | 0/6 | 4/4 | 0/2 |

Fair reservations recover the two early and two middle clean draws after
the powers provider. Both late clean draws need a larger nested share and
remain unavailable in either two-provider FAIR order. When nested runs
first sequentially, those two recoveries are lost by switching to FAIR.
The affine and cubic baseline controls stay recovered. All 126 production
choices make finite predictions on all 512 external points.

Continuous paired comparison uses the worse of the two external NMSEs and
the frozen numerical tie tolerance. All [54 pairs](results/first/pairs.tsv)
are retained, including the control loss.

| Portfolio | Fair wins | Ties | Fair losses |
| --- | ---: | ---: | ---: |
| Nested only | 0 | 18 | 0 |
| Powers, then nested | 5 | 13 | 0 |
| Nested, then powers | 1 | 13 | 4 |

The five powers-first wins are the four clean recoveries and one noise
control whose worst NMSE falls from 127.101 to 16.716. In the reverse order,
the same noise draw worsens from 8.736 to 16.716. The other reverse-order
losses are the two late clean recoveries and one late noisy draw, whose error
increases from 0.000003308 to 0.101134. The one reverse-order win is an early
noisy draw improving from 6.974 to 1.526. No continuous noise-control result
is a recovery, and a reduction in a large noise error is not evidence that
the noise has a discoverable law. These losses rule out a default switch.

### Work and timing

Every non-baseline arm has identical ceilings **and identical observed core
work**: over its eighteen calls it uses 252 candidate attempts, 252 refits and
179,928 expression-node evaluations. This is fourteen attempted fits and
9,996 evaluations per call. Identical counts are a feature of this frozen
equal-size grammar panel, not a property guaranteed for arbitrary providers.
The FAIR calls leave 972 candidate slots and 216 node evaluations unspent
across all 54 calls; per-provider accounting is in
[stages.tsv](results/first/stages.tsv). Each two-provider stage receives
sixteen candidates and 5,000 evaluations before work starts.

Full discovery time includes the unchanged baseline and validation, but
excludes data generation, external scoring and the later selector script.
These are shared-host observations, not latency guarantees.

| Eighteen-call arm | First run, ms | Replay, ms |
| --- | ---: | ---: |
| Baseline | 173.384 | 195.870 |
| Nested only, sequential | 163.824 | 142.635 |
| Nested only, fair | 149.388 | 136.547 |
| Powers then nested, sequential | 157.266 | 153.943 |
| Powers then nested, fair | 164.567 | 164.117 |
| Nested then powers, sequential | 127.730 | 117.173 |
| Nested then powers, fair | 142.025 | 132.552 |

These are the recovery-run measurements. The whole first run takes
1,078.183 ms of summed discovery time; replay takes 1,042.836 ms. The original
pre-replacement aggregates were 978.738 ms and 993.898 ms; their individual
timing files could not be recovered. Small timing differences and
warmup/order effects do not support a speed ranking. Callback
tree-construction nanoseconds are separately recorded. There are no nested
learning, integration or derivative calls in this panel.

## Selection on unchanged recorded candidates

The runner records 14,080 candidates across the 126 sets, with 61 to 136
candidates per set. After restoring the archive, internal-only records are
in `first/candidates.tsv` and external scores in `first/external.tsv`; the
replay has the same layout. The selector script writes all 630 records in
`choices.tsv` before it opens external records. The raw candidate
expressions, scores and selected identities are retained, so the alternative
rules need no new search or refitting. Each restored file has its own
SHA-256 entry in the manifest.

The choices require no mathematical fitting. Reading and grouping records,
making the bounded scans and writing choices took 121.410 ms in the first
recovery run and 106.709 ms in replay. The recorded implementation has an upper bound
of 112,640 candidate visits for these scans. External diagnosis evaluates
7,208,960 candidate predictions, of which 7,186,231 are finite. A candidate
with any nonfinite external prediction receives infinite external error.
All 630 chosen results are finite on every external point.

| Frozen selector | Continuous wins vs production | Ties | Losses | Strict recoveries | Strict selection losses |
| --- | ---: | ---: | ---: | ---: | ---: |
| Production | 0 | 126 | 0 | 54/126 | 0 |
| Existing parsimonious | 7 | 119 | 0 | 54/126 | 0 |
| Unpenalized worst internal NMSE | 14 | 88 | 24 | 54/126 | 0 |
| Mean internal NMSE with existing penalty | 11 | 104 | 11 | 54/126 | 0 |
| Simplest within 10% of best worst NMSE | 9 | 109 | 8 | 54/126 | 0 |

All rules have zero false recoveries on the fourteen repeated noise-control
sets. These 126 sets are not 126 independent datasets: the same eighteen
draws occur under different scheduling arms. The existing parsimonious
rule's seven wins concern only the two early noisy draws. They are useful
diagnosis, not a seven-case independent confirmation of a new method.

The strict external oracle also recovers exactly 54 sets, so no strict
recovery is lost through selection on this panel. That binary result does
not establish good noisy selection. In the FAIR powers-first arms, the
production and oracle worse-external errors differ substantially:

| Noisy draw | Production worst NMSE | External oracle worst NMSE |
| --- | ---: | ---: |
| Early, seed 13007 | 37.583045 | 0.000283240 |
| Early, seed 41011 | 1.526313 | 0.000535721 |
| Middle, seed 13007 | 10.956297 | 0.000209278 |
| Middle, seed 41011 | 6.665671 | 0.000346426 |
| Late, seed 13007 | 0.101134 | 0.007868379 |
| Late, seed 41011 | 0.094392 | 0.008469344 |

For example, the first row's selected interpolation NMSE is only 0.000160487
while extrapolation NMSE is 37.583045. Existing internal holdouts do not
guarantee extrapolation. The oracle uses external labels solely to separate
candidate availability from selection loss; it is never an executable
selection rule. The complete `first/selection.tsv` and
`replay/selection.tsv` in the archive preserve every alternative, gain and
regression. Their historical hashes match after normalizing the original
Python writer's CRLF line endings; their field values are unchanged.

## Qualification and reproduction

The original focused Maven qualification passed **28 tests**: eleven
scheduling regressions, six existing pipeline tests, six shared-fitter tests
and five recursive-search tests. After recovery, the coordinated production
qualification passed **58 tests**, including all those same 28, with strict
production/test compilation. Its complete log is archived as
`qualification/production-qualification.log`. This experiment reused the
already qualified classes and did not invoke Maven again. The research
runner was freshly compiled with `-Xlint:all -Werror`.

The scheduling tests cover real candidate/evaluation starvation, both
provider orders, stable-ID remainders, zero shares, unused reservations,
callback and observer failure, cancellation, both recursive stages, old
constructors, unchanged baseline candidates, holdout invariance and global
accounting. The core and runner source hashes are recorded in the archived
`environment/execution.json`.

Both recovery runs match all original non-time table hashes and every
deterministic replay field: all 14,080 internal records, all 14,080 external
records, all 630 choices and selected-score rows, all 54 pairs and every
current run/stage work counter. The historical comparison converts only
Python TSV line endings to the original CRLF encoding in memory. The actual
archived rerun files are preserved byte-for-byte, with no normalization.
Exact comparisons and excluded timing fields are in
[verification.json](results/verification.json). The original run/stage files
included timing columns and are unavailable; their historical aggregate
counts and the complete original non-time tables agree with the new results.

### Restore the full raw records

The archive contains **25 files and 12,713,557 uncompressed file bytes**.
Its XZ payload is 363,044 bytes; the ASCII base64 representation is 490,430
bytes. These include both full raw runs, surviving historical evidence,
execution provenance, strict-runner compile log, production qualification
log and verification results. No rows were discarded to reduce review size.

From the repository root, choose a destination that does not already exist:

```bash
python3 docs/research/validated-strategies/portfolio/results/restore_raw.py /tmp/portfolio-raw
```

The standard-library script checks base64, XZ, tar and every member's size
and SHA-256 before writing. It accepts only bounded, unique regular files
with safe relative paths, and does not overwrite existing output. The
[restore checks](results/archive-checks.json) verify a complete round trip,
rejection of corrupted data, rejection of a parent path and rejection of an
existing destination. Small run tables, stage tables, paired results and
summaries remain readable outside the archive and are byte-identical copies
of its members.

### Repeat the coordinated experiment without another Maven invocation

The recovery used Temurin Java 25.0.5 with `JAVA_TOOL_OPTIONS=-Xmx512m`.
The original math Surefire XML had been removed by a later no-test upstream
build. The coordinating agent therefore supplied the qualified SDK test XML,
whose classpath contains the same complete core/math runtime plus unused
SDK entries. No dependency was changed or downloaded. Run the following
from an already qualified repository root; the archived execution record
also retains the exact resolved classpath and compile command.

```bash
export JAVA_HOME=/workspace/scratch/743c18c2db2f/math-reach.4xbJwv/jdk25
export JAVA_TOOL_OPTIONS=-Xmx512m
python3 - <<'PY'
import os, pathlib, subprocess, xml.etree.ElementTree as ET
root = pathlib.Path.cwd()
jdk = pathlib.Path(os.environ['JAVA_HOME'])
xml = root / 'regelsuche-discovery-sdk/target/surefire-reports/TEST-de.regelsuche.sdk.discovery.LogIntegralPrototypeEquivalenceTest.xml'
properties = ET.parse(xml).getroot().find('properties')
classpath = next(p.attrib['value'] for p in properties if p.attrib['name'] == 'java.class.path')
classes = root / 'regelsuche-math-algorithms/target/portfolio-study-recovery'
classes.mkdir(exist_ok=True)
subprocess.run([str(jdk/'bin/javac'), '-Xlint:all', '-Werror', '-cp', classpath,
                '-d', str(classes), 'docs/research/validated-strategies/portfolio/PortfolioBudgetStudy.java'], check=True)
for arm in ('first', 'replay'):
    output = pathlib.Path('/tmp/portfolio-reproduce') / arm
    output.mkdir(parents=True, exist_ok=True)
    subprocess.run([str(jdk/'bin/java'), '-cp', str(classes) + os.pathsep + classpath,
                    'de.regelsuche.math.algorithms.scientific.PortfolioBudgetStudy', str(output)], check=True)
    subprocess.run(['python3', 'docs/research/validated-strategies/portfolio/select.py', str(output)], check=True)
PY
```

The original `run.sh OUTPUT_DIRECTORY` remains available for a fresh
qualified Java 25/Maven 3.x environment that also needs the focused Maven
qualification. It invokes Maven offline, uses no dependency overrides, and
then runs the same study. `select.py OUTPUT_DIRECTORY` can replay selection
alone on restored raw candidates without searching or fitting a model.
