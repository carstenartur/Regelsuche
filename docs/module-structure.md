# Modulstruktur

Regelsuche besitzt einen vollständigen Maven-Produktreaktor für Java 25.
Fachliche Verantwortungen werden in eigenständigen Modulen gehalten; `app` bleibt die äußere Composition Root für
Web, konkrete CLI, Bootstrap und technische Adapter.

`pom.xml` und die jeweiligen Modul-POMs beschreiben den Maven-Reaktor und seine
Abhängigkeiten. Maven bindet auch die vollständigen Qualitäts-, Browser- und
Reproduktionsprüfungen ein. Ein einzelner Maven-Modultest ersetzt diese
Qualifikationen nicht; historische Gradle-Belege behalten ihren damaligen Umfang.
Diese Seite erklärt die beabsichtigte Verantwortung und darf keine abweichende zweite Dependency-Definition erzeugen.

## Modulübersicht

| Modulverzeichnis | Verantwortung | Typische direkte Grundlagen |
| --- | --- | --- |
| `regelsuche-core` | AST, Parser, kanonische Identität, Annahmen und atomare Transformationen | keine Projektabhängigkeit |
| `regelsuche-extension-api` | suchunabhängige Extension Points, Plugin-Verträge, Kataloge und Herkunftsmetadaten | Core (API-Lifecycle-Annotationen) |
| `regelsuche-extension-runtime` | Headless-Lifecycle, transaktionale Katalogpublikation und Zulassung externer Artefakte | Extension API |
| `regelsuche-egraph` | E-Graph, Equality Saturation und E-Matching | Core |
| `regelsuche-search` | Suchprobleme, Strategien, Budgets, Scoring und Search Memory | Core, E-Graph |
| `regelsuche-validation` | Äquivalenz-, Validation- und Counterexample-Verträge | Core |
| `regelsuche-measurement-core` | interne Algorithmen für Abdeckung, Messkanalauswahl, Graphkontrast und Lichtplanung | keine Projektabhängigkeit |
| `regelsuche-math-algorithms` | reine mathematische Algorithmen und interne Referenzverfahren | Core, Validation, Search, Measurement Core |
| `regelsuche-math-jas` | optional isolierte JAS-nahe Adapter | Validation |
| `regelsuche-math-sympy` | optionaler typisierter SymPy-Faktorisierungsadapter, eingebettete GraalPy-Runtime und CPython-Kontrolltransport | Core |
| `regelsuche-solver-ir` | solver-neutrale Obligationen, Übersetzungen, Ergebnisse und Executions | Core, Search, Validation, Math Algorithms |
| `regelsuche-solver-portfolio` | capability-aware Backend-Auswahl, Budgets, Cache und Konflikte | Solver IR |
| `regelsuche-learning` | Mining, Anti-Unification, Kandidaten, schematische Beweispläne und Rewrite-Program-Lernen | Core, Search, Validation, Math Algorithms, Solver IR |
| `regelsuche-discovery` | domänenneutrale Discovery-Typen, Profile und Lifecycle-Handoff sowie solverneutrale Beweisdomänen | Core, Search, Validation, Solver IR, Math Algorithms |
| `regelsuche-optimization-sdk` | externe Fassade für typisierte numerische Rechenpläne, Messplanung und unabhängige Java-Semantikprüfung | Search, Math Algorithms, Measurement Core |
| `regelsuche-discovery-sdk` | kleine externe Java-25-Fassade, Domain-Builder und ServiceLoader-SPI | Discovery |
| `regelsuche-experiments` | Experiment-, Corpus-, Budget- und Evidence-DAG-Verträge | Search, Validation, Discovery, Math Algorithms |
| `regelsuche-benchmarks` | track-spezifische Vergleiche und Informationsparität | Search, Solver IR, Solver Portfolio |
| `regelsuche-persistence` | technologiearme Persistenzports, Konfiguration und Checkpoints | Core |
| `regelsuche-persistence-hibernate` | PostgreSQL, Hibernate ORM/Search, Migrationen und relationale Repositories | Persistence und benötigte Fachmodule |
| `regelsuche-autopilot` | Composition von Experiment-, Learning- und Campaign-Verträgen | Experiments, Learning |
| `regelsuche-release` | Qualification, Evidence Profiles, Utility und Reproduktionsartefakte | explizite obere Fachmodule |
| `regelsuche-cli` | projektunabhängige CLI-Primitiven und Optionsverarbeitung | keine Projektabhängigkeit |
| `app` | Composition Root, Web-Workbench, konkrete CLI, Docker-/Runtime-Wiring | produktive Fachmodule und Adapter |
| `regelsuche-plugin-api` | portable Regel- und Plugin-Verträge für externe Java-Consumer | Search |
| `regelsuche-bom` | Versionsabgleich veröffentlichter Bibliotheken, ohne Laufzeitcode | keine Laufzeitabhängigkeit |
| `regelsuche-quality` | Architektur-, Qualitäts- und Evidenzprüfer | Quellen und Berichte des Reaktors |
| `regelsuche-quality-aggregate` | vollständige Qualitätsentscheidung aus frischen Reaktorberichten | Quality, App, Release |
| `maven-build-contract` | Maven-, Workflow- und Release-Verträge | POMs und Buildquellen |
| `regelsuche-browser-tests` | isolierte Browser- und Pixelprüfung | App und gepinnter Browser-Worker |
| `regelsuche-integration-tests` | Datenbank- und Workbench-Containerintegration | App und Testcontainers |
| `regelsuche-proof-tests` | tatsächliche Lean-/SMT-Prüfung | Benchmarks, App und gepinnte Solver |
| `regelsuche-jmh` | isolierte Such-/E-Graph-Messungen | Search, E-Graph, Quality |
| `regelsuche-sympy-jmh` | isolierte Messungen des SymPy-Adapters | Math SymPy, Math Algorithms, Quality |
| `playwright-bootstrap` | Vorbereitung der Browserabhängigkeiten | keine fachliche Projektabhängigkeit |

