# Pre-outcome amendment 1: retain the existing segment cap

The first execution stopped while constructing the first refined validation
segment: the existing `MultipleShooting.Segment` permits at most 1024 points,
whereas the frozen protocol requested 1025. No CSV was written and no panel
outcomes were inspected before this amendment.

The second and mismatch validation grids therefore use **1023 points** on the
same closed interval, retaining the maximum step interval/8192, target RMS
thresholds, samples, seeds, cases, limits and all other protocol conditions.
The first grid remains 513 points. The denser grid is an independent finite
check rather than an exact subdivision of the first grid. The production
segment cap remains unchanged. The request refinement helper rejects any
subdivision that would exceed 1024 points before numerical execution.

The original protocol is retained unchanged with SHA-256
`557c110b153b58df6802a6985547f919435983bc768872a4342e9998cfc38958`.
The study driver checks both that digest and this amendment's digest.
This correction does not change a numerical acceptance threshold or select
cases based on outcomes.
