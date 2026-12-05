# Qualified trend reference before incremental scientific equation search

Merged PR [#1483](https://github.com/carstenartur/Regelsuche/pull/1483) supplied the independently qualified reference. Its [CI](https://github.com/carstenartur/Regelsuche/actions/runs/47514461634) passed all fourteen source jobs and the [aggregate checkout-local check](https://github.com/carstenartur/Regelsuche/actions/runs/47514461634/job/145675729552). The tested merge, PR head and resulting main commit share Git tree `6541844d9930f8218b71bf647fb8049debe22d59`. The PR head is the second parent of main merge `36592ea16cb1c090c4e8605597e5628e14189450`.

The [accepted check](accepted-check.json) passed its [committed seed](previous-baseline.json). The snapshot measured 1,002,755 estimated context tokens, an increase of 12,285 over 990,470. The active baseline is a byte-for-byte copy of [that snapshot](metrics-snapshot.json). A local run of the incremental search changes measured 1,005,675 tokens. Against the previous seed its increase was 15,205. Against the qualified reference its increase was 2,920. The budget remains 15,000.

## Verification

The [quality acceptance archive](https://github.com/carstenartur/Regelsuche/actions/runs/47514461634/artifacts/15933455239) matched its published byte count and SHA-256 digest. Its index attested a complete, clean checkout. All 294 indexed entries matched their paths, sizes and digests. All 64 included tracked files matched the Git blobs in the accepted tree. The [provenance record](provenance.json) records the hashes, jobs, policy files and extractor inputs.

Use the [native projection procedure](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) with the retained [complexity](accepted-complexity.json), [check](accepted-check.json) and [original seed](previous-baseline.json). Two clean compilations of the released extractor and driver reproduced the [snapshot](metrics-snapshot.json) and [trend](accepted-trend-projected.json) byte for byte.
