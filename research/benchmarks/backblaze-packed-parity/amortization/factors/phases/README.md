# Does Compilation Explain the Late Break-Even Shift?

Follow-up to the [phase anomaly](../README.md) at 4 KiB per shard, JDK 25.0.5.1,
17+3 geometry. The original 23.39 → 59.51 comparison used different phases
of the same eight JVMs without added load during either comparison window.
Those historical runs have no JFR recording. We replay the protocol on this
VM, not the original events. No production threshold changes.

## Reproduction

Use the [parent prerequisites](../README.md) including the clean pinned
Backblaze checkout and J25. Supply a directory containing only the four
Maven Central jars listed in jars.sha256. Coordinates are org.openjdk.jmh
(jmh-core and jmh-generator-annprocess 1.37), org.apache.commons
(commons-math3 3.6.1), net.sf.jopt-simple (jopt-simple 5.0.4).
Use absolute paths and fresh directories. Run sequentially.

```bash
export J25=/path/to/jdk25
out=/tmp/phase-study
lib=/path/to/jars
bash trace.sh /path/to/JavaReedSolomon "$out"
"$J25/bin/javac" --release 25 -d "$out" Dump.java
"$J25/bin/java" -cp "$out" qualification.Dump "$out"/*.jfr > "$out/events.csv"
bash jmh.sh "$out" "$lib"
bash pages.sh "$out"
bash confirm.sh "$out" "$lib"
python3 export.py "$out" "$out/results"
cp "$out/classes/host.txt" "$out/results/"
here=$PWD
(cd "$out/results" && python3 "$here/analyse.py" && python3 "$here/control.py" && python3 "$here/check.py" "$out/check")
```

For archived analysis, copy data/ to a writable directory and run analyse.py,
control.py and check.py from that directory without arguments. Requires NumPy,
pandas and SciPy. JMH 1.37 emitted an Unsafe deprecation warning on JDK 25.

## Phase Replay

Five groups of eight processes, 640 timed arms per JVM in addition to
warmup. The parent repeat protocol, codec checks and seeds are reused.
Rotate original, trace and plain runs per seed. The plain variant keeps
warmup but replaces both middle cache treatments with uninterrupted series
(no JNI eviction or timer split). Historical phase labels persist in its CSV.
Run the two Linux page probes separately in alternating order by seed.
Trials 2–7 determine the crossing by interpolating the zero of an isotonic
fit to median paired savings. An unbracketed crossing above 80 ranks above
all finite observations and is stored as inf. Medians use all eight JVMs.

| Protocol | Early | Late idle |
|---|---:|---:|
| Uninstrumented replay of the parent (original MXBeans retained) | 24.30 | 51.17 |
| Custom JFR windows and JIT log | 24.71 | 26.35 |
| Same instrumentation without middle intervention | 22.83 | 28.05 |
| Linux thread page counters | 23.83 | 29.84 |
| Same counters and AlwaysPreTouch | 23.08 | 23.82 |

One late original run had no win by 80. Seven of eight original runs shifted
later. At 28 calls the median default time was 2.12 → 2.13 ms and packed
1.96 → 3.04 ms. A descriptive Theil–Sen fit to default minus packed by
length puts the median fixed disadvantage at 1.01 → 1.87 ms and the slope
at 42.8 → 40.2 µs/call. The intercept includes other fixed work and is
not an isolated measurement of plan construction. Instrumented groups
showed smaller median shifts. Different JVMs and time periods prevent
assigning this difference solely to the instrumentation.

## Flight Recorder and HotSpot Logs

16 recordings, 12,800 arm events including warmup, 6,192 compilations,
128 deoptimization events, 32 collections. Every codec compilation ID in
the filtered JFR data was found in the corresponding unified compilation
log. The two clocks have different origins. Join by run and compile ID.
A made-not-entrant entry alone is not counted as a JFR deoptimization.

All 22 events with Factors.time in the recorded stack occurred during
warmup. They were BitSet.recalculateWordsInUse loop_limit_check events
during SharedByteXor.compile. The late interval starts at the first idle
or load event and ends with the last arm. No deoptimization was recorded
there. 184 compilation events intersected this span, including 14 level-3
SDK wrapper compilations. No successful non-OSR level-4 recompilation of
SharedByteXor.compile, PackedParityPlan.prepare, PackedParityPlan.encode or
InputOutputByteTableCodingLoop.codeSomeShards intersected it. The timing
loop itself did reach level 4 late in six full recordings. This does not
exclude effects from inlining or code generated earlier.

Dropping whole pairs whose JFR arms overlap GC leaves the full trace
crossings unchanged and shifts the plain late median from 28.05 to 27.45.
This tests direct overlaps, not all GC consequences. The strongest original
outliers were unrecorded, so no event can be assigned to them retrospectively.

## Heap Control

getrusage(RUSAGE_THREAD) samples enclose each timing on the benchmark
thread. In the demand group, 45/384 early and 192/384 late idle packed
windows had at least 50 minor faults (descriptive cut). With pre-touch
both counts were zero. There were no major faults. For each block subtract
the early-to-late shift with pre-touch from that without. Median reduction
4.18 calls, exploratory 95% bootstrap interval −3.60 to +9.50 (20,000
block resamples). Matched idle lengths with and without many faults also
show mixed signs. Pre-touch moves work to startup, excluded here. Memory
first touch is a plausible contributor, not a sufficient explanation.

## JMH Comparison

JMH 1.37 average time, one thread, same CPU affinity, heap and G1. Each
invocation represents a complete series. Invocation setup clears the plan,
the first packed call constructs it inside the timer, teardown checks parity
and restores input. The generated average-time stub was checked for this
ordering. Checks and resets can still affect the following cache state.
Each fork uses five 300 ms warmup and six 300 ms measurement iterations.
The primary series ran all default lengths first, then all packed lengths,
five independent JVMs per cell. The follow-up alternated length and arm
order by block, one fresh JVM per cell in each of five blocks.

| Calls | Default ms | Packed ms | Mean gain ms | Follow-up gain ms |
|---:|---:|---:|---:|---:|
| 16 | 1.305 | 1.850 | −0.545 | |
| 24 | 2.203 | 2.400 | −0.197 | |
| 28 | 2.473 | 2.557 | −0.084 | −0.242 |
| 32 | 2.854 | 2.601 | +0.253 | −0.151 |
| 48 | 3.918 | 3.224 | +0.695 | |
| 64 | 5.271 | 4.047 | +1.224 | |

Resample the five fork means independently by arm in the first series,
and the five block differences in the second (20,000 draws, descriptive
95% percentile intervals). These differ from JMH's default score intervals.
The initial 32-call interval [+0.017,+0.482] did not replicate
[−0.644,+0.177]. Both 28-call intervals include zero. Gains at 48 and 64
calls were larger in the primary study. These lengths were not separately repeated.
Do not infer a universal cutoff or assume stationarity from warmup alone.

## Data Notes

The five timing CSVs follow the parent schema with condition renamed phase.
Page probes append minor and major fault counts. Probe deltas enclose split
interventions where applicable. JFR CSV times are ns relative to the first
warmup arm, so some timestamps are negative. Compilation reason/action
columns hold OSR and success flags. The id column is the compile ID or GC ID.
The JIT extracts keep lines for the project, Backblaze, runner and BitSet.
Raw JFR binaries and full JVM logs remain outside Git. Reproduction regenerates
them. The JSON files preserve iteration scores, omit the local JVM executable
path and add the launch block in check.json. Derived CSVs use ms unless
otherwise labelled. The aggregate analysis uses whole JVMs as units.
