# Dependency-Regeln

Diese Regeln definieren die zulässigen Abhängigkeitsrichtungen zwischen den
Java-Modulen. In den folgenden Diagrammen bedeutet `A → B`: **A darf von B
abhängen**.

Die tatsächlichen Maven-Kanten stehen in den Modul-POMs. Die bestehenden
`build.gradle`-Dateien und Architekturtests bleiben während der Migration
zusätzliche Prüfgates; ein Wechsel des Buildwerkzeugs ändert keine Trust-Grenze.
Diese Seite erklärt die architektonische Absicht und die fachlichen Grenzen.

## Hauptrichtung

```mermaid
flowchart TD
    app --> release
    app --> autopilot
    app --> persistenceHibernate
    app --> portfolio
    app --> search
    app --> optimizationSdk[regelsuche-optimization-sdk]
    optimizationSdk --> search
    optimizationSdk --> math
    app --> mathSympy
    app --> extensionRuntime
    app --> extensionApi

    discoverySdk --> discovery
    extensionRuntime --> extensionApi
    extensionApi --> core

    release --> autopilot
    autopilot --> experiments
    autopilot --> learning

    experiments --> discovery
    experiments --> search
    experiments --> validation
    experiments --> math

    benchmarks --> portfolio
    benchmarks --> solverIr
    benchmarks --> search

    learning --> solverIr
    learning --> search
    learning --> validation
    learning --> math

    persistenceHibernate --> persistence

    portfolio --> solverIr
    solverIr --> search
    solverIr --> validation
    solverIr --> math

    mathSympy --> core
    search --> egraph
    search --> core
    egraph --> core
    validation --> core
    math --> core
    math --> search
    persistence --> core
```

Das Diagramm zeigt die wesentlichen Schichtkanten, nicht jeden optionalen oder
rein testbezogenen Build-Eintrag.

## Verbindliche Modulregeln

### Innerer Kern

- `:regelsuche-core` besitzt keine Projektabhängigkeiten.
- Core enthält keine Hibernate-/JPA-, Web-, Docker-, Neo4j-, SymPy-, Z3- oder
  GraalPy-/Polyglot-Integration.
- `:regelsuche-egraph` baut nur auf Core auf.
- `:regelsuche-search` verwendet Core und E-Graph; technische Persistenz- und
  Prozessadapter bleiben außerhalb.
- `:regelsuche-validation` definiert fachliche Validation-Verträge auf Basis
  des Core.

### Generische Erweiterungen

`:regelsuche-extension-api` darf direkt ausschließlich von `:regelsuche-core`
abhängen; aktuell benötigt es daraus die API-Lifecycle-Annotationen.
`:regelsuche-extension-runtime` darf direkt ausschließlich von
`:regelsuche-extension-api` abhängen. Beide Module bleiben unabhängig von
Search, Discovery, `app`, Web und Persistenz. Diese direkten Projektkanten
werden in `ArchitectureBoundariesTest` geprüft.

Externe Beiträge gelangen über die generischen Extension Points in einen
unveränderlichen Katalog. `app` darf die Extension API und Runtime direkt
verwenden: `InstalledExtensionRuntime` verbindet dort die authentisierte
Distribution mit der v2-Aktivierung. Die umgekehrten Kanten bleiben verboten;
die generische Runtime übernimmt weder `app` noch das alte Pluginmodell als
Abhängigkeit. Die Nutzung des Katalogs in konkreten App-Befehlen und Discovery
bleibt eine gesonderte Migration. Die Artefaktzulassung schützt die dokumentierte
Ladegrenze für vertrauenswürdige In-process-Erweiterungen, ist aber keine Sandbox.
Details stehen unter
[Generische Erweiterungen](generic-extensions.md).

### Mathematische Algorithmen und Adapter

- `:regelsuche-math-algorithms` enthält reine oder klar begrenzte mathematische
  Verfahren und keine Campaign-Entscheidungen.
