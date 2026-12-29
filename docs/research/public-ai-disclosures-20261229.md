# Public AI disclosures and release metadata

29 December 2026 · [Issue #1746](https://github.com/carstenartur/Regelsuche/issues/1746)

The public catalogue now shows the Silverbox provenance correction. The six Zenodo
descriptions inspected on this date still lack an explicit AI-use disclosure.
The text below is a proposal for the record owners. This review changed no
deposit, historical release, PDF or identifier. Generative AI assisted with
the audit, consistency checks and writing.

## What readers can see

The [main build](https://github.com/carstenartur/Regelsuche/actions/runs/52425185423)
published [the generated site](https://github.com/carstenartur/Regelsuche/commit/e5ec4989648bfbfd9d4c4a82563150be9bdd4684).
The [Pages deployment](https://github.com/carstenartur/Regelsuche/actions/runs/52439609273)
succeeded. The [live catalogue](https://carstenartur.github.io/Regelsuche/forschungsnotizen/)
shows the general disclosure, the Silverbox addendum and the links to the
Jacobsthal, finite sieve and Golomb–Keller notes. The catalogue source and
deployed HTML share Git blob `b617f237263fa35429b2c306fb97bfb796612990`.

The Golomb–Keller v7 PDF and ZIP matched their SHA-256 manifest. All 82
internal hashes matched. Visual inspection of pages 1, 17 and 18 of the
22-page PDF confirmed the preprint status and disclosure covering
mathematics, code and writing. Hash agreement checks file integrity only.

The [Silverbox addendum](silverbox/ai-provenance-addendum-20261220.md)
identifies five preserved PDFs. In addition to the [earlier v1 and v2 title-page checks](https://github.com/carstenartur/Regelsuche/issues/1746#issuecomment-8150426292),
this review covered pages 1 and 6 of the v2 draft, 1 and 5 of v2.1, and
1 and 3 of the reproduction addendum. The latter three files contain 28
pages in total. Searching their extracted text for AI, KI, artificial
intelligence, generative, Copilot, ChatGPT, Codex, LLM, language model and
automated assistance found no explicit disclosure. The review of an audit
plan does not establish independent review of the entire manuscript.
The v2.1 and addendum file checksums matched the MD5 values shown by Zenodo.

## Record-specific proposals for owner review

The check covered the visible description and any displayed notes. The
[concept record](https://zenodo.org/records/20951899) redirected to the
Regelsuche version below. The six links identify the versions inspected.

| Record | Supporting evidence | Suggested dated disclosure |
| --- | --- | --- |
| [Regelsuche 0.5.5](https://zenodo.org/records/25141550) | [Development history](release-ai-provenance-20261222.md) | Generative AI contributed substantially to project development, tests, mathematical work and writing. The repository documents GitHub Copilot contributions. The role and extent of assistance for each artifact in this release remain undocumented. |
| [Silverbox 1.0](https://zenodo.org/records/25021937) | [Report history](silverbox/ai-provenance-addendum-20261220.md) | The Regelsuche project used generative AI for software, mathematical work and writing. The records reviewed do not assign specific contributions to the development, derivation or writing of this report. |
| [Silverbox 2.1](https://zenodo.org/records/25253704) | [Report history](silverbox/ai-provenance-addendum-20261220.md) | Regelsuche used substantial generative AI assistance. The division of work on this report is undocumented. Automated reproduction checks do not constitute independent peer review. |
| [Sandbox 1.3.12](https://zenodo.org/records/25217407) | [PR #191](https://github.com/carstenartur/sandbox/pull/191) | The release history includes Copilot-assisted work on JUnit constraints in the encoding quickfix test manifest. The exact contribution to the shipped files is undocumented. |
| [Fresnel 0.1.9](https://zenodo.org/records/25124152) | [PR #61](https://github.com/carstenartur/Fresnel/pull/61) | The release history includes Copilot-assisted work on design comparison and parameter studies. Attribution for individual results remains undocumented. |
| [Audio Analyzer 0.1.0](https://zenodo.org/records/25135591) | [PR #223](https://github.com/carstenartur/audio-analyzer/pull/223) | The release history includes Copilot-assisted development of the experiment modeling workbench. The exact contribution to individual release files remains undocumented. |

The [cross-project inventory](cross-project-ai-provenance-20261221.md) records
the ancestry checks. The current README disclosures and citation tests were
subsequently integrated in [Sandbox](https://github.com/carstenartur/sandbox/pull/2106),
[Fresnel](https://github.com/carstenartur/Fresnel/pull/251) and
[Audio Analyzer](https://github.com/carstenartur/audio-analyzer/pull/435).
Owners should verify the human contribution and scope before dating and
applying any text. See [external decisions](../TODO-extern.md).

## Historical metadata inventory

The six earlier tags add 22 existing files to the [32 files in the later review](https://github.com/carstenartur/Regelsuche/issues/1746#issuecomment-8172028612).
The table gives Git blob prefixes at each linked revision. The two missing
files were absent from the corresponding Git trees. The bounded text search
for AI terms, named tools and attribution statements identified no explicit
development disclosure in the 54 files. This cannot establish sole human
authorship. Release descriptions are a distinct source and include earlier
explicit Copilot credits.

| Tag | .zenodo.json | CITATION.cff | codemeta.json | CITATION.md |
| --- | --- | --- | --- | --- |
| [v0.1.0](https://github.com/carstenartur/Regelsuche/tree/266e5564c96fc13e6c478c9aaeab10c11d136e8d) | 40d4b50f | 87cf53af | 8b5cb1f8 | absent |
| [v0.1.1](https://github.com/carstenartur/Regelsuche/tree/8b2fedba12894217a995a7c6b267df0e1e2e90e8) | 19bdaacb | b33f77fd | 8534b1da | absent |
| [v0.1.2](https://github.com/carstenartur/Regelsuche/tree/46ec6a433f2cf80e5afb078db60bd062bb8dea50) | cf216d7b | bdfafde5 | 055845da | b45c0b7b |
| [v0.1.3](https://github.com/carstenartur/Regelsuche/tree/b6d75a885b2d48dc5c215810f7a67921c44188ce) | 6684478c | 82438d29 | 4f3c67ce | e9eb6344 |
| [v0.1.4](https://github.com/carstenartur/Regelsuche/tree/7c5c360dbc679bb5a84f6aa4f45059f85966d0aa) | 6ce386bb | 12a5e269 | 8ce8f196 | 587db2c0 |
| [v0.2.0](https://github.com/carstenartur/Regelsuche/tree/aebf9221f7ad7d9aa9a52d1ea81120111eb01990) | ab0a1e12 | b74cab38 | 41a58abc | 7701796c |
| [v0.3.0](https://github.com/carstenartur/Regelsuche/tree/b9a19fc8fe69962ae1880d46ac158108dea8711d) | 888e7760 | f8e86ba2 | e80da6f2 | 9c0be6c4 |
| [v0.4.0](https://github.com/carstenartur/Regelsuche/tree/a5f17cfe7ce9a6bed71c4a56f80254f509eebc46) | f25e1ca7 | df939d93 | 71c53645 | 739e3f25 |
| [v0.5.0](https://github.com/carstenartur/Regelsuche/tree/f4d12bc698f2fa92e37ac018957cc125e74289f8) | f50d65ea | 948b68f7 | eca74543 | 601c65ad |
| [v0.5.1](https://github.com/carstenartur/Regelsuche/tree/9bc8f6b2c4a6cd13347ff18458f3a0ea549ec7f1) | 6a60c048 | 05e65334 | 09115be9 | 43f7d17d |
| [v0.5.2](https://github.com/carstenartur/Regelsuche/tree/ca38d64cca3e415e7c7823e39cadbf762b908ef6) | b922e238 | d6ce1281 | cb144d4a | 2b0ae68a |
| [v0.5.3](https://github.com/carstenartur/Regelsuche/tree/3ffbfb2d1ed63b73926e7c06471116714068cf1b) | 87b7e8af | 7a6029d5 | e56d9963 | d9e3d6bd |
| [v0.5.4](https://github.com/carstenartur/Regelsuche/tree/40b391317f441f7b60292b67210e35767d81479c) | eb4824e7 | aaccf01a | f100b09e | 96777d7c |
| [v0.5.5](https://github.com/carstenartur/Regelsuche/tree/817dbfd6dac52b7efb2db48ab205a69b4472de54) | 53bca834 | 6d7892d8 | 4b944f10 | 469392ac |
