# Architektur

Regelsuche besitzt einen Java-25-Maven-Reaktor mit einem technologiearmen
mathematischen Kern, expliziten Capability-Modulen und einer dünnen
Laufzeitkomposition. Die Root- und Modul-POMs beschreiben den Java-Produktbuild
und seine Verifikation. Maven bindet auch die Browser-, Container- und
Reproduktionsprüfungen ein ([Modulstruktur](module-structure.md), [Testing](testing.md)).
Die Architektur soll drei Eigenschaften gleichzeitig
sichern:

1. mathematische Semantik bleibt unabhängig von Web, Datenbanken und CI;
2. Such-, Lern- und Evidence-Ergebnisse bleiben reproduzierbar und
   nachvollziehbar;
3. externe Systeme dürfen Claims nur innerhalb ihrer ausdrücklich gebundenen
   Rolle beeinflussen.

Die exakten Projektabhängigkeiten stehen in [Dependency-Regeln](dependency-rules.md),
die aktuelle Paketzuordnung in [Modulstruktur](module-structure.md).

## Formelsuche für Messwerte

[SDK, Kommandozeile und Workbench](search-clients.md) verwenden den gemeinsamen
Einstieg `ScientificSearch`. Das [Verzeichnis der Verfahren](research/scientific-capabilities.md)
zeigt die Aufrufpfade und die Auswahl je Profil. Der
[Vergleich mit gespeicherten Ergebnissen](research/search-architecture-20261229/README.md)
trennt die Wirkung der Profilwahl von den Ergebnissen der Nachbearbeitung.
Die [Kalibrierung des Standards](research/adaptive-refinement-20261229/README.md)
zeigt die Kosten der Verfahren und die Grenzen der automatischen Auswahl.

## Systemkontext

```mermaid
flowchart LR
    user[Nutzer / Experimentplan] --> interfaces[Web-Workbench / CLI]
    interfaces --> orchestration[Runtime- und Campaign-Orchestrierung]
    orchestration --> capabilities[Search / Learning / Discovery / Validation]
    capabilities --> core[AST / Regeln / kanonische Identität]
    capabilities --> adapters[Solver / Persistenz / externe Tools]
    orchestration --> evidence[Evidence / Reports / Reproduktion]
    adapters --> evidence
```

Die Web-Workbench und die CLI sind Eingänge in dieselben fachlichen
Komponenten. GitHub Actions ist kein Teil der fachlichen Architektur: Der
autoritative Verifikationsvertrag liegt im Checkout.

## Architekturschichten

### 1. Mathematische Grundlage

- `regelsuche-core` — AST, Parser, kanonische Ausdrucksidentität, atomare
  Transformationen, exakte Vorbereitungsspezialisten und deren Registry,
  semantische Views sowie exakte Koeffizientendomänen, Polynomringe,
  Faktorisierungsengine- und Verifier-Verträge.
- `regelsuche-egraph` — Equality-Saturation-Strukturen auf Basis des Core.
- `regelsuche-search` — Suchprobleme, Strategien, Scoring, Budgets,
  Frontier-/Transposition-Memory und die Koordinatoren für direkte, exakte und
  lokal mustergerichtete Regelvorbereitung.
- `regelsuche-validation` — Äquivalenz-, Annahmen- und Validierungsverträge.
- `regelsuche-solver-ir` — solver-neutrale Obligationen und Ergebnisse.
- `regelsuche-math-algorithms` und `regelsuche-math-jas` — klar abgegrenzte
  mathematische Algorithmen und optionale Backend-Integration.

Diese Schicht darf keine Web-, Datenbank-, Testcontainers- oder
GitHub-spezifischen Abhängigkeiten benötigen.

### 2. Fachliche Capabilities

- `regelsuche-learning` — Mining, Anti-Unification, Kandidaten- und
  Rewrite-Program-Lernen, generationengetrennte Schatteninventare sowie die
  enge Promotion exakt bewiesener assumption-free Polynom-Pattern.
- `regelsuche-discovery` — domänenneutrale Discovery-Verträge,
  Folgenportfolios, aktive Versuchsschleifen und Lifecycle-Handoffs.
- `regelsuche-experiments` — Experiment-, Benchmark- und Corpus-Primitiven.
- `regelsuche-benchmarks` — vergleichende und kandidatunabhängige
  Benchmarkausführung.
- `regelsuche-persistence` — technologiearme Persistenzports und Checkpoints.
- `regelsuche-persistence-hibernate` — relationale und Hibernate-Search-
  Adapter.
- `regelsuche-solver-portfolio` — capability-aware Auswahl und Ausführung
  mehrerer Solver-Backends.

Capabilities kommunizieren über versionierte Typen und explizite Ports. Ein
Backend darf nicht stillschweigend zusätzliche Semantik in den Kern einführen.

### 3. Orchestrierung und Auslieferung

- `regelsuche-optimization-sdk` und `regelsuche-discovery-sdk` — externe
  Java-Fassaden. Sie adaptieren öffentliche Typen und delegieren fachliche
  Verfahren an Search, Math Algorithms und Discovery.
- `regelsuche-autopilot` — begrenzte Campaign-Planung, Ausführung und
  Ressourcenbilanz.
- `regelsuche-release` — Qualification, Release-Profile, Result Cards und
  Reproduktionsartefakte.
- `regelsuche-cli` — wiederverwendbare CLI-Optionen und Command-Primitiven.
- `app` — Runtime-Wiring, Web-Workbench, konkrete CLI, HTTP, Adapterauswahl und
  End-to-End-Komposition.

`app` ist die äußere Hülle. Neue fachliche Logik soll nur dort verbleiben, wenn
sie tatsächlich Laufzeitkomposition oder Infrastruktur ist.

## Grenzen innerhalb der Anwendung

