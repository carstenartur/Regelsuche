# Longer JMH Runs and Allocation Profiles

Follow-up to the [phase investigation](../README.md) using the same
[Series.java](../Series.java), codecs, input seeds, JDK 25.0.5.1 and geometry.
The question is how many calls repay a freshly built plan at 4 KiB per shard,
17 data and three parity shards. No automatic threshold changes.

## Reproduction

Use Linux x86-64, a JDK 25 at J25, Python with NumPy, pandas and SciPy, gcc,
taskset and the clean Backblaze checkout d3c481dc69471e0c47ff6f67f33d53bde941675e.
The [four JMH dependencies](../jars.sha256) go in a separate directory.
Run each command from this directory. Choose two available logical CPUs,
use new output directories and run the studies sequentially. The JMH lock
is local to each output directory. Ensure no other timed workloads compete
for the selected CPUs. The generated benchmark and codec adapter bytecode
from the standalone preparation were checked against the prior build.

```bash
export J25=/path/to/jdk25 CPUS=7,8
lib=/path/to/jars
out=$(mktemp -d)
bash prepare.sh /path/to/JavaReedSolomon "$lib" "$out/classes"
bash run.sh "$out/classes" "$lib" "$out/long"
bash profile.sh "$out/classes" "$lib" "$out/alloc"
bash phase.sh "$out/classes" "$out/phase"
bash run.sh "$out/classes" "$lib" "$out/mid" midpoint
bash hardware.sh "$out/classes" "$lib" "$out/hardware" || test "$?" -eq 2
python3 collect.py "$out/long" "$out/alloc" "$out/hardware" "$out/data" "$out/mid"
"$J25/bin/java" Boundary.java "$out/alloc/"*.jfr > "$out/data/boundary-check.csv"
script=$(realpath analyse.py)
(cd "$out/data" && python3 "$script")
phase=$(realpath phase.py)
(cd "$out/data" && python3 "$phase" "$out/phase/phase.csv")
```

For archived analysis use a writable copy of data/ and run analyse.py and phase.py
from that copy. The compressed timing and GC JSON files retain all measured
iterations, remove the local Java executable path and add launch block.
The thread and sample CSVs contain the direct observations. JFR binaries
stay in the working directory. Stats in stat.txt are snapshots of the
selected /proc/stat CPU rows just before each fork and once at the end.
The steal field describes aggregate vCPU scheduling over those intervals,
not the time stolen from a particular thread.

## Timing Protocol

The eight treatment cells use one worker, G1, 768 MiB fixed heap, ActiveProcessorCount=2.
Each of ten blocks rotates the order of the four lengths. For each length,
launch two fresh JVMs, alternating which encoder starts by block. One invocation
is one series including one lazy plan build in the packed arm. Invocation setup
clears the plan and teardown checks parity and restores the data outside
the timed region. The previous five warmup and six timed iterations are
lengthened from 300 to 500 ms each. These are iteration targets, not a
guarantee that the JVM converged. No profiling options during timing.

Compare mean elapsed time per series in each matched block. Positive gain
means default minus packed is positive. Resample ten paired block differences
50,000 times with seed 411 for exploratory 95% percentile intervals. The
unit is the block, not a single iteration. No outlier removal or multiplicity
correction. Also report paired median, wins, order strata, the range of means
after dropping one block and means using the first or last three measured
iterations in each fork. Percent saved is relative to the overall default
mean. Order and elapsed time can still interact.

After seeing preliminary results for the four primary lengths, a supplementary
run tested 40 calls in ten further paired blocks, seed 413 for bootstrap.
It ran separately after the profiles and phase controls. Its launch blocks
cannot be matched to the four original lengths. The point was chosen
adaptively and is exploratory.

The shared VM had another JMH job at launch. CPUs 7 and 8 were quiet in
a short preflight sample and were used instead of the prior 1 and 2.
These are affinity restrictions, not dedicated CPUs. Other tenants, clock
changes and scheduling can affect this run. Do not pool it with earlier
campaigns as if executed under identical conditions.

## Allocation Protocol

* Separate JMH GC profiler runs at 28 and 64 calls, three forks per cell
  with the parent 300 ms iterations. gc.alloc.rate.norm is bytes per series,
  not retained heap. The profiler may count harness and other threads.
  Its throughput timings are excluded from the primary results.
* Three more JVMs each measure 192 observations after 128 warmups for
  each combination of 1, 28 and 64 calls and default, packed or reused.
  Read getCurrentThreadAllocatedBytes immediately around Series.series.
  Verification is outside the observations. Reuse starts with an existing
  plan and skips reset. Estimate fresh-plan overhead as the difference of
  fresh and reused medians in each JVM. This is not a direct object-size
  measurement. The returned parity is checked after every series.