- Feste Potenzketten, deren unabhängige Prüfung, Inversenwiederverwendung und
  generische Ausführungspläne gehören hierher. Ebenso gehören die exakte
  Partitionierung konkurrierender Folgenprognosen und allgemeine
  Referenzrekurrenzen hierher. SDK-Typen und Quellenkataloge sind keine
  Voraussetzungen dieser Verfahren.
- Die Paarsummensuche verbindet den typisierten Paarbinder aus Core mit
  Synthese und unabhängiger Prüfung im Mathematikmodul. Sie führt beide Züge
  über dieselbe Frontier wie die übrige Zugsuche aus. Workbench und
  Optimierungs-SDK greifen auf diese Fähigkeit zu.
- `:regelsuche-math-jas` und `:regelsuche-math-sympy` sind technische
  Mathematikadapter und dürfen von den stabilen inneren Verträgen abhängen.
- `:regelsuche-math-sympy` darf GraalPy, Polyglot, eingebettete Python-Pakete
  und den CPython-Kontrolltransport kapseln; Core, Search und Validation dürfen
  nicht von diesem Modul abhängen.
- SymPy-Ergebnisse bleiben `FactorizationEngine`-Proposals. Nur der im Core
  definierte `FactorizationVerifier` darf daraus Regelsuche-Evidence für die
  exakte Produktrekonstruktion ausstellen.
- Das Adaptermodul darf Laufzeiten diagnostisch messen, aber keine
  umgebungsabhängige Wandzeit in mathematische Zertifikatsidentitäten aufnehmen.

### Solver

- `:regelsuche-solver-ir` definiert Obligation, strukturierte Annahmen,
  Übersetzung, Resultat und Execution.
- `:regelsuche-solver-portfolio` darf Backends auswählen, budgetieren,
  ausführen und Konflikte berichten; es darf Resultate nicht semantisch
  umetikettieren.
- Ein Portfolio-, Planner- oder Benchmarkstatus ersetzt niemals die konkrete
  Solver Execution, die eine mathematische Aussage trägt.

### Learning, Discovery, SDK und Experimente

- `:regelsuche-learning` verwendet mathematische und Search-Verträge, einschließlich
  der exakten, technischen-losen Algorithmen aus `:regelsuche-math-algorithms`, kennt
  aber keine Web- oder App-Orchestrierung.
- `:regelsuche-discovery` enthält portable Domänen-, Pfad- und Handoff-Typen;
  konkrete Web- und Persistenzadapter bleiben außen. Der formale Proof-Port
  liegt im inneren Solver IR; ein produktiver Lean-/Rebuild-Adapter gehört
  nach `:regelsuche-solver-portfolio`, nie als direkte Discovery-Runtime-Abhängigkeit.
- Discovery besitzt außerdem Folgenportfolios und aktive Versuchsschleifen.
  Es ruft mathematische Verfahren direkt auf. Auswahl, Kauf, erneute Anpassung
  und empirischer Bestätigungsstopp benötigen kein Discovery-SDK.
- `:regelsuche-discovery-sdk` darf ausschließlich die portable Discovery-
  Schicht und deren innere Abhängigkeiten als äußere Java-Fassade exportieren.
  Die wissenschaftliche Gleichungsfindung wird über die Discovery-Fassade
  delegiert; ihre mathematischen Ergebnistypen werden über deren API exportiert.
  Als einzige weitere direkte Kante darf es `:regelsuche-extension-api` für
  typisierte Provider-Kataloge und Herkunftsmetadaten verwenden. Die generische
  Extension-API und ihre Runtime bleiben unabhängig vom Discovery-SDK.
  Es darf weder `app`, Spring, Hibernate, Persistenz, Web noch Release-
  Orchestrierung transitiv einführen.
- Das SDK darf Boilerplate reduzieren, aber keine Invariante erfinden, einen
  leeren Gegenbeispielfund als Bestätigung interpretieren oder ein Zertifikat
  ersetzen.
- Innere Produktionsmodule dürfen weder direkt noch transitiv von einem SDK
  abhängen. Die SDKs halten öffentliche Datentypen und Übersetzungen bereit;
  wiederverwendbare mathematische Implementierungen bleiben darunter.
  DLMF-Namen, Referenztexte und Herkunft bleiben im Quellenadapter, während
  die exakte Rekurrenzauswertung im Mathematikmodul liegt.