Die Paketprüfung löst Verweise auf tatsächlich in `app` deklarierte Klassen
auf. Das ist bei den vorhandenen geteilten Java-Paketnamen entscheidend:
`de.regelsuche.mining.RuleCandidate` gehört zum Lernmodul, während
`RuleDiscoveryService` die Anwendung mit ihrem Graphspeicher verbindet.
Ein Import aus demselben Paketnamen beweist deshalb noch keine Rückkante auf
die Anwendung. Die Prüfung lässt javac die tatsächlichen Symbole auflösen und
ordnet ihre deklarierenden Klassen den Anwendungsquellen zu. Das erfasst
vollqualifizierte Verwendungen, verschachtelte Typen und statische Member.
Wildcard-Imports erzeugen erst dann eine Kante, wenn ein aufgelöstes Symbol
zu einer Anwendungsklasse gehört. Unbenutzte Typen im selben Paket,
gleichnamige lokale Variablen und Kommentare erzeugen keine Kante.

Im Ausgangsstand `4faea4f290` bildeten `api`, `api.searchgraph`, `explain`,
`export`, `export.layout`, `graph`, `inventory`, `learning`, `mining` und
`provenance` eine gemeinsame zyklische Komponente. Die folgenden
Verantwortlichkeiten trennen ihre Gegenrichtungen:

| Frühere Gegenrichtungen und konkrete Verbraucher | Aktueller Eigentümer |
| --- | --- |
| Die Query-Dienste in `api` brauchten Exporter und Graphspeicher; die Exporter verwendeten API-Ergebniswerte. | `application.query` besitzt `ExportQueryService`, `RuleInventoryQueryService` und `TransformationQueryService`. Die Ergebnis-DTOs bleiben in `api`. |
| `PathReplayDto`, Suchgraph-DTOs und `ExplanationService` brauchten mathematische Darstellung aus `export`; Exporter brauchten dieselben DTOs. `export.layout` griff seinerseits auf Renderer und `MathPresentation` zurück. | `presentation` besitzt Renderer, Layoutwerte, Ausdrucksdifferenzen und Literaturdarstellung gemeinsam. DTOs, Erklärung und Export verwenden diese HTTP-unabhängige Darstellung. |
| `RuleInventoryRepository` und API-Bundle-DTOs verwendeten den Exportcontainer aus dem Exporter-Paket. | `export.model.ExportBundle` ist der unveränderliche Transportwert. Seine Bestandteile bleiben die bestehenden Discovery-, Kandidaten- und Regelwerte. |
| `GraphEdge` verwendete `mining.MacroMoveExpansion`; `RuleDiscoveryService` verwendete den Graphspeicher. | `graph.replay` besitzt `MacroMoveExpansion` und `MacroMoveStatistics`. Mining und Graphpersistenz teilen dieselben Replaywerte. |
| `Neo4jSearchGraphRepository` im Suchgraphpaket verwendete den Provenienzassembler; dieser brauchte wiederum die Suchgraphwerte. | `persistence.neo4j` besitzt den konkreten Neo4j-Adapter. Der Port `SearchGraphRepository` und seine Werte kennen diesen Adapter nicht. |
| Der Regelradar verwendete Body-Parser aus `web`, während die Workbench den Radar aufrief. | `http` besitzt `BoundedRequestBody` und `StreamingJsonRequestBody`. Radar und Workbench verwenden dieselben Größen- und JSON-Grenzen. |
| `MoveCandidateTransformationEngine` und `MoveRealizer` verwendeten `moves.enumerate`; die Enumeratoren importierten gemeinsame Werte aus `moves`. | `moves.model` besitzt `MoveParameter`, `MoveParameterKind`, `MoveOrdinal`, `RewriteMoveKind` und `RewriteMove`. Enumeration, Realisierung, Suche und Berichte verwenden dieselben unveränderten Werte. |

Diese Verschiebungen ändern Java-Importpfade innerhalb der Anwendung. Die
HTTP-Felder, Statuscodes, Exportformate, gespeicherten Graph- und Replaywerte
sowie ServiceLoader-Namen bleiben bestehen. Die veröffentlichten Artefakte
und historischen Versuchsdaten werden dadurch nicht umgeschrieben.

`RuntimeCodeIdentity` bindet die vollständigen ausgelieferten Klassenbytes.
Der umgebaute Produktstand erhält deshalb einen neuen
Implementierungsfingerprint. Ein früheres Safe-Runtime-Artefakt behält
seinen eingefrorenen Binärstand als Replay-Autorität; ein Replay gegen einen
anderen Build darf weiterhin ausdrücklich an der Identitätsprüfung scheitern.
Die Paketverschiebung ersetzt diese Prüfung nicht durch eine Alias- oder
Kompatibilitätsbehauptung.

`ApplicationPackageBoundariesTest` prüft alle tatsächlich in `app` deklarierten
Pakete auf Zyklen. Es gibt keine Paket-Positivliste: Auch neue, nur mittelbar
erreichbare oder vollständig getrennte Paketgruppen unterliegen derselben
Prüfung. Die Maven-Modulrichtung und das SDK-Verbot in inneren Modulen bleiben
eigene Architekturprüfungen.

### Workbench als Komposition und HTTP-Adapter

`WebWorkbenchServer` verbindet Dienste und Routen und besitzt deren
Lebenszyklus. `WorkbenchHttpTransport` übernimmt Listener, TLS,
Authentifizierung und die gemeinsame OpenAPI-Prüfung vor jeder Route. Das
betrifft auch falsche HTTP-Methoden, unbekannte Unterpfade, ungültiges JSON
und zu große Request-Bodies. Statische Ressourcen haben einen eigenen
Adapter. Die HTTP-Status- und Medienverträge bleiben an dieser Grenze.

