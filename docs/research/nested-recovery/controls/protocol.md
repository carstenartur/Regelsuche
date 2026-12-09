# Controlled extrapolation of nested laws

Freeze the driver, cases and acceptance rule before fitting either profile. These are deliberately constructed tests of the search grammar, kept separate from any benchmark. No task name, formula, coefficient or variable role enters the SDK.

| Law | Target |
| --- | --- |
| Log sum | a log(u + sin(v)) + b √w |
| Cosine difference | a cos(√u − v) − b |
| Exponential ratio | a exp(u / v) / (w + v) |
| Scaled sine | a w sin(log(u) + √v) |
| Noise | Independent uniform draw on [−1, 1) |

For each seed in 509, 2957 and 7841 and each law in table order starting at index zero, let `key = 16 * seed + 3 * index`. Sample a and b in order from [0.4, 1.6) using Java `SplittableRandom(key)`. The last two signal laws use only a. Use random streams with seeds key + 1 and key + 2 for the 168 training rows and 200 external rows. Draw all three coordinates independently and uniformly on [0.65, 2.25) for training. Each external coordinate independently selects [0.27, 0.60) or [2.35, 3.1) with equal probability and is uniform within its interval. Thus every external coordinate leaves the training range, all logarithms have positive arguments and both divisors stay positive. For noise, draw each target after sampling its three coordinates.

For every matrix preserve its targets while presenting the columns in orders (u, v, w) and (w, u, v). Report both orders as paired checks of 12 signal draws and three noise draws. Compare `broadSearch().withJointCoordinatePairs().withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws().withShortDecimalCoefficients()` with the same configuration plus `withNestedCoordinateLaws()`. For each trial, fit both arms on identical independent copies of the training observations and fix both rankings and choices before constructing the external rows.

For a numerical pass all 200 external predictions must be finite and each absolute error must be at most `1e-8 + 1e-6 * abs(target)`. Report the presence of a passing candidate separately from the outcome of the ordinary SDK choice (`parsimonious`, falling back to `best`). Preserve failures, empty results, the first passing rank (one-based, zero if absent), its formula, and the actual selection. Break down the results by law, arm and order. The first passing rank is diagnostic only. Numerical agreement does not prove a symbolic identity.

With Java 25 on Linux, set `controls` to the absolute directory containing this file and run from the project root.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" \
  "$controls/NestedControls.java" > "$controls/results.tsv"
```
