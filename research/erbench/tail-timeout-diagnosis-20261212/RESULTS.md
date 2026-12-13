# Two historical timeout inputs: completed training-only diagnosis

**The search tail was not reproduced under the current isolated conditions.**
On the two preselected saved training matrices, the corrected full search and
30-second cooperative modes both complete the entire search/export/native
round trip in 2.525--3.077 seconds. Neither cooperative allowance is reached.
This is no observed timeout rescue and does not explain the sixteen historical
timeouts. Their results and `NOT_QUALIFIED` decision remain unchanged.

## Declaration and execution boundaries

The original [declaration](PROTOCOL.md) was committed before any saved-case fit
as `cb88371313222ccbdc7e8ea067dd71b8a8a414ea`. An independent read-only review
identified conservative cap accounting and truncated-log edge cases; those
pre-launch corrections were committed as
`cd75f9f967e007cab27a9b389e8d4bce807c99f7`. Constructed completion, process-kill
and partial-output controls passed before the first saved-case attempt.

The first four attempts all returned from the production search but then
failed during native encoding: the standalone probe classpath omitted Jackson
JARs. The exception was `NoClassDefFoundError` for
`com/fasterxml/jackson/core/JsonFactory`. These remain **four export errors**.
Strict driver compilation and process controls alone had not verified the
entire runtime dependency path. No first-run receipt or timing was replaced.

The coordinator explicitly authorized a separate corrected transport control,
with the same inputs, options, case order and resource limits. Its
[new declaration](CORRECTED-PROTOCOL.md) and complete-dependency preflight were
committed as `7ac15819f146fcd43218c0b0f48de3eb0fa4c396` before the second run.
The [constructed preflight](codec-preflight.json) exercises the unchanged full
driver, portfolio output and RNP1 encode/decode on 24 generated affine rows.
It completes in 1.068 seconds with bitwise native agreement and binds all
fourteen dependency JARs from the fresh SDK Maven test classpath. The second
run requires that receipt for its actual Java binary, classpath and driver.

Both runs use product commit `ff7e1a63d138e2e395db6fdcdbf225928e466be3`.
The pre-change classes from the earlier synthetic study are no longer
separately available, so no additional pre-change arm was introduced. These
are current unrestricted/optional-deadline comparisons, not repetitions of
the historical `68012a87` product under its original shared-host conditions.

## Inputs and fixed resources

The two cases are the lexicographically first and last of the sixteen frozen
timeout IDs. Selection uses only timeout status and anonymous ID. No prior
success, reference equation, external target or accuracy outcome selects a
case, setting or model. The saved training bytes match their historical hashes.
All sixteen training files remain available; their headers contain 128--256
rows and two--four inputs. Only the two declared cases are fitted here.

Each attempt has a fresh Java 25.0.5.1 JVM, a 768 MiB heap cap, affinity to CPU 0,
one active processor and the same **45-second external wall limit including
startup**. Attempts run serially after the native agent releases the CPU.
The optional inner allowance is exactly 30,000 ms; full mode has none.
No allowance or search setting changes between attempts. Search selection
remains the original translated profile, provider `none`, and
`parsimonious().or(best)`, including both internal validation folds.

## All eight process outcomes

The process interval includes startup and export. The search interval measures
only the production call. The original process errors are shown independently
from the corrected completions; their search returns remain valid partial
observations, not completed export results.

| Run | Case | Mode | Search (s) | Process (s) | Process outcome |
| --- | --- | --- | ---: | ---: | --- |
| Initial | `8b983b02d77225bee7481ee9` | full | 2.549004 | 2.827045 | Export error, exit 1 |
| Initial | same | 30 s | 2.596659 | 2.878756 | Export error, exit 1 |
| Initial | `bdd9154978a72ca1845be08d` | full | 2.095950 | 2.351062 | Export error, exit 1 |
| Initial | same | 30 s | 1.916522 | 2.173066 | Export error, exit 1 |
| Corrected | `8b983b02d77225bee7481ee9` | full | 2.455694 | 3.074190 | Complete, exit 0 |
| Corrected | same | 30 s | 2.460606 | 3.076879 | Complete, exit 0 |
| Corrected | `bdd9154978a72ca1845be08d` | full | 1.913168 | 2.525026 | Complete, exit 0 |
| Corrected | same | 30 s | 2.043756 | 2.720575 | Complete, exit 0 |