| Anwendungsfall | HTTP-Adapter | Bestehende oder gemeinsame Ausführung |
| --- | --- | --- |
| Ausdruckssuche und Kandidatenbildung | `SearchRoutes` | `SearchApplicationService` besitzt Suchläufe und deren Worker-Freigabe; sichere Ausführung und Replay verwenden weiterhin `SafeRuntimeAdapter`. |
| Pfade, Graphen und Replay | `GraphRoutes` | `WorkbenchGraphQueries` berechnet die Sichten und bindet Makroexpansionen weiterhin an Pfad, Schritt und eindeutige Kante. |
| Export und Berichte | `ExportRoutes` | `WorkbenchExportService` erstellt Berichte und ZIP-Inhalt aus denselben Graph- und Inventarwerten. |
| Erklärung und Regelinspektion | `InspectionRoutes` | Die bestehenden Explanation-, MoveAnalysis- und RuleInspection-Dienste bleiben die fachlichen Implementierungen. |
| Didaktik | `DidacticRoutes` | Validator, Hint-, Analytics- und Exportdienste verwenden denselben Event Store wie zuvor. |
| Beweise und Jobs | `ProofRoutes` | `ProofBridgeService` und `ProofWorkbenchService` behalten Ausführung, Status und Abbruch der asynchronen Jobs. |
| Gespeicherte Discovery-Läufe | `RetainedDiscoveryRoutes` | Die bestehenden Run-, Evidence-, Literatur- und NativeSearch-Dienste behalten Speicherung und asynchronen Betrieb. |
| Domänenregistrierungen | `DiscoveryDomainRoutes` | `DomainDiscoveryApplicationService` wählt ausschließlich vom Host freigegebene Provider aus und delegiert an die Discovery-Fassade. |
| Weitere Sichten | `InventoryRoutes`, `PluginRoutes`, `MemoryRoutes`, `DemoRoutes`, `BenchmarkRoutes`, `MathematicalWorkbenchRoutes` | Kleine Adapter für Inventar, Plugin-Katalog, Suchgedächtnis, Demos, Benchmarks und bestehende mathematische Fähigkeiten. |

Die Beendigung des Servers schließt weiterhin NativeSearch und den Radar.
Ein Suchaufruf gibt seine eigenen Worker im `finally`-Block frei. Die
historische Demo teilt ihren Replayhinweis über einen eigenen atomar
publizierten Zustand; eine andere Route erzeugt diesen Hinweis nicht neu.

### Erweiterungseinstiege und getrennte Autorität

Installierte generische Erweiterungen und ausdrücklich freigegebene
`DiscoveryDomainProvider` münden bereits in denselben fachlichen Einstieg:
`RegelsucheDiscovery.forRegistration(...).campaign(...).run()`.
`DomainDiscoveryApplicationService` besitzt die Host-Auswahl für die
Workbench; `InstalledDiscoveryCommand` verwendet weiterhin `DiscoveryCli`
mit dem aus dem zugelassenen Extension-Katalog gebildeten Domain-Katalog.
Die jeweiligen Seed-IDs, Herkunftsangaben, CLI-Exitcodes und
Installationsnachweise bleiben sichtbar. Die Workbench aktiviert keinen
Provider anhand eines Klassennamens aus einem HTTP-Request.

Der ältere `PluginRuntime` hat einen anderen Vertrag: Rewrite-Regeln,
AST-Visitorzustand, Profile, Deaktivierung und Replay der aktiven Regeln.
Er ist weiterhin der Besitzer dieses Ablaufs, einschließlich der
CLI-/HTTP-Anbindung über `SafeRuntimeAdapter`. Der generische
`ExtensionRuntime` aktiviert dagegen typisierte Beiträge aus einer
zugelassenen Installation. Eine generische Registrierung erteilt keine
Rewrite- oder Replay-Autorität. Eine Zusammenlegung dieser beiden SPIs
würde diese Unterschiede verlieren; es gibt dafür keinen zweiten
mathematischen Discovery-Solver, der konsolidiert werden müsste.

Bei verlagerten Komplexitäts-Hotspots bindet `methodRelocations` in der
Qualitätspolitik die neue, exakte Quell-/Methodenidentität an ihren
ursprünglichen Messwert. Die Limits und historischen Baseline-Zeilen bleiben
unverändert. Doppelte Zuordnungen oder eine gleichzeitige Beanspruchung
desselben Budgets durch alten und neuen Code sind Fehler. Ein eigener Test
prüft, dass Zielklasse und Methodensignatur im Checkout tatsächlich bestehen.

## Wiederverwendung unterhalb der SDKs

Die [SDK-Integrationsprüfung vom 12. Dezember 2026](discovery/sdk-integration-review-20261212.md)
ordnet die numerischen Konfigurationen, Ergebnisobjekte und Budgetgrenzen ein.
Sie dokumentiert den gemeinsamen Anschluss von Provider-Portfolios an aktive
Messplanung und Streaming sowie die bewusst getrennten Verträge für Suchformeln
und native Prädiktoren.

Ein mathematisches Verfahren besitzt eine gemeinsame Implementierung in
`regelsuche-math-algorithms`. Entscheidungen über mehrere Modelle und der
Ablauf bezahlter Beobachtungen gehören nach `regelsuche-discovery`. Die
öffentlichen SDK-Typen bleiben kompatible Adapter dieser Implementierungen;
innere Aufrufer benötigen kein SDK-Artefakt.

| Fähigkeit | Fachlicher Eigentümer | Interner Aufruf |
| --- | --- | --- |
| Feste Potenzen, unabhängiger Kettenprüfer, Inversenwiederverwendung und Ausführungsplan | Math Algorithms, Paket `power` | `SharedPowerEvaluation.evaluateWithFixedPowers` verwendet geprüfte Pläne innerhalb der vorhandenen modularen Auswertung. |
| Folgenportfolio, vollständige Prognose und Bindung des Exports an das gewählte Modell | Discovery, `scientific.SequenceDiscovery` | `SequenceMeasurementWorkflow` verbindet Portfolio und Messplanung; `LinearRecurrenceSequenceDomain.planMeasurement` übergibt ausschließlich beobachtete Werte. |
| Exakte Prognosepartitionen, Minimax-Abfrage und parameterabhängige Referenzrekurrenzen | Math Algorithms, Paket `sequence` | Discovery übergibt neutrale Kandidaten. Der SDK-Adapter bindet DLMF-Quellenmetadaten an diese Verträge. |
| Versuchsauswahl und erneute Anpassung nach einem Kauf | Discovery, `scientific.ActiveEquationExperiments`; mathematische Auswahl und Rauschschätzung in Math Algorithms | `domains experiment` führt eine kostenbegrenzte Reihe aus bereitgestellten Beobachtungen aus. |

