# When Does the Generated Vector Circuit Pay for Itself?

[Repeated JVM starts, forecast validation and Linux performance counters](repeat/README.md)

The [earlier steady-state comparison](../README.md) found a throughput
advantage for the generated shared vector circuit after extended warmup on
**OpenJDK 28-ea+29-2360**. This experiment starts the clock at the first
use of each encoder. It covers the same 17+3 geometry at 1, 4, 16, 64,
256 and 1024 KiB per shard. One call processes 17 times the shard size in
input, writing another three shards. Calls reuse the same arrays. The
volume is cumulative and is not the size of a resident dataset.

## What Is Charged

- [cached.py](cached.py) times a private content-addressed cache lookup.
  On a miss it launches [Discover](../Discover.java), runs the shared
  vector-only branch of [emit.py](../emit.py), invokes javac in a separate
  process and publishes the resulting class directory by rename. The cache
  key includes the compiler release metadata, compiled dependencies, the
  generator and the harness input classes. Each hit verifies the file
  digest. The directory must be private and trusted. A checksum detects
  accidental corruption, not malicious replacements.
- The total charge includes running the child processes, key generation,
  compilation and class verification. The enclosing Python interpreter's
  startup, project build, launcher, benchmark JVM launch, JMH setup, data
  creation and post-shot parity checks are excluded. The build figures are
  **external wall-clock measurements**. They are added once to the vector
  series. The general encoder needs no generated artifacts.
- [Life.java](Life.java) uses JMH 1.37 SingleShotTime without discarded
  warmup. One fork per size and block, one worker. First use includes
  loading and creating the corresponding kernel, first plan creation in
  the packed arm and the initial encode. The first arm may also initialize
  shared classes. The class file may survive a process restart. The JIT
  state does not. This is a new JVM, not an OS page-cache flush.
- A pair consists of one shot per encoder, switching order each pair and
  rotating the starting arm between blocks. One initial call, then a
  cumulative 32 MiB per shard, then increments of 32 MiB per shard.
  Every call changes one byte. After each shot Backblaze verifies the final
  parity and the input is restored. The complete [score records](data/shots.csv)
  include order, cumulative calls and the two shot times in microseconds.
  Never average the JMH aggregate across different workloads.
- Accumulate each encoder's elapsed times separately. At checkpoint n,
  net savings are cumulative packed time minus cumulative vector time
  minus the build or hit charge. A crossing is the first **tested** count
  that is strictly ahead there and at all later tested counts. The previous
  checkpoint bounds the interval. Zero denotes no observed sustained lead.
  The last point alone may qualify for reporting, but not for dispatch.
- Both arms run in one JVM. Background compilation may overlap the other
  arm or a parity check. The result is a paired estimate, not the latency
  of two entirely separate standalone programs. The [JIT record](data/jit.csv)
  reports the number of row methods with a regular level-4 compilation
  and first/last initial timestamps since JVM startup, excluding OSR.
  These timestamps are not additive costs. No separate sum of JIT
  duration is added to elapsed time.

## Two Experiments

Linux x86-64 shared VM reporting Xeon Platinum 8573C, 768 MiB fixed
G1 heap and two active processors per fork. The incubating Vector API is
restricted to the benchmark module. The generated kernel assumes a
fixed matrix and separate 17+3 equal-length arrays. The packed adapter
retains its source checks. Neither code generation nor the table path
changes Backblaze.

1. [Sequential calibration](run.sh), blocks 0–2 on logical CPUs 7 and 8.
   Three rotations of the six sizes, 1 GiB cumulative per shard per arm
   in each fork. Each rotation starts a new private cache, then five JVMs
   reuse it. [Forecast](data/forecast.csv) uses the deficit at 1 GiB
   and the average marginal saving over the second half of that run.
   For a positive saving d, predict floor(n + deficit/d) + 1, clamped
   to one. No positive slope means no forecast. Each rotation uses its
   own measured miss and median hit times. This linear extrapolation
   does not determine automatic selection.
2. [Extended validation](extend.sh), blocks 3–4. Six new builds and six
   separate restarts using those exact files. First run per size pays
   full generation. Second run per size uses a stored class, rotates
   CPU pairs and changes the starting arm. After inspecting calibration
   times the limits were set at 4, 5, 7, 8, 8 and 7 GiB per shard,
   respectively. The script schedules three single-worker tests concurrently on
   distinct logical CPU pairs 1/2, 3/4 and 7/8. Shared machine load and
   the number of active jobs vary. This second campaign tests longer
   horizons under a different load. Each size/state has one extended
   observation, not a population confidence interval. Never subtract
   the two thresholds to estimate the benefit of a stored class.

**Run log.** A separate build and Maven tests shared CPUs 1/2
with the first stored-class 16 KiB run. Its [excluded shots](data/overlap.csv)
show a sustained crossing at 249,856 calls. The setup charge is repeated
for context and applies only once. The replacement ran the same block,
input seed, cache and horizon on CPUs 5/6 without those tests. During
the repeat up to four benchmark processes were active. The other JVMs
had distinct affinities but shared host resources. For reproduction use
the normal three lanes, with no external build or test jobs.

## Findings

In sequential calibration the median build took **1,891.5 ms** across
three builds. Phase medians were 96.4 ms for discovery, 35.1 ms to emit
source and 1,773.6 ms for javac. Phase medians need not sum to the median
total. The median of 15 verified hits was **2.14 ms**. All builds produced
the same 20,240-byte class. In the 18 calibration forks the last of the
17 row methods reached regular level 4 between 3.486 and 12.724 seconds
after JVM start. The vector path saved time over the second half in all
18 calibration runs. At the end of 1 GiB per shard, however, it was
still behind in 17 runs even before charging for code generation.

