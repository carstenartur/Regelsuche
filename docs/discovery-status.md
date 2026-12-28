# Current release and research status

**Maintained overview: 13 December 2026.** This is the current entry for software
availability, development, benchmark qualification and external submission.
An experiment keeps its original source revision, data and result when this
page changes. [Documentation map](README.md#wo-was-liegt) · [English start](start-here.md)
· [Research notes and preprints](https://carstenartur.github.io/Regelsuche/forschungsnotizen/).

## Check the live software status

[![CI](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml/badge.svg?branch=main)](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml?query=branch%3Amain)
[![Tests](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/maven-tests/badge.json)](https://carstenartur.github.io/Regelsuche/maven-tests/)
[![Coverage](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/coverage/badge.json)](https://carstenartur.github.io/Regelsuche/coverage/)
[![Performance](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/dev/bench/badge.json)](https://carstenartur.github.io/Regelsuche/dev/bench/)

CI runs identify the commit under test. The three published report badges refer
to the last successful Pages deployment and can lag newer commits. Open the
[CI run for the commit you mean](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml?query=branch%3Amain)
and the linked report when interpreting a badge. [Dashboard sources and publication rules](quality-dashboards.md).

<a id="zusammenfassung"></a>
## Release and development

| Item | Current state | Authoritative reference |
| --- | --- | --- |
| Published software | **0.5.5**, Java 25, Maven Central group `io.github.carstenartur` | [GitHub release](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.5), [release sources at `817dbfd6`](https://github.com/carstenartur/Regelsuche/tree/817dbfd6dac52b7efb2db48ab205a69b4472de54), [release notes](releases/0.5.5.md) |
| Development | **0.5.6-SNAPSHOT**; a source build is not a published release | [Maven project version](../pom.xml) and [main](https://github.com/carstenartur/Regelsuche/tree/main) |
| First use | Three English workflows use released **0.5.5** dependencies | [Symbolic exploration](tutorials/symbolic-exploration.md), [equation discovery](tutorials/equation-discovery.md), [checked Java plans](tutorials/checked-java-plans.md) |
| Recorded browser demo | Historical Sophie-Germain trace and SDK **0.5.2** recording | [Open demo](https://carstenartur.github.io/Regelsuche/demos/recorded-discovery.html), [provenance](demos/README.md) |
| Human usability and independent reproduction | No completed external session is claimed by this documentation change | [Human-DX protocol](java-sdk-human-dx.md), [independent reproduction](independent-reproduction.md) |

Use the [SDK quickstart](java-sdk-quickstart.md) for published artifacts and the
[availability matrix](mathematical-capabilities.md) for API scope. Build authority
is documented in [Testing](testing.md) and
[Maven verification](maven-verification-migration.md). The native Maven verification
path was integrated in [PR #1704](https://github.com/carstenartur/Regelsuche/pull/1704).
A local test,
CI qualification, merge and public deployment are separate events.

## Mathematical work and available editions

The [research collection](https://carstenartur.github.io/Regelsuche/forschungsnotizen/)
is the reading entry for the existing Primachsenraum and Regelsuche manuscripts.
Its [version catalogue](forschungsnotizen/README.md) links dated PDFs, current
reading editions and reproduction material. These are distinct from the
software experiments indexed under `docs/research/`.

| Work | Existing result and current boundary |
| --- | --- |
| [Jacobsthal](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/index.html) · [English](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/english.html) | The 28 November note already derives an additional logarithmic factor from the cited quantitative sieve theorem. The 13 December HTML addendum makes constant choices and inversion explicit; PDF v1 is unchanged. The added factor has no project-owned formal proof, and priority and independent mathematical review remain open. |
| [Golomb–Keller editions](https://carstenartur.github.io/Regelsuche/forschungsnotizen/#golomb-keller) and [recurring prime gaps](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primzahlluecken/index.html) | [Review draft v7 (PDF)](forschungsnotizen/golomb-keller/Golomb_Keller_v7_Review_Draft.pdf), dated 10 December 2026, includes the 140-million prefix results. [Source and verification archive](forschungsnotizen/golomb-keller/Golomb_Keller_v7_Source_Verification.zip) · [SHA-256](forschungsnotizen/golomb-keller/Golomb_Keller_v7_SHA256SUMS.txt) · [Archived v6](forschungsnotizen/golomb-keller/Golomb_Keller_v6_Review_Draft.pdf). The separate prime-gap note states the relation to the smallest recurring gap and leaves the infinitude of twin primes open. |
| [Shifted tableaux](https://carstenartur.github.io/Regelsuche/forschungsnotizen/verschobene-streifen/index.html) | The 8 December manuscript gives the minimal recurrence order at each fixed height, an exact counting comparison and applications. |
| [Applications in five fields](https://carstenartur.github.io/Regelsuche/forschungsnotizen/anwendungen/index.html) | Existing geometry, physics, chemistry and biology examples include exact certificates and negative efficiency findings. Each example retains its original model and scope. |

<a id="implementierter-umfang"></a>
## Supported workflows and their limits

| Workflow | Available path | Meaning of a successful result |
| --- | --- | --- |
| Symbolic exploration | Workbench paths/replay and Java rule APIs | A retained derivation with its rules and assumptions. Arbitrary plugin code is not automatically a formal proof. |
| Equation discovery | `RegelsucheDiscovery.discoverEquations`, provider configuration and CLI in SDK 0.5.5 | Numerical candidate selection with declared fitting/validation data. A small error does not establish a physical law or safe extrapolation. |
| Checked computation plans | Optimization SDK, typed numeric domains and independent verifiers | A certificate for the supported mathematical contract. A Java source adapter must additionally preserve effects, exceptions and numeric semantics. |
| Learned reuse | Explicit acquisition, frozen knowledge, reload and independent checking | Reuse under the named domain and cost model. Benefit must include acquisition and validation costs. |

The [architecture](architecture.md#suche-lernen-und-geprüfte-rechenpläne),
[mathematical algorithms](mathematical-algorithms.md), [known limits](limits.md)
and [strategy index](research/strategies.md) give the detailed contracts.

<a id="vergleichsverfahren-und-historische-aufgaben"></a>
## Benchmarks and external submission

| Evidence | Status at this overview | What it does not establish |
| --- | --- | --- |
| Silverbox version 2 | **Submitted 12 December 2026; form receipt recorded; curator review pending.** Frozen local official-segment RMSE: 0.2256257243 / 0.2905894153 / 0.2390576984 mV. [Submission and method](research/silverbox/submission-v2.md), [receipt](research/silverbox/submission-v2-receipt-20261212.md), [frozen evaluation](research/silverbox/refinement-20261212/official-evaluation/README.md). | Receipt is not curator acceptance or a new leaderboard position. The v1 DOI does not describe the v2 report. |
| ERBench prequalification and follow-up | **NOT_QUALIFIED remains unchanged.** [Frozen qualification](research/hybridsr/erbench-prequalification/PUBLICATION.md) and [native/author follow-up](research/erbench/native-author-followup-20261212/RESULTS.md) retain failed cases, timeouts and export limits. | Later diagnostics do not grant submission approval or revise the historical competition result. |
| Scientific equation comparisons | Results are bound to each published corpus, source revision, selection rule and budget. [Source-qualified comparison](research/source-qualified-comparison/README.md) and [external-source validation](research/external-source-validation/README.md). | Known development corpora do not show universal superiority or untouched-family performance. |
| Learning and plan reuse | Positive and negative lifecycle findings remain available in the linked studies below. | Logical work counts are not measured runtime speedups. Automated checks are not independent human reproduction. |

<a id="ausgeführte-begrenzte-lern-und-kostenversuche"></a>
<a id="neuere-rechenpläne-und-lernbefunde"></a>
<a id="drei-kumulative-wissensgenerationen"></a>
<a id="lernen-mit-denselben-strukturellen-fähigkeiten"></a>
<a id="vorbereitete-sitzungen-und-bezahlte-selbstverbesserung"></a>
## Retained learning and cost studies

- [Cumulative task knowledge](research/cumulative-task-knowledge.md): three
  acquired generations, reload and the complete declared-work balance.
- [Structural construction learning](research/structural-construction-learning.md):
  shared baseline capabilities and explicit acquisition costs.
- [Knowledge lifecycle study, 7 November](research/knowledge-lifecycle-improvement-2026-11-07.md):
  no demonstrated amortization against the persistent-session control.
- [Autonomous discovery walkthrough](autonomous-discovery-walkthrough.md):
  retained candidate lineage and paired search paths on named development cases.
- [Strategy index](research/strategies.md): the current map from hypothesis to
  implementation, experiment, negative control and conclusion.

<a id="frühere-eingefrorene-ergebnisse-und-ihre-bedeutung"></a>
The [earlier overview based on 16 November](https://github.com/carstenartur/Regelsuche/blob/4faea4f290b0d957e1b8fbeab8b09eb1dde7d996/docs/discovery-status.md)
retains its complete tables and source bindings. Its measurements have not been
rerun or relabelled as SDK 0.5.5 results. The [research methodology](research-methodology.md)
explains how data access, controls, denominators and cost boundaries are reported.

<!-- capability-status:start -->
## Maschinengebundener Capability-Status

Die folgende Kurzmatrix wird aus den kanonischen Release-, Domain-, Trust- und Runtime-Verträgen erzeugt. Die vollständige Matrix mit Evidence-Roots steht in [`capability-status.md`](generated/capability-status.md).

| Capability | Status |
|---|---|
| `AUTONOMOUS_CAMPAIGN` | `QUALIFIED` |
| `DOMAIN_GENERIC_DISCOVERY` | `QUALIFIED` |
| `EXTERNAL_NOVELTY_REVIEW` | `BLOCKED` |
| `FORMAL_PROOF_OF_RETAINED_CANDIDATE` | `NOT_EVALUATED` |
| `PLUGIN_ARTIFACT_TRUST` | `IMPLEMENTED` |
| `PLUGIN_INDEX_AUTHENTICATION` | `IMPLEMENTED` |
| `PLUGIN_TRUST_STATE_REVISIONS` | `IMPLEMENTED` |
| `PROMOTION` | `NOT_EVALUATED` |
| `PUBLIC_EVIDENCE` | `NOT_EVALUATED` |
| `PUBLIC_PLUGIN_DISTRIBUTION` | `BLOCKED` |
| `SAFE_PREPARATION_PRODUCT` | `EXPERIMENTAL` |

`QUALIFIED` autorisiert nur den jeweils benannten Claim. Externe mathematische Neuheit, formaler Beweis, Promotion und Public Evidence werden nicht aus einem anderen erfolgreichen Profil abgeleitet.
<!-- capability-status:end -->

<a id="weitere-wissenschaftliche-fragen"></a>
## Open scientific questions

Transfer to untouched mathematical families, complete lifecycle economics and
independent external reproduction still require their own protocols. External
mathematical novelty, journal peer review and curator acceptance must be decided
by the relevant outside parties. Project tests and automated reviews cannot
supply those outcomes.

<a id="build-und-reproduktion"></a>
## Reproduce the result you mean

For current software use the [release quickstart](java-sdk-quickstart.md) or the
checkout's [testing guide](testing.md). For an experiment, use the exact source,
artifact hashes, dataset and command in its retained report. Building a new
release does not reproduce an older study by itself. Generated evidence and
published tags remain unchanged.