Die Potenz- und Folgenanbindungen sind explizite Aufrufe. Sie aktivieren keine
neue globale Suchstrategie und machen empirische Prognosen nicht zu Beweisen.
Der Mathematikbereich darf weiterhin Search verwenden; Search erhält deshalb
keine Rückabhängigkeit auf Math Algorithms oder ein SDK. Die Maven-Prüfung
`MathematicalCapabilitiesArchitectureTest` kontrolliert Projektkanten,
transitive SDK-Abhängigkeiten und SDK-Imports in inneren Produktionsquellen.
Verträge und Reproduktionsbefehle stehen unter
[Gemeinsame mathematische Fähigkeiten](shared-mathematical-capabilities.md).

## Suche, Lernen und geprüfte Rechenpläne

Die Aufrufer wählen den Einstieg anhand der Aufgabe. Bei der Ausdruckssuche
ist ein ganzer Ausdruck der Zustand des Suchgraphen. Bei einem Rechenplan
ist der Zustand die Information, die seine Ausführung zwischen zwei
Schritten behalten muss. Bei einem Lernlauf entsteht aus geprüften
Ergebnissen Wissen für spätere Aufrufe.

| Aufgabe | Einstieg | Zusammenspiel |
| --- | --- | --- |
| Einen Ausdruck umformen | `regelsuche-core` und `regelsuche-search` | Der Kern liefert den Ausdrucksbaum, Regeln und Bindungen. Das Suchprofil bestimmt anwendbare Schritte, Kosten und Grenzen. Der aufgezeichnete Pfad kann mit seinen Annahmen wiederholt und geprüft werden. [Suchausführung und Replay](recorded-search-execution.md) |
| Kandidaten entdecken | `RuleDiscoveryService` für Ausdrücke, `RegelsucheDiscovery` und `DomainDiscoveryRunner` für registrierte Domänen | CLI und Workbench wählen den jeweiligen Einstieg. Die Prüfung und Freigabe von Kandidaten folgt den Verträgen des gewählten Aufrufs. [Discovery-Domänen](generic-discovery-domains.md) |
| Gemeinsame bilineare Produkte berechnen | `BilinearProgramSdk` mit dem Quelltensor und optionalen Betragsbreiten | Der mathematische Kern prüft die Koeffizienten und vergleicht ausführbare ganzzahlige Pläne mit der direkten Rechnung. Der Verbraucher kann einen Plan für weniger geschätzte Wortarbeit oder mit zusätzlicher Allokationsgrenze wählen. [Suche, Ausführung und Messung](research/bilinear-program-search.md) |
| Eine geordnete Summe oder ein Fenster berechnen | `OrderedReductionSearch` in `regelsuche-math-algorithms` | Der Aufrufer übergibt den typisierten Term und die Zeilenbedingungen. Die Suche leitet einen Plan mit Teilzuständen her und prüft dessen Beiträge und Indexgrenzen. Die Workbench ruft Summen- und Fensterpläne auf. `OrderedReductionSdk` bietet zusätzlich Punktänderungen und Paarzustandswissen an. [Blockzustände und Punktänderungen](research/ordered-block-reductions.md) |
| Eine Rekurrenz untersuchen | `RecurrenceInvariantSynthesis` und `RecurrenceObservationKrylov` in `regelsuche-math-algorithms` | Die Invariantensynthese sucht Gesetze für den gegebenen Übergang. Der Krylov-Aufruf nimmt eine vorgegebene polynomiale Beobachtung und leitet für einen festen Übergang eine skalare Rekurrenz für Indexabfragen ab. Beide haben einen eigenen exakten Prüfschritt. [Synthese](research/coupled-recurrence-synthesis.md) · [Krylov-Plan](research/recurrence-observation-krylov.md) |
| Eine ganzzahlige Schleifenrekurrenz ausführen | `LinearIterationOptimizer` über das Java-SDK | Der eigenständige Java-Consumer nutzt Synthese, Nachprüfung und Ausführung mit exakter Ganzzahlrechnung oder Java-Überlauf. PR #1269 verlegt die fachliche Implementierung nach `regelsuche-math-algorithms`. [SDK-Verträge für Iterationen](../regelsuche-optimization-sdk/FINITE_SERIES.md) · [PR #1269](https://github.com/carstenartur/Regelsuche/pull/1269) |
| Geprüfte Lösungen wiederverwenden | `CumulativeTaskKnowledge` in `regelsuche-learning` | Bei einer Rekurrenzanfrage kann der Lernbestand ein geeignetes, bereits bewiesenes Gesetz auswählen und auf den neuen Übergang übertragen. Ein ausdrücklicher Lernbatch und separate Validierungsaufgaben entscheiden über neue Wissensgenerationen. Beim Laden werden Nachweise erneut geprüft. [Wissensgenerationen](research/cumulative-task-knowledge.md) · [Rekurrenztransfer](research/recurrence-proof-selection.md) |
| Einen endlichen Zähler fortschreiben | `CounterStateSynthesis` in `regelsuche-search` | Aus Beobachtung und erlaubten Änderungen entsteht eine Übergangstabelle. Ein Prüfer vergleicht alle erlaubten Änderungen innerhalb der angegebenen Grenze. [Zählerzustand](derived-incremental-counter-states.md) |

Beim Rekurrenztransfer bleibt der mathematische Solver im Algorithmenmodul.
Das Lernmodul übernimmt Katalog, Auswahl, Zuordnung, Akzeptanzprüfung und
erneutes Laden. Kann es einen Beweis übertragen, berechnet es den Anfangswert
für die neue Anfrage. Bei Bedarf ruft es den direkten Solver mit dem
verbleibenden Budget auf. Damit kann derselbe Solver als Vergleich und als
Fallback dienen.

