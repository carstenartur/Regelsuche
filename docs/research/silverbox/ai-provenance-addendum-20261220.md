# Silverbox: AI-use provenance addendum

**20 December 2026 — retrospective documentation audit, not a new experiment.**
Source issue: [#1746](https://github.com/carstenartur/Regelsuche/issues/1746).

## Scope

This addendum accompanies the original Silverbox [report v1.0](technical-report-v1.md),
[report v2.0](technical-report-v2.md) and [report v2.1](technical-report-v2.1.md),
including their retained PDF versions. The original reports and numerical evidence
are not rewritten. Their Markdown sources were inspected at
[main on 20 December](https://github.com/carstenartur/Regelsuche/tree/701fa4f9d8755229da707a32e262c27b4bf763e2/docs/research/silverbox);
this audit does not establish the wording of the rendered PDFs.

## Attribution and evidence boundaries

- **AI-assisted development and writing:** The [project-level disclosure](../../ai-use.md)
  records substantial generative AI assistance in code, tests, documentation,
  mathematical work and manuscripts. Artifact-specific provenance is undocumented
  for the Silverbox development, mathematical derivation and report writing in
  the reviewed records. The project declaration cannot establish which individual
  contributions were made by AI or humans, or whether a particular contribution
  was AI-free.
- **Autonomous program execution:** Section 1 of the original
  [v1 Markdown](https://github.com/carstenartur/Regelsuche/blob/701fa4f9d8755229da707a32e262c27b4bf763e2/docs/research/silverbox/technical-report-v1.md)
  explicitly excludes language-model calls in the submitted identification path.
  This is a statement about execution, not about development or manuscript
  authorship. The [v2 report source](https://github.com/carstenartur/Regelsuche/blob/4eb1c555af9e2fd3c4f374d80d82a89fe057b77c/docs/research/silverbox/technical-report-v2.md)
  documents the selected local numerical refinement and frozen evaluation.
  The [v2.1 report source](https://github.com/carstenartur/Regelsuche/blob/c62d7d9cb4d8b768bb97a29aa6d77f82798e9fec/docs/research/silverbox/technical-report-v2.1.md)
  retains that method and adds reproduction evidence.
- **Automated verification:** The
  [14 December reproduction addendum](reproduction-addendum-20261214.md)
  and its [audit records](reproduction-audit-20261214/README.md)
  identify the pinned Java/Python execution, independent numerical implementations
  and positive/negative scorer controls. Automated verification is not independent
  human review. The terms "independent simulator" and "independent verification"
  refer to technical checks, not independent expert authorship.
- **Independent review:** The v2 and v2.1 reports explicitly state that they are
  not peer reviewed. Curator review remains a separate decision in those records.
  The reviewed sources do not establish an independent human expert assessment
  of the scientific claims. No new acceptance, leaderboard rank or experimental
  result is asserted here.

## Historical and external records

The DOI [10.5281/zenodo.25021937](https://doi.org/10.5281/zenodo.25021937)
identifies the original v1 report according to the retained report and submission
documentation. This addendum is a repository-level clarification; it does not
change any published DOI metadata, archived PDF, submission receipt or frozen
result. Decisions about external corrections remain with the authorized owner
([external decisions](../../TODO-extern.md)).

## Follow-up audit: retained PDF content (26 December 2026)

The earlier audit was limited to Markdown. The [26 December PDF audit](https://github.com/carstenartur/Regelsuche/issues/1746#issuecomment-8095643131)
inspected the five retained Silverbox PDFs in the [original successful main artifact](https://github.com/carstenartur/Regelsuche/actions/runs/51524829408/artifacts/17754052275)
from revision `98e9647e79019532073290a47e04a91c96c6c86a`. It compared the extracted text
using Poppler and PyMuPDF and inspected rendered excerpts. The SHA-256 values bind
this clarification to the exact historical PDF bytes, not to future editions.

| Retained PDF at the audited revision | SHA-256 | Pages | Observed boundary |
| --- | --- | ---: | --- |
| [Report v1](https://github.com/carstenartur/Regelsuche/blob/98e9647e79019532073290a47e04a91c96c6c86a/docs/research/silverbox/technical-report-v1.pdf) | `ba9d1452833bca0c9628037ab46b8af968c8f4b89ca4c336ea20470d49acf296` | 11 | Page 2 excludes language-model calls in the submitted execution path; page 7 distinguishes CI reproduction from external scientific replication. |
| [Report v2 review draft](https://github.com/carstenartur/Regelsuche/blob/98e9647e79019532073290a47e04a91c96c6c86a/docs/research/silverbox/technical-report-v2-draft.pdf) | `7b856ce8362a2a16a0e165c5c00c2e66c7b5a90476a4d7c4381eb48df4ba3c3e` | 9 | Page 1 identifies an unpublished review draft, not submitted to the curator. |
| [Report v2](https://github.com/carstenartur/Regelsuche/blob/98e9647e79019532073290a47e04a91c96c6c86a/docs/research/silverbox/technical-report-v2.pdf) | `ef3e60b5e23905010bb336ba1e85b58143dfd0dd8f823d81e7dd1921e88b2146` | 9 | Page 1 states that the report is not peer reviewed and the benchmark update is pending. |
| [Report v2.1](https://github.com/carstenartur/Regelsuche/blob/98e9647e79019532073290a47e04a91c96c6c86a/docs/research/silverbox/technical-report-v2.1.pdf) | `7a0647352847452c6648abda2961d811f08a45e09a0e609b46420cb0c30e64ce` | 11 | Page 1 states that the report is not peer reviewed and curator review is pending. |
| [14 December reproduction addendum](https://github.com/carstenartur/Regelsuche/blob/98e9647e79019532073290a47e04a91c96c6c86a/docs/research/silverbox/reproduction-addendum-20261214.pdf) | `8380de6fbbffb53331100c22927e28490e2806db0792302348f483289328af43` | 8 | Page 1 treats the curator's decision as separate from technical reproduction. |

No explicit generative-AI development or writing disclosure was found in the
extracted text of these five PDFs. Artifact-specific AI provenance remains undocumented.
Absence of such a statement does not establish AI-free development or authorship.
Automated verification is not independent human review. The previous report's
project-level attribution limits remain in force. This follow-up does not revise
any historical PDF, result, release, DOI or Zenodo record. It does not establish
public HTTP delivery or claim independent review, a new result or curator acceptance.
