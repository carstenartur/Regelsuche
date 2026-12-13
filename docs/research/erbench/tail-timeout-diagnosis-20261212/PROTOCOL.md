# Two saved timeout cases: training-only runtime diagnosis

## Purpose and selection fixed before execution

This is a new diagnosis of two previously timed-out fits, not a continuation or
replacement of the historical native/author experiment. Its sixteen timeouts,
all numerical outcomes and `NOT_QUALIFIED` decision stay unchanged. No external
holdout matrix, reference expression or author score is an input to this work.

From the immutable `native-author-followup-20261212/completed/cases.json.gz`,
select the lexicographically first and last IDs whose `fit_process_status` is
`timeout`. This rule uses only timeout status and anonymous ID. It does not
select on the seven previously successful formulas or any accuracy outcome.

| ID | Training rows / columns | Bound training SHA-256 |
| --- | --- | --- |
| `8b983b02d77225bee7481ee9` | 192 / 3 | `e1dd9663c0471e053e201f7e4ea6e854b27795ada28ef3614d79a2b2453ec40d` |
| `bdd9154978a72ca1845be08d` | 128 / 2 | `1655259c5a1a9b0a18d22144bf2227d331655dfc7f1d3e080fa2c52e48a48687` |

All sixteen timeout training files are still locally available and match their
recorded hashes. Their headers contain 128--256 rows and two--four columns.
Only their bytes for hashing and dimension headers were inspected to establish
availability. The two selected matrices are copied into a new private run
directory; evaluation files and the expression-bearing manifest are not copied
or opened. Foreign matrices are not committed to this repository.

## Product, arms and resources

The product under diagnosis is deadline commit
`ff7e1a63d138e2e395db6fdcdbf225928e466be3`, based on
`64850fc511e3b611bb6ffa081d3682f42d327e08`. No product source changes for this
diagnosis. The driver and protocol receive a separate commit before launch;
its ID, source bytes, compiled classpath, Java runtime and input hashes are
bound in a runtime receipt.

The pre-change classes from the earlier synthetic comparison were overwritten
by its normal rebuild. The separately preserved historical `68012a87` runtime
is a different product baseline, so it is not substituted as a third arm.
There are exactly **four fits**: for each selected ID, current unrestricted
mode followed by current mode with an explicit **30,000 ms** cooperative
allowance. This is an option comparison on the current source, not a claim
that the historical product or shared-host conditions were reproduced.

Both arms use the original translated option chain, diagnostics enabled,
provider `none`, and `parsimonious().or(best)`. The only search-setting
difference is the optional invocation deadline. Candidate ordering, final
selection and both internal validation folds remain production behavior.
No fit is retried and no settings change after observing any result.

Every fit gets a new JVM, `-Xmx768m`, `-XX:ActiveProcessorCount=1`, affinity to
logical CPU 0, and a **45-second external wall cap including JVM startup**.
The fits are serial, after the concurrent native-coverage agent releases the
CPU window. Each runs in a separate process group; timeout kills that group
and retains the partial logs. Four caps bound the fitting window by 180 seconds
plus lightweight preparation and accounting. Serial isolation differs from
the historical two-worker run and cannot establish the historical host cause.

## Observations and limits

The driver reports entry, input-read, search-return and export-complete markers,
monotonic durations, main-thread CPU time, cumulative GC time, input shape,
candidate count and observed termination reason. A daemon samples the main
thread stack once per second into the durable process log. This instrumentation
is identical in both arms and has overhead; the four runs are not a statistical
speedup study. Existing search-stage timers are recorded where production
already provides them. Uninstrumented ordinary families are not assigned an
invented per-family time.

Export covers every ranked candidate's original training-prediction hash, the
selected expression and predictions, and available RNP1 encode/decode checks.
Only training inputs are evaluated. There is no competition-accuracy score.
Completed results can therefore be compared for retained candidates, native
transport and work done, without consulting holdouts. Completion itself is
not a scientific success criterion.

The coordinator retains exclusive start/completion receipts, source/runtime
and input hashes, command, process status, elapsed time, sampled resident memory
and host load/memory observations. A killed or failed process remains such.
Partial output is not relabeled as a completed fit.
The copy and completed driver training hashes must agree with the declared
input. A process completing just after the cap is conservatively `over_budget`,
even if it exits zero before the coordinator can deliver a kill.
If neither full run reproduces the tail, report non-reproduction under these recorded conditions.
If the 30-second allowance is not reached, it provides no observed rescue.
If an atomic family crosses the hard cap, record that failure of cooperative
checkpoints rather than enlarging the allowance or retrying the case.

The result report will explicitly distinguish the two observed current runs
from an explanation of the sixteen historical timeouts. Any later hotspot
optimization needs its own synthetic regression and separate verification.
