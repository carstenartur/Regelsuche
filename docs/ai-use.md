# AI use in Regelsuche / Einsatz von KI

**Deutsch.** Carsten Hammer hat Regelsuche initiiert und verantwortet das
Projekt. Generative KI-Werkzeuge waren an Programmcode, Tests, Dokumentation,
mathematischen Herleitungen, Prüfprogrammen und Manuskripten erheblich
beteiligt. Eine unabhängige fachliche Begutachtung der mathematischen
Manuskripte steht aus. Was im Einzelfall von Menschen und was von KI stammt,
ist nur dort belegt, wo es in Git-Historie, Pull Requests oder Issues
nachvollziehbar ist. Fehlt ein Beleg, gilt die Herkunft als nicht dokumentiert.

**English.** Carsten Hammer initiated and is responsible for Regelsuche.
Generative AI tools contributed substantially to source code, tests,
documentation, mathematical derivations, verification programs and manuscripts.
Independent expert review of the mathematical manuscripts is pending. The split
between human and AI contributions is documented only where Git history, pull
requests or issues show it. Where no record exists, the provenance is
undocumented.

## What the labels mean

| Label | Meaning |
| --- | --- |
| AI-assisted development | AI tools helped write or modify code, tests or documentation. Maintainer responsibility does not establish human review of every contribution. |
| AI-assisted derivation or writing | AI tools took part in mathematical derivations, proofs or manuscript text. |
| Autonomous Regelsuche execution | The program produced a result with its recorded inputs and configuration. This does not imply AI-free development or derivation; the claim requires a linked execution record. |
| Automated verification | Programs and CI checks ran the checks; they are not an independent human review. |
| Independent review | A person outside the project reviewed the claim. Pending unless a page cites a concrete review. |

A test result, a benchmark or an AI judgement is not an expert review.
Historical releases and archived DOIs keep their original text. Corrections
appear as dated addenda.

## Evidence and correction policy / Beleg- und Korrekturregeln

The central disclosure was restored in [PR #1747](https://github.com/carstenartur/Regelsuche/pull/1747).
The [research-notes catalogue](forschungsnotizen/README.md) independently documents
substantial AI assistance in mathematical drafts and pending expert review.
These are project-level disclosures, not an attribution inventory for each
individual artifact.

For new or revised documentation:

- Record AI assistance in code, derivation and writing separately, with the
  affected artifact or revision and the available supporting record (commit,
  issue, pull request or dated provenance statement).
- Identify autonomous execution and automated verification by their own
  retained run and evidence references. Neither is evidence of independent
  human review or of the authorship of a derivation.
- Name the scope and source of a documented independent review; do not infer
  independence from an AI response, a CI result, a benchmark or a merge.
- Where specific attribution cannot be established, mark it undocumented.
  Do not reconstruct contribution shares or attribute work to particular
  people or tools without evidence.
- Preserve versioned historical PDFs, release archives, receipts and their
  checksums. For omissions or errors, prepare a dated correction or addendum
  that identifies the affected version. External publication or metadata
  changes require the authorized owner's decision.
- Link this policy from current project entry points, research indexes and
  draft-manuscript documentation. A central link does not establish that
  every historical artifact already contains an adequate disclosure.

The remaining per-artifact audit is tracked in
[#1746](https://github.com/carstenartur/Regelsuche/issues/1746).
The Maven disclosure contract guards the central wording and entry-point
links, not individual authorship or review claims. See the
[external decisions](TODO-extern.md) for publication and metadata authority.

For related projects, the [dated cross-project AI provenance inventory](research/cross-project-ai-provenance-20261221.md) identifies concrete merged contributions and the remaining project-specific disclosure work.

The [dated release-note AI provenance audit](research/release-ai-provenance-20261222.md) separates recorded Copilot contributions, shared Git ancestry, and undocumented release-specific attribution.

## Dated benchmark provenance addenda / Datierte Herkunftsnachträge

- [ERBench search-stage experiment (27 December 2026)](research/search-stages-20261227/README.md#nachtrag-zur-herkunft-und-evidenzgrenze--28-dezember-2026): artifact-specific attribution is undocumented; the addendum separates automated checks from independent review and records the existing CPU deadline evidence.
- [ERBench protected search windows (27 December 2026)](research/search-windows-20261227/README.md#nachtrag-zur-herkunft-und-evidenzgrenze--28-dezember-2026): artifact-specific attribution is undocumented; the addendum checks the existing public aggregates without rerunning the benchmark and preserves the numerical-loss and CPU-budget limits.
- [Taylor inversion experiment (28 December 2026)](../research/benchmarks/hipparchus423/AI-PROVENANCE-2026-12-28.md): recorded AI assistance, automated verification and resource-comparison limitations are distinguished from undocumented individual contributions and independent review.

These pointers were prepared with generative AI assistance. They do not change the original measurements or establish independent review.

## Zenodo record-description preparation — 28 December 2026

The [Zenodo depositor policy published on 17 December 2026](https://support.zenodo.org/help/en-gb/13-policies/227) expects substantive generative-AI assistance to be disclosed in the record description. It also distinguishes legitimate human-conducted research from AI output without a research basis. The current source template `.zenodo.json` therefore carries the established disclosure in `description` as well as `notes`. The specific Copilot example is supported by [merged PR #1](https://github.com/carstenartur/Regelsuche/pull/1); it is not an exhaustive list of tools or a claim about individual authorship. This AI-assisted source correction does not establish human research contribution, independent review, Zenodo acceptance, or the state of any deposited record. The authorized owner must assess these separately before any deposit or external correction; see [external decisions](TODO-extern.md).

The [29 December public record review](research/public-ai-disclosures-20261229.md) covers six visible Zenodo descriptions, fourteen Git tags and the deployed research catalogue. It includes proposed corrections for owners to review. The published records are unchanged.
