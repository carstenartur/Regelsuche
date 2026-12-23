# What Does a Worker Actually Reuse?

These follow-up measurements keep the earlier [Compact selection and calibration](../README.md) fixed. We ran 126 single-threaded JMH 1.37 forks on a shared AMD EPYC 9V74 Linux VM with a 384 MiB fixed heap and two active processors. The builds were OpenJDK 27.0.1.1+4-22 and 28 EA+29-2360. Compare within a JDK. All runs encode 17 input shards of 4 KiB into three parity shards using the same matrix. Only one input byte changes per call. The upstream library stays unchanged.

## Fresh Workers

[Field.fresh](Field.java) times a single batch with zero warm-up in each of 30 JVMs. The codec, delegating loop and buffers exist before timing. The clock includes adapter creation, first use, compilation during execution and all encodes. JVM launch, source generation, javac, disk traffic and parity checks are outside. Original selects the stock InputOutputByteTableCodingLoop through the same delegate. Seeds 9401–9405 pair independent JVMs by input. We reverse the implementation order on even seeds.

| JDK | Loop | 1 | 256 | 4,096 | 32,768 |
|---|---|---|---|---|---|
| 27 | Original | 7.20 | 66.48 | 574.91 | 4,678.48 |
| 27 | Packed | 12.48 | 68.68 | 235.06 | 1,460.81 |
| 27 | CompactPREFERRED | 170.76 | 523.86 | 573.68 | 862.06 |
| 28 | Original | 8.09 | 68.37 | 585.65 | 4,738.40 |
| 28 | Packed | 11.96 | 82.68 | 258.43 | 1,408.48 |
| 28 | CompactPREFERRED | 144.96 | 695.14 | 745.42 | 958.30 |

Each cell is the median cumulative time in milliseconds over five forks. Read columns as checkpoints in an uninterrupted run. The [opening experiment](../data/initial.csv) instead stops a different process at each length. [fresh.csv](fresh.csv) stores the JMH outer batch score in microseconds followed by cumulative nanoseconds after call one and every 256 calls through 32,768.

At 256 calls Original wins 3/5 on 27 and 5/5 on 28 EA. Packed wins every 4,096-call comparison and Compact every 32,768-call comparison. These are decisions for fixed batch lengths, not thresholds at which a running application should switch implementations.

![Batch lengths](reuse-three.png)

## What Can We Predict?

We locked the rate to the earlier [warm data](../data/warm.csv) at 4 KiB, subtracting Compact's median fork mean from Packed's (28.62 µs on 27 and 31.66 µs on 28 EA). None of the new warm measurements or validation suffixes set that rate. Given a positive saving, forecast the tie in calls as

    k + max(0, CompactElapsed(k) - PackedElapsed(k)) / savingPerCall

Use the same time units throughout. A tie is a continuous estimate. The observation is the first positive Packed-minus-Compact checkpoint that stays positive through the end. Resolution is 256 calls after call one. A blank observation means no sustained lead by the end. It is not a zero or an exact crossing at 32,768.

* After 1 and after 256 use the prefixes of both validation traces. These are diagnostic forecasts conditional on measuring both implementations.
* Prior 256 uses the median of five such 256-call forecasts from seeds 9001–9005. Prior median simply reuses the earlier median observed checkpoint. Both are available before starting a new job.

| JDK | Crossings / 5 | Median observed (completed) | Error after 1 | Error after 256 | Error prior 256 | Error prior median |
|---|---|---|---|---|---|---|
| 27 | 5 | 15872 | 9400 | 1926 | 1009 | 1536 |
| 28 | 5 | 18432 | 13210 | 1137 | 4928 | 3328 |

[All paired estimates](forecasts.csv) and [calculation](report.py). Errors are median absolute distances in calls to observed checkpoints. These five pairs per JDK describe this machine and workload. A production decision requires the distribution of work per worker and the cost of choosing the wrong loop.

For example, JDK 28 EA seed 9405 had a deficit of 695.135 − 83.764 = 611.371 ms by call 256. At 31.656 µs saved per call this predicts a tie near 19,569. The first lasting lead appeared at 18,432. On 27, seed 9402 overshot by 12,040 calls. A longer prefix improved the median error over a single call on both JDKs. When restricted to earlier runs, the prior 256 model beat the empirical median only on 27.

![Paired forecasts](reuse-prediction.png)

## Warm Requests and Working Sets

[Construct](Construct.java) creates the loop and the entire ReedSolomon object including its matrix for each encode. It uses the library constructor directly. [Field.warm](Field.java) keeps the codec and delegate and changes the active loop every one or 16 encodes, or retains it throughout. This separates two integration choices. Differences between those paths also include dispatch and object lifetime effects. We keep the geometry constant, so a change of matrix is outside this timing comparison.

| JDK | Loop | New codec + loop | New loop | New loop per 16 | Reuse 1 set | 64 sets | 1,024 sets |
|---|---|---|---|---|---|---|---|
| 27 | Original | 173.15 | — | — | 164.22 | 155.37 | 159.43 |
| 27 | Packed | 130.72 | 86.86 | 45.03 | 39.35 | 55.11 | 65.74 |
| 27 | CompactPREFERRED | 81.34 | 47.29 | 10.61 | 9.87 | 10.08 | 18.02 |
| 28 | Original | 197.93 | — | — | 138.98 | 175.34 | 180.56 |
| 28 | Packed | 137.29 | 93.36 | 52.69 | 41.17 | 48.89 | 56.02 |
| 28 | CompactPREFERRED | 74.32 | 56.56 | 11.81 | 6.86 | 8.25 | 14.71 |

Values are microseconds per encode, median of three fork means after five 400 ms warm-ups and six 400 ms measurement periods per fork. The [constructor results](construct.csv) and [other warm results](ready.csv) retain all six iteration means in µs per JMH operation. For batch 16 divide by 16. Batch zero means a reused loop and one encode. One thread owns each adapter and all arrays. Teardown checks parity against Backblaze for every touched buffer set and checks Compact's final adapter execution count.

Rotating 1, 64 or 1,024 preallocated sets changes the payload from 80 KiB to 5 MiB to 80 MiB. This changes locality, including ring indexing and address translation. It does not isolate cache misses. Forks can vary considerably on a shared VM. We retained all iterations and show individual Compact means.

![Reuse and rotating sets](reuse-buffers.png)

## Reproduction

Use the [parent setup](../reproduce.sh) through its build and audit steps to obtain a working directory containing j27, j28, lib and v78. With an absolute path to this directory in FIELD, run the following from that working directory.

```bash
bash "$FIELD/run.sh"
bash "$FIELD/construct.sh"
work=$PWD
cd "$FIELD"
python3 report.py "$work/field" "$work/construct"
python3 figures.py
```

To audit archived measurements, run just `python3 report.py` and `python3 figures.py` here. The latter needs NumPy and Matplotlib and also renders the earlier [batch comparison](../data/initial.csv), [JFR](../data/zoom.csv), [balance](../data/traces28.csv) and [volume](../data/summary.csv) figures for the article.