```mermaid
flowchart TD
    request["Rekurrenzanfrage"] --> lookup["Geprüftes Gesetz im Katalog suchen"]
    lookup -->|geeignetes Gesetz| transfer["Gesetz und Anfangswert prüfen"]
    lookup -->|Suche mit Restbudget| direct["Gesetz direkt herleiten und prüfen"]
    transfer --> result["Geprüftes Ergebnis"]
    direct --> result
```

Der Krylov-Plan ist im Quellstand über die Java-API des Algorithmenmoduls
ausführbar und durch gezielte Tests belegt. Die Zusagen zur Kompatibilität
der veröffentlichten Java-Pakete stehen in der [SDK-API-Policy](java-sdk-api-policy.md).
Die automatisiert überprüften Links zu Implementierung, Tests und früheren
Vergleichen stehen im [Strategien-Index](research/strategies.md).

In PR #1269 erhalten Anwendungen einen direkten Java-Einstieg für
ganzzahlige Schleifenrekurrenzen im Algorithmenmodul. Das SDK delegiert
Suche, Verifikation und Ausführung an dieselbe Implementierung. Sandbox
verwendet die SDK-Aufrufe von seiner ULR-Anbindung aus. Die Tests zum
PR prüfen diese Aufrufe mit dem neu gebauten SDK.

## Fachliches Ausführungsmodell

```mermaid
flowchart TD
    expression[Ausdruck und Annahmen] --> canonical[Parse und kanonische Identität]
    canonical --> inventory[Regelprofil und content-addressed Inventar]
    inventory --> enumerate[Anwendbare Regeln und vorbereitbare Principals]
    enumerate --> search[Suchstrategie und Budget]
    search --> path[Retained Pfad / Kandidat / Nullresultat]
    path --> validation[Validation und Counterexample Search]
    validation --> proof[Proof-Obligation und Solver-Ergebnis]
    proof --> lifecycle[Qualification / Handoff / Report]
    lifecycle --> manifest[Kanonisches Manifest und Reproduktion]
```

### AST und Suchgraph

Ein vollständiger Ausdruck ist ein Zustand im globalen Suchgraphen. Innerhalb
dieses Zustands besitzt der Ausdruck einen AST. Eine konkrete Suchkante besteht
aus:

- einer AST-Position;
- einer ausführbaren Regel und ihrer Herkunft;
- den gebundenen Platzhaltern;
- den emittierten Annahmen oder Nebenbedingungen;
- dem erzeugten vollständigen Folgeausdruck;
- Kosten-, Work- und Trace-Metadaten.

Der [AST-Regelradar](ast-rule-radar.md) macht genau diese lokale
Position-zu-Kante-Beziehung sichtbar. AST und Suchgraph sind unterschiedliche
Strukturen und dürfen nicht vermischt werden.

## Vorbereitung fast passender Regeln

Die sichere Vorbereitung besitzt eine explizite Trust-Reihenfolge:

```mermaid
flowchart TD
    source[Ausdruck + Annahmen] --> direct[Konkreter Executor direkt]
    direct -->|Treffer| directGuard[Typisierte Guards]
    direct -->|kein Treffer| exact{Nativer Exact-Spezialist registriert?}
    exact -->|ja, unguarded native principal| specialist[Spezialist + eigenes Certificate]
    exact -->|nein| local[Bounded pattern-targeted local bridge]
    specialist --> replay[Konkreter Principal-Replay]
    local --> replay
    replay --> verify[Unabhängige Verifikation]
    directGuard --> outcome[Retained Outcome]
    verify --> outcome
```

Wesentliche Grenzen:

- Der konkrete Executor wird vor der Applicability-Schemaanalyse versucht.
- `RewriteApplicabilitySchema` beschreibt Anwendbarkeit und Guards, erzeugt aber
  keinen Ergebnis-AST.
- `SafePreparationEngineRegistry` bindet die vorhandenen exakten Spezialsolver
  an Reihenfolge, Implementierung und native Principal-ID.
- Ein nur ähnlich aussehendes Pattern erbt keinen fremden Solververtrag.
- Der allgemeine lokale Fallback arbeitet unter einem eingefrorenen,
  äquivalenzbewahrenden Vorbereitungsinventar.
- Technische Fehler werden retained und nicht als Nichtanwendbarkeit getarnt.
- Historische Evidence behält ihre damaligen Engine- und Inventaridentitäten.

Der `UnifiedRulePreparationCoordinator` ist implementiert und charakterisiert,
aber noch nicht als allgemeines Workbench-/CLI-Defaultprofil ausgewählt.
Details stehen unter
[Sicherer Regelvorbereitungskoordinator](safe-rule-preparation-coordinator.md).

## Trust-Grenze für gelernte Regeln

Gelernte Kandidaten durchlaufen zwei unterschiedliche Ausführungsklassen:

```mermaid
flowchart LR
    genome[EvolutionGenome] --> preflight[Preflight]
    preflight --> raw[CompiledGenomeRule: ausführbar, untrusted]
    preflight --> exact[Exakter Polynom-Identitätsnachweis]
    exact --> receipt[PromotionReceipt + Evidence-Root-Bindung]
    receipt --> promoted[Neue PatternRewriteRule + ApplicabilitySchema]
    promoted --> preparation[Allgemeine lokale Vorbereitung]
```

Rohe `CompiledGenomeRule`s deklarieren bewusst keine Äquivalenzerhaltung. Der
erste Promotionsadapter akzeptiert nur assumption-free Identitäten in einem
begrenzten exakten Polynomfragment. Er bindet Evidence-Root-Hashes, lädt oder
verifiziert deren Artefakte in v1 aber nicht selbst. Der übergeordnete
Qualification-/Release-Lifecycle bleibt daher zwingend.

Die Implementierung eines Mechanismus ändert den öffentlichen Capability-Claim
nicht: `PROMOTION` bleibt bis zu einer realen qualifizierten Promotion
`NOT_EVALUATED`. Gelernte `RewriteProgram`s benötigen eine eigene
programmbasierte Applicability-/Replay-Grenze.

