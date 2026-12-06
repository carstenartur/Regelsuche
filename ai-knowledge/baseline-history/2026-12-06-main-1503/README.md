# Qualified main reference after PR #1503

The merged revision `eb3ba93590ada5f8e1152e462f0fe9f2d63ae302` passed its own CI push with the previous 1,021,655-token reference. Its 1,031,335 tokens were an increase of 9,680, within the existing 15,000 allowance. This checkout predates the competition features. When the reference was qualified, the later #1504 main push had been cancelled and the #1505 push was still running. [Merged PR](https://github.com/carstenartur/Regelsuche/pull/1503) · [Accepted push](https://github.com/carstenartur/Regelsuche/actions/runs/47653828070) · [Source, jobs, reports and hashes](provenance.json)

The [original acceptance archive](https://github.com/carstenartur/Regelsuche/actions/runs/47653828070/artifacts/15995745544) matched its published length of 29,215,938 bytes and SHA-256 `5682926945664150f327385454122f6c2b7aa6585f6c3e08bbc313fffc6bb5e3`. The archive identified a complete, clean checkout. Every one of its 294 indexed entries matched its size and SHA-256. Each of the 64 entries present in Git matched the blob on that revision. A fresh native scan with released extractor v0.1.10 reproduced the [original check](accepted-check.json) and [original complexity report](accepted-complexity.json) byte for byte. The consumer semantic verification and the native policy covering 17 hotspots also passed.

| Checkout measured against the original reference | Estimated tokens | Increase | Trend |
| --- | ---: | ---: | --- |
| #1503, independently accepted on main | 1,031,335 | 9,680 | Pass |
| Binomial-power feature on merged #1505 | 1,035,275 | 13,620 | Pass |
| Local integration of the binomial-power feature and #1506 | 1,036,815 | 15,160 | Exceeds the allowance by 160 |

The candidate was measured locally. Its source and tree are recorded in the provenance. The [original failed trend](original-integration-trend.json) retains the failed comparison. With the independently accepted [snapshot](metrics-snapshot.json) as its reference, the [same candidate comparison](replayed-integration-trend.json) records +5,480 tokens. All three trend thresholds are identical in these reports. The unchanged [previous reference](previous-baseline.json) remains available alongside the [qualified source’s original comparison](accepted-trend.json).

The [native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) reproduces the snapshot from the retained accepted reports. The active reference is an exact copy of that snapshot. The subsequent Pull Requests require their own CI runs.
