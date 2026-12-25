# Do We Need the XOR Search to Fill a Packed Table?

A controlled comparison for the Backblaze 17+3 geometry. Hold the
packed format, cache, source snapshot, adapter, scratch buffer and
encoding loops constant. Change only how a missing map is built and
verified. These are isolated benchmark classes, not production switches.

## Three Builders

* **xor** compiles the unchanged PackedParityPlan. It finds shared bit
  pairs, evaluates the circuit for each possible byte and independently
  checks all 256 outputs against the original multiplication table.
* **direct** packs the three source bytes for each x directly. It still
  rejects nonlinear tables. Check zero, then for every nonzero x check
  the word against the word for x with its lowest set bit cleared, XOR
  the corresponding basis word. The smaller index has already been
  checked, so this tests the entire linear extension of the eight basis
  values. A source comparison with the same expression that filled the
  table would be circular.
* **basis** fills the words by that recurrence with zero initialization.
  It keeps the original exhaustive source comparison unchanged. This
  isolates the discovery step even if the order of checking matters.
  On cache hits all three builders run the full source comparison.
* **default** is Backblaze's own Java loop, used only as the external
  reference for the amortization and encoding comparisons.

[generate.py](generate.py) creates separate class paths. At trial start,
each packed JVM checks all 17 × 256 words against a separate direct
implementation and rejects a modified non-basis value (83) on both a
populated and an empty cache. Every encoding series is checked against
Backblaze after timing. No recovery or disk I/O is timed.

## Counting and Timing Are Different Experiments

[Circuit.java](Circuit.java) calls the actual bestPair selector and
replays substitutions for each input column. For a sum of m bits count
max(0,m−1) two-input XORs. Count one more per shared gate. Verify the
result on every possible byte. [Counts by column](data/circuit.csv) use
zero-based indices and −1 for an absent pair. In the first column bits
3 and 5 co-occur 11 times. The final column needs no gates. Across
the 17 maps the cost for evaluating all bit equations once falls from
1,184 to 569 (−51.9%). This is a circuit model, not machine instructions
or work in the encoding loop. A direct builder does not need to evaluate
these bit equations. The packed words contain no record of the gates.

## Protocol

Linux x86-64 shared VM, reported Intel Xeon Platinum 8573C, affinity 7,8,
G1, 768 MiB fixed heap, two active processors, one worker. JMH 1.37 and
Java 25 bytecode across Temurin 25.0.5.1+2-LTS, OpenJDK 27.0.1.1+4-22
and 28-ea+29-2360. JDK 28 is early access. Reuse the pinned dependencies
from [the earlier study](../sizes/README.md).

1. [TableStudy](TableStudy.java) uses SingleShotTime. Seven launch blocks,
   each covering three JDKs and four separate class paths in rotated order.
   Each JVM visits 16 tasks 20 times to warm up and 30 times for measurement.
   Tasks rotate within each sweep. Each block uses matching seeds and order.
   Worker-thread allocations bracket timing and exclude resets and checks.
   They include possible harness overhead and are not retained heap.
2. [FreshBuild](FreshBuild.java) runs separately after the mixed study
   with AverageTime. Three additional launch blocks per JDK and builder.
   Four warmup and six measurement iterations of 300 ms each. Clear the
   product cache before each invocation outside the timer. Invocation
   setup can affect cache locality and timing overhead. No codec or
   input allocations in the measured method. This cross-check gives
   the builder more time to compile. Do not pool the two protocols.

| Mode | Inside the timer |
|---|---|
| empty | One fresh prepare with product cache cleared before timing |
| warm | One fresh prepare with products from previous work |
| ready | One encode with an already used plan at 1, 4, 16 or 64 KiB per shard |
| series | 1, 2, 4, 8, 16, 24, 32 or 64 calls at 4 KiB per shard, new plan and cleared products |
| reuse | 1 or 16 calls at 4 KiB, new plan with existing products |
| filler | Single calls occupying the two build slots for default, excluded from analysis |
| confirm | Dedicated AverageTime run with empty product cache |

