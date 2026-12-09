# Independent controls for multi-term and rational equations

Freeze these four constructed laws, the noise control and the scoring rules before running either search. No task label, expression, coefficient or coordinate role enters the SDK. These probes test specific mechanisms separately from the public benchmark.

| Law | Target |
| --- | --- |
| Additive | a sin(u) − b log(v) + c √w + d/u − e cos(v) |
| Mixed | a u cos(v) − b log(w)/u + c √v − d w |
| Unanchored | (a sin(v) + b √w − c) / (u + d/v + e √w) |
| Anchored | (a log(u) + b v − c cos(w)) / (1 + d √v + e w) |
| Noise | Independent uniform draw on [−1, 1) |

For each seed in 191, 1483 and 5323 and each law in table order starting at index zero, set `key = 16 * seed + 3 * index`. Draw a, b, c, d and e in order from [0.35, 1.65) with Java `SplittableRandom(key)`. The two denominators stay positive throughout both samples. Use separate random streams with seeds key + 1 and key + 2 for the 160 training rows and 192 external rows. Draw u, v and w independently and uniformly from [0.35, 2.4) for training. Each external coordinate independently selects [0.06, 0.30) or [2.5, 4) with equal probability and is uniform within its interval. All external coordinates thus leave the training range. For noise, draw the target after each triple.

Present each matrix in orders (u, v, w) and (v, w, u) with identical targets. Treat permutations as paired checks of the same 12 signal draws and three noise draws. Compare `broadSearch().withJointCoordinatePairs().withRecombinedResponses().withExpandedCoordinateLaws()` against those same options plus `withProjectedCoordinateLaws()`. For each trial, fit both arms on fresh identical copies of the training observations and fix both rankings and choices before constructing the external sample.

A candidate passes when all 192 external predictions are finite and each absolute error is at most `1e-8 + 1e-6 * abs(target)`. Record availability of any passing candidate separately from success of the ordinary SDK choice (`parsimonious`, falling back to `best`). Keep fit failures, empty results, the first passing rank (one-based, zero if absent), its formula, and the actual selection. Report outcomes separately by law, arm and order. The first passing rank is diagnostic only. Numerical agreement does not establish a symbolic identity.

With Java 25 on Linux, set `controls` to the absolute directory containing this file and run from the project root.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" \
  "$controls/ProjectedControls.java" > "$controls/results.tsv"
```
