# Regelsuche-Dokumentation

Diese Seite ist der zentrale Einstieg in die Dokumentation zu symbolischer
Suche, kumulativem Lernen und geprüfter Rechenoptimierung. Sie ordnet Seiten
nach Zielgruppe und Aufgabe. Die [Forschungsmethodik](research-methodology.md)
erläutert die untersuchten Verfahren und die Rolle von Referenzmessungen.

**Öffentliche Startseite:** [Regelsuche](https://carstenartur.github.io/Regelsuche/). **Aktueller Stand:**
[Release, Entwicklung, Benchmarks und Einreichungen](discovery-status.md).
**Forschung lesen:** [Forschungsnotizen und Preprints](https://carstenartur.github.io/Regelsuche/forschungsnotizen/).
**Prüfstatus:** [CI auf main](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml?query=branch%3Amain)
und [Test-, Coverage- und Performanceberichte](quality-dashboards.md).

English: [Start here](start-here.md) · [Symbolic exploration](tutorials/symbolic-exploration.md)
· [Equation discovery](tutorials/equation-discovery.md) · [Checked Java plans](tutorials/checked-java-plans.md).
Alle drei Tutorials verwenden das veröffentlichte SDK **0.5.5** mit Java 25.
Ohne Installation: [aufgezeichnete Demo](https://carstenartur.github.io/Regelsuche/demos/recorded-discovery.html).
Der [Maven-Schnellstart](java-sdk-quickstart.md) beschreibt den vollständigen Einstieg.

## Wo was liegt

| Bereich | Zweck und Einstieg |
| --- | --- |
| Software benutzen: `docs/` | [Installation und erster Ablauf](getting-started.md), [SDK](java-sdk-quickstart.md), [Workbench](web-ui-user-guide.md). Diese Handbücher beschreiben die Bedienung und die unterstützten APIs. |
| Aktueller Stand | [discovery-status.md](discovery-status.md) führt Release, Forschung und Einreichungen zusammen. [quality-dashboards.md](quality-dashboards.md) erklärt die laufenden CI-Prüfungen und veröffentlichten Berichte. |
| Mathematische Arbeiten: `docs/forschungsnotizen/` | Der [öffentliche Lesekatalog](https://carstenartur.github.io/Regelsuche/forschungsnotizen/) enthält die vorhandenen Arbeiten aus Primachsenraum und Regelsuche, darunter [Jacobsthal](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/index.html). Der [Quellen- und Versionskatalog](forschungsnotizen/README.md) verbindet HTML, datierte PDFs und Prüfprogramme. |
| Softwareversuche: `docs/research/` | Der [Strategien-Index](research/strategies.md) erschließt Hypothesen, Implementierungen, Protokolle, Messungen und Fehlversuche. Ein Messbericht behält seinen damaligen Quellstand. [Datierter KI-Herkunftsnachtrag zu ERBench](research/erbench-ai-provenance-20261220.md). [Datierter KI-Herkunftsnachtrag zu den neuen Suchverfahren](research/erbench-search-ai-provenance-20261221.md). |
| Ausführbare Forschung: `research/`, `reproduction/`, `examples/` | Datensätze, Vergleichsprogramme und ausführbare Verbraucher. Der jeweilige Versuch oder das Tutorial verlinkt den passenden Einstieg; [Release-Beispiele](../reproduction/software/) sind ein solcher Einstieg. |
| Papiere über die Software: `paper/` | [Methodenmanuskript](../paper/manuscript.md), [Softwarebericht](../paper/software-paper.md) und [Aussagen mit Nachweisen](../paper/claims-and-evidence.md). Sie verweisen auf Versuche, statt deren Ergebnisse neu zu datieren. [Datierter KI-Herkunftsnachtrag](research/paper-ai-provenance-20261220.md). |
| Generierte Berichte: `docs/generated/` | Aus gebundenen Nachweisen erzeugte Tabellen und Abbildungen, darunter der [Capability-Status](generated/capability-status.md). Änderungen erfolgen an Quelle oder Generator. |
| Entwicklungsentscheidungen: `docs/adr/`, `docs/superpowers/` | Architekturentscheidungen und datierte Arbeitspläne. Für den heutigen Funktionsumfang gelten die Handbücher und der Statusüberblick. |

**HTML-Lesefassung und PDF-Version sind nicht dasselbe.** Ein datierter Nachtrag
kann die Lesefassung ergänzen, während eine bereits zitierte PDF unverändert
bleibt. Der Katalog nennt beide Stände. Das gilt etwa für die
[Jacobsthal-Ergänzung zu Konstanten vom 13. Dezember](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/index.html#konstanten)
und die weiterhin verfügbare PDF v1 vom 28. November.

## Der passende Einstieg

| Ich möchte … | Empfohlener Einstieg |
| --- | --- |
| Release und Entwicklung unterscheiden | [Veröffentlichtes 0.5.5](releases/0.5.5.md) und [aktueller Stand 0.5.6-SNAPSHOT](discovery-status.md) |
| Regelsuche ausprobieren | [Getting Started](getting-started.md) |
| die Web-Workbench bedienen | [Web-Workbench](web-workbench.md) und [Benutzerhandbuch](web-ui-user-guide.md) |
| einen vollständigen Anwendungsfall nachvollziehen | [User Workflows](user-workflows.md) und [Demo Gallery](demo-gallery.md) |
| verstehen, wie fast passende Regeln vorbereitet werden | [Sicherer Regelvorbereitungskoordinator](safe-rule-preparation-coordinator.md) und [Rule-directed Preparation Planning](rule-directed-preparation-planning.md) |
| die Grenze für selbst gelernte Regeln verstehen | [Promotion gelernter Pattern-Regeln](learned-pattern-rule-promotion.md) und [Evolutionäre Suche](evolutionary-search.md) |
| einen generationenbasierten Mining-Lauf reproduzieren | [Generationenbasiertes Regelmining](generational-rule-mining.md) |
| die Polynom- und Faktorisierungsarchitektur verstehen | [Domänenbewusste Polynomfaktorisierung](domain-aware-polynomial-factorization.md), [parsergebundene exakte Faktorisierung](exact-parsed-factorization-pipeline.md), [verifizierte Faktorisierungstransformation](exact-factorization-transformation-pipeline.md), [univariate Polynomgrundlage](univariate-polynomial-foundation.md), [Inhalts- und Primitivteilnormalisierung](univariate-content-normalization.md), [Primkörperfaktorisierung](finite-field-factorization.md), [Primzahlauswahl](suitable-prime-selection.md) und [quartische Zerlegungsengine](polynomial-decomposition-synthesis.md) |
| verfügbare mathematische APIs, Releases und Demos vergleichen | [Mathematische Verfügbarkeit](mathematical-capabilities.md) |
| den aktuellen Forschungsstand verstehen | [Discovery- und Forschungsstand](discovery-status.md) |
| mathematische Arbeiten und Beweise lesen | [Forschungsnotizen und Preprints](forschungsnotizen/README.md), insbesondere [Jacobsthal](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/index.html), [Primzahllücken](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primzahlluecken/index.html) und [Anwendungen](https://carstenartur.github.io/Regelsuche/forschungsnotizen/anwendungen/index.html) |
| den Build- und Messstatus prüfen | [CI auf main](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml?query=branch%3Amain) und [Dashboards samt Bedeutung der Badges](quality-dashboards.md) |
| verfolgen, was bei einer Strategie schon versucht wurde | [Strategien-Index mit Befunden und Codeverweisen](research/strategies.md) |
| Forschungsfragen und Vergleichsverfahren einordnen | [Forschungsmethodik](research-methodology.md) und [externe Polynomvergleiche](external-polynomial-comparison.md) |
| geprüftes Wissen über mehrere Läufe wiederverwenden | [Kumulatives Aufgabenwissen](research/cumulative-task-knowledge.md) und [vorbereitete Wissenssitzungen](prepared-task-knowledge.md) |
| Claims und Evidence korrekt einordnen | [Capability-Status](generated/capability-status.md), [Glossar](glossary.md) und [Release Readiness](release-readiness.md) |
| die Architektur verstehen oder Code ändern | [Architektur](architecture.md) und [Developer Guide](developer-guide.md) |
| einen Release durchführen | [Release-Betrieb](release-operations.md) |
| Regeln oder Plugins entwickeln | [Erweiterungssystem](extension-system.md), [typisierte Regeldateien](rule-files.md) und [Java-Umformungsprogramme mit Wertebereichen](java-rewrite-programs.md#exact-value-ranges-and-conditional-java-rules) |
| Java-Berechnungen optimieren oder einen CAS anbinden | [Java-Optimierungs-SDK](../regelsuche-optimization-sdk/README.md) und [JDT/CAS-Architektur](superpowers/specs/2026-10-26-typed-cas-computation-design.md) |
| Summen, Rekurrenzen und Paarberechnungen in geprüfte Pläne überführen | [Endliche Summen und Iterationen](../regelsuche-optimization-sdk/FINITE_SERIES.md) und [Standalone-Summen-CLI](../regelsuche-optimization-sdk/README.md#standalone-counted-sum-cli) |
| Quellen an Regeln und Herleitungen binden | [Literaturreferenzen und private Vorarbeitsprüfung](literature-references.md) |
| einen Lauf reproduzieren | [Scientific Reproducibility](scientific-reproducibility.md) und [Independent Reproduction](independent-reproduction.md) |
| inkrementelle Zählerzustände ableiten | [Geprüfte Zustandssynthese](derived-incremental-counter-states.md) |
| einen JSON-Vertrag nachschlagen | [Schema-Katalog](schema-catalog.md) |

## Verbindliche Quellen

Regelsuche verwendet je Informationstyp genau eine maßgebliche Quelle:

| Information | Maßgebliche Quelle |
| --- | --- |
| Bedienabläufe und sichtbare Zustände | Markdown-Handbücher und Browser-E2E-Tests |
| HTTP-Methoden, Pfade, Payloads und Statuscodes | lokale Swagger UI und OpenAPI 3.1 |
| aktueller Forschungsstand | `discovery-status.md` mit Datumsangabe |
| veröffentlichte mathematische Manuskripte und ihre Fassungen | `forschungsnotizen/README.md` und der öffentliche Lesekatalog; datierte Manuskripte behalten ihren Versionsstand |
| Forschungsziel und Rolle von Referenzverfahren | `research-methodology.md` |
| Capability- und Claim-Status | generierte Capability-Matrix und gebundene Evidence |
| Architekturentscheidungen | Architekturtexte und ADRs unter `docs/adr/` |
| maschinenlesbare Verträge | versionierte JSON-Schemas unter `docs/schemas/` |
| Build- und Testsemantik | Maven-POMs, JUnit und versionierte Java-/Python-Verifier; vollständige Profile laut Testing |

Die Regeln für Pflege, Sprache, Claim-Grenzen und generierte Abschnitte stehen in
[Dokumentationskonventionen](documentation-conventions.md).

## Nutzung und Produkt

- [Getting Started](getting-started.md) — Standarddemo, lokaler Start,
  Full Mode, Sicherheit und erste Schritte.
- [Web-Workbench](web-workbench.md) — fachliche Bereiche und sichtbare
  Ergebnisse der Oberfläche.
- [Streaming-JSON-Request-Bodies](streaming-json-request-bodies.md) —
  bytebegrenztes Token-Parsing und Fail-Closed-Regeln für HTTP-Eingaben.
- [Web-Workbench-Benutzerhandbuch](web-ui-user-guide.md) — vollständige
  Beschreibung der aktuellen Tabs und Bedienelemente.
- [User Workflows](user-workflows.md) — geführte Abläufe für Suche, Replay,
  Discovery, Proof, Qualität und Export.
- [Demo Gallery](demo-gallery.md) — reproduzierbare Produktdemos mit
  testgenerierten Screenshots.
- [AST-Regelradar](ast-rule-radar.md) — positionsgebundene Regelanwendungen im
  Ausdrucksbaum.
- [Replay und Reports](replay-and-reports.md) — Rechenwege,
  Änderungsdarstellung und Reportartefakte.
- [Nativer target-free Run-Workspace](native-target-free-workspace.md) —
  tatsächliche Suchereignisse, Quellvorkommen und gespeicherte Graph-/Replay-Ansicht.
- [Math-Domains](math-domains.md) — Gleichungen, Ungleichungen, Analysis und
  lineare Algebra.
- [Glossar](glossary.md) — einheitliche Begriffe für Produkt, Forschung und
  Entwicklung.

## Forschung, Benchmarks und Evidence

Die [Forschungsnotizen und Preprints](forschungsnotizen/README.md) erschließen
die mathematischen Manuskripte. Die folgenden Verweise behandeln die Software,
ihre Versuche und die zugehörigen Prüfverträge.

### Status und Claim-Grenzen

- [Softwarebericht](../paper/software-paper.md) — begrenzter Bericht über Bedarf,
  Architektur, veröffentlichte Arbeitsabläufe und ihre Nachweise.
- [Ausführbare Release-Beispiele](../reproduction/software/) — drei unabhängige
  Maven-Consumer mit Gegenprüfungen und maschinenlesbarem Ausführungsbeleg.
- [Nachweise und Claim-Grenzen](research/product-readiness.md) — Zuordnung von
  Softwarefunktionen, internen Vergleichen und externen Ergebnissen.
- [Unabhängige Erprobung](external-evaluation.md) — ausführbare Aufgaben und
  noch nicht erhobene Teilnehmerdaten.

- [Silverbox Version 2](research/silverbox/submission-v2.md) — am 12. Dezember
  2026 eingereicht; [Eingang bestätigt, Kuratorenprüfung offen](research/silverbox/submission-v2-receipt-20261212.md).
  [Bericht und Koeffizienten](research/silverbox/technical-report-v2.md) ·
  [PDF](research/silverbox/technical-report-v2.pdf).
  Der [Version-1-Bericht mit eigenem DOI](https://doi.org/10.5281/zenodo.25021937)
  bleibt getrennt erhalten.

- [Forschungsfragen und Vergleichsmethodik](research-methodology.md)
- [Aktueller Discovery- und Forschungsstand](discovery-status.md)
- [Generierte Capability- und Claim-Matrix](generated/capability-status.md)
- [Release Readiness](release-readiness.md)
- [Von Umformungen zu mathematischen Entdeckungen](from-transformations-to-discovery.md)
- [Bekannte Grenzen](limits.md)

### Suche, Vorbereitung, Discovery und Lernen

- [Kumulatives geprüftes Aufgabenwissen](research/cumulative-task-knowledge.md) —
  echte Wissensgenerationen, Persistenz und Erwerbs-/Wiederverwendungsbilanz.
- [Strukturelle Konstruktionen und Aufgabenlernen](research/structural-construction-learning.md) —
  quellengestützte Faktorisierungen, Quadratsummen und gelernte Konstruktionen.
- [Vorbereitetes Wissen und kostenbewusste Selbstverbesserung](prepared-task-knowledge.md) —
  begrenzte Sitzungen und gemessene Übernahmeentscheidungen.
- [Search Intelligence](search-intelligence.md) — Suchprofile,
  Diversity-Kontrolle, begrenztes Reachability-Orakel und historischer
  Rediscovery-Atlas.
- [Typisierte Suchausführung und Artefakt-Replay](recorded-search-execution.md) —
  getrennte primitive und exakte Theorie-Arbeit, persistierte Provenienz und
  erneute unabhängige Verifikation geladener Suchpfade.
- [Sicherer Regelvorbereitungskoordinator](safe-rule-preparation-coordinator.md) —
  direkte Ausführung, native Exact-Registry, lokale Pattern-Bridges, Guards und
  Zertifikate.
- [Rule-directed Preparation Planning](rule-directed-preparation-planning.md) —
  Spezialsolver, Partial Matching, Work Accounting und Aktivierungsgrenzen.
- [Promotion exakt bewiesener gelernter Pattern-Regeln](learned-pattern-rule-promotion.md) —
  enger Polynom-Promotionspfad und seine Claim-Grenzen.
- [Generationenbasiertes Regelmining](generational-rule-mining.md) —
  generationsgetrennte Schatteninventare, exakte Kandidatenprüfung und
  kumulative Wiederverwendung gelernter Transformationen.
- [Exakte Polynom-Suchintegration](exact-polynomial-search-integration.md) —
  explizite Profile, gemeinsame Verifier-Autorität für Suche und Replay,
  Miner-Übergabe und offene Grenze zur Nutzenqualifikation.
- [Domänenbewusste Polynomfaktorisierung](domain-aware-polynomial-factorization.md) —
  exakte Koeffizientendomänen, Polynomringe, kanonische Sparse-Polynome,
  untrusted Engine-Proposals und verifier-ausgestellte Evidence.
- [Exakte Parser-zu-Faktorisierungs-Pipeline](exact-parsed-factorization-pipeline.md) —
  parsergebundene Literalprovenienz, direkte `Q[x]`-Extraktion und ein
  nicht zurücksetzbares Request-/Verifier-Arbeitsbudget.
- [Exakte Faktorisierungs-Transformationspipeline](exact-factorization-transformation-pipeline.md) —
  deterministisches Bruch- und Faktorenrendering, erneutes exaktes Parsen,
  Ringrekonstruktion und occurrence-gebundene Transformationsevidence.
- [Univariate Polynomgrundlage, Inhalt und quadratfreie Zerlegung](univariate-polynomial-foundation.md) —
  verlustfreie univariate Projektion, exakte Arithmetik, allgemeine
  charakteristik-0-Algorithmen und ihre Claim-Grenzen.
- [Univariate Inhalts- und Primitivteilnormalisierung](univariate-content-normalization.md) —
  exakte Nennerbeseitigung, kanonischer rationaler Skalar, primitiver Teil in
  `Z[x]`, Zwischenwertgrenzen und unabhängige Rekonstruktionsprüfung.
- [Deterministische Faktorisierung über endlichen Primkörpern](finite-field-factorization.md) —
  explizite `PrimeField`-Ringe, Berlekamp-Kern und -Splitting, gemeinsame
  Arbeitsbudgets sowie unabhängige Rekonstruktions- und Irreduzibilitätstests.
- [Deterministische Auswahl einer geeigneten Primzahl](suitable-prime-selection.md) —
  gebundene Kandidatenfolge, bewahrte Ablehnungsgründe und vollständige
  modulare Faktorisierung als auditierten Eingang für Hensel-Lifting.
- [Semantische Polynomansicht und quartische Zerlegungsengine](polynomial-decomposition-synthesis.md) —
  strukturelle AST-Atome und die erste begrenzte Faktorisierungsengine ohne
  Katalog benannter Einzelfallidentitäten.
- [Evolutionäre Suche und gelernte Regelprogramme](evolutionary-search.md)
- [Discovery Engine](discovery-engine.md)
- [Discovery Evidence v1](discovery-evidence-v1.md)
- [Hypothesis Mining](hypothesis-mining.md)
- [Rule Discovery](rule-discovery.md)
- [Makroregeln und emergente Identitäten](macro-rules.md)
- [Autopilot Planner](autopilot-planner.md)
- [Experiment Runner](experiment-runner.md)

### Vergleich und Reproduktion

- [Externe Referenzverfahren für Polynomaufgaben](external-polynomial-comparison.md)
- [Polynomverfahren: Operationszahl und Kosten](research/native-polynomial-parity-2026-11-06.md)
- [Historische Aufgaben: Konstruktion, Invarianten und Wiederverwendung](research/historical-sympy-comparison-2026-11-06.md)
- [Wissenssitzungen und weitere Lernversuche im Lebenszyklus](research/knowledge-lifecycle-improvement-2026-11-07.md)
- [Comparative Discovery Benchmarks](discovery-benchmarks.md)
- [JMH-Performance-Historie](performance-history.md) — checksumgebundene
  Snapshots, einheitliche `ms/op`-Charts und Maven-/Gradle-Reproduktion.
- [Scientific Reproducibility](scientific-reproducibility.md)
- [Autonomous Discovery Result Card](autonomous-discovery-walkthrough.md)
- [Independent Reproduction Artifact](independent-reproduction.md)
- [Candidate-independent Benchmark](candidate-independent-benchmark.md)
- [Discovery Cost Ledger](discovery-cost-ledger.md)
- [Vector Amortization Report](vector-amortization-report.md)

### Flagship und evolutionäre Programme

- [Flagship Freeze Execution](evolution-rewrite-program-flagship-freeze-execution.md)
- [Evolution Study Contracts](evolution-study-contracts.md)
- [Deterministische TRAIN-Populationen](evolution-population-engine.md)
- [Reale TRAIN-Suchfitness](evolution-train-fitness.md)
- [Rewrite-Program-Mutationen](evolution-rewrite-program-mutations.md)
- [Promotion gelernter Pattern-Regeln](learned-pattern-rule-promotion.md)

### Domänen und Solver

- [Bipartite Matchings und Hall-Zertifikate](research/bipartite-matching.md) —
  maximale Zuordnungen und nachprüfbare Defizite in endlichen Graphen.
- [Aktivierte Kongruenzüberdeckungen](research/congruence-coverage.md) —
  exakte Vereinigungen, kleinste freie Werte und begrenzte Bonferroni-Zählgrenzen.
- [Geprüfte endliche Summen und Iterationen](../regelsuche-optimization-sdk/FINITE_SERIES.md) —
  Polynomsummen, Komposition, lineare Zustände, Paar-/Fenster-/Tupelreduktionen
  und Inversionspläne mit expliziten Definitionsbereichen.
- [Literaturreferenzen](literature-references.md) — Quellen im Replay und Export,
  private Kandidatenbewertung und optionaler externer Abruf.
- [Geprüfte gemeinsame Rechenpläne als externes SDK-Beispiel](checked-modular-profile-example.md) —
  begrenzte Komposition und Ausführung; vollständige Studie und Daten in Primachsenraum.
- [Generische Discovery-Domänen](generic-discovery-domains.md)
- [Domänenneutraler Lifecycle-Handoff](domain-lifecycle-handoff.md)
- [Generischer Domain-Discovery-Export](domain-discovery-export.md)
- [Export-Verifikation](domain-discovery-export-verification.md)
- [Gespeicherte Sequenz-Exporte in der Workbench](domain-export-workspaces.md)
- [Domain-generic Qualification](domain-generic-qualification.md)
- [Exakte lineare Rekurrenzen](linear-recurrence-discovery-domain.md)
- [Solver-neutrale IR](solver-neutral-ir.md)
- [Capability-aware Solver-Portfolio](solver-portfolio.md)

## Architektur und Entwicklung

- [Mitwirken und Support](../CONTRIBUTING.md) — Änderungspfad, Prüfungen und Kontakt über Issues.
- [Architektur](architecture.md) — Systemkontext, Schichten, Trust-Grenzen und
  zentrale Ausführungsflüsse.
- [ADR: Domänenbewusster Polynomkern statt Quartik-API](adr/domain-aware-polynomial-factorization.md) —
  Entscheidung gegen parallele Alt-APIs und für Domain-, Ring-, Engine- und
  Verifier-Grenzen.
- [Sicherer Regelvorbereitungskoordinator](safe-rule-preparation-coordinator.md)
  — gemeinsame Policy-Grenze zwischen direkter Ausführung, nativen
  Exact-Spezialisten, lokaler Bridge-Suche und verifiziertem Replay.
- [Modulstruktur](module-structure.md) — Maven-Module und fachliche Zuständigkeiten.
- [Dependency-Regeln](dependency-rules.md) — erlaubte und verbotene
  Abhängigkeitsrichtungen.
- [Developer Guide](developer-guide.md) — lokaler Entwicklungsablauf und
  Änderungstypen.
- [Testing](testing.md) — Maven-Lebenszyklen, vollständige Prüfprofile und Diagnose.
- [GitHub Merge Governance](github-merge-governance.md) — required Check,
  Up-to-date-Policy, Bypass-Grenze und Remote-Ruleset-Audit.
- [Testing-Strategie](testing-strategy.md) — Testschichten und Zuständigkeiten.
- [Dokumentationskonventionen](documentation-conventions.md) — Seitentypen,
  Quellen der Wahrheit und Claim-Regeln.
- [Einsatz von KI](ai-use.md) — Offenlegung und Bedeutung der Kennzeichnungen.
- [Documentation Quality Checklist](documentation-quality-checklist.md) —
  Review-Raster für alle Dokumenttypen.
- [ADRs](adr/) — versionierte Architekturentscheidungen.

## Erweiterungen

- [Erweiterungssystem](extension-system.md) — Auswahlhilfe und Trust-Modell für
  alle Erweiterungsformen.
- [Plugins](plugins.md) und [Plugin-API](plugin-api.md) — externe Java-JARs,
  Registries, Paketierung und Reload.
- [Plugin-Veröffentlichung, Kompatibilität und Governance](plugin-publishing-governance.md) —
  reproduzierbarer Publishing-Ablauf, Versionierung, Kuration, Security,
  Incident Response und Revocation.
- [Regeldateien](rule-files.md) — typisierte Real-Regeln, ausführbare Bedingungen,
  lokale Imports, Profile, Rechenwege und ungeprüfter Lean-Export.
- [Java-Umformungsprogramme](java-rewrite-programs.md) — bestehende Engines
  kombinieren und [exakte Wertebereiche](java-rewrite-programs.md#exact-value-ranges-and-conditional-java-rules)
  direkt als typisierte Regelbedingungen angeben.
- [Knowledge Packs](knowledge-packs.md) — kuratierte Regelbestände mit
  Provenienz und Reviewstatus.
- [Regel-Tiers und Ablation](rule-tiers.md) — Kernel, First-Party-Packs,
  Plugins, Profile und Regelinventar-Manifest.
- [Makros](macros.md) — deklarierte Makros als Suchkanten.
- [Plugin Artifact Index](plugin-artifact-index.md)
- [Plugin Artifact Trust](plugin-artifact-trust.md)
- [Plugin Trust Store Revisions](plugin-trust-store-revisions.md)
- [Plugin Distribution Client](plugin-distribution-client.md) und
  [Recoverable Checkpoint Transactions](plugin-checkpoint-transactions.md) —
  explizite Paketoperationen mit externen PostgreSQL-Receipts.

Nicht jede interne Registry ist ein öffentlicher Plugin-Endpunkt. Solver,
Discovery-Promotion, Public Evidence und externe Verteilung behalten eigene
Verträge und Gates.

## Betrieb und Integration

- [Java-Optimierungs-SDK](../regelsuche-optimization-sdk/README.md) — typisierte
  Berechnungen, Java-Semantik, unabhängige Prüfung und [aktueller Qualifikationsstand](superpowers/plans/2026-10-26-typed-cas-computation.md#current-status-2026-10-27).
- [Release-Betrieb](release-operations.md) — verpflichtender Trockenlauf,
  Versionierung, Veröffentlichung, Wiederholung und Nachkontrolle.
- [Persistenz](persistence.md) — unterstützte Betriebsmodi und Konfiguration.
- [Storage Architecture](storage-architecture.md) — In-Memory, JSON,
  PostgreSQL/Hibernate und Artefaktablage.
- [Proof Bridge](proof-bridge.md) — von einem Suchpfad zur versionierten
  Beweisobligation.
- [Proof Workbench](proof-workbench.md) — Job-Lebenszyklus und Artefakte.
- [Mathematical Algorithms](mathematical-algorithms.md) — Algorithmen,
  Registries und Backend-Grenzen.
- **REST-Referenz:** lokale Swagger UI unter
  `/static/openapi/index.html`; OpenAPI JSON unter
  `/static/openapi/openapi.json`.

## Referenz und generierte Dokumente

- [Schema-Katalog](schema-catalog.md) — gruppierter Einstieg in die
  maschinenlesbaren Verträge.
- [Capability-Status-Schema](schemas/regelsuche-capability-status-v1.schema.json) —
  verbindlicher Vertrag der generierten öffentlichen Capability-Matrix.
- [`docs/schemas/`](schemas/) — vollständiger, versionierter Schema-Bestand.
- [`docs/generated/`](generated/) — aus Evidence erzeugte Status- und
  Ergebnisdokumente; nicht manuell editieren.
- [Benchmark Report](https://carstenartur.github.io/Regelsuche/benchmark-report.md) —
  aus dem Checkout erzeugter Qualitäts- und Benchmarkbericht (nicht ins
  Repository eingecheckt; wird von `./gradlew benchmarkReport` erzeugt und als
  CI-Artefakt bereitgestellt).