## Build- und Auslieferungsstand

Mit JDK 25 und Maven 3.9.9+ aus der 3.x-Linie:

```bash
mvn --batch-mode --no-transfer-progress test
mvn --batch-mode --no-transfer-progress package
```

Das standardmäßig aktive Profil `product-reactor` ergänzt die Basis um
Hibernate-Persistenz, Autopilot, Release, Benchmarks, `app` und Qualitätsaggregation.
`package` erzeugt JAR und ZIP/TAR-Distributionen unter `app/target/`.
`-Pfull` aktiviert zusätzlich die vollständigen Prüfmodule; `verify` verlangt die
jeweiligen Docker-/Solver-/Browser- und Release-Prüfvoraussetzungen. Die
zusätzlichen Module `regelsuche-bom`, `regelsuche-quality`,
`regelsuche-quality-aggregate` und `maven-build-contract` gehören ebenfalls zum
Root-POM. Die konkreten Prüfprofile und Voraussetzungen stehen in
[Testing](testing.md).

Die externe SDK-Verwendung benötigt diesen Reaktor nicht: Das veröffentlichte
[Maven-SDK 0.5.5](java-sdk-quickstart.md) wird über veröffentlichte Artefakte und
die zugehörige BOM bezogen. Das [unabhängige Beispielprojekt](../reproduction/software/)
führt drei Arbeitsabläufe ohne Produktreaktor aus.

## Schichten

```mermaid
flowchart TD
    app[app / Runtime Composition]
    release[Release / Autopilot / Benchmarks]
    sdk[External Discovery SDK]
    capability[Learning / Discovery / Experiments / Persistence / Solver Portfolio]
    adapter[Math Adapter: JAS / SymPy]
    foundation[Search / Validation / Solver IR / Math Algorithms]
    core[Core / E-Graph]

    app --> release
    app --> capability
    app --> adapter
    sdk --> capability
    release --> capability
    capability --> foundation
    adapter --> core
    foundation --> core
```

Die Darstellung zeigt Verantwortungsebenen, nicht jede einzelne direkte
Modul-Kante. Verbindliche Richtungen stehen in
[Dependency-Regeln](dependency-rules.md).

## Mathematischer Kern

`regelsuche-core` bildet die innerste Grenze. Es enthält keine
Datenbanktreiber, Webserver, Containerlogik, Polyglot-Runtime oder externen
Prozessadapter.

`regelsuche-egraph`, `regelsuche-search` und `regelsuche-validation` bauen auf
dieser Grundlage auf, ohne die äußere Runtime zu kennen. Dadurch können
Suchsemantik und mathematische Regeln unabhängig von Web und Persistenz getestet
werden.

Reine allgemeine Verfahren liegen in `regelsuche-math-algorithms`. Technische
Mathematikadapter bleiben in eigenen Modulen. Insbesondere kapselt
`regelsuche-math-sympy` GraalPy, das eingebettete Python-Paket und den
CPython-Kontrolltransport hinter dem im Core definierten
`FactorizationEngine`-Vertrag. Details stehen unter
[Eingebettete SymPy-Faktorisierung](sympy-factorization-adapter.md).

## Generische Erweiterungsgrenze

`regelsuche-extension-api` hängt direkt nur von `regelsuche-core` ab und
verwendet dessen API-Lifecycle-Annotationen. Die Verträge benötigen weder Search
noch Discovery, Web oder Persistenz. `regelsuche-extension-runtime` baut direkt
nur auf der Extension API auf; es besitzt den Headless-Lifecycle, die
transaktionale Katalogpublikation und die Zulassungsgrenze für externe JARs.

Die bestehenden Anwendungsplugins in `regelsuche-plugin-api` und die Discovery-
SPI sind dadurch noch nicht migriert. Die neuen Module dürfen diese oberen
Schichten nicht als Rückabhängigkeit einführen. `ArchitectureBoundariesTest`
prüft beide erlaubten direkten Kanten ausdrücklich. Öffentliche Verträge und
Laufzeitgrenzen beschreibt [Generische Erweiterungen](generic-extensions.md).

