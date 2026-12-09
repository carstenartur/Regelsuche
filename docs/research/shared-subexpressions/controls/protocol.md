# Controlled extrapolation with repeated subexpressions

Freeze this driver, the four signal laws, the noise control and the acceptance rule before fitting the two profiles. The intermediate expression z appears in more than one role in every signal law. The SDK receives only the three numeric inputs and the target. The experiment measures numerical recovery, which can also succeed through an algebraically equivalent formula.

| Case | Intermediate z | Target |
| --- | --- | --- |
| Log sum | u + sin(v) | a z + b log(z) + d |
| Wave product | log(u) + v | a z cos(z) + b √u + d |
| Ratio | u / v | (a z + b sin(z)) / (z + c) |
| Three branches | √u + v | a sin(z) + b √z + c z + d |
| Noise | none | independent uniform draw on [−1, 1) |

For each seed in 1361, 4813 and 9721 and each case in table order starting at index zero, use `key = 32 * seed + 4 * index`. A Java `SplittableRandom(key)` draws a, b, c and d in that order, uniformly on [0.6, 1.8), [−1.6, −0.5), [0.3, 1.3) and [−0.5, 0.5). The ratio omits d. The same coefficients apply to training and external points.

Use independent streams with seeds key + 1 and key + 2 for 168 training rows and 200 external rows. Draw u, v and the irrelevant w independently and uniformly on [0.65, 2.25) for training. Each external coordinate independently selects [0.27, 0.60) or [2.35, 3.1) with equal probability and is uniform within its interval. Every external coordinate leaves the training range. All logarithm and square-root arguments are positive since u and v are positive and v is less than π. The ratio denominator exceeds 0.3. For noise draw the target after all three coordinates of each row.

Keep targets fixed and pass the columns in orders (u, v, w) and (w, u, v). Report both orders as paired checks of the same 12 signal draws and three noise draws. Compare the inner profile from the [previous study](../../inner-coefficients/README.md) with the same configuration plus `withSharedSubexpressions()`. Fit the two profiles on identical independent copies of each training matrix. Fix both rankings and choices before constructing the external rows.

A passing candidate gives finite real predictions at all 200 external points and each absolute error is at most `1e-8 + 1e-6 * abs(target)`. Report the existence of a passing model separately from success of the ordinary SDK choice (`parsimonious`, falling back to `best`). Preserve failures, empty results, the first passing rank (one-based, zero if absent), its formula and the actual selection. The first passing rank is diagnostic only.

With Java 25 on Linux, set `controls` to the absolute directory containing this file and run from the project root.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" \
  "$controls/SharedControls.java" > "$controls/results.tsv"
```
