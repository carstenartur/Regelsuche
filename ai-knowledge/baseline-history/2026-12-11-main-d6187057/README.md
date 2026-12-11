# Accepted main d6187057 context reference

The reference is the independently qualified main revision `d6187057d41058ffcc3994156e245424524ca775`,
tree `eb432d3047e4ec948517ab4c9c23439cc3a40857`, not the pending #1665 head.
The actual [push CI 48815780488](https://github.com/carstenartur/Regelsuche/actions/runs/48815780488)
completed with all fourteen authorities, ciCheck and report publication successful.
The downloaded [quality-acceptance-evidence ZIP](https://github.com/carstenartur/Regelsuche/actions/runs/48815780488/artifacts/16549235062)
matches the GitHub SHA-256, binds the clean accepted revision/tree, and all 307 indexed
members match their byte lengths and SHA-256. Eight tracked workflow, baseline, policy
and evidence-collection blobs were also checked against the exact Git tree. The original
hosted check reports zero trend violations and all seventeen hotspot checks passed.

The original hosted complexity report gives 1,191,435 estimated context units,
concept radius 157 and normalized debt 12.86. The snapshot and trend here are local
native projections, not purported original main snapshot/trend files (not included
in the smaller quality ZIP). The pinned extractor v0.1.10's TrendAnalyzer,
ExtractionOptions and JsonSupport sources were compiled with JDK 21 after verifying
all three exact Git blob IDs. The source values come directly from the original reports.
The original [rejected PR report](https://github.com/carstenartur/Regelsuche/actions/runs/48883795039/artifacts/16574491222)
has a verified ZIP digest. Native replay reproduces its original metrics-snapshot.json
and trend.json byte-for-byte before projecting the same unchanged measurement against
the accepted main snapshot. The source blobs, original archive/member digests and
replay outputs are recorded in [provenance.json](provenance.json).

| Report | Estimated context increase | Result |
| --- | ---: | --- |
| [Accepted main against its prior reference](trend.json) | 14,940 | Passed |
| [Original #1665 rejection](rejected-1665-trend.json) | 15,080 | Failed |
| [Same #1665 measurement against accepted main](reprojected-1665-trend.json) | 140 | Passed |

All thresholds, selectors, weights and policies remain unchanged. The former
reference is retained in the a8e5c76d history. This does not substitute for fresh
extraction, full product CI, ordinary review, or actual integration of #1663 and
#1664 before qualifying their combined successor. No candidate establishes its
own reference, and no new full local repository scan or product test is claimed.
