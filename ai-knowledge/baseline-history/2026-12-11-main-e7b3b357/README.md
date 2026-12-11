# Accepted context reference: e7b3b357

Source: actual merged main `e7b3b35727fc72bff3e248c7cb7d5d49002e187e` (tree `14318f791dc64c0b31e3d6fdb2ecb76d21e22d2b`), [successful complete main push](https://github.com/carstenartur/Regelsuche/actions/runs/48742504017), original [quality acceptance artifact](https://github.com/carstenartur/Regelsuche/actions/runs/48742504017/artifacts/16506320555). All 307 indexed files were verified against their recorded sizes and digests, including 67 exact tracked Git blobs and two untracked generated benchmark outputs. The index hash, original ZIP hash and source bindings are recorded in `provenance.json`.

The accepted original complexity and check reports are retained byte-for-byte in `native-projection-evidence.tar.gz`, along with the prior baseline, the new complete snapshot and trend, the original failing candidate trends and the projected comparisons. The accepted ZIP itself does not contain snapshot/trend files. Those are calculated using the unmodified pinned extractor 0.1.10 native TrendAnalyzer and StableIo, not claimed to be original hosted reports. The separate replay driver uses typed Java maps with a strict JSON transport; it reproduced all six existing candidate snapshot/trend files byte-for-byte with the previous baseline before replacing it. The original source SHA-256 identities are recorded in provenance. The archive includes the replay script (temporary working directory `/tmp/context-e7`, with original ZIP inputs; see script for filenames). The original ZIPs remain available through their GitHub artifact IDs.

| Candidate | Original delta | Proposed delta |
| --- | ---: | ---: |
| #1657 | +15640 | +12800 |
| #1658 | +15800 | +12960 |
| #1659 | +15400 | +12560 |

The accepted revision itself measured +2,840 context units with zero trend violations and all 17 hotspot checks passing. Six native policy/seed/configuration files match the current base byte-for-byte; the seventh, the Gradle verification task wiring, has already migrated from Python to Java on main. That migration is not reversed. The plugin configuration, limits, and selectors are not altered. The 15,000-unit ceiling remains in place. A replay is not a new successful candidate CI. A fresh complete run against the integrated reference is still required for each candidate, and this PR requires its own normal CI and review.