Details:
[Promotion gelernter Pattern-Regeln](learned-pattern-rule-promotion.md).

## Generationengetrennte Schatteninventare

Regelbildung und Regelverwendung sind im experimentellen Lernpfad nicht dieselbe
Operation. Jede Generation arbeitet gegen eine eingefrorene Inventarrevision:

```mermaid
flowchart LR
    i0[Inventar I_n eingefroren] --> search[Targetfreie Suchläufe]
    search --> freeze[Kandidatenmenge einfrieren]
    freeze --> qualify[Validation / Counterexamples / Holdouts / Leakage / Exact Proof]
    qualify --> accepted[Akzeptierte Regeln]
    accepted --> i1[Neues Schatteninventar I_n+1]
```

Architekturregeln:

- Eine in Generation `n` gebildete Regel darf frühestens in Generation `n+1`
  ausgeführt werden.
- Inventar, Aufgaben, Budgets, Regelquellen und Berichtsrevision sind vor jeder
  Generation eingefroren und content-addressed.
- Akzeptierte und verworfene Kandidaten bleiben einschließlich terminaler Gründe
  und Work Accounting erhalten.
- Ein positives kumulatives Ergebnis muss die tatsächlich verwendete
  Regelgeneration im Replay nachweisen; bloße Inventaranwesenheit genügt nicht.
- Die Kampagne verändert ausschließlich ein experimentelles Schatteninventar.
  Produktionsinventar und Capability-Status werden nicht implizit mutiert.

Damit verhindert die Architektur same-generation feedback und eine
nachträgliche Vermischung von Such- und Qualifikationswissen. Der Mechanismus
ist in [Generational Rule Mining](generational-rule-mining.md) dokumentiert.

## Endliche kombinatorische Zertifikate

`regelsuche-math-algorithms` besitzt die Suche und Prüfung für endliche
bipartite Matchings sowie aktivierte Kongruenzüberdeckungen. Eine Matching-Urkunde
bindet den vollständigen Eingabegraphen, ein Matching und einen Hall-Zeugen;
die unabhängige Prüfung leitet dessen Nachbarschaft und eine Knotenüberdeckung ab.
Bei Kongruenzen gibt es neben der exakten Vereinigung einen getrennten Modus
für Bonferroni-Zählgrenzen aus vollständigen Schnittschichten.

Das Optimierungs-SDK vermittelt Eingaben, Budget und Abbruchsignal. Die Anwendung
begründet Herkunft und Vollständigkeit ihres Graphen oder ihrer Sperrregeln.
Insbesondere enthält der CORE keine kanonischen Greedy-Aktivierungsdaten und
keine Annahme über eine unendliche Primzahlfamilie. Verträge und reproduzierbare
Vergleiche stehen bei [Hall-Zertifikaten](research/bipartite-matching.md) und
[Kongruenzüberdeckungen](research/congruence-coverage.md).

## Repräsentationsbrücken

Nicht jede mathematische Verbesserung ist ein skalares AST-Rewrite. Exakte
Gleichungssysteme besitzen einen eigenen Objektpfad:

```text
skalare affine Gleichungen
  -> A*x=b
  -> unabhängige Blöcke
  -> RREF
  -> eindeutige, parametrisierte oder inkonsistente Lösung
```

Mit expliziten Modellrollen können symbolische Systeme außerdem als
Eigenproblem erkannt werden. Diese Brücken behalten Relationstyp,
Objektidentität, Variablenrollen und Round-trip-Evidence. Sie werden nicht in
einen einzelnen Ausdrucksstring abgeflacht.

Der typisierte Einstieg `UnifiedRulePreparationCoordinator.prepareRepresentation`
verwendet den gemeinsamen Core-Koordinator `RepresentationPreparation` für
Formation und konkreten Principal-Replay. Relationstypen und Nachweise bleiben
getrennt erhalten. Die [Matrix- und Operatorvorbereitung](matrix-operator-preparation.md)
nutzt denselben Ablauf für begrenzte Quell- und Katalogvorschläge; die Workbench
zeigt und reproduziert deren vollständige Evidenz. Weitere Vorbereitungsfamilien
bleiben außerhalb der festgelegten öffentlichen Produktqualifikation.

CLI und Workbench konsumieren inzwischen denselben
[`SafeRuntimeAdapter`](shared-safe-runtime.md). `DIRECT_V1` verwendet die
eingefrorene V3-Direktautorität; `SAFE_PREPARATION_V4` ergänzt die explizite
V4-Autorität für verschachtelte Vorbereitung mit lokal gebundenen Guards.
Beide exportieren das vollständige sichtbare Inventar, dieselben angeforderten
Annahmen und Budgets, primitive/theoretische Ausführung und gelernte Receipts.
Typisierte Kandidaten behalten ihre Relation und konkrete nachgelagerte Prüfung.

Die additive [öffentliche Produktqualifikation](safe-runtime-product-qualification.md)
steuert die tatsächlich installierte CLI und `/api/search` mit 14 vorab
festgelegten Quellfällen. Ein unabhängiger Verifier rekonstruiert die Entscheidung
und führt jeden Export erneut durch beide Produktpfade aus. Zwei saubere
Checkout-Builds und ein gepinnter Offline-Container müssen die vollständigen
kanonischen Bytes einschließlich Klassenidentität reproduzieren. Das frühere
V2-Experiment bleibt eine eigene historische Autorität. Der begrenzte grüne
DIRECT-/V4-Vergleich begründet weiterhin ein opt-in Profil.

## Domänenbewusste Polynomdarstellung und Faktorisierung

Eine semantische View ist weder bloße Formatierung noch automatisch ein Beweis.
Die Polynomarchitektur trennt deshalb Syntaxinterpretation, mathematische
Identität, algorithmische Vorschläge und autorisierte Evidence:

