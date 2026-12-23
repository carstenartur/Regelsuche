# Executing the Parity Circuit Without Product Tables

Follow-up: [Startup-inclusive crossings, persistent reuse and opt-in selection](payback/README.md).

Does sharing common XOR expressions help when the generated code actually
executes the gates? Compare plain and shared equations in the same execution
model. Separately compare the resulting encoders to the current packed path.

## What Runs

[Discover.java](Discover.java) reads the three coefficient rows of the pinned
Backblaze 17+3 matrix. It calls the same SharedByteXor.discover used by the
opt-in SDK builder. For each of 17 inputs it exports the eight basis words,
ordered gates and 24 lists of output wires. [emit.py](emit.py) generates two
classes per representation. Plain expressions are reconstructed directly
from the basis. Shared expressions use the discovered gates, reducing the
model count from 1,184 to 569 two-input XORs. HotSpot can also optimize
plain Java expressions. These counts do not measure machine instructions.

* **Scalar** generates an unrolled expression per output bit for one byte
  at a time. It combines the results into three bytes.
* **Slice** splits 64 consecutive bytes into eight 64-bit planes using
  Long.compress. Each long XOR now operates on 64 independent positions.
  Long.expand reconstructs each output. Both transpositions are timed.
* **Vector** evaluates the expressions in parallel across ByteVector lanes,
  using logical shifts, masks, XOR and OR. All tested JVMs reported 64
  preferred byte lanes. This does not establish a hardware instruction count.
* **Packed** is a reused directly built plan through the checked adapter.
  **Backblaze** is the upstream default. They include their usual argument
  checks. The generated research kernels assume 17+3 disjoint equal-sized
  rows, offset zero and a fixed matrix. They write all outputs and use
  Backblaze for incomplete final groups. At the measured size there is no
  tail. These are experimental specializations, not SDK dispatch choices.

All eight variants use the same positions and seeded data for each block.
One operation mutates one byte and encodes 17 × 4 KiB of input into
3 × 4 KiB of parity. There is no I/O, recovery, matrix discovery, source
generation, javac or first plan preparation inside the timer. Results
describe reuse only. They do not measure end-to-end cold startup.

## Checks and Measurement

[Measure.java](Measure.java) compares each variant with the reference on
17 single-column tests covering every byte, then twice on 16 lengths
from 1 through 65,536 including partial groups and untouched suffixes.
[Checks](data/checks.txt) cover all three JVM versions. In the isolated
benchmark parity is checked after every iteration. In the interleaved
benchmark every single operation is checked outside timing.

JMH 1.37, Java 25 bytecode, Linux x86-64 VM reporting Xeon Platinum 8573C,
affinity 7,8, two active processors, one worker, G1, 768 MiB fixed heap.
JDK 25.0.5.1+2-LTS, 27.0.1.1+4-22 and 28-ea+29-2360. The incubating
Vector API is needed only for these research programs.

1. **Isolated** uses 72 sequential JVMs with default compilation settings.
   Rotate the launch order in three blocks, each with eight methods and
   three JDKs. AverageTime, four 350 ms warmups, five 300 ms measurements.
   Compute the mean per fork, then the median of three means. Short warmup
   and varying host contention make this a test of that particular protocol,
   not an estimate of peak throughput. No observations removed.
2. **Mixed** uses nine additional JVMs to shorten the gap between paired
   observations. Each JVM rotates all eight kernels in a common call site,
   over 40 warmup and 80 measured sweeps. SingleShotTime, synchronous
   compilation, tiered compilation disabled and a reduced threshold for
   generated row methods. [Interleaved.java](Interleaved.java) records
   worker CPU time and allocated bytes around each timer, including some
   harness costs. The CPU clock excludes other threads and does not
   represent elapsed latency. [Compilation](data/compilation.csv) counts
   distinct row methods with a regular C2 compilation before measurement
   and by process end, excluding OSR. This does not prove that the compiled
   code remained active or that it used particular instructions.

[Summary](data/summary.csv) and [fork scores](data/forks.csv) keep the
protocols separate. Mixed values are medians of three per-JVM medians.
Ratios use the median of paired fork ratios. Values below one favor the
numerator. Plain comparisons apply only to shared variants. Repeated
observations inside one fork are not independent JVMs. The protocols vary
several factors and cannot identify the cause of timing differences.

## Reproduction

From this directory with J25, J27, J28, BB and LIB exported as absolute
paths. Use the clean Backblaze checkout d3c481dc69471e0c47ff6f67f33d53bde941675e
and the [four JARs](../../jars.sha256). Adjust CPUS for the host. Use
paths without spaces for JMH fork arguments.

```bash
work=$(mktemp -d)
bash ../../longrun/prepare.sh "$BB" "$LIB" "$work/base"
bash build.sh "$work/base" "$LIB" "$work/kernels"
bash run.sh "$work/base" "$LIB" "$work/kernels"
bash interleave.sh "$work/base" "$LIB" "$work/kernels"
python3 collect.py "$work/kernels" "$work/data"
python3 analyse.py "$work/data"
```

The generated sources and compilation logs stay in the temporary directory.
To recompute the published summaries from the compressed records alone,
run `python3 analyse.py data` with pandas installed.

