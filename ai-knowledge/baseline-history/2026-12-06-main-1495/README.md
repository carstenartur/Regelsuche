# Qualified main reference after PR #1495

The [successful CI push on main](https://github.com/carstenartur/Regelsuche/actions/runs/47618626577) tested the merged revision `2d05c3144626765734687440f4ec2dc96627635c`, tree `06f803bdf9b7c03634475cd86ac4ab99c4652b02`. This revision is the merge base of the first recurrence evidence branch and was already on main before this feature. The full workflow, including its checkout-local CI check, succeeded. [Merged PR #1495](https://github.com/carstenartur/Regelsuche/pull/1495) · [Ancestry comparison](https://github.com/carstenartur/Regelsuche/compare/2d05c3144626765734687440f4ec2dc96627635c...c26b97def31c69126a0d25629405190802dc99dc)

The [acceptance ZIP](https://github.com/carstenartur/Regelsuche/actions/runs/47618626577/artifacts/15978361761) had the published 29,216,499 bytes and SHA-256 `24e2c077df0347d6822bb806d189165b8cf856eb378dca999126aafda18567a3`. Its index recorded a complete clean checkout of the qualified revision. All 294 included files matched their indexed sizes and hashes. All 64 entries backed by tracked files matched the original Git blobs. A fresh native scan on a second clean checkout reproduced [check.json](accepted-check.json) and [complexity.json](accepted-complexity.json) byte for byte, passed semantic coverage and retained 17 accepted hotspots.

| Input to the native comparison | Estimated tokens | Reference | Increase | Existing 15,000 limit |
|---|---:|---:|---:|---|
| Qualified merged main, #1495 | 1,021,655 | 1,015,035 | 6,620 | pass |
| Local sequence and measurement integration before exact limit certificates, `67ff5da` | 1,029,835 | 1,015,035 | 14,800 | pass |
| Local integration with limit certificates, `12264d9` | 1,031,195 | 1,015,035 | 16,160 | fail |
| Same certified integration against qualified main | 1,031,195 | 1,021,655 | 9,540 | pass |

The active reference is the [complete native snapshot of #1495](metrics-snapshot.json). The [previous seed](previous-baseline.json), [accepted comparison](accepted-trend.json), [original integration failure](original-integration-trend.json) and [comparison against the qualified predecessor](replayed-integration-trend.json) retain both outcomes. The feature and its policy files stay identical across the two integration comparisons. Further integration must pass a fresh checkout scan and the regular CI gates.

The [native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) applies directly to this folder with the previous seed and original accepted reports. Its output files are `metrics-snapshot.json` and `accepted-trend.json`. Both were reproduced byte for byte with a fresh compilation of the four projection sources from extractor v0.1.10. [Run, source, artifact and report hashes](provenance.json)