* In each of these JVMs, after a separate 256-series warmup, sample 1,600
  fresh series of 28 calls with jdk.ObjectAllocationSample. Keep only
  stacks containing Series.series. Count each sample once in order of
  precedence, SharedByteXor.bestPair, remaining SharedByteXor.compile,
  remaining PackedParityPlan.prepare, PackedParityPlan.encode or other.
  Report the mean of per-recording shares of sample weights. Sampling
  estimates allocation pressure. No inference about elapsed-time shares.

## Hardware Status

hardware.sh records a capability probe before any perf run. Exit 2 means
the host could not qualify. This VM reported a hypervisor, no perf executable
and ENOENT on all three perf_event_open requests. No cycle, reference-cycle
or hardware cache-miss observations were obtained. No separate physical
host was available. The optional perfnorm branch requires a confirmed
physical host with accessible counters and has not been validated here.
Run the unprofiled campaign separately there. Inspect counter availability,
multiplexing, CPU topology and scaling before interpreting normalized
events, which can include JVM and validation work. They are not direct GHz.

## Phase Counter Protocol

Eight more JVMs replay the [parent sequence](../../README.md) using the
same block seeds and warmup. A ThreadMXBean read surrounds each series
outside the elapsed timer. The early baseline and late idle control have
no added load during measurement. Other phases still include cache
treatments and four arithmetic threads on vCPUs 3–6. On other machines
select CPUs that do not overlap this set. The 25 ms sleeps before late
blocks remain. Keep trials 2–7 as in the parent. Fit the monotone median
gain per length and interpolate the zero. Values outside the grid are
stored as signed infinities. Counter deltas in intermediate treatments
also encompass the intervention. Use only baseline and idle to assess drift.

## Results and Limits

The original timing wrapper encountered a shell parsing error after its
last result when the script was edited during execution. All 80 completed
JMH exports matched the planned launch order in the console log. All 480
measurement values and per-fork iteration counts were validated. The last
CPU snapshot was collected separately at completion. The corrected wrapper
is also used for the supplemental run.

### Timing Results

| Calls | Default ms | Packed ms | Gain ms | 95% interval ms | Packed wins |
|---:|---:|---:|---:|---:|---:|
| 28 | 2.605 | 2.943 | -0.339 | -0.782 … 0.201 | 2/10 |
| 32 | 3.033 | 3.441 | -0.407 | -1.012 … 0.266 | 3/10 |
| 40\* | 4.180 | 3.464 | 0.716 | -0.047 … 1.620 | 7/10 |
| 48 | 4.638 | 3.910 | 0.728 | -0.352 … 1.566 | 8/10 |
| 64 | 7.240 | 4.462 | 2.778 | 1.178 … 5.232 | 10/10 |

The asterisk marks the adaptive follow-up. At 48 calls the interval spans
zero. At 64 all ten pairs favoured the packed implementation. One default
fork averaged 18.275 ms with a single iteration at 46.021 ms. Removing
that whole block reduces mean gain from 2.778 ms to 1.647 ms. Median paired
gain was 1.479 ms. At 48, default-first and packed-first blocks give −0.096
and +1.552 ms respectively. Five pairs per order cannot isolate causality.
The primary median steal fraction was 8.80% over the two vCPUs. Neither
this fraction nor an isolated outlier was used to adjust the estimates.
These workloads support reporting tested ranges rather than selecting a
universal first profitable count.

### Allocations

Median allocation in fresh minus reused series was 312,880 B in two JVMs
and 313,696 B in the third, at all three lengths. A reused plan allocated
2,096 B per call, compared to 32 B for default. At 28 calls the median
fresh total was 371,568 B compared to the GC profiler's 371,655 B per
operation. At 64 it was 447,024 vs 447,168 B. These are cumulative
allocations. They do not measure retained bytes or resident set size.

In each recording the first in-scope sample had an anomalous weight
(538.7 to 539.5 million bytes vs at most 523,816 thereafter). It appears
to cover activity before the target loop. Boundary.java verifies chronology.
We retained these events in the data and excluded the first per recording
for the site estimates after inspecting the mismatch. The resulting total
weight was within 0.11% of 1,600 times the independently observed median
bytes in each JVM, compared to about 1.9 times the expected total before
correction. This consistency check does not guarantee per-site accuracy.
sites.csv includes both raw and adjusted shares.

The largest path was SharedByteXor.bestPair (mean 70.1%, range 65.6–74.6%
of adjusted weights). Most of that weight was attributed to the counts
matrix at line 54. PackedParityPlan.encode allocates a scratch array at
line 88. Reusing the counts workspace within a single preparation and
checking per-call scratch reuse are hypotheses for future tests. No
implementation or concurrency behaviour was changed.

### Replay With Thread Allocation Counters

The estimated crossing moved from 22.54 to 26.57 calls. At 28 calls the
packed median time increased from 1.883 to 2.237 ms with a median 371,568 B
in both phases. Within each of the 64 JVM/length combinations, median
packed bytes were identical across phases. This argues against an increase
in allocation volume in these replays. The cost of allocating the same
number of bytes could still change. The historical 23 → 60 shift did not
recur at its original magnitude and remains unexplained.
