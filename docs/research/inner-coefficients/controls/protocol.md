# Controlled extrapolation with unknown inner coefficients

Fix the driver, cases and acceptance rule before fitting either profile. These constructed diagnostics are separate from the public benchmark. Only numeric training observations enter the SDK.

| Case | Target |
| --- | --- |
| Product with phase | a sin(k u v + b) + d |
| Shifted logarithm | a log(u / v + b) + d |
| Exponential of a difference | a exp(−k (u − v)) + d |
| Mixed cosine | a cos(k u − h √v) + d |
| Noise | Independent uniform draw on [−1, 1) |

For each seed in 883, 3929 and 8263 and each case in table order starting at index zero, use `key = 32 * seed + 4 * index`. A Java `SplittableRandom(key)` draws a, d, k, b and h in that order, uniformly on [0.6, 1.8), [−0.5, 0.5), [0.55, 2.1), [0.2, 1.4) and [0.55, 2.1). Keep the same coefficients for training and extrapolation. Equivalent reparameterizations can pass. A pass does not imply uniquely identified coefficients.

Use independent streams with seeds key + 1 and key + 2 for 168 training rows and 200 external rows. Draw u, v and the irrelevant w independently and uniformly on [0.65, 2.25) for training. Each external coordinate independently selects [0.27, 0.60) or [2.35, 3.1) with equal probability and is uniform within its interval. Every external coordinate leaves the training range. For noise, draw each target after sampling its three coordinates.

Keep the targets fixed and supply the columns in orders (u, v, w) and (w, u, v). Report both orders as paired checks of the same 12 signal draws and three noise draws. Compare the nested profile from the [previous study](../../nested-recovery/README.md) with the same configuration plus `withInnerCoordinateCoefficients()`. Within each trial fit both profiles on identical independent copies of the training observations. Fix the two rankings and choices before constructing the external rows.

A passing candidate must give finite real predictions at all 200 external points, each with absolute error at most `1e-8 + 1e-6 * abs(target)`. Report availability and the ordinary SDK choice (`parsimonious`, falling back to `best`) separately. Preserve failures, empty results, the first passing rank (one-based, zero if absent), its formula and the actual choice. The first passing rank is diagnostic only.

With Java 25 on Linux, set `controls` to the absolute directory containing this file and run from the project root.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" \
  "$controls/InnerControls.java" > "$controls/results.tsv"
```
