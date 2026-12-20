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
