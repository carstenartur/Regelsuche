# Mixed-coordinate controls

Fix these cases before evaluating either search. The purpose is to distinguish missing candidates from unsuccessful selection, and to check sensitivity to column order. Each law is a synthetic probe. Its coefficients, name and coordinate roles stay outside the SDK.

Use seeds 293, 1069 and 4013. For each seed, draw three coefficients once with Java `SplittableRandom(seed)`, adding independent uniform draws on [0,1) to 2, 0.4 and 0.25 respectively to obtain a, b and c. Evaluate four laws and one independent noise control.

| Case | Response |
| --- | --- |
| nested | a + b cos(√u) − c log(v) |
| interactions | a + b u sin(v) − c log(w) / v |
| outer | w log(a + b √u + c v / u) |
| multiplier | √v (a + b cos(u) − c / w) |
| noise | Uniform on [−1,1), independently of the three inputs |

Use the same 96 training inputs per seed across all cases, with three independent coordinates uniform on [0.65,1.85). On 160 external rows each coordinate independently chooses [0.16,0.60) or [1.95,2.95) with equal probability and is uniform within its chosen interval. All three coordinates therefore leave the training range. Training and external data use separate random streams, with one noise draw after each triple. Present each matrix in orders (u,v,w) and (w,u,v), preserving its targets. These permutations form paired checks on the same observations. There are 12 underlying signal cases and three noise controls, each seen twice per arm.

Use the ordinary SDK with `broadSearch().withJointCoordinatePairs().withRecombinedResponses()` and the same options plus `withExpandedCoordinateLaws()`. Freeze both ranked sets and the ordinary choices (`parsimonious`, falling back to `best`) before constructing external rows. Count a strict pass only if every external prediction is finite and its absolute error is at most `1e-8 + 1e-6 * abs(target)`. For each arm report signal and noise separately, broken down by input order. Record coverage by any ranked candidate and by the actual choice. Retain the first passing rank (one-based, zero if absent), its formula, the chosen formula and all failures. The first passing rank is diagnostic only. This experiment measures numerical extrapolation on constructed data and does not establish symbolic identity.

With Java 25 and the reactor classes built, run from the project root on Linux:

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" \
  docs/research/expanded-candidates/controls/MixedControls.java > target/mixed-controls.tsv
```
