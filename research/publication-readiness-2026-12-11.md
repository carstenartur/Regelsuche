# Competition and publication assessment — 11 December 2026

## Decision

Prepare a qualified new ERBench solver before requesting another task set. The new
targeted method panels do not yet justify a fresh competition score or a broad
superiority claim. Finish integration and release qualification before publishing
the next stable software version. Drafting a paper can proceed in parallel; the
final results must identify immutable, reproducible software and evidence.

This is an assessment of the three additions in
[#1657](https://github.com/carstenartur/Regelsuche/pull/1657),
[#1658](https://github.com/carstenartur/Regelsuche/pull/1658) and
[#1659](https://github.com/carstenartur/Regelsuche/pull/1659).
It does not record a new submission, release or paper publication.

## What the present experiments establish

| Addition | Recorded evidence | Limit on the conclusion |
| --- | --- | --- |
| Bidirectional formula proposals | On the fixed 20-case signal panel, the native and forward-only variants solve 16/20, and bidirectional proposals solve 20/20 at the specified two holdout thresholds. | A mechanism-focused panel with additional proposal-generation work. It is not a new ERBench/SRBench score or a general speed result. |
| Prescribed Darboux cofactors | Fixed-grid controls reduce 125 linear solves to 15 and 19 while retaining the same five certificates in the two cases. | Exact identities in a declared finite rational search domain. This is not a complete implementation of unrestricted SCoPe. |
| Inverse oscillator design | Six cases pass the declared dense-grid error threshold; forward objective evaluations fall from 312 to 6, with 1,021 separately counted projection evaluations. | The inverse method receives exact target derivatives. The comparison does not establish equal-input noisy identification performance or a wall-clock speedup. |

The recorded protocols and source manifests remain tied to their measured source
versions. Later platform integration tests establish transport, budgeting and
acceptance behavior; they do not retroactively change the historical measurements.
See the [method provenance record](method-provenance.md) and
[bibliography](references.bib) for the original methods and their adaptations.

## Evaluation routes

| Route | Current official evidence | Recommendation |
| --- | --- | --- |
| ERBench | The live results retain `Regelsuche_2026_12_07_18_15_02`, recovery 0.10825. Among nine listed entries this is second by recovery; PySR has 0.15625. This ordering is not an overall ranking across all metrics. | Highest priority for a new entry after a frozen broader comparison. Use fresh official tasks for a new entry; do not tune against the final tasks. |
| Living SRBench | The current contribution guide accepts method pull requests to `dev`, subject to its adapter, local test and container requirements. | A useful independent evaluation route after the full adapter is qualified. The 2022 competition is closed and the 2023 page is historical. |
| LLM-SRBench | The primary repository documents local searcher integration and evaluation. The paper describes 239 problems; the repository's existing pinned Regelsuche study records 240 data tasks. | Preserve the dataset identity and count difference. Run a complete matched evaluation before comparing a subset with published aggregate results. A current official score-submission portal was not established in this audit. |
| Silverbox | The existing Regelsuche submission/report concerns the already measured identification model. Official reporting requires public implementation, a preprint/report, the official data split and free-run metrics. | Retain that submission. The new inverse-control panel solves a different supplied-target problem and is not grounds for a duplicate Silverbox score. A new entry would need a changed identification result under the official protocol. |

Sources, retrieved 11 December 2026:
[ERBench guide](https://equation-discovery.ti2.fmi.uni-jena.de/submission/submission.html),
[ERBench live result data](https://equation-discovery.ti2.fmi.uni-jena.de/download/leaderboard_results.json),
[SRBench contribution guide](https://cavalab.org/srbench/contributing/),
[2022 guide](https://cavalab.org/srbench/competition-guide/),
[2023 event](https://cavalab.org/srbench/competition-2023/),
[LLM-SRBench source](https://github.com/deep-symbolic-mathematics/llm-srbench),
[LLM-SRBench paper](https://proceedings.mlr.press/v267/shojaee25a.html), and
[Nonlinear Benchmark reporting rules](https://www.nonlinearbenchmark.org/results-reporting).
The current curator acceptance/rank of the existing Silverbox submission was not
independently verified by this audit.

### Qualification before a new ERBench entry

Freeze the solver configuration and compare the old and new implementations on the
same public development cases, splits, seeds and explicit resource budgets. Include
formula recovery, prediction errors on interpolation and extrapolation sets, expression
size, numerical failures, timeouts, proposal-generation work and fitting/validation
work. Retain all cases and report failed or extreme outputs; average successful fits
alone are insufficient. Use ablations to identify whether the bidirectional provider
adds useful candidates or merely changes budget allocation. Repeated timing is needed
only for a timing claim, with the environment and measurement procedure fixed.

The initial bidirectional integration explicitly rejects its unsupported cross-validation
combination. This is a visible limit, not qualification of that mode for SRBench CV.
The competition adapter must select the tested provider configuration, export valid
SymPy expressions and reproduce the locked public qualification before a new entry.

## Release before paper

The latest published release observed through the GitHub API is
[v0.5.4](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.4), published
2 December 2026 at 11:29:24 UTC, with release commit
`40b391317f441f7b60292b67210e35767d81479c`. The development metadata is
`0.5.5-SNAPSHOT`; it does not mean that 0.5.5 has been released.

For a paper presenting the integrated platform, use this order:

1. Complete code review, required CI, API compatibility, packaging and release-readiness
   checks for the exact proposed source.
2. Freeze the study protocol and source/artifact identities. Reproduce the results
   affected by implementation changes and retain original unsuccessful outcomes.
3. Synchronize release metadata, including `CITATION.cff`, `CITATION.md` and `.zenodo.json`.
   Publish the tested release through the existing release process and verify its assets.
4. Verify the archive record and the DOI of that specific software version separately.
5. Finalize the paper against those exact bytes; cite the adopted primary methods, the
   software version and the experiment record, and link software and paper archives.

An internal draft need not wait for a stable release. A public research note can use an
independently archived research snapshot or prerelease if its installation, exact source
and evidence are reproducible and its maturity is stated. A moving SNAPSHOT reference
alone is insufficient. JOSS, for example, allows preprints before or during review and
requires a tagged, DOI-archived software version at successful review completion; that
is venue-specific policy, not a universal release-before-writing rule.
[JOSS submission policy](https://joss.readthedocs.io/en/latest/submitting.html).

Zenodo uses `.zenodo.json` when both it and `CITATION.cff` exist, so updating only CFF
would leave archival metadata inconsistent. A GitHub release must finish archive
processing; a tag or repository badge alone does not establish the version-to-DOI
mapping. Cite the particular version record for reproducibility.
[Metadata precedence](https://help.zenodo.org/docs/vcs/describe-software/zenodo-json/),
[release processing](https://help.zenodo.org/docs/vcs/archive-software/vcs-upload/),
[version records](https://help.zenodo.org/docs/deposit/manage-versions/).
The existing software DOI's current version mapping could not be independently retrieved
in this audit. This does not establish that an archive is missing, and no new DOI is
invented here.

## Suitable next manuscript

A systems/methods report could describe the reusable Java architecture, exact certificate
contracts, bounded numerical proposals and explicit trajectory acceptance, supported by
reproducible experiments. The bidirectional search idea, prescribed-cofactor theory and
inverse oscillator rearrangement must remain credited prior work. A performance paper
needs broader independent problem families, matched information and budgets, ablations
and complete failure accounting beyond the current targeted panels. The existing
Silverbox report remains tied to its historical implementation and results after any
new software release.
