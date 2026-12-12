# Search-graph overlay screenshot readiness

## Observed failure and evidence boundary

The [product/Docker job for PR #1681](https://github.com/carstenartur/Regelsuche/actions/runs/48969278871/job/150616572957)
ran 238 browser tests: 237 passed and `searchGraphOverlayMatchesBaseline` failed.
Its retained 70 × 30 image differs from the accepted image at five pixels above
the unchanged channel tolerance. The ratio is 5 / 2,100 = 0.00238095, above the
unchanged 0.002 limit. The [original comparison](ci-comparison.json),
[actual image](ci-actual.png), and [difference image](ci-diff.png) are preserved.
The differing pixels lie at the lower rounded corners; the formula interior
does not differ. A local surrounding view also exposes two edge captions
behind this node, so those corners include other overlays' backgrounds and
shadows.

The exact five-pixel CI event was **not reproduced locally**. Both the original
waiter and the corrected waiter reproduce the accepted search-graph PNG byte
for byte on the extracted, policy-pinned Chromium. CPU throttling and alternate
edge ordering did not reproduce that particular failure. The evidence therefore
does not identify the original CI event conclusively as an animation race.

## Demonstrated readiness defect and correction

The previous waiter observed only the first `.graph-node-math` element. It could
release a screenshot while a background edge caption was still moving. The
new parameterized browser control holds the first formula stationary and moves
an overlapping background caption by 80 pixels using three mechanisms:

- a continuous Web Animation;
- a step animation whose geometry stays constant before its final jump;
- JavaScript updates on animation frames, without a Web Animation object.

With the original waiter from `3c058ac`, all three controls fail because the
background still reports `running` when readiness returns. With the correction,
all three pass and independently check the final background position and the
unchanged foreground position. See [red output](readiness-red.txt) and
[green output](readiness-green.txt).

The waiter now requires all overlays' positions, sizes, transforms, opacities,
and identities to remain stable, and rejects pending or running animations in
the overlay subtree. Its existing 250 ms stable interval and 15 second timeout
are unchanged. The product layout, screenshot contents, all committed PNGs, and
every comparison tolerance remain unchanged.

## Verification and limitations

- The 22-module Maven browser dependency reactor completed `test-compile`.
  This is compilation evidence, not an executed browser-suite result.
- The changed Java file compiles with Java 25, `-Xlint:all -Werror`.
- The three controlled regressions fail with the original waiter and pass with
  the corrected waiter, without skipped cases.
- The unchanged search-graph pixel test and both visual-policy contract tests
  pass: three tests, no failures or skips. Its [comparison receipt](unchanged-comparison.json)
  records identical actual/baseline SHA-256 values and zero differing pixels.
  See [the complete focused output](unchanged-pixel-and-policy.txt).
- An attempted complete local JUnit browser run ended with SIGKILL (`-9`).
  Before termination, it recorded a passing, byte-identical search-graph image,
  but also failing local image comparisons: `demoSummaryMatchesBaseline`
  (2,482 pixels), `inspectorMatchesBaseline` (324 pixels), and dimension
  mismatches for `replayBlockMatchesBaseline` (976 × 251 instead of 976 × 250)
  and `retainedCandidateReplayRadarAndProofMatchBaselines`' replay image
  (672 × 417 instead of 672 × 410). That run is neither complete nor green.
  A separate, unnecessary classpath-export rebuild also ended with SIGKILL;
  neither aborted attempt is counted as a pass.

The local executable is Chromium 159.0.8154.6 extracted from the policy-bound
Playwright image, and Java Playwright is 1.65.2. The remaining host environment
is Debian 13, not the complete pinned Ubuntu container. Local checks therefore
do not replace the required hosted product/Docker run. That complete run must
qualify the integrated source before merging.

The published baseline `fd37516cc582c3e89b8ca519ba023bf8f1d61333` and local
`3c058aced7ed1fc373ae23972fbafea59de011d4` share the exact tree
`58166ad1f5f593a9fddb9d6459a919c7ae626a35`. [Source and artifact bindings](bindings.json)
record the controlled source variants and retained evidence identities.

## Maven reproduction

With Java 25 and Docker available, run the existing complete browser authority:

```bash
mvn --batch-mode --no-transfer-progress -Pfull \
  -pl regelsuche-browser-tests -am verify
```

The new controls belong to `MathRenderingVisualTest`, so the existing pinned
browser runner discovers them alongside every original visual baseline.
No additional workflow, rerun allowance, or comparison exemption is introduced.