Here empty never means a new process or flushed CPU caches. A ready call
includes adapter checks and a one-byte mutation. Repeated series use
the same arrays, restoring the input after the final parity check.

[Summary](data/summary.csv) uses the median of seven JVM medians for
mixed tasks and the median of three JVM means for confirmation, in µs.
Ratios use the median of paired JVM ratios, with values below 1 faster.
Min/max ratios show the range over launch blocks. [Crossings](data/crossings.csv)
uses the first tested series length beating default in at least 4/7 pairs
there and at all larger tested lengths. The 95% bootstrap range uses
20,000 resamples of complete blocks (seed 411), retaining unresolved
crossings as infinity. Sparse grids and shared-VM variability limit precision.

## Reproduce

The generator reads the original PackedParityPlan and SharedByteXor
blobs from fb34e97a so the historical XOR arm still compiles the search
builder. Use a full checkout containing that commit.

From this directory with absolute J25, J27, J28, BB and LIB variables
exported, a clean Backblaze checkout d3c481dc69471e0c47ff6f67f33d53bde941675e
and the [pinned jars](../../jars.sha256). Adjust CPUS if necessary.

```bash
work=$(mktemp -d)
bash ../../longrun/prepare.sh "$BB" "$LIB" "$work/build"
bash run.sh "$work/build" "$LIB" "$work/raw"
bash confirm.sh "$work/build" "$LIB" "$work/raw"
python3 collect.py "$work/raw" "$work/data"
"$J25/bin/java" -cp "$work/build/classes" Circuit.java > "$work/data/circuit.csv"
python3 analyse.py "$work/data"
```

For analysis alone run `python3 analyse.py data` with NumPy and pandas.
The three compressed CSVs preserve every measured score including fillers,
iteration order, VM build, launch block and worker allocations where available.

## Results and Limits

With an empty cache in the mixed experiment, direct packing wins all
21 paired build comparisons. At 4 KiB per shard, ready-plan encoding
medians differ by less than 0.3 µs between search and direct packing in
each JDK. Across all twelve ready cases, median paired search/direct
ratios range from 0.961 to 1.028. These are observations, not an
equivalence test. The loop, table contents and layout are unchanged.

| JDK | Build µs search / direct / basis | Build bytes search / direct | Ready 4 KiB µs search / direct | First calls search / direct / basis |
|---|---|---|---|---|
| 25 | 1038.5 / 37.6 / 40.7 | 73280 / 26776 | 29.37 / 29.19 | 24 / 2 / 2 |
| 27 | 948.1 / 41.0 / 40.4 | 73192 / 26728 | 26.68 / 26.90 | 24 / 2 / 1 |
| 28 EA | 920.0 / 55.4 / 53.5 | 73192 / 26728 | 27.56 / 27.53 | 24 / 2 / 2 |

The mixed-study median paired search/direct build ratios are 22.6, 23.8
and 16.6. A ratio of marginal medians can differ. This is especially
important for warm products where map generation is bypassed. For example
the two JDK 25 warm medians are 56.9 and 28.5 µs but the median paired
ratio is only 1.045. No stable warm-cache advantage is claimed.

Direct packing wins at two calls in 5/7, 4/7 and 4/7 pairs respectively.
Its bootstrap crossing ranges are 1–4, 1–4 and 2–4 calls. Search ranges
are 24–32, 24–24 and 24–32. A qualifying majority is not a guaranteed
win for a particular new plan. These thresholds apply to 4 KiB only.

The findings favor a search-free builder for this table-based execution
path. They do not rank direct packing versus basis expansion reliably,
evaluate a backend executing the circuit itself, or justify dropping
source checks. No change to production behavior in this experiment.

The dedicated AverageTime confirmation also favors direct packing in
9/9 pairs. Median JVM means for search / direct / basis in µs were
925.1 / 39.5 / 35.4 on JDK 25, 990.3 / 39.7 / 58.7 on 27 and
1111.0 / 35.0 / 68.7 on 28 EA. Variation was substantial. On JDK 25
the direct fork means ranged from 33.1 to 117.7 µs, with a pronounced
drop during the first fork. No convergence or exact speedup is assumed.
All iterations were retained.
