# Selection controls

Freeze this driver before either comparison run. Run it unmodified with the previous and revised Java classes. For each profile use the normal public scientific search and the usual `parsimonious().or(result::best)` choice. The test isolates selection by offering two fixed executable laws through `withTransferSources` for four of the six cases. These are engineering stress tests with a known answer in the candidate pool. They do not measure blind symbolic discovery. Both linear controls use the ordinary search alone.

- Saturation compares a response clipped at input 0.8 with its unsaturated reciprocal approximation, which has a pole just above 1. The fitting experiment contains one high input at 1. External inputs range from 0.85 to 1.05.
- Cancellation compares (exp(u) − 1) / u with a continuation using expm1 near zero. One input is 1e−20. All external inputs are in [1e−22, 1e−18).
- Clean and noisy use the same affine response, once exactly and once with uniform additive noise in [−0.02, 0.02).
- Weak adds a small quadratic contribution to a nonlinear response plus the same noise amplitude. Both the simpler and complete response are offered.
- Growth includes a real exponential trend and an additive sine term. Its simpler competitor drops the sine.

Use seeds 20411, 38083 and 65257 and multiply responses including any noise by 1e−12, 1 or 1e12. Repeat each sample with both columns swapped and row order reversed. These are paired sensitivity checks of the same three independent draws per law. Each run uses 128 observations and 256 fresh test points from a separate seed. The test points are generated only after selection. Normalize predictions by the response multiplier. Require finite absolute errors no greater than 1e−8 + 1e−6 times the absolute target on every external point for deterministic cases. For the two noisy cases require normalized external RMSE against the underlying mean no larger than 0.025. A missing choice fails. Report the first rank, selected rank and expression, numerical pass and error for all 108 runs.

From each checkout with Java 25, set `controls` to the absolute path of this directory and choose a different `output` file for each revision.

```bash
mvn -B -ntp -pl regelsuche-math-algorithms -am compile
classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" "$controls/SelectionControls.java" > "$output"
```