## Targeted Bit-Slicing Control

After seeing a large difference between JDK 25 and the later builds, we
ran the same SliceShared kernel in 12 further JVMs. The default and
disabled arms both log compilations, with order reversed in the second
launch block within each JDK. Only the disabled arm adds
`-XX:DisableIntrinsic=_compress_l,_expand_l`. This control uses the
isolated AverageTime schedule. Run after the commands above.

```bash
bash intrinsic.sh "$work/base" "$LIB" "$work/kernels"
python3 intrinsic.py "$work/kernels" "$work/data"
```

[Intrinsic control](data/intrinsic.csv) reports all five iterations
and each fork mean. Tag counts are literal occurrences in HotSpot
compilation logs, not the number of executed instructions. This small,
exploratory control tests the two substitutions together. It cannot
assign a separate effect to each one.

## Longer JDK 28 EA Cross-Check

The mixed experiment suggested a different ranking for the Vector API
on JDK 28 EA. To check for warmup sensitivity, the following separate
experiment uses ordinary tiered compilation with compilation logging,
20 one-second warmup iterations and six 500 ms measurements. Two launch
blocks in reverse order include both vector classes and the packed adapter.
This follow-up is exploratory and limited to this particular EA build.

```bash
bash extended.sh "$work/base" "$LIB" "$work/kernels"
python3 extended.py "$work/kernels" "$work/data"
```

[Extended records](data/extended.csv) retain the displayed warmup values
and full precision measured scores. The last column counts distinct C2
row methods at exit, excluding OSR. This is not a timestamp of convergence.

## Results

[How the packed table works and where it came from](../../../../../OVERVIEW.md#where-the-packing-idea-came-from). Compare the two values within each pair to isolate expression sharing. The packed table combines several outputs per lookup and uses no XOR search in this experiment.

Median wall time in µs per complete 4 KiB/shard call in the mixed control.
Values in pairs are independent equations / shared XORs.

| JDK | Backblaze default | Directly built packed table | Scalar | Bit-sliced | Vector API |
|---|---:|---:|---:|---:|---:|
| 25 | 74.4 | 51.9 | 1106.3 / 979.6 | 4854.1 / 4499.2 | 92.1 / 90.8 |
| 27 | 72.6 | 46.6 | 890.5 / 864.9 | 150.9 / 150.9 | 89.4 / 85.8 |
| 28 EA | 71.7 | 50.5 | 952.3 / 794.3 | 149.6 / 150.1 | 31.3 / 27.6 |

All 102 generated row methods per JVM had a non-OSR C2 compilation
before mixed timing. This is not a blanket warmup guarantee. On the first
JDK 28 EA run the packed adapter's matchesSource received a regular C2
compilation during measurement. In the mixed control, sharing saved 3.9%,
4.4% and 13.0% of worker CPU time in vector code relative to the plain
vector class on 25, 27 and 28 EA respectively (paired median). For sliced
code the changes on 27 and 28 EA were below 1% in magnitude. The scalar
class still took more than ten times the packed wall time. The timed
worker's median allocation delta was zero bytes for the generated kernels
in the mixed control. This excludes the prior code generation and JIT.

The isolated runs are highly variable. For example, on JDK 28 EA the
shared vector class ranged from 3,969 to 70,847 µs per operation, compared
with 26.6 to 28.0 µs across mixed JVM medians. Short timings cannot be
extrapolated to a fully compiled kernel. All 1,176 preflight comparisons
passed, as did the iteration checks. The Maven verification targeted
SharedByteXorTest, PackedParityPlanTest and TableXorReductionSdkTest
(15 tests). AdapterChecks passed and historical ablation sources were
regenerated and compared with the originally measured files.

In the isolated bit-slicing control, both default runs on JDK 27 and 28 EA
showed HotSpot substitutions for Long.compress and Long.expand. With both
disabled the JDK 27 means rose from 141–144 µs to 4525–4719 µs, and 28 EA
from 150–173 µs to 5083–5413 µs. The default 25 logs contained neither tag.
All four 25 runs were between 4.5 and 5.6 ms. These observations concern
these builds and this virtual CPU. They support a strong effect of the
two substitutions here, not a general statement about all JDK 25 systems.

In the longer JDK 28 EA runs all 17 regular vector row methods reached
C2 by exit. Each vector JVM needed several seconds of warmup. The first
one-second interval below 100 µs per call occurred at iterations 8 and
8 with sharing and 13 and 15 without. This diagnostic is not a cutoff
for convergence. Means of the six measured iterations per fork were:

| Order block | Packed µs | Independent vector µs | Shared vector µs |
|---|---:|---:|---:|
| 0 | 35.78 | 30.73 | 23.55 |
| 1 | 35.88 | 31.39 | 24.39 |

Sharing reduced elapsed vector time by 23.3% and 22.3%. This comparison
isolates the effect of explicit sharing more closely than the comparison
with the general, guarded packed adapter. It does not show that the
specialized class repays generation and compilation costs for short jobs.
Only two JVMs per variant were used in this follow-up. Keep direct packing
as the general SDK default and treat generated vector code as a candidate
for long-lived fixed matrices, pending other CPUs and a final JDK build.
