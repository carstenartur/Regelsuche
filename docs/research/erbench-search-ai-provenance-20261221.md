# Optional structure search: AI-use provenance addendum

**21 December 2026 — source-level attribution audit, not a new experiment.**
Source issue: [#1746](https://github.com/carstenartur/Regelsuche/issues/1746).

## Scope

This dated addendum covers three current research reports, inspected at the
integrated source revision [`da9829c3`](https://github.com/carstenartur/Regelsuche/commit/da9829c3b60a1baeb3f6f628436491e7b69d8cb2).
The historical report text, numerical evidence and reproduction code remain unchanged.

| Report source at the audited revision | Git blob |
| --- | --- |
| [Structure reconstruction](https://github.com/carstenartur/Regelsuche/blob/da9829c3b60a1baeb3f6f628436491e7b69d8cb2/docs/research/structure-reconstruction-20261220/README.md) | `909485024c10e4cb970e1ab13bf8a639959d732f` |
| [Joint grammar and block selection](https://github.com/carstenartur/Regelsuche/blob/da9829c3b60a1baeb3f6f628436491e7b69d8cb2/docs/research/joint-grammar-20261221/README.md) | `8b9e1382483f2cba2765eed6ac798bfb1d827b53` |
| [Ambiguous phases and three coupled blocks](https://github.com/carstenartur/Regelsuche/blob/da9829c3b60a1baeb3f6f628436491e7b69d8cb2/docs/research/phase-blocks-20261221/README.md) | `f383e50fa1fa6704cc5e606adb18cafda9a0e50a` |

## Attribution and evidence boundaries

- **AI-assisted development:** The [project-level disclosure](../ai-use.md)
  records substantial generative AI assistance in code, tests and documentation.
  Artifact-specific provenance is undocumented in the three audited reports
  and the reviewed PR descriptions. This does not establish that the development
  was AI-free or identify the origin of individual contributions.
- **AI-assisted derivation or writing:** The project-level disclosure also
  covers mathematical work and manuscripts. The specific contributions to the
  derivations and text of these three reports are undocumented in the reviewed
  records. No human/AI contribution shares or individual tool attribution are
  inferred.
- **Program execution:** The reports document recorded Regelsuche runs, budgets,
  candidate selection, generated cases and forward evaluation. The optional
  strategies and results are described in [#1767](https://github.com/carstenartur/Regelsuche/pull/1767)
  and [#1774](https://github.com/carstenartur/Regelsuche/pull/1774).
  Execution and authorship are separate; an executed search is not proof of
  AI-free development or of autonomous derivation of the search algorithm.
  The phase-block report explicitly distinguishes numerical evaluation from
  symbolic identity. Its historical development panel showed no additional
  hits from the new phase-block provider, and its synthetic gains concern
  deliberately included structures. The optional strategies are not a new
  competition result.
- **Automated verification:** The [main CI after #1767](https://github.com/carstenartur/Regelsuche/actions/runs/50767024511)
  and the [qualified #1774 CI](https://github.com/carstenartur/Regelsuche/actions/runs/50766640416)
  completed successfully. These runs establish the corresponding software
  checks; they do not establish independent reproduction of every private
  historical measurement or every scientific claim.
  Automated verification is not independent human review.
- **Independent review:** No independent human expert review of these reports
  is established by the reviewed source and PR descriptions. Independently
  sampled inputs and external numerical checks are not expert review.

## Retention and external authority

No frozen data, archived result, original report or DOI metadata is modified.
The private historical input archive is not included in this addendum and was
not accessed in this audit. No additional study, benchmark submission or
publication decision is made. Any external correction requires the authorized
owner's decision ([external decisions](../TODO-extern.md)).
