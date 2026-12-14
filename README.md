# Regelsuche

[![CI](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml/badge.svg?branch=main)](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml)
[![Coverage](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/coverage/badge.json)](https://carstenartur.github.io/Regelsuche/coverage/)

**Explore symbolic derivations, discover equations from measurements, and check
Java computation plans.** Regelsuche is a Java 25 research workbench and SDK.
It exposes the alternatives, assumptions and checks behind a result so that you
can inspect how it was obtained and where its claim ends.

[**Open the demo**](https://carstenartur.github.io/Regelsuche/demos/recorded-discovery.html)
· [English start](docs/start-here.md) · [Deutscher Einstieg](docs/getting-started.md)
· [Documentation](docs/README.md) · [Current status](docs/discovery-status.md)

**Published: [0.5.5](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.5).
Development: 0.5.6-SNAPSHOT.** The [current overview](docs/discovery-status.md)
keeps release, benchmark and submission status separate. The recorded demo uses
retained historical evidence, including SDK 0.5.2; its provenance is shown in
[the demo notes](docs/demos/README.md).

<a id="einen-ein-pass-algorithmus-aus-einer-paarsumme-herleiten"></a>
<a id="geprüfte-rechenpläne-herleiten"></a>
## Choose your first workflow

| You want to… | Start here | What you will inspect |
| --- | --- | --- |
| Understand a symbolic derivation | [Symbolic exploration](docs/tutorials/symbolic-exploration.md) | Rule application, a rejected input and replay; then paths in the Workbench |
| Find a formula from measurements | [Equation discovery](docs/tutorials/equation-discovery.md) | Training inputs, internal validation and predictions on new points |
| Derive a checked computation plan | [Checked Java plans](docs/tutorials/checked-java-plans.md) | An independently verified reduction and its exact result |

All three English tutorials have complete Java 25 execution paths using
**released SDK 0.5.5**. The [Maven quickstart](docs/java-sdk-quickstart.md)
explains installation and version selection. No web server is required for
those SDK workflows.

<a id="schnellstart"></a>
## Run the Workbench

The standard local demo uses a single Docker image, with no external database
or graph service. To build the published source version:

```bash
git clone --depth 1 --branch v0.5.5 https://github.com/carstenartur/Regelsuche.git
cd Regelsuche
docker build --build-arg "REGELSUCHE_PREPARATION_REVISION=$(git rev-parse HEAD)" -t regelsuche .
docker run --rm -p 127.0.0.1:8080:8080 regelsuche
```

Open <http://127.0.0.1:8080/>. This local HTTP demo has no login; the loopback
binding keeps it local. See [Getting Started](docs/getting-started.md) for
setup, source builds and troubleshooting. Source-build instructions follow the
checkout's [build and test guide](docs/testing.md).

Source builds use **JDK 25 and Maven 3.9.9 or newer in the 3.x line**. `mvn test` runs the ordinary
JUnit suites; `mvn -Pfull verify` adds the container, quality and reproduction
checks and requires Docker. The [Maven verification guide](docs/maven-verification-migration.md)
explains the focused profiles and their prerequisites.

<a id="erster-ablauf-einen-rechenweg-verstehen"></a>
## First Workbench run: understand a derivation

1. In **Workbench**, enter `(x+3)^2` in **Ausdruck**, choose **Schulweg** as
   **Ziel**, then **Suche starten**. The **Binomische Formel** demo supplies
   the same starting point.
2. Compare the derivations under **Pfade**. **Schulbuch** or **Schritte**
   displays the transformations leading to `x^2 + 6*x + 9`.
3. Open a path in **Replay** and inspect the changed expression, rule and
   assumptions at each step.
4. Use **Exporte** for Markdown or LaTeX output.

[User workflows](docs/user-workflows.md) and the [Workbench gallery](docs/demo-gallery.md)
cover the next steps. Replay makes the derivation inspectable. Formal proof
requires the separate [proof workflow](docs/proof-workbench.md).

<a id="lernen-muss-sich-auf-unbekannten-fällen-auszahlen"></a>
<a id="einen-gelernten-pfad-untersuchen"></a>
## Research and evidence

Learning is useful when acquisition, selection, loading and verification costs
are repaid on later tasks. The [research overview](docs/discovery-status.md)
links positive results, failed transfer and unresolved limits. The
[strategy index](docs/research/strategies.md) connects each hypothesis to its
implementation and retained experiment.

For example, the [autonomous discovery walkthrough](docs/autonomous-discovery-walkthrough.md)
retains this known development case:

| Variante | Ziel erreicht | Untersuchte Zustände | Umformungen |
| --- | --- | ---: | ---: |
| Verbesserte Basis | ja | 26 | 3 |
| Mit gelernter Regel | ja | 3 | 1 |

[Inspect its retained search graph](docs/generated/autonomous-discovery-walkthrough-exact-state-v4/representative-search.svg).
These are visited states and transformations, not measured speedups or a full
learning-cost balance. This is project-local reuse, with no claim of external
mathematical novelty.

<a id="sophie-germain-in-der-workbench-faktorisieren"></a>
<a id="ein-früherer-sophie-germain-suchlauf"></a>
## Discovery evidence

The historical [complete-square evidence](docs/generated/discovery/complete-square/evidence.json)
and [Sophie-Germain evidence](docs/generated/discovery/sophie-germain/evidence.json)
retain their original inputs and results. The [gallery](docs/demo-gallery.md)
links the corresponding graphs and Workbench views. Editing this entry does not
turn those recordings into measurements of a new release.

<details>
<summary>Technical qualification and claim status</summary>

<!-- capability-status:start -->
## Verifizierter Capability- und Claim-Status

Die folgende Kurzmatrix wird aus den kanonischen Release-, Domain-, Trust- und Runtime-Verträgen erzeugt. Die vollständige Matrix mit Evidence-Roots steht in [`capability-status.md`](docs/generated/capability-status.md).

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

</details>

The generated statuses refer to their named profiles and bound evidence.
Automated project checks do not establish independent external review.

<a id="in-wenigen-zeilen-erweitern"></a>
<a id="eigene-discovery-domänen-mit-dem-java-sdk"></a>
<a id="mitwirken"></a>
<a id="verifikation-aus-einem-checkout"></a>
## Extend or contribute

- [Contributing and support](CONTRIBUTING.md) — changes, checks and where to report an issue.
- [First Java rule](docs/java-sdk-quickstart.md), [typed discovery domains](docs/java-sdk-domain-tutorial.md)
  and [Discovery SDK](docs/java-discovery-sdk.md).
- [Architecture](docs/architecture.md), [developer guide](docs/developer-guide.md)
  and [testing](docs/testing.md).
- [Mathematical API availability](docs/mathematical-capabilities.md) and
  [known limits](docs/limits.md).

<a id="optional-full-mode"></a>
### Optional Full Mode

`docker compose up --build` enables the optional PostgreSQL/Neo4j environment.
It is not a prerequisite for the standard demo. Read the
[deployment instructions](docs/getting-started.md) before using it.

<a id="dokumentation-nach-zielgruppe"></a>
<a id="zitation-und-lizenz"></a>
## Documentation and citation

The [documentation index](docs/README.md) organizes user, developer and research
references. The [earlier detailed README](https://github.com/carstenartur/Regelsuche/blob/4faea4f290b0d957e1b8fbeab8b09eb1dde7d996/README.md)
preserves the pre-audit presentation and its historical links.

For released software, use the [v0.5.5 citation](https://github.com/carstenartur/Regelsuche/blob/v0.5.5/CITATION.cff).
The [current citation metadata](CITATION.cff) follows the development version.
For Silverbox, [version 2 and its submission receipt](docs/research/silverbox/submission-v2.md)
are separate from the [version 1 DOI](https://doi.org/10.5281/zenodo.25021937).
Regelsuche is distributed under the [MIT license](LICENSE).