The extended runs show the last non-winning and first persistently
winning checkpoint as **(previous → first]** in calls. This notation
describes samples only. It does not imply a monotone curve within an
interval. A dash means no sustained win by the last sample. The final
two columns are the more conservative selection rules, also in calls.

| KiB per shard | New class | Stored class | Tested up to | Select if new | Select if stored |
| ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | (2,195,456 → 2,228,224] | (1,507,328 → 1,540,096] | 4,194,304 | 2,359,296 | 1,540,096 |
| 4 | (819,200 → 827,392] | (548,864 → 557,056] | 1,310,720 | 827,392 | 557,056 |
| 16 | (286,720 → 288,768] | (221,184 → 223,232] | 458,752 | 288,768 | 233,472 |
| 64 | (95,232 → 95,744] | (88,576 → 89,088] | 131,072 | 112,128 | 89,088 |
| 256 | (16,512 → 16,640] | (20,096 → 20,224] | 32,768 | 22,912 | 20,224 |
| 1024 | (5,280 → 5,312] | (5,600 → 5,632] | 7,168 | 6,560 | 5,632 |

[Crossings and final times](data/crossings.csv) include actual preparation
costs. In [the cumulative curves](data/trajectory.csv), vector_s excludes
the external one-time charge, net_saved_s includes it. The [profile](data/profile.csv)
is an example specific to these runs. Use zero for an unconfirmed option.

### How Well Does the Shorter Run Predict the Longer One?

Median of three forecasts per state from the sequential runs versus one
observation from the extended campaign. These use different JVMs and
different system load. Errors include both model and run-to-run variation.

| KiB | Predicted new | Observed new | Predicted stored | Observed stored |
| ---: | ---: | ---: | ---: | ---: |
| 1 | 1,717,739 | 2,228,224 | 1,169,599 | 1,540,096 |
| 4 | 1,036,671 | 827,392 | 765,352 | 557,056 |
| 16 | 266,704 | 288,768 | 222,838 | 223,232 |
| 64 | 99,402 | 95,744 | 86,622 | 89,088 |
| 256 | 22,486 | 16,640 | 19,102 | 20,224 |
| 1024 | 5,628 | 5,312 | 5,020 | 5,632 |

A stored class saves generation work but gives no guarantee of an earlier
observed crossing in a different process. For a short series or unknown
reuse, keep direct packing. Validate longer series from first use on the
target machine before enabling the policy.

## Selection and Limits

The SDK record `TableXorReductionSdk.ParityCalibration` holds one shard size
and separate call counts for generating or loading a class. A zero threshold
means the packed implementation remains selected. This is an opt-in policy,
not a new default or hardware detector. The SDK does not depend on the
incubating Vector API. [Adaptive](Adaptive.java) is the runnable 17+3
integration. It uses the SDK decision once per series, not once per call.

To avoid reacting to a late sign change, [analyse.py](analyse.py) applies
each of the two measured setup costs to **both** extended timing traces for
that size. Each trace must show at least four winning checkpoints at its end.
The policy takes the later of the two sustained crossings. A missing crossing
on either trace disables that option. This is a conservative heuristic, not
an independent test set or statistical bound. For expected usage beyond the
last measured point it assumes the lead persists. In particular, never
infer an exact integer threshold from the checkpoint grid.

Use a trusted local profile from the target CPU, JDK and fixed matrix.
Runtime version and class digest checks are additional safeguards, not
a way to trust an arbitrary calibration. The caller must not modify the
Backblaze multiplication table. Class selection uses a private application
cache. [populate.py](populate.py) publishes a digest-named hard link to
the cached file on filesystems supporting hard links. Missing profiles,
unsupported shapes, mismatched class bytes or a failed build in the Java
integration fall back to the packed encoder. The command-line launcher
requires an existing well-formed profile. A cache miss with insufficient
expected reuse does not launch a compiler. The launcher includes validation
and dispatch work outside JMH. The measured thresholds compare the kernels
and their preparation, not Python/Java launcher overhead, array validation
or the time to read a policy file. A previous in-process warm vector kernel
is a different workload. Retain the selected encoder for the series.

## Reproduction

Use an isolated host, a clean Backblaze checkout at
d3c481dc69471e0c47ff6f67f33d53bde941675e and the pinned
[JMH jars](../../../jars.sha256). Export absolute J25, J28, BB and LIB paths.
J25 prepares the common baseline, J28 compiles and runs the specialized
harness. Use paths without spaces, Python 3.11+ and Linux taskset. Set CPUS,
LANE0, LANE1 and LANE2 for the available CPU pairs as needed.

```bash
work=$(mktemp -d)
base="$work/base"
dir="$work/harness"
bash ../../../longrun/prepare.sh "$BB" "$LIB" "$base"
bash build.sh "$base" "$LIB" "$dir"
bash run.sh "$base" "$LIB" "$dir" "$work/raw"
bash extend.sh "$base" "$LIB" "$dir" "$work/raw"
python3 collect.py "$work/raw" "$work/data"
python3 analyse.py "$work/data"
python3 test_analysis.py
bash client.sh "$base" "$dir"
bash checks.sh "$base" "$dir" "$work/tests"
bash auto.sh "$base" "$dir" "$work/data/profile.csv" "$work/client-cache" 4096 100
```

The example arguments are **bytes per shard** and **expected calls**.
The example verifies one real encode and prints the chosen route and client
setup time in ns. It does not execute the entire forecast workload. Run the
example again with a higher expected count to test generation and reuse.
For offline analysis of the archived inputs run `python3 analyse.py data`.
The original calibration used the pre-policy baseline classes. The additive
SDK record does not change the measured methods. Rebuilding the common
classes can invalidate the cache key. Recalibrate before deployment.
