# Cross-project AI provenance — source inventory, 2026-12-21

This dated inventory supports [issue #1746](https://github.com/carstenartur/Regelsuche/issues/1746) and the [AI-use policy](../ai-use.md). It records concrete, merged GitHub Copilot contributions in related projects. Each entry was checked against the pull request metadata and the actual merge commit and changed paths on 2026-12-21. It is not a complete attribution inventory.

| Project | Merged pull request | Immutable merge commit | Observed scope |
| --- | --- | --- | --- |
| Sandbox | [#1637](https://github.com/carstenartur/sandbox/pull/1637) | [`6254d02c`](https://github.com/carstenartur/sandbox/commit/6254d02c62c7c7aa8ae16f2c5491df49dd7cbb9a) | Unified diff formatting, cleanup CLI and regression tests. |
| Sandbox | [#1634](https://github.com/carstenartur/sandbox/pull/1634) | [`922503f9`](https://github.com/carstenartur/sandbox/commit/922503f9aa3b5709860313e833406e7705d891fd) | Charset reuse and binding-aware encoding cleanups. |
| Fresnel | [#69](https://github.com/carstenartur/Fresnel/pull/69) | [`3a548927`](https://github.com/carstenartur/Fresnel/commit/3a5489270833ef615c3b948335ce86e3807218bf) | Validation, calibration and scoring documentation. |
| Fresnel | [#66](https://github.com/carstenartur/Fresnel/pull/66) | [`190a96f0`](https://github.com/carstenartur/Fresnel/commit/190a96f0c09604b463295e7c06103cbbae5b608c) | Experiment handbook and documentation; no evidence here of a performed physical experiment. |
| Audio Analyzer | [#250](https://github.com/carstenartur/audio-analyzer/pull/250) | [`200973fa`](https://github.com/carstenartur/audio-analyzer/commit/200973fa074ea22d3745a42085acfa3a9078f311) | Spring Boot and HTTP workbench integration. |
| Audio Analyzer | [#238](https://github.com/carstenartur/audio-analyzer/pull/238) | [`e620007c`](https://github.com/carstenartur/audio-analyzer/commit/e620007ca6aed84ccdf2209b8d569bea5f573f06) | GLSP adapter, architecture checks and editor spike. |

## Limits and coordination

These records establish AI-assisted development, documentation or tests in the listed changes. They do not establish authorship of every line, a contribution percentage, AI-assisted mathematical derivation, or independent human review. Artifact-specific provenance is undocumented where no supporting record is available. Automated verification is not independent human review. Autonomous Regelsuche execution is a separate claim and requires its own execution evidence.

Project-specific README and policy corrections, their regression checks and any broader historical audit remain open. Use the immutable sources above when preparing those changes; retain existing supported disclosures and historical artifact bytes. No other repository was modified for this inventory. No release, external publication or DOI metadata change is authorized by this addendum.

## Follow-up 2026-12-23 — release ancestry

The versions cited by Regelsuche's [citation metadata](../../CITATION.cff) are now linked to concrete historical AI-assisted changes. On 2026-12-23 the earlier release descriptions explicitly credited Copilot for the listed PRs, and GitHub's PR metadata identified the author as Copilot and confirmed the merge. The cited release tags were resolved to commit SHAs; each comparison below returned `ahead`, zero commits behind, and the PR merge commit as the exact merge base.

| Project | Earlier release with explicit credit | Merged PR / scope | Cited release | Cited release commit | Ancestry comparison |
| --- | --- | --- | --- | --- | --- |
| Sandbox | [v1.3.0](https://github.com/carstenartur/sandbox/releases/tag/v1.3.0) | [#191](https://github.com/carstenartur/sandbox/pull/191) — JUnit constraints in the encoding quickfix test manifest | [v1.3.12](https://github.com/carstenartur/sandbox/releases/tag/v1.3.12) | `55729e775c58bf67d32bfdcd73fcfb1f24ac7277` | [1638 ahead, 0 behind](https://github.com/carstenartur/sandbox/compare/0ed41f282bf46610d64af71becf1fb9a4e84c733...55729e775c58bf67d32bfdcd73fcfb1f24ac7277) |
| Fresnel | [0.1.5](https://github.com/carstenartur/Fresnel/releases/tag/0.1.5) | [#61](https://github.com/carstenartur/Fresnel/pull/61) — design comparison and parameter-study workflow | [0.1.9](https://github.com/carstenartur/Fresnel/releases/tag/0.1.9) | `3bc557ee7d0553512fef397cb20c3801f0f0315c` | [826 ahead, 0 behind](https://github.com/carstenartur/Fresnel/compare/e0c03ebe8cb8a91dfaced3d1124bbb4a7cf66ad7...3bc557ee7d0553512fef397cb20c3801f0f0315c) |
| Audio Analyzer | [v0.0.4](https://github.com/carstenartur/audio-analyzer/releases/tag/v0.0.4) | [#223](https://github.com/carstenartur/audio-analyzer/pull/223) — experiment modeling workbench foundation | [v0.1.0](https://github.com/carstenartur/audio-analyzer/releases/tag/v0.1.0) | `579861b810bd3f79122cf7ec6acac78d07bd5e10` | [751 ahead, 0 behind](https://github.com/carstenartur/audio-analyzer/compare/c1ffe5de7110b90fca66ee2ba48bd0514621d76f...579861b810bd3f79122cf7ec6acac78d07bd5e10) |

The complete cited release descriptions were also read. No explicit development-provenance statement was found for these three releases; the Sandbox description links to Copilot instructions, which is not an attribution statement. The earlier credit plus ancestry establishes a recorded AI-assisted development contribution in the release history, not the presence of every original line in the final tree, a contribution percentage, AI-assisted mathematical derivation, or independent human review. Artifact-specific provenance is undocumented where no supporting record is available.

**Source-level correction proposal (not applied to the related projects):** each project can state that its development history includes documented Copilot contributions and link to its own PR above. The statement should distinguish automated verification from independent human review and leave undocumented artifact-specific attribution unknown. The project-specific README/policy changes and regression checks remain separate work; already published release descriptions and DOI records require the authorized owner's decision. No related repository, historical release, DOI record, or other published artifact was changed for this follow-up.