```mermaid
flowchart LR
    source[ExactParsedTerm] --> view[PolynomialSemanticView]
    view --> ring[CoefficientDomain + PolynomialRing]
    ring --> polynomial[Canonical SparsePolynomial]
    polynomial --> request[FactorizationRequest]
    request --> engine[FactorizationEngine: untrusted proposals]
    engine --> verifier[FactorizationVerifier]
    verifier --> evidence[Verified candidates + report evidence]
    evidence --> adapter[Search / Discovery adapter]
```

Der mathematische Kern enthält:

- `CoefficientDomain<C>` und getrennte algebraische Fähigkeiten wie
  `ExactField<C>` und `GcdDomain<C>`;
- einen `PolynomialRing<C>` mit geordneten Variablen und ausdrücklich gewählter
  Monomordnung;
- ein unveränderliches, kanonisches `SparsePolynomial<C>`;
- typisierte Faktorisierungsanforderungen mit einem nicht zurücksetzbaren
  Gesamtbudget;
- eine backendneutrale Engine-Schnittstelle;
- einen unabhängigen Verifier als einzige Quelle vertrauenswürdiger
  Faktorisierungsevidence.

Im aktuellen Entwicklungsstand trägt `NumberExpr.value()` einen normalisierten
`ExactRational`; Ganzzahl- und Dezimalliterale werden ohne `double`-Umweg gelesen.
`parseExactTerm` liefert zusätzlich Quellbereiche und Literalzertifikate;
`PolynomialSemanticView` bindet diese an die konkreten Vorkommen. Ein `double`-
Konstruktor gehört nicht mehr zum numerischen AST. Auch die tatsächlich
veröffentlichten Core-Binärdateien des SDK 0.5.2 tragen bereits diesen rationalen
Werttyp; für eine konkrete Integration bleiben die Javadocs ihrer Version maßgeblich.
Konkrete AST-Vorkommen und Anzeigezeichenfolgen verbleiben im View; die Engine
arbeitet auf dem mathematischen Polynom. Details: [Exakte Zahlen im AST](exact-numeric-ast.md).

Eine `FactorizationEngine` darf Kandidaten vorschlagen und eigene Backend-Claims
retained ausgeben. Diese Daten sind ausdrücklich untrusted. Erst
`FactorizationVerifier` prüft mindestens:

- Engine- und Koeffizientendomänenidentität;
- Request-, Kandidaten- und Work-Budgets;
- Ringgleichheit aller Faktoren und des Restes;
- exakte Rückmultiplikation von Einheit, Faktoren, Multiplizitäten und Rest;
- die Trennung von Backend-Claim und unabhängig autorisierter Claim-Stärke.

Das stage-getrennte Work Ledger besitzt eine tatsächlich kanonische
Schlüsselreihenfolge. Hashmaterial darf nicht von der nicht spezifizierten
Iterationsreihenfolge einer unveränderlichen Java-Map abhängen.

Die erste integrierte Engine ist
`BinaryQuarticFactorizationEngine`. Sie löst begrenzt und exakt die
quadratisch-mal-quadratisch-Zerlegung binärer homogener Quartiken. Der
`PolynomialDecompositionSynthesisOperator` ist nur noch ein Adapter vom
Ausdruckspfad zur Engine-/Verifier-Grenze und zurück zur Suchkante. Seine
historische Bezeichnung definiert weder das Polynommodell noch die allgemeine
Faktorisierungs-API.

Wesentliche Grenzen:

- Ein Engine-Miss ist kein Irreduzibilitätsbeweis.
- Ein Backend-Claim ist keine unabhängig zertifizierte Vollständigkeit.
- Die aktuelle Quartikengine belegt eine exakte Zerlegung, nicht die
  Irreduzibilität jedes ausgegebenen Faktors.
- Die allgemeine begrenzte `NativeUnivariateFactorizationEngine` für `Z[x]` und
  `Q[x]`, Primkörperfaktorisierung, Hensel-Lifting, Zassenhaus-Rekombination und
  rationale Reassemblierung sind inzwischen implementiert. Produktgleichheit,
  Originaldomänen-Irreduzibilität und Vollständigkeit bleiben getrennte Claims;
  nur ein erfolgreicher unabhängiger Nachweis autorisiert die stärkere Aussage.
- Gröbner-Basen für kleine rationale Ideale werden bereits durch
  `GroebnerBasisEngine` berechnet. Größere multivariate Verfahren sowie
  F4/F5 und LLL-/van-Hoeij-Rekombination sind dadurch nicht abgedeckt.
  [Mathematische Algorithmen](mathematical-algorithms.md) und
  [Faktorisierungsvertrag](domain-aware-polynomial-factorization.md) beschreiben
  Budgets, unterstützte Fragmente und unabhängige Zertifikate.
- Die früheren verschachtelten Quartiktypen werden nicht als parallele
  Kompatibilitäts-API weitergeführt.

Details stehen in
[Domänenbewusste Polynomfaktorisierung](domain-aware-polynomial-factorization.md),
[Semantische Polynomansicht und quartische Zerlegungsengine](polynomial-decomposition-synthesis.md)
und im
[ADR zum domänenbewussten Polynomkern](adr/domain-aware-polynomial-factorization.md).

## Regel- und Erweiterungsmodell

Regeln werden nach Herkunft und Vertrauensgrenze unterschieden:

1. **Kernel-Regeln** — minimaler, stabiler Kern;
2. **First-Party-Packs** — kuratierte Fähigkeiten mit eigener Aktivierung;
3. **Regeldateien und deklarative Makros** — lokale, prüfbare Erweiterungen;
4. **Java-Plugins** — externe ausführbare Erweiterungen;
5. **gelernte Kandidaten und Makros** — zunächst quarantänisiert; ein enger
   exakt bewiesener Patternpfad kann eine neue promoted Regelidentität erzeugen,
   die allgemeine Promotion bleibt aber separat zu qualifizieren.

Ein content-addressed Regelinventar bindet das tatsächlich aktive Profil. Damit
lassen sich Ablationen durchführen, ohne Ergebnisse nachträglich durch ein
verändertes Inventar umzudeuten. Semantische Syntheseoperatoren besitzen eine
eigene Theorie- und Budgetidentität und werden nicht als unmarkierte Kernelregel
in das Inventar hineingerechnet. Details:
[Regel-Tiers und Ablation](rule-tiers.md) und
[Erweiterungssystem](extension-system.md).