- `:regelsuche-experiments` darf eingefrorene Inputs, Budgets, Runner und
  Evidence-DAGs verbinden, aber keine UI- oder Deploymentverantwortung
  übernehmen.
- `:regelsuche-autopilot` ist eine Composition-Schicht über Experiment- und
  Learning-Verträgen. Es darf die inneren Status- und Ressourcenbedeutungen
  nicht neu definieren.

### Persistenz

- `:regelsuche-persistence` enthält Ports, Konfiguration und leichtgewichtige
  Checkpoint-Typen ohne Hibernate, JPA oder Datenbanktreiber.
- `:regelsuche-persistence-hibernate` kapselt relationale Entities, Migration,
  Hibernate ORM/Search und PostgreSQL-Integration.
- Fachmodule dürfen nicht von der Hibernate-Implementierung abhängen.
- Abgeleitete Suchindizes sind keine Autorität für mathematische Evidence.

### CLI und Anwendung

Die editierbare CNF-Zählung in `:app` ruft `FiniteConstraintSdk.countCnf` aus
`:regelsuche-optimization-sdk` auf. So verwenden Web-Workbench und externe
Java-Aufrufer denselben Vertrag für Budget, Abbruch und Zertifikat. Die
direkten Projektabhängigkeiten des SDK sind Search, Math Algorithms und
Measurement Core.

- `:regelsuche-cli` bleibt frei von Fachmodulabhängigkeiten und stellt
  wiederverwendbare Parsing-/Command-Primitiven bereit.
- `:app` ist die äußere Composition Root und darf produktive Module sowie
  ausdrücklich ausgewählte optionale Adapter verdrahten.
- `app` darf nicht als Ablage für neue Kernsemantik verwendet werden, wenn eine
  fachliche Capability-Grenze existiert.

## Solver-Invariante

Der autoritative Fluss lautet:

```text
Solver Obligation
  → Backend-spezifische Translation
  → Solver Result
  → Solver Execution
```

Ein Status wie `UNKNOWN`, `UNAVAILABLE`, Timeout oder technischer Fehler bleibt
von `CONFIRMED`, `REFUTED` oder formaler Proof-Evidence getrennt. Kein äußerer
Report darf diese Bedeutung überschreiben.

## Faktorisierungsinvariante

Der autoritative Adapterfluss lautet:

```text
FactorizationRequest
  → Backend-spezifische exakte Translation
  → untrusted FactorizationEngine.Proposal
  → FactorizationVerifier
  → verifier-ausgestellte Evidence
```

Ein eingebettetes CAS darf weder den ursprünglichen Ringvertrag ersetzen noch
einen Backend-Claim selbst zu unabhängiger Vollständigkeit oder
Irreduzibilität hochstufen.

## Benchmark-Regeln

Vergleichende Benchmarks sind nach Capability und Informationsregime getrennt.
Ein Benchmark darf:

- Suchstrategien unter identischen Inputs, Targets, Inventaren und Budgets
  ausführen;
- externe oder eingebettete CAS-, SMT- oder Prover-Adapter auf einem
  ausdrücklich gemeinsamen Fragment vergleichen;
- Backend-only, verifier-inclusive, Warm- und Cold-Start als getrennte Spuren
  messen;
- Wandzeit und Durchsatz als nichtkanonische Diagnostik erfassen;
- ungemessene oder unsupported Bereiche als Coverage Gaps bewahren.

Ein Benchmark darf nicht:

- zielgerichtete Suche und targetfreie Discovery in einem Score vermischen;
- Prozess-/Interpreterstart als algebraische Kernlaufzeit bezeichnen;
- Validation als Candidate Formation zählen;
- Search-Erfolg als Proof darstellen;
- fehlende, übersprungene, unsupported oder inconclusive Fälle entfernen;
- Qualification-, TEST-, Review- oder Hidden-Reference-Informationen entgegen
  dem Parity Manifest verwenden;
- eine zweite, permissivere Ergebnissemantik neben dem autoritativen Vertrag
  pflegen.

