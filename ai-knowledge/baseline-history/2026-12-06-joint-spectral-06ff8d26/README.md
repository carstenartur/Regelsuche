# Qualified trend reference for the measurement monitor

The [joint spectral discovery run](https://github.com/carstenartur/Regelsuche/actions/runs/47599605677) qualified merged [PR #1491](https://github.com/carstenartur/Regelsuche/pull/1491) at head `06ff8d26dc1dffb66d98db2f312b25bd28b8b696`. The tested checkout `7c15f57fa35a68adb8bbe878a592c71fdca76ad1` and the head share tree `9eeaa6294816785ea02c8e4f72b614e2f439d7a1`. Main subsequently merged that head into a newer base. The trend reference uses the qualified PR tree. Changes on the newer main base therefore enter the monitor's measured increase.

The [acceptance evidence](https://github.com/carstenartur/Regelsuche/actions/runs/47599605677/artifacts/15968958567) had the published byte count and SHA-256. Its clean checkout index was complete. All 294 indexed entries matched their digests and sizes. All 64 included repository files matched their Git blobs at the qualified head. The [native check](accepted-check.json) passed with the [preceding seed](previous-baseline.json). The complete projected [snapshot](metrics-snapshot.json) becomes the active reference.

| Native comparison | Measured tokens | Increase | 15,000-token check |
|---|---:|---:|---|
| Accepted #1491 against the preceding reference | 1,015,035 | 12,280 | Pass |
| [Original #1492 failure](original-pr1492-trend.json) against the preceding reference | 1,017,855 | 15,100 | Fail |
| [Original #1492 measurement against qualified #1491](replayed-pr1492-trend.json) | 1,017,855 | 2,820 | Pass |

The [original failing job](https://github.com/carstenartur/Regelsuche/actions/runs/47609389399/job/145955558095) used checkout `38a205377e6d125c75db4371fb341d01d62c616e`, whose tree matches the analyzed PR head `6dc58ed70c1ef8eab8daeb8db2e5c14b0075a14a`. For reproduction, use the [released projection driver and procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) with the [accepted complexity](accepted-complexity.json), check and seed from this folder. For the two #1492 comparisons use the raw complexity and check from [artifact 15969928949](https://github.com/carstenartur/Regelsuche/actions/runs/47609389399/artifacts/15969928949), first with the preceding seed and then with the accepted snapshot. Two independent compilations of extractor v0.1.10 reproduced all three projections and the original failing snapshot and trend byte for byte. The [provenance record](provenance.json) binds the reports, artifacts, policy and extractor sources.