## Evidence-Architektur

Regelsuche behandelt Evidence als eigenständige Architekturkomponente. Ein
fachliches Ergebnis besteht nicht nur aus einem Endausdruck, sondern aus einer
prüfbaren Kette:

```text
Konfiguration
  → Eingaben und Inventar
  → ausgeführte Arbeit
  → Beobachtungen und Lineage
  → Validierungs-/Proof-Ergebnisse
  → Claim-Entscheidung
  → Manifest und Reproduktionsreceipt
```

### Kanonische und diagnostische Daten

- **Kanonisch:** mathematische Inputs, Konfigurationen, Regelidentitäten,
  Ergebnisse, Work Accounting, Statusvokabular und Hashbindungen.
- **Diagnostisch:** Wandzeit, Hardwaredetails, Logs, Traces und nicht stabile
  Laufzeittelemetrie.

Diagnostische Performance darf Optimierungen begründen, aber keine
mathematische Arbeitsbilanz oder Claim-Schwelle ersetzen.

### Fail-closed Semantik

Fehlende, widersprüchliche oder nicht gebundene Evidence führt zu einem
expliziten Blocker. Ein Schema-valides JSON-Dokument ist noch kein erfolgreicher
wissenschaftlicher Nachweis; unabhängige Verifier prüfen Beziehungen,
Vollständigkeit und Hashes.

## Trust- und Informationsgrenzen

| Grenze | Regel |
| --- | --- |
| Direct vs. Preparation | Direkter konkreter Executor wird vor jedem schema-gesteuerten Vorbereitungsversuch ausgeführt |
| Exact-Spezialist vs. fremde Regel | Nur die registrierte native Principal-ID erhält den jeweiligen Solververtrag |
| Rohe Lernregel vs. Promotion | Ausführbarkeit oder Fitness autorisiert keine Äquivalenz; Promotion erzeugt eine neue Identität nach eigenem Nachweis |
| Generation `n` vs. `n+1` | Neu gebildete Regeln werden erst nach vollständigem Generationsabschluss im nächsten eingefrorenen Schatteninventar aktiv |
| Semantische View vs. mathematischer Claim | Repräsentationserkennung autorisiert nur einen gebundenen mathematischen Request; Ergebnis und Relation werden separat verifiziert |
| Faktorisierungsengine vs. Verifier | Engine-Proposals und Backend-Claims sind untrusted; nur der unabhängige Verifier autorisiert eine Faktorisierungskante |
| Search vs. Validation | Validatoren beurteilen Outputs; sie erzeugen nicht den zu bewertenden Kandidaten |
| TRAIN vs. VALIDATION | VALIDATION darf Konfigurationen auswählen, aber keine TRAIN-Fitness erzeugen |
| VALIDATION vs. FINAL TEST | FINAL TEST wird erst nach eingefrorener Auswahl genau einmal geöffnet |
| Discovery vs. externe Novelty | Literatur- und Expertenwissen darf nicht rückwirkend Candidate Formation beeinflussen |
| Solver vs. Proof Claim | Nur ein tatsächlich bestätigtes Ergebnis autorisiert den entsprechenden Proof-Status |
| Plugin vs. Core | Externe Artefakte werden vor Aktivierung auf Identität, Signatur, Kompatibilität und Policy geprüft |
| GitHub vs. Checkout | Workflows provisionieren und veröffentlichen; Assertions und Evidence-Semantik bleiben lokal |

## Persistenz und Betriebsmodi

Die Ports in `regelsuche-persistence` trennen fachliche Speicherung von der
konkreten Infrastruktur.

- **Standarddemo:** lokale JSON-/Dateispeicherung ohne externe Dienste;
- **Full Mode:** PostgreSQL, Hibernate ORM und Hibernate Search;
- **optionale Graph-Provenienz:** Neo4j;
- **Evidence und Proof-Artefakte:** unveränderliche Dateien und Manifeste unter
  konfigurierten Ausgabepfaden.

Details stehen in [Persistenz](persistence.md) und
[Storage Architecture](storage-architecture.md).

## Verifikation und CI

Die Architektur wird nicht nur beschrieben, sondern durch den Build geprüft:

- Maven-Modul-POMs und die zugehörigen JUnit-Verträge beschreiben und prüfen Modulgrenzen;
- JUnit charakterisiert fachliche und infrastrukturelle Verträge;
- Python- und Shell-Verifier prüfen kanonische Artefakte aus dem Checkout;
- Testcontainers führt reale Container- und Datenbankintegration lokal aus;
- `mvn test` prüft den normalen Java-Produktreaktor; `mvn -Pfull verify` ergänzt
  die vollständigen Maven-Verträge mit ihren Laufzeitvoraussetzungen;
- der geschützte Check `Checkout-local ciCheck` bestätigt die erforderlichen
  Maven-Produzenten und ihre abschließende Coverage-Prüfung;
- `MavenWorkflowSemanticsContractTest` verhindert workfloweigene Parallel-Logik.

Siehe [Testing](testing.md) und [Testing-Strategie](testing-strategy.md).

## Regeln für Architekturänderungen

Eine Änderung an einer Modul- oder Trust-Grenze benötigt:

1. eine fachliche Begründung und benannte Verantwortung;
2. eine explizite Abhängigkeitsrichtung;
3. Charakterisierung der positiven und negativen Semantik;
4. Auswirkungen auf kanonische Identitäten und Evidence;
5. Migrations- oder Versionsentscheidung für externe Verträge;
6. Aktualisierung der relevanten Architektur- und Betriebsdokumentation;
7. bei grundlegenden Entscheidungen einen ADR unter [`docs/adr/`](adr/).

Bevor eine neue Technologieabhängigkeit in ein inneres Modul aufgenommen wird,
ist zu prüfen, ob ein Port und ein äußerer Adapter die geeignetere Grenze sind.
