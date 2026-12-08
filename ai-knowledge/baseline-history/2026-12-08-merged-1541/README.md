# Accepted main reference for the shifted-strip width proofs

The [main push after #1541](https://github.com/carstenartur/Regelsuche/actions/runs/48000515066) passed with 1,073,415 estimated context tokens at commit ece7b5ed11476dffb4471ea77045261df9d3cfd4. The [independent PR run](https://github.com/carstenartur/Regelsuche/actions/runs/47987206400) tested the identical Git tree and produced the same native snapshot.

| Source | Reference | Estimated tokens | Increase | Outcome |
|---|---|---:|---:|---|
| Accepted main after #1541 | Previous #1539 | 1,073,415 | 9,760 | Passed |
| Original #1544 study | Previous #1539 | 1,080,915 | 17,260 | Exceeded the 15,000-token limit |
| Identical #1544 reports replayed | Accepted main after #1541 | 1,080,915 | 7,500 | Passed |

The accepted main archive contains 294 indexed files. Every size and SHA-256 matches. Its 64 tracked files also match their Git blobs. Both accepted archives identify clean checkouts. The [provenance](provenance.json) records the commits, jobs, archive digests and policy hashes. The active reference copies the [accepted native snapshot](metrics-snapshot.json) byte for byte.

The [original Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/48001650822/job/147259701752) measured the complete study at caa36f21ef757ee2667f98c400984752e59bc173. Using extractor v0.1.10, the [native projection](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) reproduces its [original rejection](original-width-trend.json) and original snapshot byte for byte against the [previous reference](previous-baseline.json). The [accepted-main replay](replayed-width-trend.json) uses the same original reports. Both comparisons use the 15,000-token, three-radius-unit and ten-normalized-debt-unit thresholds.
