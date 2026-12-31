# Getting Started

[Formellabor öffnen](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html) und eine Tabelle einfügen oder die
[Abkühlung](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#cooling) untersuchen. Modelle vergleichen, zwölf zurückgehaltene
Messungen prüfen und die Formel exportieren. Die [Anleitung](../browser/formellabor/README.md)
erklärt auch die lokale Java-App.

Ohne Installation: [aufgezeichnete Browserdemo](https://carstenartur.github.io/Regelsuche/demos/recorded-discovery.html).
Externe Java-Integration: [veröffentlichtes SDK 0.5.5 mit Maven-Beispiel](java-sdk-quickstart.md).
English overview: [Start here](start-here.md).
Generative KI war an diesem Projekt erheblich beteiligt; eine unabhängige
fachliche Begutachtung steht aus ([Einsatz von KI](ai-use.md)).

Diese Anleitung beschreibt den **aktuellen Quellstand 0.5.6-SNAPSHOT** und
führt zur ersten nachvollziehbaren Suche. Für die Standarddemo sind weder
PostgreSQL noch Neo4j oder ein externer Solver erforderlich. Der
[Release-Einstieg im README](../README.md#schnellstart) baut ausdrücklich die
veröffentlichten **v0.5.5-Quellen**; [Release und Entwicklung](discovery-status.md)
bleiben getrennt.

## Quellcheckout vorbereiten

Mit Git erhältst du den aktuellen Entwicklungsstand:

```bash
git clone --depth 1 https://github.com/carstenartur/Regelsuche.git
cd Regelsuche
```

Alle folgenden Befehle beginnen in diesem Verzeichnis. Wenn ein Checkout schon
vorliegt, verwende dessen eigene Anleitung und Version. Für einen reinen
SDK-Consumer genügt der [Maven-Schnellstart](java-sdk-quickstart.md).

## Voraussetzungen

Zwei Wege führen zur ersten Demo.

- **Docker:** aktueller Docker-Daemon; keine lokale Java-Installation nötig.
- **Lokaler Java-Produktbuild:** JDK 25 und Maven 3.9.9+ aus der 3.x-Linie;
  `mvn test` prüft die normalen JUnit-Tests, `mvn package` erstellt die
  ZIP-/TAR-Distributionen unter `app/target/`. Nach dem Entpacken startet
  `bin/regelsuche serve --host 127.0.0.1 --port 8080` die Workbench mit ihrem
  `lib`-Verzeichnis.

Der aktuelle Build- und Verifikationsvertrag liegt in Maven. Die nativen
Release-Evidence-Prüfungen verwenden einen Linux-amd64-Host. Das Vollprofil
`mvn -Pfull verify` benötigt zusätzlich Docker und für die unabhängige
Reproduktion einen sauberen, committed Quellstand. Gepinnte Python-, Browser- und
Proof-Worker bringen ihre Werkzeuge im Container mit. Wer eine native
GraalPy-Laufzeit direkt auf Linux startet, muss außerdem deren Anforderungen
wie `patchelf` erfüllen. Die Profile, Grenzen und getrennten
Reproduktionsläufe sind in [Testing](testing.md) beschrieben.

## 1. Standarddemo starten

```bash
docker build --build-arg "REGELSUCHE_PREPARATION_REVISION=$(git rev-parse HEAD)" -t regelsuche .
docker run --rm -p 127.0.0.1:8080:8080 regelsuche
```

Öffne anschließend `http://127.0.0.1:8080/`.

Der Build übergibt die Revision des sauberen Quellcheckouts. Damit bewahrt die
Anwendung ihre Herkunft auch im Docker-Kontext ohne Git-Verzeichnis; neue
Cockpit-Läufe können sie in ihren unveränderlichen Belegen binden. Ein offizielles
Quellarchiv trägt diese Revision bereits. Ohne überprüfbare Quellrevision bleibt
die Belegausgabe gesperrt; eine fremde deklarierte Revision wird beim Build
abgewiesen, wenn sie der vorhandenen Archiv- oder Checkout-Revision widerspricht.

Die Bindung an `127.0.0.1` ist absichtlich lokal. Die Standardinstanz verwendet
HTTP ohne Anmeldung und ist nicht für eine öffentliche Bereitstellung gedacht.

### Alternative ohne Docker

```bash
mvn -B -ntp -pl app -am -DskipTests package
java --enable-native-access=ALL-UNNAMED \
  -cp "app/target/classes:$(cat app/target/runtime-classpath.txt)" \
  de.regelsuche.App serve --host 127.0.0.1 --port 8080
```

Der Server verwendet ebenfalls `http://127.0.0.1:8080/`. Ohne zusätzliche
Persistenzkonfiguration bleiben seine Daten im Arbeitsspeicher. Für lokale
Dateispeicherung vor dem Start `REGELSUCHE_PERSISTENCE_MODE=JSON_FILE` setzen;
der Standardpfad ist `./data/regelsuche`. Der erste Befehl erzeugt die Anwendung
und ihre Reaktorabhängigkeiten; `-DskipTests` ist hier nur für den Startbuild
gedacht. Für eine Prüfung die folgenden Verifikationsbefehle verwenden.

## 2. Eine geführte Suche ausführen

1. Wähle in der Workbench eine Demo, zum Beispiel **Binomische Formel** oder
   **Bruchkürzung**.
2. Starte die Suche. Die Oberfläche blendet anschließend die relevanten
   Ergebnisbereiche ein.
3. Öffne **Graph**, um Zustände und Suchkanten zu sehen.
4. Öffne **Replay**, um den ausgewählten Rechenweg Schritt für Schritt zu
   verfolgen.
5. Öffne **AST-Regelradar**, wähle einen Baumknoten und prüfe die dort konkret
   anwendbaren Regeln samt Bindungen, Annahmen und Vorschau.
6. Lade unter **Exporte** ein Bundle für Dokumentation oder maschinelle
   Weiterverarbeitung herunter.

Die [Demo Gallery](demo-gallery.md) zeigt die empfohlenen Demos mit
browsertestgenerierten Screenshots. [User Workflows](user-workflows.md)
beschreibt vollständige Abläufe für unterschiedliche Rollen.

## 3. Einen eigenen Ausdruck untersuchen

Im Bereich **Workbench** kannst du einen Ausdruck, ein optionales Ziel, ein
Suchprofil und Regelbereiche wählen.

Für einen ersten eigenen Lauf empfiehlt sich:

- ein kleiner algebraischer Ausdruck;
- ein sichtbares Ziel, wenn du einen Rechenweg zu einer bekannten Form suchst;
- das Standardprofil `core`;
- ein begrenztes Suchbudget.

Targetfreie Suche ist ein anderer Experimenttyp: Sie erhält keinen
Zielausdruck und wählt einen Zustand nach einer eingefrorenen Policy. Ein
besuchter, aber nicht ausgewählter Ausdruck zählt dabei nicht als Ergebnis.

## 4. Ergebnisse richtig lesen

### Eigene endliche Zählaufgabe

Öffne in diesem Quellbuild die Seite **Exakte Rechennachweise** unter
`http://127.0.0.1:8080/static/certificate-demos.html#cnfTitle`. Dort lassen sich
Variablenzahl, Klauseln, feste Werte und Arbeitsbudget bearbeiten. Die
Klausel `1 2 3` bedeutet, dass mindestens eine der drei Variablen wahr ist;
ein Minuszeichen negiert ein Literal. Mit drei Variablen und dieser einen
Klausel ist die exakte Anzahl sieben.

Ein erfolgreicher Lauf bietet die Anzahl und den vollständigen geprüften
JSON-Beleg zum Download an. Große Anzahlen bleiben exakte Dezimalstrings.
Nach einer Eingabeänderung ist ein neuer Lauf nötig. **Abbrechen** sendet ein
Abbruchsignal an den laufenden Zähler; die Oberfläche wartet auf dessen
Ergebnis. [Eingabevertrag und Grenzen](research/finite-constraint-counting.md)

### Logischen Einzelbeleg wieder öffnen

Im Domain-Export kann ein logischer Kandidat geprüft und der erzeugte
Einzelbeleg über seinen Link nach einem Neuladen wieder geöffnet werden.
Der Abruf prüft erneut die Bindung an Quelle, Kandidatenzustand und
Beweisgraph. Der angezeigte Backendstatus beschreibt die gespeicherte
Prüfung. Eine neue Prüfung mit den aktuell konfigurierten Lean-Projekten
wird ausdrücklich neu gestartet.
[Vollständiger Ablauf](domain-export-workspaces.md)

### Suchgraph

Ein Knoten ist ein vollständiger Ausdruckszustand. Eine Kante ist eine konkrete
Regelanwendung an einer bestimmten AST-Position. Der Graph zeigt den erkundeten
Raum; er ist nicht mit dem AST innerhalb eines einzelnen Zustands identisch.

### Replay

Replay stellt einen retained Pfad erneut dar. Es zeigt Regelherkunft,
Änderungen und Annahmen. Ein Replay ist nachvollziehbare Ableitungsevidence,
aber nicht automatisch ein formaler Beweis.

### Proof-Status

Regelsuche kann Proof-Obligationen und Solver-Artefakte erzeugen. Ein Status wie
`FORMALLY_PROVED` darf nur erscheinen, wenn das konfigurierte Backend die
Obligation tatsächlich bestätigt hat. Ein Test- oder Mock-Backend ist kein
fachlicher Beweis.

### Discovery- und Novelty-Status

`NOVEL_WITHIN_PROJECT` bezeichnet Neuheit gegenüber dem gebundenen
Projektinventar. Daraus folgt keine externe mathematische Neuheit. Die
Statusbegriffe sind im [Glossar](glossary.md) definiert.

## 5. Technische REST-Referenz

Die Anwendung liefert ihre REST-Dokumentation selbst aus:

- Swagger UI: `http://127.0.0.1:8080/static/openapi/index.html`
- OpenAPI 3.1 JSON: `http://127.0.0.1:8080/static/openapi/openapi.json`

Swagger/OpenAPI ist die maßgebliche Quelle für Methoden, Pfade, Payloads,
Responses und Statuscodes. Markdown-Handbücher dokumentieren den sichtbaren
Produktfluss und duplizieren den HTTP-Vertrag nicht.

## Optional: Full Mode mit PostgreSQL

```bash
docker compose up --build
```

Der Full Mode ergänzt die Anwendung um PostgreSQL, Hibernate ORM, Hibernate
Search und persistente Volumes. Anwendung und Datenbank werden standardmäßig
nur lokal gebunden.

Die in `docker-compose.yml` vorhandenen Fallback-Zugangsdaten dienen
ausschließlich der lokalen Demo. Vor jeder anderen Verwendung müssen eigene
Credentials, authentifiziertes TLS, Netzwerkgrenzen, Backup und Betriebskonzept
festgelegt werden.

Neo4j bleibt ein optionales Profil für Graph-Provenienz:

```bash
docker compose --profile neo4j up --build
```

Details: [Persistenz](persistence.md) und
[Storage Architecture](storage-architecture.md).

## Optional: Proof-Image

Das Proof-Image enthält Z3 und cvc5; Lean kann beim Build optional ergänzt
werden:

```bash
docker build -f Dockerfile.proof -t regelsuche-proof .
```

Konfiguration, Job-Lebenszyklus und Artefakte beschreibt
[Proof Workbench](proof-workbench.md).

## Messdatenmonitor

Die Anwendung passt einmalig ein Modell auf einer Trainingsdatei an. Jede anschließend über die Standardeingabe gelesene Beobachtung erzeugt eine Vorhersage. Das Desktopfenster zeigt den Messwert und den auf denselben Eingaben berechneten Modellwert in Eingangsreihenfolge. Die dritte Kurve zeigt die Differenz **Messwert minus Modellwert**. Die ersten beiden Kurven teilen sich eine Werteskala. Die dritte hat eine eigene, um null zentrierte Skala. Der vollständige Ausdruck erscheint auf der Konsole.

Aus dem entpackten Distributionsarchiv mit Java 25:

```sh
bin/regelsuche domains monitor training.csv --series --window 600 < messstrom.csv
bin/regelsuche domains monitor training.csv --series --window 600 --png vergleich.png < messstrom.csv
```

Mit `--series` ist jede Trainingszeile `serienID,x0,...,xN,y`. Ohne diese Option beginnt sie direkt mit den Eingaben. Im Strom gilt immer `x0,...,xN,y`. Beide Dateien enthalten endliche Zahlen, ein Komma als Feldtrenner, einen Punkt als Dezimaltrennzeichen und keine Kopfzeile. Ein Sensorprogramm kann die Zeilen über eine Pipe liefern. Das Fenster aktualisiert die letzten `--window` Punkte während der Aufnahme (Standard 512). Der PNG-Modus schreibt das letzte Fenster am Ende der Eingabe. Eine für einen neuen Punkt undefinierte Modellvorhersage erscheint als Lücke. [SDK-Beispiel](java-discovery-sdk.md#ein-frequenzgesetz-über-mehrere-versuchsbedingungen-suchen) · [Beispiel mit Pendelmessungen](research/condition-frequency-runtime.md)

## Lokale Verifikation

Für einen gewöhnlichen Entwicklungscheck:

```bash
mvn -B -ntp verify
```

Für den vollständigen Maven-Reaktor einschließlich der verpflichtenden
Container- und Reproduktionsprüfungen:

```bash
mvn -B -ntp -Pfull verify
```

Der Produktjob in CI ergänzt die Profile `sdk-release` und
`web-workbench-image`. Isolierte JMH-Messungen, SymPy-Laufzeitqualifikation
und der vollständige Nachbau aus einem registrierten Git-freien Quellarchiv
haben eigene Maven-Aufrufe. Der weiterhin so benannte GitHub-Pflichtcheck
`Checkout-local ciCheck` sammelt diese Entscheidungen; er startet keinen
Gradle-Lebenszyklus. Für kurze lokale Zyklen genügen gezielte Modulprüfungen,
zum Beispiel `mvn -B -ntp -pl regelsuche-core -am test`.
Die genaue Abgrenzung steht in [Testing](testing.md).

Die CI startet mit einer kurzen Vertragsprüfung, bevor die langen
unabhängigen Prüfjobs anlaufen. Dieselbe Vorprüfung lässt sich lokal ausführen:

```sh
mvn -B -ntp -pl maven-build-contract,regelsuche-core -am \
  '-Dtest=Maven*ContractTest,StrategyCodeReferencesTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

## Fehlerdiagnose

### Port 8080 ist belegt

Verwende einen anderen lokalen Host-Port:

```bash
docker run --rm -p 127.0.0.1:8081:8080 regelsuche
```

Öffne anschließend `http://127.0.0.1:8081/`.

### Ein direkt auf dem Host gestarteter Browser kann Chromium nicht starten

Installiere auf Linux einmalig die von Playwright benötigten Hostbibliotheken:

```bash
mvn --batch-mode --no-transfer-progress -f playwright-bootstrap/pom.xml \
  org.codehaus.mojo:exec-maven-plugin:3.5.0:java
```

Das installiert nur Chromium-Hostbibliotheken über den eigenständigen,
versionierten Maven-Bootstrap; es führt keine Browser-Tests aus. Der reguläre
Browserlauf `mvn -Pfull -pl regelsuche-browser-tests -am verify` verwendet
stattdessen das gepinnte Playwright-Image und benötigt Docker.

### Docker-/Datenbanktests werden übersprungen oder schlagen fehl

Prüfe, ob der Docker-Daemon für den aktuellen Benutzer erreichbar ist. Die
Tests verwenden Testcontainers und zufällige Host-Ports; fest konfigurierte
GitHub-Service-Container sind nicht erforderlich.

### Ein Evidence-Verifier blockiert

Nicht umgehen. Prüfe den ersten fachlichen Fehler im Log sowie die erzeugten
Artefakte unter `<modul>/target/surefire-reports`, `target/failsafe-reports`
und `target/reports`. Einige unverändert übernommene Belegerzeuger schreiben
weiterhin in ausdrücklich benannte `build/reports`-Pfade; die vollständige
Zuordnung steht in [Testing](testing.md). Ein Blocker soll
fehlende, inkonsistente oder nicht reproduzierbare Evidence sichtbar machen.

## Nächste Schritte

- [Web-Workbench](web-workbench.md) — Bereiche und sichtbare Ergebnisse.
- [Web-Workbench-Benutzerhandbuch](web-ui-user-guide.md) — alle aktuellen
  Bedienelemente und Zustände.
- [User Workflows](user-workflows.md) — geführte End-to-End-Abläufe.
- [AST-Regelradar](ast-rule-radar.md) — lokale Regelanwendungen verstehen.
- [Discovery- und Forschungsstand](discovery-status.md) — aktuelle Ergebnisse
  und Claim-Grenzen.
- [Architektur](architecture.md) — Module, Flüsse und Trust-Grenzen.
- [Erweiterungssystem](extension-system.md) — Regeln, Packs und Plugins.
