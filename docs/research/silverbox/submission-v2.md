# Silverbox version 2 submission - received, review pending

The revised cubic model improves all three official test segments in the local
frozen evaluation. The public version 2 report and revised results were submitted
through the benchmark's official form on 12 December 2026. The form confirmed
receipt; curator review and publication remain pending. The request explicitly
asks to update the earlier entry without creating a duplicate. The original v1
report and DOI remain separately citable. The [submission receipt](submission-v2-receipt-20261212.md)
records the submitted source and report revisions. No separate email was sent.

| Submission field | Submitted value |
|---|---|
| Author | Carsten Hammer |
| Method | Regelsuche implicit polynomial feedback with validation-gated simulation refinement |
| System | Silverbox |
| Test RMSE, official order, mV | **[0.226; 0.291; 0.239]** |
| Full-precision test RMSE, mV | [0.22562572427189417; 0.29058941534566884; 0.23905769843807184] |
| Previous submitted rounded values | [0.247; 0.326; 0.252] mV |
| Relative reduction vs frozen same-run QR baseline | [8.484%; 10.962%; 4.958%] |
| Technical report | [Version 2.0, Markdown](technical-report-v2.md) · [Submitted PDF revision](https://github.com/carstenartur/Regelsuche/blob/31094538ac4c773da1749159cce193ac42a6f1b9/docs/research/silverbox/technical-report-v2.pdf) |
| Existing report retained | [Version 1.0, DOI](https://doi.org/10.5281/zenodo.25021937) |
| Public project | [carstenartur/Regelsuche](https://github.com/carstenartur/Regelsuche) |
| Verified local training snapshot | bed4f9afe8c2ea36b3371313fdc4f6ef061b93ae, with file-hash/source-snapshot evidence |
| Verified local frozen-test snapshot | 9a5a329160ae671d2020844ee9c795db87d4050c, with file-hash/source-snapshot evidence |
| Execution cost | Complete selected cubic workflow: 2.959 s in the first recorded JVM; 2.797 s in replay. Includes candidate QR fits, validation, selected prefix refinement and full refit/refinement. Excludes setup, compilation and test scoring. |
| Training platform | Linux x86-64, AMD EPYC 9V74 80-Core Processor, Temurin OpenJDK 25.0.5+8-LTS; CPU implementation |
| Prior-knowledge rating | 6 of 10, proposed self-assessment as in v1; cubic-feedback physics motivates the family |
| Frozen coefficient/model artifacts | [Training table](refinement-20261212/evidence/first/models.tsv), [model fingerprints](refinement-20261212/frozen-candidates.json) |
| Verification | [All twelve official model/segment results](refinement-20261212/official-evaluation/evidence/results.json); unchanged authors' loader/RMSE at f9fb388; independent native/analytic vector check |

## Submitted method description

The original 42 polynomial-feedback structures and chronological split are
unchanged. QR fits use the first 48,000 of 65,062 official training samples. Free
simulation on the remaining 17,062 selects the smallest model within 5% of the
best validation RMSE. The selected fitting-prefix model is then locally refined
against free-run simulation error using bounded recursive sensitivities and
QR-based damped steps. Refinement is retained only for strictly smaller finite
validation RMSE. The chosen structure/arm is subsequently refitted on all
training data with the same fixed per-refinement limits.

The nonlinear structure remains at 20 coefficients, nine input taps, polynomial
terms from three output lags and a monotone instantaneous cubic. A separate
protocol freezes all final coefficients and source/metric hashes before test
access. Each official simulation receives only 50 measured initialization
outputs, with the remaining outputs recursively simulated. No coefficient,
structure, option or variant changes after test access. The linear control
slightly worsens full-arrow error; its negative outcome remains reported.

## Publication and submission boundary

The final report documents the original frozen evaluation. The submission
uses the stable public revision of that report and the published code revision
corresponding to its file hashes. Published evidence is retained in
[PR #1680 source](https://github.com/carstenartur/Regelsuche/tree/3b28bca56006924b32dd0107d947673bf3d29430/docs/research/silverbox/refinement-20261212). The local execution commit identifiers
above are provenance labels, not claims that those exact commits are accessible
on GitHub. The existing v1 DOI must not be presented as if it already describes
v2. Form receipt does not establish curator acceptance or a new leaderboard
position. No new Zenodo report version or DOI update is claimed.
