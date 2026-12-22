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

## Follow-up audit: adaptive portfolio (21 December 2026)

The [adaptive portfolio report](https://github.com/carstenartur/Regelsuche/blob/8c76f4b6c27f653bf48da94f5fc51743cc8b25e1/docs/research/adaptive-portfolio-20261221/README.md) from [PR #1777](https://github.com/carstenartur/Regelsuche/pull/1777) was checked at its actual
[merge revision](https://github.com/carstenartur/Regelsuche/commit/8c76f4b6c27f653bf48da94f5fc51743cc8b25e1) and at integrated main 49738e21.
Both report sources have the same Git blob:
`dd4b83e81949e63df3c64d301445838dc9e3faa6`.

Artifact-specific AI provenance is undocumented in the audited report,
PR description and merge message. The project-level disclosure above applies;
no individual attribution or share of human or AI contributions is inferred.
The report describes an optional search, recorded numerical results,
historical development cases and independently generated synthetic cases.
It explicitly distinguishes numerical agreement from symbolic identity and
equal work ceilings from equal runtime. These are execution and evaluation
claims, not evidence about the authorship of the software or report.

The [qualified PR CI](https://github.com/carstenartur/Regelsuche/actions/runs/50820245000) completed successfully.
This establishes the software checks, not independent human expert review
or independent reproduction of the private historical input archive.
The private inputs were not accessed in this audit.
No new study, competition submission or external publication was performed.
The original report and its numerical results remain unchanged.

## Follow-up audit: extrapolation, denominator search and FM (22 December 2026)

Five additional reports were inspected at their actual merge revisions and at
[main 928d8309](https://github.com/carstenartur/Regelsuche/commit/928d830931df1ec1309a4fc1d12ca9677ca51b13).
For each report the Git blob and text were identical between those two
revisions. The original reports and numerical results remain unchanged.

| Report at its merge revision | Git blob |
| --- | --- |
| [Extrapolation guard](https://github.com/carstenartur/Regelsuche/blob/9ebb59fb1be5a80514c731d7f965f63010920367/docs/research/stability-20261221/README.md) | `b1f1473a9c690fc993a721358142ba4e3567a498` |
| [Shared-subtree quotients](https://github.com/carstenartur/Regelsuche/blob/9ebb59fb1be5a80514c731d7f965f63010920367/docs/research/shared-ratios-20261221/README.md) | `076789bb670e183a15976a5d878e6286ae3ce293` |
| [Profiled ratios](https://github.com/carstenartur/Regelsuche/blob/29e0d6dc28fbd6dfd433d1773bbcb279e8bfb944/docs/research/profiled-ratios-20261221/README.md) | `a7ab99b9e11ab9863aa3a61639de9f2d679e7b30` |
| [Dependent denominators](https://github.com/carstenartur/Regelsuche/blob/29e0d6dc28fbd6dfd433d1773bbcb279e8bfb944/docs/research/linked-denominators-20261221/README.md) | `dacc9090f09ddb733cde072287691f755d2f97f1` |
| [Frequency modulation](https://github.com/carstenartur/Regelsuche/blob/8b9e2407030f39c85355ecf77ee52ee612349dbe/docs/research/frequency-modulation-20261221/README.md) | `5f32c147055a0c8c2aa69f7784a02a3fe0dc7dd7` |

The report texts, descriptions of [#1778](https://github.com/carstenartur/Regelsuche/pull/1778),
[#1779](https://github.com/carstenartur/Regelsuche/pull/1779) and
[#1780](https://github.com/carstenartur/Regelsuche/pull/1780), and their merge messages do not
document individual AI/human contributions. Artifact-specific AI provenance
is undocumented in these reviewed records. The project-level disclosure
applies; no individual tool attribution or contribution percentage is inferred.
This does not establish AI-free development or AI-free mathematical derivation.

The reports describe optional search strategies, numerical evaluations, known
development cases, synthetic structural controls and limitations. The
extrapolation safeguard is not an additional correct formula; the FM report
does not establish recovery of multiple superposed carriers. Matched work
ceilings are not matched elapsed time. These are execution and evaluation
claims, separate from software, mathematical and manuscript authorship.
The original FM report describes its then-pending integration; its subsequent
merge does not change the recorded experiment.

The corresponding software CI runs
[#1778](https://github.com/carstenartur/Regelsuche/actions/runs/50882187864),
[#1779](https://github.com/carstenartur/Regelsuche/actions/runs/50880575771) and
[#1780](https://github.com/carstenartur/Regelsuche/actions/runs/50884666402) completed successfully.
Automated verification is not independent human review. These CI results
are not evidence of independent reproduction of every private measurement,
mathematical proof of numerical fits, or new competition results.
The private inputs were not accessed in this audit. No independent human
expert review of these five reports is established by the reviewed records.
No new study, external publication or metadata change was performed.

## Follow-up audit: recursive inverse composition and affine joins (22 December 2026)

Four further reports were inspected at their actual merge revisions and at [main 717a8f4d](https://github.com/carstenartur/Regelsuche/commit/717a8f4dadf3f0a6d8a1d85e860ddfe3aec88e4d). Their report bytes and Git blobs are identical in both snapshots. The original reports and numerical results remain unchanged.

| Report at its merge revision | Git blob |
| --- | --- |
| [Recursive inverse composition](https://github.com/carstenartur/Regelsuche/blob/9c5155c12cbe702419df50febe64a421140066d1/docs/research/inverse-composition-20261221/README.md) | `142acf52ec8a72b51c3fa2e872daa68af8b26487` |
| [Signal-aware budget allocation](https://github.com/carstenartur/Regelsuche/blob/9c5155c12cbe702419df50febe64a421140066d1/docs/research/signal-allocation-20261221/README.md) | `2473a1ee93484c2aa321175e284e57833e67a931` |
| [Reversible subtree joins](https://github.com/carstenartur/Regelsuche/blob/717a8f4dadf3f0a6d8a1d85e860ddfe3aec88e4d/docs/research/reversible-join-20261221/README.md) | `145e2d5875a783207324ac859bae2b2cd912565b` |
| [Affine joins and free offsets](https://github.com/carstenartur/Regelsuche/blob/717a8f4dadf3f0a6d8a1d85e860ddfe3aec88e4d/docs/research/affine-join-20261221/README.md) | `ffbb44c0322355b94d6ba63e87a4623bc22a7e6f` |

The report texts, descriptions of [#1782](https://github.com/carstenartur/Regelsuche/pull/1782) and [#1783](https://github.com/carstenartur/Regelsuche/pull/1783), and their merge messages do not document individual AI/human contributions. Artifact-specific AI provenance is undocumented in the reviewed records. The project-level disclosure applies; no individual tool attribution or contribution percentage is inferred. This does not establish AI-free development or AI-free mathematical derivation.

The reports describe recorded numerical searches with fixed work ceilings and different actual work. The recursive report explicitly says the historically named blind series was not a blind test. The 444 historical cases informed development. The reversible-join report describes its intermediate losses, and the later affine-join report records their recovery; the historical gains predate the isolated affine pass. These are numerical evaluation claims, not symbolic identity or a new competition result. Newly sampled parameters, withheld rows and numerical checks do not establish independent expert review.

The corresponding software CI runs [#1782](https://github.com/carstenartur/Regelsuche/actions/runs/50954265131) and [#1783](https://github.com/carstenartur/Regelsuche/actions/runs/50954271855) completed successfully. Automated verification is not independent human review. The private inputs were not accessed in this audit. No independent reproduction of the private matrices or per-case records is established by this source audit. No new study, external publication or metadata change was performed.
