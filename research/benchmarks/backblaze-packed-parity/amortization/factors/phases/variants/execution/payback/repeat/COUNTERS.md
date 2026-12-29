# What Does One Cycle Mean?

A wall-time crossover measures when a job finishes earlier. Cycles count
processor work while a thread runs, not time waiting to run. Instructions
per cycle and misses per input byte are useful diagnostics, but cannot
replace elapsed time in the calculation. An invariant timestamp counter
or a frequency multiplied by elapsed time is not a hardware cycle count.

## Linux Availability

On this host JMH 1.37 reported that perf, perfasm and perfnorm could not
start the perf executable. A direct, user-only perf_event_open probe
also returned ENOENT on cycles, instructions, cache-misses and ref-cycles.
Software events opened. This does not distinguish virtualization from
every other possible host restriction. Installing perf alone would not
change the result of that syscall. The [probe output](data/probe.csv)
refers only to a short counter availability test, never a parity workload.

```bash
gcc -O2 -Wall -Wextra -Werror counters.c -o "$work/probe"
"$work/probe"
```

A nonzero exit indicates missing hardware events. No privilege or kernel
changes are required by the experiment. Hardware profiling needs another
host with usable events. See the [Linux ABI](https://man7.org/linux/man-pages/man2/perf_event_open.2.html).

## Profile a Fixed Operation

[perfnorm.sh](perfnorm.sh) targets the earlier **Measure.encode** benchmark
with one full 17+3 encode per operation. Build the original execution
classes with the grandparent build.sh, separately from the Life harness.
Use the same JMH jars and base. An example from this directory follows.

```bash
bash ../../build.sh "$base" "$LIB" "$work/fixed"
BYTES=4096 bash perfnorm.sh "$base" "$LIB" "$work/fixed" "$work/hardware"
```

This optional hardware run has **not** been validated on a working PMU
here. Check event names, supported events, multiplexing and perf output
on the target CPU. Report cycles/op, instructions/op, cache-misses/op and
the CPU model. Divide by 17 times BYTES for counts per input byte. Repeat
with a reduced event list when the available physical counters cannot
schedule the requested combination. The generic cache-misses event has
CPU-specific meaning. perfasm is useful to locate samples in compiled
code and is not the same experiment. A profiler around the JVM can also
include work by JIT, GC and infrastructure threads.

Never read perfnorm output on Life.chunk as cycles per encoding. One shot
can be one call or a large batch and the benchmark alternates two kernels.
The fixed benchmark instead profiles separate warmed-up variants. It does
not measure cold-start amortization. Windows and macOS assembly profilers
are platform-specific and were not evaluated.

## Worker-Level Diagnostic

Run separately from the main campaign on Linux with a C compiler and JDK.

```bash
bash diagnostic.sh "$base" "$LIB" "$dir" "$work/worker"
python3 -B worker_results.py "$work/worker" "$work/replayed"
```

[Worker.java](Worker.java) delegates to the same Life methods. It brackets
each shot with snapshots in invocation setup and teardown. [worker.c](worker.c)
reads Linux task-clock for the JMH worker and requests hardware events on
that same thread. An unavailable or multiplexed event is left blank, never
replaced by zero. getrusage(RUSAGE_THREAD) supplies voluntary and involuntary
context switches and minor and major page faults. A page fault is not a
CPU cache miss. The task clock is a software estimate of scheduled thread
time, not a split into user and system time.

[JMH wall times and event deltas](data/worker.csv) cover slightly different
boundaries. Snapshots bracket the JMH timer and add their own overhead.
Exclude verification, build and the cache lookup. JIT compiler and GC threads
are not in this worker's CPU count. JVM stops and scheduling can affect
wall time. A gap does not by itself identify a cause. [Window totals](data/worker_totals.csv)
are diagnostic only. Both 4 KiB forks run in sequence after the primary
campaign, with a different load and seeds. Each covers 5 GiB per data shard.
Do not pool them into the statistical sample.
