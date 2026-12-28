# Dual phase anchors · 28 December 2026

[Java 25 run 52296064922](https://github.com/carstenartur/Regelsuche/actions/runs/52296064922) succeeded on [dfb040de](https://github.com/carstenartur/Regelsuche/commit/dfb040de6c5118511eecedebe64a007ca9a73726). The six provider tests passed. The [log extract](summary.log) preserves the paired counts. [Four case-level TSVs](https://github.com/carstenartur/Regelsuche/actions/runs/52296064922/artifacts/18050742267) have seven-day retention. The digest reported by Actions is `sha256:67d2e7ad356dbb404a6cd2cafbcc7486b00af747786ec1888bc4e536ebebbb94`.

## Decision

Keep dualAnchors opt-in for clean affine sine and cosine models. No historical improvement was observed. This experiment provides no reason to switch the default or submit a new competition entry.

## Paired numerical results

| Panel | Wide | Dual | Gained | Lost | Calling-thread CPU s, wide / dual |
|---|---:|---:|---:|---:|---:|
| 444 historical, provider | 0 | 0 | 0 | 0 | 0.937 / 0.921 |
| 444 historical, portfolio | 7 | 7 | 0 | 0 | 152.592 / 152.361 |
| 240 synthetic, provider | 112 | 145 | 33 | 0 | 0.238 / 0.161 |
| 240 synthetic, portfolio | 118 | 153 | 35 | 0 | 42.804 / 42.815 |

The 40 draws per family gave the following selected portfolio results.

| Family | Wide | Dual |
|---|---:|---:|
| Affine sine | 17 | 33 |
| Affine cosine | 16 | 35 |
| Exponential | 40 | 40 |
| Squared affine form | 40 | 40 |
| Nested sine | 5 | 5 |
| Sine with training noise | 0 | 0 |

All 444 training hashes matched the archived panel. Both historical portfolio arms reached the evaluation limit twice and completed 442 times. Both standalone arms reached the generation limit twelve times. No timeouts occurred. All 240 synthetic pairs completed in both modes. Actual portfolio CPU over both panels was 195.396 vs 195.176 seconds. This single run supports a quality comparison at matched caps. It does not establish a speed advantage.

The 444 tasks were filtered by a previous solver. The control is the nine-provider paths profile with parsimonious selection and best fallback. This deliberately isolates one provider change. The 38/444 reported for a different historical configuration is not the reference for this study. No symbolic oracle or private leaderboard was used. The synthetic draws have fresh parameters within prespecified families. They are independent draws, not a blind sample of all formula structures. Two additional portfolio gains beyond the standalone gain should not be attributed to an individual search stage without tracing the selected trees.

See [protocol and reproduction](README.md). The workflow used for the single run is retained as a non-triggering example in this directory.