## Solver- und Benchmark-Grenze

`regelsuche-solver-ir` definiert mathematische Problem- und Ergebnisverträge.
`regelsuche-solver-portfolio` entscheidet über Backend-Ausführung, Budget und
Aggregation. Ein Portfolio-Report ist Ausführungsevidence; mathematische
Bestätigung bleibt an eine konkrete Solver Execution gebunden.

`regelsuche-benchmarks` darf Suchstrategien und externe Backends unter einem
expliziten Parity-Vertrag verbinden. Es darf keine zweite Solver-IR und keinen
universellen Capability-Score einführen.

Ein externer oder eingebetteter CAS-Adapter darf Ergebnisse vorschlagen. Die
issuer-eigene mathematische Evidence entsteht erst an der dafür zuständigen
Verifier-Grenze.

## Learning, Discovery, SDK und Experimente

- `regelsuche-learning` enthält portable Candidate- und Programmlernlogik;
- `regelsuche-discovery` enthält domänenneutrale Discovery- und Handoff-
  Verträge. Seine beweisführenden Domänen sehen nur den Solver-IR-Port;
  die echte Lean-Ausführung und unabhängige Rekonstruktion verbleiben im
  äußeren Solver-Portfolio-Adapter;
- `regelsuche-discovery-sdk` bietet darüber eine schmale externe Fassade,
  einen boilerplatearmen Domain-Builder und die Provider-SPI, ohne Web- oder
  Persistenzabhängigkeiten einzuführen;
- `regelsuche-experiments` beschreibt eingefrorene Inputs, Budgets, Runner und
  Evidence-DAGs;
- `regelsuche-autopilot` komponiert diese Bausteine zu einer begrenzten
  Campaign, ohne die inneren Verträge umzudefinieren.

Das SDK ist eine äußere Benutzungsschicht. Es darf Statusbedeutungen,
Gegenbeispielsemantik, Zertifikatsanforderungen oder kanonische Evidence nicht
vereinfachend umdeuten. Externe Verbraucher werden aus einem isolierten
Maven-Repository gebaut und dürfen `app`, Spring, Hibernate oder Persistenz
nicht transitiv erhalten.

## Persistenzgrenze

`regelsuche-persistence` enthält Ports und Konfiguration ohne Hibernate oder
Datenbanktreiber. Relationale Implementierung, Migration und Suchindex liegen
in `regelsuche-persistence-hibernate`.

Datei-, Graph- und Webadapter, die nur für die konkrete Anwendung nötig sind,
dürfen in `app` verbleiben, bis eine stabile allgemeine Portgrenze vorhanden
ist.

## Composition Root

`app` darf Fachmodule verdrahten und konkrete Adapter auswählen. Es soll jedoch
keine neue mathematische Kernsemantik beherbergen, nur weil dort bereits alle
Abhängigkeiten verfügbar sind.

Neue Logik gehört in `app`, wenn sie tatsächlich eine der folgenden Rollen hat:

- HTTP- oder UI-Adapter;
- konkrete CLI-Komposition;
- Runtime-Konfiguration;
- Prozess- oder Infrastrukturadapter ohne eigenständige stabile Modulgrenze;
- Bootstrap und Lifecycle-Wiring.

Ein eigenständig nutzbarer technischer Mathematikadapter wie SymPy erhält
dagegen ein eigenes Modul und bleibt für Verbraucher ausdrücklich opt-in.

## Noch nicht eigenständig modularisierte Bereiche

Web, einzelne Search-Index-, Provenienz-, CAS- und Dashboard-Anteile sind
teilweise noch in `app` oder bestehenden Adaptermodulen enthalten. Eine
physische Auslagerung ist erst sinnvoll, wenn:

1. die Verantwortung stabil benannt ist;
2. ein technologiearmer Port existiert;
3. keine Rückabhängigkeit in innere Module entsteht;
4. Tests die neue Grenze unabhängig charakterisieren;
5. der Nutzen die zusätzliche Modulkomplexität rechtfertigt.

Vorgesehene Modulnamen sind keine implementierte Capability und werden nicht
als Architekturstatus geführt.

## Regeln für neue Module

Ein neues Modul benötigt:

- eine eindeutige fachliche Verantwortung;
- eine gerichtete, azyklische Dependency-Position;
- einen öffentlichen Port oder klar begrenzte API;
- unabhängige Tests;
- dokumentierte Auswirkungen auf Evidence und Versionierung;
- Aktualisierung von Root-/Modul-POMs, der betroffenen Maven-Prüfverträge, dieser Seite und
  [Dependency-Regeln](dependency-rules.md).

Reine Verzeichnisorganisation oder die Umgehung eines bestehenden Zyklus ohne
fachliche Grenze ist kein ausreichender Grund für ein neues Modul.
