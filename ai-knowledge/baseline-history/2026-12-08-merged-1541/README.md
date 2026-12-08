# Accepted main reference for the shifted-strip research

The [main push after #1541](https://github.com/carstenartur/Regelsuche/actions/runs/48000515066) passed with 1,073,415 estimated context tokens at commit `ece7b5ed11476dffb4471ea77045261df9d3cfd4`. The [independent PR run](https://github.com/carstenartur/Regelsuche/actions/runs/47987206400) checked the same Git tree and produced the same native snapshot. The archive verification covers 294 indexed files and 64 tracked Git blobs in each accepted run. The active reference copies the [accepted native snapshot](metrics-snapshot.json) byte for byte.

## Interpolation after the scoped workspace and scalar worker changes

The [original Gradle check](https://github.com/carstenartur/Regelsuche/actions/runs/48064572806/job/147471100598) measured commit `3526c0aa14e31b10d5e11e975f2d024c85d51008`, which combines the #1542 interpolation with main after #1548 and #1552. The only [original trend violation](original-integrated-interpolation-trend.json) was the estimated context size.

| Source | Reference | Estimated tokens | Increase | Outcome |
|---|---|---:|---:|---|
| Accepted main after #1541 | Previous #1539 | 1,073,415 | 9,760 | Passed |
| Original integrated #1542 | Previous #1539 | 1,078,775 | 15,120 | Exceeded the 15,000-token limit by 120 |
| Same #1542 reports replayed | Accepted main after #1541 | 1,078,775 | 5,360 | Passed |

The [native verification](https://github.com/carstenartur/Regelsuche/actions/runs/48065146542/job/147473122282) reproduced the original snapshot and trend byte for byte. Applying the accepted main reference to those same reports gives the [replayed trend](replayed-integrated-interpolation-trend.json). Both comparisons use limits of 15,000 additional tokens, three units of concept radius and ten normalized context-debt units. The [provenance](integrated-interpolation-provenance.json) identifies the exact source trees, extractor, archive digests, policy hashes and raw report hashes. The [original driver](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) runs the released extractor's projection.

## Original width-proof comparison

The #1544 study measured 1,080,915 estimated tokens. Its [original comparison](original-width-trend.json) against #1539 increased by 17,260. The [native replay](replayed-width-trend.json) against the accepted #1541 reference increased by 7,500. [Width-proof provenance](provenance.json)

The [original Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/48001650822/job/147259701752) measured the complete study at caa36f21ef757ee2667f98c400984752e59bc173. Using extractor v0.1.10, the [native projection](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) reproduces its [original rejection](original-width-trend.json) and original snapshot byte for byte against the [previous reference](previous-baseline.json). The [accepted-main replay](replayed-width-trend.json) uses the same original reports. Both comparisons use the 15,000-token, three-radius-unit and ten-normalized-debt-unit thresholds.
