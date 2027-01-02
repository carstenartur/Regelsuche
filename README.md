# Regelsuche

[![CI](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml/badge.svg?branch=main)](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml)
[![Release](https://img.shields.io/github/v/release/carstenartur/Regelsuche)](https://github.com/carstenartur/Regelsuche/releases/latest)
[![SBOM](https://img.shields.io/badge/SBOM-CycloneDX-informational?logo=owasp&style=flat)](https://github.com/carstenartur/Regelsuche/dependency-graph/sbom)
[![MIT license](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Software DOI (all versions)](https://zenodo.org/badge/DOI/10.5281/zenodo.20951899.svg)](https://doi.org/10.5281/zenodo.20951899)
[![RRID:SCR_029478](https://img.shields.io/badge/RRID-SCR_029478-blue)](https://scicrunch.org/resolver/SCR_029478)

**Last published measurement reports:**

[![Tests](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/maven-tests/badge.json)](https://carstenartur.github.io/Regelsuche/maven-tests/)
[![Coverage](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/coverage/badge.json)](https://carstenartur.github.io/Regelsuche/coverage/)
[![Performance](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/dev/bench/badge.json)](https://carstenartur.github.io/Regelsuche/dev/bench/)

**Explore symbolic derivations, discover equations from measurements, and check
Java computation plans.** Regelsuche is a Java 25 research workbench and SDK.
It exposes the alternatives, assumptions and checks behind a result so that you
can inspect how it was obtained and where its claim ends.

[Write and debug typed search programs](docs/search-script.md) · [VS Code support](tools/search-language/README.md)

### Formellabor · From measurements to a formula

[**Formellabor auf Deutsch**](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html) · [**Find a formula in English**](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#en)
· [**Try a cooling curve**](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#en/cooling)
· [**Open a NIST calibration**](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#en/norris)
· [**Calibrate a sensor**](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#en/calibration)

Open CSV or XLSX, or paste your table. Compare formulas by prediction error and complexity,
inspect residuals and reveal the reserved rows when you have chosen a model.
Export to LaTeX, a spreadsheet or code. Keep the whole project on your device.
The [sensor workspace](browser/formellabor/calibration.md) compares constrained curves and lookup tables,
generates C code and tests, and shows the rounding error. See the [comparison on 30 temperature sensors](browser/formellabor/calibration-study/README.md#ergebnisse).
The [standalone Java app](browser/formellabor/README.md#vollständige-suche-auf-dem-eigenen-gerät) adds the full SDK search.

[**Fit your data in the browser**](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html)
· [**Open the recorded demo**](https://carstenartur.github.io/Regelsuche/demos/recorded-discovery.html)
· [**Research notes / Forschungsnotizen**](https://carstenartur.github.io/Regelsuche/forschungsnotizen/)
· [**Status and reports**](#status-and-reports)
· [English start](docs/start-here.md) · [Deutscher Einstieg](docs/getting-started.md)
· [Documentation map](docs/README.md#wo-was-liegt)

## Status and reports

| What you want to check | Where to look | What the status means |
| --- | --- | --- |
| Current build | [CI runs on `main`](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml?query=branch%3Amain) | Open the run for the commit you are inspecting, including pending and failed jobs. |
| Tests, coverage and performance | [Tests](https://carstenartur.github.io/Regelsuche/maven-tests/) · [Coverage](https://carstenartur.github.io/Regelsuche/coverage/) · [JMH](https://carstenartur.github.io/Regelsuche/dev/bench/) | Reports and endpoint badges describe the last successfully deployed `main` run. They can lag newer commits. [How to read them](docs/quality-dashboards.md). |
| Available software | [Release 0.5.5](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.5) · Development: 0.5.6-SNAPSHOT | Use the released SDK for the tutorials; source development has its own version. |
| Equation refinement | [ERBench results and verification script](docs/research/inverse-refinement-20261229/README.md#messwerte-und-prüfweg) | Compare gains, losses and CPU time per task across three replays of stored formulas. |
| Java optimization | [Reed–Solomon encoder study](research/benchmarks/backblaze-packed-parity/OVERVIEW.md) | Check construction costs, memory use and the number of calls needed to recover the initial cost. |
| Research and submissions | [Current research status](docs/discovery-status.md) · [Published manuscripts](https://carstenartur.github.io/Regelsuche/forschungsnotizen/) | Read the dated result, its evidence and its review status. A passing build alone does not qualify a mathematical claim. |

[Formellabor](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html) runs locally in the browser. The quick comparison fits up to 13 model
families. Offline symbolic discovery accepts up to 16 inputs and 1,024 measurements.
[Usage, example data and offline builds](browser/formellabor/README.md#offline-datei-erzeugen)
are documented alongside the [search limits](browser/formellabor/discovery.md)
and [diagnostic assumptions](browser/formellabor/diagnostics.md).

The recorded demo uses retained historical evidence, including SDK 0.5.2,
with [explicit provenance](docs/demos/README.md).

<a id="einen-ein-pass-algorithmus-aus-einer-paarsumme-herleiten"></a>
<a id="geprüfte-rechenpläne-herleiten"></a>
## Choose your first workflow

| You want to… | Start here | What you will inspect |
| --- | --- | --- |
| Understand a symbolic derivation | [Symbolic exploration](docs/tutorials/symbolic-exploration.md) | Rule application, a rejected input and replay; then paths in the Workbench |
| Test a proposed rewrite | [Find a counterexample in Java](docs/java-sdk-quickstart.md#find-a-counterexample-with-one-java-file) | A concrete input where the two sides differ; no Maven or Workbench |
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

The [public research collection](https://carstenartur.github.io/Regelsuche/forschungsnotizen/)
contains the existing mathematical manuscripts from **Primachsenraum and
Regelsuche**, with proofs, dated PDFs and reproduction materials. The
[repository catalogue](docs/forschungsnotizen/README.md) explains the versions.

| Topic | What is already available | Read or reproduce |
| --- | --- | --- |
| Counting coprime integers in short intervals | For every integer starting point, averaging Banthia’s sieve bound gains a factor of `log log Y` over our November lower bound for sufficiently large Y in the stated modulus range. Lean verifies the corollary. A separate finite calculation guarantees at least 484 valid strides per 4,096 consecutive integers for modulus 47#. Independent review is pending. | [English proof (PDF)](docs/forschungsnotizen/jacobsthal/coprime-intervals-v1.pdf) · [BibTeX](docs/forschungsnotizen/jacobsthal/coprime-intervals-v1.bib) · [Lean theorem](docs/forschungsnotizen/jacobsthal/RelativeCount.lean) · [Reproduce the proof](docs/forschungsnotizen/jacobsthal/verify.sh) · [Python experiment](docs/forschungsnotizen/jacobsthal/finite.py) |
| Finite sieves | Explicit ordinary and paired Jacobsthal coverings and lower bounds for admissible tuple diameters. | [Three notes in English and German, PDFs, Lean proofs and verification code](docs/forschungsnotizen/endliche-siebe/README.md) |
| Jacobsthal's function | A written derivation of an additional power of `log k` in an upper bound, using the cited quantitative sieve theorem; priority and independent mathematical review remain open. | [Existing note and dated constants addendum](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/) · [English](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/english.html) |
| Greedy offsets and prime gaps | Golomb–Keller bounds, finite certificates and the relation to the smallest recurring prime gap, each with its stated scope. | [Golomb–Keller v7 (PDF)](docs/forschungsnotizen/golomb-keller/Golomb_Keller_v7_Review_Draft.pdf) · [Number-theory manuscripts](https://carstenartur.github.io/Regelsuche/forschungsnotizen/#dezember) |
| Checked algorithmic reductions | For exact integers, the pair sum `sum(i<j, (a_i-a_j)^2)` becomes `n*sum(a_i^2)-sum(a_i)^2`: one pass instead of pair enumeration. | [Executable SDK tutorial and independent verifier](docs/tutorials/checked-java-plans.md) |
| Models and informative measurements | Equation fitting and prospective measurement selection are implemented; examples and comparison protocols distinguish predictions, observations and validation. | [Discovery SDK](docs/java-discovery-sdk.md) · [Silverbox report 2.1](docs/research/silverbox/technical-report-v2.1.md) · [v2 submission](docs/research/silverbox/submission-v2.md) |
| Feedback control | Six controllers share hourly forecasts for simulated heat pumps and PV batteries. With equal model-call budgets, grid MPC led the six original methods. A follow-up PV test favored exact MPC with earlier charging on ties. | [Study and replay](research/benchmarks/energy-control/README.md) · [Paired cases](research/benchmarks/energy-control/results.csv) |
| Live audio modelling | Audio Analyzer fits local tones with the Discovery SDK. Compare the original, reconstruction and residual in plots or by listening. | [Signal model and listening experiment](https://github.com/carstenartur/audio-analyzer/blob/v0.1.0/docs/features/signal-model.md) |
| Java source optimization | Regelsuche supplies checked plans; Sandbox connects supported plans to Eclipse analysis, preview and source rewriting. Whole-call performance needs the relevant measurement. | [Current integration and retained qualification](docs/java-optimization-sdk-integration.md) |

The [strategy index](docs/research/strategies.md) connects software hypotheses to
implementations, experiments and negative results. The [current overview](docs/discovery-status.md)
tracks their status. The linked lifecycle studies report acquisition, selection,
loading and verification costs within their declared cost models.

<details>
<summary>A retained example of learned reuse</summary>

For example, the [autonomous discovery walkthrough](docs/autonomous-discovery-walkthrough.md)
retains this known development case:

| Variant | Goal reached | States visited | Transformations |
| --- | --- | ---: | ---: |
| Improved baseline | yes | 26 | 3 |
| With learned rule | yes | 3 | 1 |

[Inspect its retained search graph](docs/generated/autonomous-discovery-walkthrough-exact-state-v4/representative-search.svg).
These are visited states and transformations, not measured speedups or a full
learning-cost balance. This is project-local reuse, with no claim of external
mathematical novelty.

</details>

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

SciCrunch-approved resource citation: **Regelsuche, RRID:SCR_029478** ([resource resolver](https://scicrunch.org/resolver/SCR_029478)). Include the RRID alongside the DOI of the exact software release used. The RRID identifies the resource across versions and does not imply scientific validation.

| Location | Purpose |
| --- | --- |
| [Documentation map](docs/README.md#wo-was-liegt) | Find the software manuals, current status and reference material. |
| [Research notes](docs/forschungsnotizen/README.md) | Published mathematical reading editions, versioned manuscripts and their reproduction packages. |
| [Research strategies](docs/research/strategies.md) | Software experiments, hypotheses, comparisons and recorded failures. |
| [Software and methods papers](paper/README.md) | Manuscript drafts about Regelsuche and the evidence supporting their claims. |

Historical results keep their original dates, source revisions and filenames.
The catalogue links a later edition or addendum where one exists.

The [software concept DOI](https://doi.org/10.5281/zenodo.20951899) covers all
archived versions and resolves to the latest archived release. For a reproducible
result, cite the particular version used: [Regelsuche 0.5.5](https://doi.org/10.5281/zenodo.25141550)
has its own immutable DOI and [release citation metadata](https://github.com/carstenartur/Regelsuche/blob/v0.5.5/CITATION.cff).
The [current citation metadata](CITATION.cff) follows the development version.

The [Silverbox technical report 2.1](https://doi.org/10.5281/zenodo.25253704)
and its [reproduction instructions](docs/research/silverbox/reproduction-addendum-20261214.md)
document a check of the [original workflow](https://doi.org/10.5281/zenodo.25021937)
on Regelsuche 0.5.5. The [v2 submission and receipt](docs/research/silverbox/submission-v2.md)
refer to the separate source revision in the [report](docs/research/silverbox/technical-report-v2.1.md).
Curator review of v2 remains pending.

[Sandbox 1.3.12](https://doi.org/10.5281/zenodo.25217407) embeds the 0.5.5 SDK.
[Fresnel 0.1.9](https://doi.org/10.5281/zenodo.25124152) used 0.5.5-preview.2.
[Audio Analyzer 0.1.0](https://doi.org/10.5281/zenodo.25135591) used 0.5.5-preview.3.

Regelsuche is distributed under the [MIT license](LICENSE).

## AI use / Einsatz von KI

Generative AI contributed substantially to the code, tests, documentation,
mathematical derivations and manuscripts of this project. Independent expert
review of the mathematical manuscripts is pending; automated checks are not a
substitute. Generative KI war an Code, Tests, Dokumentation, Herleitungen und
Manuskripten erheblich beteiligt. Eine unabhängige fachliche Begutachtung
steht aus. Details: [AI use / Einsatz von KI](docs/ai-use.md).