Every search reports `COMPLETED`. The first case returns **327 candidates**,
the second **437**. Within each case, all four search returns have identical
portfolio SHA-256 values, selected expression bytes and hashes of every
ranked candidate's training predictions. The selected training vectors also
match across all four returns. The corrected four processes additionally
verify native RNP1 encode/decode bit equality. No external accuracy is scored.

## Where current time is spent

In the corrected runs, driver preparation takes 42.6--71.8 ms. This includes
management/sampling setup and input reading, rather than a pure I/O measure.
The measured production call takes 1.913--2.461 s, and complete portfolio/native
export after it takes 0.449--0.504 s. The remaining process time outside the
driver interval is 35.0--69.2 ms; it includes startup, shutdown and coordinator
overhead and is not an isolated JVM-startup estimate.

Sampled maximum resident memory is 117.2--121.1 MiB; final used Java heap is
17.6--18.7 MiB. These are sampled RSS and final heap observations, not an exact
peak or a historical memory diagnosis. Reported cumulative GC time is 15--51 ms. Whole-child user
plus system CPU time is 2.517--3.053 s. Main-thread search CPU time alone is
0.814--1.070 s; JVM compiler, GC and other thread time is not included in that
thread counter. The difference must not be attributed entirely to host waiting.

Among the already instrumented stages, shared-coordinate work takes
0.218--0.413 s in the corrected full runs and inner-coordinate work
0.160--0.195 s. These are useful locations for a future focused profile, but
the ordinary families are not all individually timed, so the largest reported
stage is not established as the overall bottleneck. Two main-thread stack
samples per fit visit several families and validation/export code. This sparse
trace does not establish a single persistent hotspot or the historical cause.

The historical run used two workers, another product source and the shared
host state at that time. The present serial low-load observations cannot
isolate which of those differences mattered. A fixed 30-second allowance that
never activates provides no evidence of rescue on these two inputs. The
separate deterministic deadline tests and one-second synthetic experiment
remain the evidence for retaining completed candidates after truncation.

## Preserved evidence and reproduction

[results.json.gz](results.json.gz) retains all eight process results, stage times,
stack samples, original exceptions, CPU/memory observations, source/runtime
identities and cross-return hash comparisons. The two runtime inventory hashes
are `8947f1555cc158e77397317440e4337a26262911c93fb0a70dd3aa78622c3e5d`
and `3f0907877a3850fbbe2f3c009133175de55cbf5dfdf093dbd95b0dc57c673585`.
All 5,022/5,036 bound runtime files respectively are unchanged after their runs.

A private checkpoint preserves the exact original receipts, logs, portfolios,
selected training vectors, native packets, both copied training inputs and
runtime inventories. It contains no evaluation files and does not duplicate
repository source. Its 72 members are individually hash-bound; archive size is
918,038 bytes and SHA-256 is
`efda40f2dbcafa611330fad8facb425f4ee73d5f1a1b1d48c58745ad7ded9147`.
The first and corrected runs use separate directories and remain distinct.

The source [preflight](preflight.py), [coordinator](run.py) and
[driver](TailFitProbe.java) reproduce the declared operations after the SDK
reactor and its focused tests are built. Preflight derives dependencies from
that actual SDK Surefire report. A newly authorized replay must use a new
output directory and explicit protocol; neither stored run is resumable or
silently replaceable. Historical qualification and submission authorization
are unchanged.
