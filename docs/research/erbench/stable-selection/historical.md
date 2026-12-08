# Retrospective comparison on the earlier ERBench stress panels

The question was whether choosing another validated formula can reduce extrapolation error more often than returning the training median when the ordinary formula looks unstable. The two panels contain 96 public structure families with two draws per family. Their error patterns had already been studied during development. The separate, prespecified 64-draw panel remains the test of whether a new private competition entry is justified. [Earlier stress study](../extrapolation-stress/README.md) · [Primary result](README.md)

All 192 training-matrix hashes and ordinary selected expressions matched the archived ordinary runs. Both Java arms completed all fits. Each used the same anonymous training matrices, one CPU core and 45 seconds per fit. The tests below use the original scales and numerical tolerances. An extreme outcome has at least one nonfinite prediction or training-scaled external RMSE above one million. A strict numerical success requires every external point to lie within absolute error `1e-6 + 1e-6 * abs(reference)`. [Frozen protocol and metric definitions](protocol.md)

| Positions in public family order | Draws | Extreme ordinary / median / SDK | Strict successes ordinary / median / SDK | SDK scaled RMSE vs median, lower / equal / higher |
| --- | ---: | ---: | ---: | ---: |
| 500–531 | 64 | 8 / 4 / 4 | 10 / 11 / 11 | 5 / 58 / 1 |
| 800–863 | 128 | 6 / 3 / 3 | 22 / 22 / 22 | 3 / 123 / 2 |

The SDK changed six ordinary predictions across five families in the first panel and five predictions across three families in the second. For all eleven changes, the official recovery check was false for both the ordinary and SDK formulas. The unchanged formulas have equal recovery within each pair. The runs therefore give zero recovery gains and zero losses. The comparison with the median shows a difference in error magnitude on eleven draws and equal aggregate counts for both thresholds. The first panel retained a finite error of about 2.76 × 10¹⁹⁹. Nonfinite outcomes remained in the second panel. [Frozen predictions, training hashes, per-draw scores and symbolic checks](historical-raw.zip)

## Reproduction

The verified Java source tree is `776eadb0dec5598dc2d5a32d4ef2105d3fbde3fc`. Check out this report revision to use the historical panel switch, install the upstream ERBench dependencies, and point `ERBENCH_SOURCE` at a clean public ERBench checkout at `95bf15c27de68c3f170ca6140d2e4a811c60344f`. Run from the repository root with Java 25 and Maven. Each output directory must be new.

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile
study=docs/research/erbench/stable-selection
python3 -m zipfile -e "$study/historical-raw.zip" target/erbench-expected
for panel in historical-500 historical-800; do
  python3 "$study/qualify.py" "$ERBENCH_SOURCE" "target/erbench-$panel" --panel "$panel" || exit 1
  for expected in "target/erbench-expected/$panel"/*.tsv; do
    cmp "$expected" "target/erbench-$panel/$(basename "$expected")" || exit 1
  done
done
```

The archive contains both numerical score tables, the training-only choices for each comparison, and the original scorer's results for every changed ordinary–SDK pair. Historical replay reports no private-entry decision. [Tested SDK revision](https://github.com/carstenartur/Regelsuche/commit/92833004ea86610fa715ff8411ee7b359150cde3)
