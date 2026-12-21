# AI-use provenance addendum — ERBench reports (2026-12-20)

This dated, bounded audit addresses four source documents linked below, under
[#1746](https://github.com/carstenartur/Regelsuche/issues/1746). See the
[AI-use and evidence policy](../ai-use.md). Generative AI tools contributed
substantially to the project, including source code, tests, documentation,
mathematical derivations, verification programs and manuscripts.
Artifact-specific provenance is undocumented where the supporting records do
not identify an individual contribution. No contribution shares are inferred.

## Checked versions

The original integrated revisions and the source examined on 20 December
(`085dd62aa50594454c899270f91d002c34c32885`) were read separately. The Git blob identities are
recorded here so these comparisons can be repeated.

| Document | Original integrated source and blob | Examined source and blob |
| --- | --- | --- |
| Adaptive comparison | [Original](https://github.com/carstenartur/Regelsuche/blob/bb005c8d061faf69517d5833b7296f6aede75303/docs/research/adaptive-erbench/README.md) `d056b07855475c9d96da881e1299811e1eeace82` | [Examined](https://github.com/carstenartur/Regelsuche/blob/085dd62aa50594454c899270f91d002c34c32885/docs/research/adaptive-erbench/README.md) `ff79151822c8bcb93f83877391d30a4d99675310` |
| Scorer correction | [Original](https://github.com/carstenartur/Regelsuche/blob/bb005c8d061faf69517d5833b7296f6aede75303/docs/research/adaptive-erbench/scorer-correction.md) `bf8617ecefc12753c9da1c89d59b134e38c9b00b` | [Examined](https://github.com/carstenartur/Regelsuche/blob/085dd62aa50594454c899270f91d002c34c32885/docs/research/adaptive-erbench/scorer-correction.md) `bf8617ecefc12753c9da1c89d59b134e38c9b00b` |
| Frozen prequalification source | [Original](https://github.com/carstenartur/Regelsuche/blob/d6187057d41058ffcc3994156e245424524ca775/docs/research/hybridsr/erbench-prequalification/PUBLICATION.md) `0d36f09c2b204f51c7884ec56f39168fab24992b` | [Examined](https://github.com/carstenartur/Regelsuche/blob/085dd62aa50594454c899270f91d002c34c32885/docs/research/hybridsr/erbench-prequalification/PUBLICATION.md) `0d36f09c2b204f51c7884ec56f39168fab24992b` |
| Native and author follow-up | [Original](https://github.com/carstenartur/Regelsuche/blob/50409b989743f96c45f5f7bc5b2cb770e3283345/docs/research/erbench/native-author-followup-20261212/RESULTS.md) `b23ab95a817f80d882ec7164dfaad1c622aa4a64` | [Examined](https://github.com/carstenartur/Regelsuche/blob/085dd62aa50594454c899270f91d002c34c32885/docs/research/erbench/native-author-followup-20261212/RESULTS.md) `b23ab95a817f80d882ec7164dfaad1c622aa4a64` |

Three pairs are byte-identical. The adaptive comparison differs in its
paragraph explaining the auxiliary per-candidate scaled RMSE overflow
and subsequent native replay correction. Neither version of these four
documents contains an explicit statement attributing writing or development
to generative AI. This comparison therefore does not establish that an
earlier AI disclosure was removed. It does establish the need to read these
reports with the central project disclosure.

## Evidence scope

- [PR #1596](https://github.com/carstenartur/Regelsuche/pull/1596) documents the frozen adaptive
  comparison, retained predictions and audits. Its reported experimental
  result is not a new improvement claim.
- [PR #1661](https://github.com/carstenartur/Regelsuche/pull/1661) records the source and executable
  freeze, pinned public data and predeclared comparison. Its reference to
  review does not identify a human reviewer in the four documents audited here.
- [PR #1692](https://github.com/carstenartur/Regelsuche/pull/1692) documents the frozen native and
  author-implementation follow-up. Execution of the benchmark author's
  evaluator is not review by that author. The report retains the
  NOT_QUALIFIED decision and does not authorize another competition entry.

Autonomous Regelsuche execution is a claim about a recorded program run,
not proof that its software, experimental design or report were developed
without AI. Automated verification is not independent human review.
Descriptions such as independent audit or independently reviewed in the
historical sources do not by themselves establish that a qualified person
outside the project reviewed the work. Individual attribution and external
review are not established by this addendum.

This addendum does not revise the historical reports or their archives.
No benchmark was repeated, no score or acceptance threshold was changed,
and no external submission, publication or DOI metadata change was made.
The four-source audit does not establish provenance for other ERBench
reports, generated PDFs, public deployments or external metadata.