Die verbindliche Score-Policy lautet:

```text
NO_UNIVERSAL_SCORE_TRACK_SCOPED_CLAIMS_ONLY
```

## Evidence- und Claim-Regel

Abhängigkeiten dürfen keine unzulässige Informationsrückkopplung erzeugen.
Insbesondere:

- Candidate Formation erhält keine FINAL-TEST-Ziele oder -Ergebnisse;
- Validatoren und Prover beurteilen vorhandene Kandidaten und erzeugen nicht
  verdeckt die zu bewertende Hypothese;
- externe Novelty-Recherche beginnt erst nach dem Einfrieren des Kandidaten;
- Promotion und Public Evidence lesen qualifizierte Upstream-Evidence, ändern
  sie aber nicht;
- Laufzeitdiagnostik darf kanonische Work-Zähler nicht ersetzen.

## Infrastrukturregel

Technische Adapter liegen außerhalb der mathematischen Grundlage:

- HTTP und UI in `app`;
- Hibernate/JPA in `:regelsuche-persistence-hibernate`;
- wiederverwendbare CAS-Runtimeadapter in eigenen `regelsuche-math-*`-Modulen;
- sonstige externe Prozessadapter in Solver-, Benchmark- oder App-Schichten;
- Docker- und Testcontainers-Wiring in äußeren Modulen und Testquellen;
- GitHub Actions ausschließlich als Plattformadapter.

Eine Infrastrukturabhängigkeit im Core oder Search-Modul benötigt eine
Architekturentscheidung und ist standardmäßig abzulehnen.

## Interface-first für neue Capabilities

Größere Erweiterungen beginnen mit einem stabilen Port oder Vertrag. Vor einer
neuen Implementierung sind mindestens zu klären:

1. fachliche Verantwortung;
2. unterstützte Inputs und Terminalzustände;
3. Budget- und Fehlersemantik;
4. kanonische Identität und Evidence-Auswirkungen;
5. zulässige Dependency-Richtung;
6. Test- und Migrationsstrategie.

Beispiele bestehender Portfamilien sind Regelindex, Search Trace Store,
Counterexample Search, Polynomial Equivalence, Factorization Engine,
Completion, Critical Pairs, Numeric Relations, Hypothesis Repository und
Discovery Experiment Runner.

## Prüfung bei Änderungen

Bei jeder neuen Modulabhängigkeit ist zu prüfen:

- Entsteht ein Zyklus oder eine Rückabhängigkeit in eine innere Schicht?
- Wird eine Technologieabhängigkeit in ein Fachmodul gezogen?
- Verändert die Kante Informationszugriff oder Claim-Autorität?
- Kann ein Port die Abhängigkeit umkehren?
- Sind Modulstruktur, Architektur und Tests aktualisiert?

Eine rein bequeme Zugriffsmöglichkeit ist keine ausreichende Begründung für
eine neue Kante.

`MathematicalCapabilitiesArchitectureTest` prüft die tatsächlichen Modul-POMs
einschließlich produktiver Profilabhängigkeiten. Es erkennt transitive
SDK-Rückabhängigkeiten und Zyklen, fixiert die erlaubten SDK-Kanten und schützt
die bestehenden Core-/Search-Grenzen. Zusätzlich sucht es nach SDK-Imports in
inneren Produktionsquellen. Test- und Pluginabhängigkeiten werden getrennt
behandelt. Diese Prüfung ergänzt die bisherigen Gradle-Architekturgates;
SDK-/Kern-Parität und fachliche Eigentümerschaft werden durch direkte
Verhaltenstests und Codeprüfung abgesichert.

### Public plugin contracts

`regelsuche-plugin-api` owns the portable `RegelsuchePlugin` extension contracts,
registries and rule DSL parser formerly packaged in `app`. It depends inward on
`regelsuche-search` and its core/e-graph closure. `app` owns runtime loading,
trust, watcher and persistence integration and depends on this API. The
`regelsuche-bom` supplies version alignment, with no runtime bytecode. External
consumer runtime assertions reject accidental app or persistence dependencies.
