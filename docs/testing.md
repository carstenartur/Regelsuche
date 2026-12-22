# Testing und Verifikation

Maven ist die aktuelle Build- und Verifikationsautorität. Testauswahl,
Fixtures, Assertions und Erfolgsentscheidungen liegen in den POMs, JUnit
und den versionierten Java-/Python-Verifiern des Repositorys. Docker-Worker
führen die dafür vorgesehenen Browser-, Python-, Datenbank- und
Proof-Prüfungen aus. Ein zusätzlicher Gradle-Volljob ist nicht erforderlich.

## Welcher Aufruf ist der richtige?

Alle Befehle beginnen im Repository-Root mit JDK 25 und Maven 3.9.9+ aus der
3.x-Linie. Die Tabelle unterscheidet Entwicklungsprüfungen von den
vollständigen Qualifikationen.

| Ziel | Befehl | Umfang und zusätzliche Voraussetzungen |
| --- | --- | --- |
| gezielter Modultest | `mvn -B -ntp -pl regelsuche-core -am test` | Modul und benötigte Reaktorabhängigkeiten |
| Anwendungstests | `mvn -B -ntp -pl app -am test` | aktuelle App-Produzenten und ihre Abhängigkeiten |
| normales Produkt einschließlich Release-Readiness | `mvn -B -ntp verify` | Standardprofil `product-reactor`; native Evidence-Prüfung unter Linux amd64 |
| vollständiger Maven-Reaktor | `mvn -B -ntp -Pfull verify` | Docker, Linux amd64; vollständige Tests, Messungen und Reproduktion |
| Produktreaktor des CI-Produktjobs | `mvn -B -ntp -Pfull,sdk-release,web-workbench-image verify` | zusätzlich SDK-Verbraucher und tatsächliches Workbench-Image |
| Browser- und Pixelprüfung | `mvn -B -ntp -Pfull -pl regelsuche-browser-tests -am verify` | gepinnter Playwright-Worker; Docker |
| Datenbank- und Containerintegration | `mvn -B -ntp -Pfull,web-workbench-image -pl regelsuche-integration-tests -am verify` | PostgreSQL, Neo4j und Workbench-Image über Testcontainers |
| vollständige SymPy-Laufzeitprüfung | `mvn -B -ntp -Pfull -pl regelsuche-math-sympy -am verify` | ursprüngliche Laufzeitsuite im gepinnten Linux-Worker |
| reale Lean-/SMT-Qualifikation | `mvn -B -ntp -Pchecked-proofs -pl regelsuche-proof-tests -am verify` | gepinnte Solver und zwei unabhängige Mathlib-Projekte |
| isolierte JMH-Qualifikation | zwei Aufrufe im Abschnitt [JMH](#isolierte-jmh-qualifikation) | eigener Messlauf; nicht gleichzeitig mit anderen Lasttests ausführen |
| Git-freier Vollnachbau | `mvn -B -ntp -Pfull verify` im registrierten Quellarchiv | vorherige Quellbaumregistrierung und anschließende Berichtsprüfung |

`-pl` begrenzt den Reaktor, `-am` ergänzt seine Abhängigkeiten. Ein gezielter
Modullauf belegt nur diesen Umfang. `test` führt die normalen Surefire-Tests
aus; die Failsafe-Prüfungen gehören zum Lebenszyklus bis `verify`.
`-DskipTests` ist kein erfolgreicher vollständiger Verifikationslauf.
Einige verpflichtende Gates überschreiben diese Option ausdrücklich.
Die unabhängige Reproduktion im Vollprofil verlangt einen sauberen,
committed Quellstand. Für Änderungen vor dem Commit stehen die normalen
und gezielten Entwicklungsprüfungen zur Verfügung.

Die kurze CI-Vorprüfung lässt sich separat ausführen:

```sh
mvn -B -ntp -pl maven-build-contract,regelsuche-core -am \
  '-Dtest=Maven*ContractTest,StrategyCodeReferencesTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

## Testschichten

### Modul- und Komponententests

Die Java-Module verwenden JUnit Jupiter. Fachliche Tests sollen deterministisch
sein und nur die benötigte Infrastruktur starten. Portable SymPy-Verträge
laufen beispielsweise mit:

```sh
mvn -B -ntp -pl regelsuche-math-sympy -am verify
```

Das SymPy-Vollprofil führt außerdem die gesamte ursprüngliche Laufzeitsuite
mit GraalPy-Kaltstart, Timeout-Erholung und CPython-Kontrolllauf im gepinnten
Container aus. Jede Testklasse erhält eine frische JVM mit JaCoCo. JUnit-XML
und Ausgabeströme liegen unter
`regelsuche-math-sympy/target/reports/sympy-runtime/`; die Ausführungsdaten
fließen in den normalen Modulbericht unter `target/site/jacoco/` ein.

Der Vergleich aus CI-Lauf 44812027827 ist ein **historischer Paritätsnachweis**:
Damals führten beide Produzenten 24 Testmethoden in neun Klassen ohne Skip aus.
Die sechs JaCoCo-Zählerarten waren identisch, einschließlich 638 erfasster
Linien und 228 erfasster Zweige. Diese Zahlen sind keine Messung des jeweils
aktuellen Checkouts.

### Browser-E2E

`regelsuche-browser-tests` startet dieselben echten Workbench-Flows und
Screenshot-Vergleiche im per Digest fixierten Playwright-Image aus der
visuellen Richtlinie. Geprüft werden sichtbare Zustände, Downloads und
semantische Darstellung sowie sieben PNG-Baselines: Demo, Replay,
Graph-Inspector, Graph-Overlay, gespeicherter Replay-Schritt, Regelradar und
Beweisverpflichtung eines tatsächlich gestarteten nativen Laufs.

Der Host erhält JUnit-XML, Vergleichs-PNGs, Standardausgabe und das Evidence-Archiv
unter `regelsuche-browser-tests/target/reports/browser/`. Fehlende Docker-Runtime,
fehlende Bilder, übersprungene Tests und Pixelabweichungen über der versionierten
Toleranz lassen diese Prüfung fehlschlagen. Der reguläre Worker aktualisiert
keine Baselines oder Dokumentationsmedien.

### Containerintegration und externe Solver

`regelsuche-integration-tests` prüft die tatsächlichen PostgreSQL- und
Neo4j-Verträge über Testcontainers und zufällige Ports. Das zusätzliche Profil
`web-workbench-image` nimmt die Workbench-Image-Prüfung auf. Ein fehlender
Docker-Daemon erfüllt den Vollvertrag nicht.

`regelsuche-proof-tests` verwendet den Linux-amd64-Worker mit Lean 4.19.0,
Z3 4.8.12 und cvc5 1.0.3. Zwei unabhängige Lake-Projekte laden denselben
fixierten Mathlib-Commit. Neben den ursprünglichen Proof-Testklassen müssen
die echten SMT-Binärdateien erfüllbare und unerfüllbare Eingaben entscheiden.
`regelsuche-proof-tests/target/reports/checked-proof/` enthält Lake-Manifeste,
JUnit-Nachweise, Eingaben, Antworten und die archivierten Proof-Artefakte.

Technische Nichtverfügbarkeit bleibt von mathematischer Refutation oder
Bestätigung getrennt. Die Discovery-Pilotprüfung verwendet für den
Z3-Vertrag den tatsächlich ausgeführten Containerbericht, nicht eine
Host-Surefire-Suite mit wegen fehlendem Host-Z3 übersprungenen Fällen.

### Script-, AI- und Supply-Chain-Verträge

Die verbleibenden Script-Assertions sind an Maven/JUnit gebunden. Der
Script-Worker prüft frische Domain-Lifecycle-, Plugin-, Capability- und
Release-Belege, Dokumentationslinks, Python-Negativkontrollen und die
wiederverwendeten tatsächlichen Pilot-Testberichte. Er startet dafür keinen
zweiten Testreaktor. Seine Eingaben und Entscheidungen liegen unter
`regelsuche-quality-aggregate/target/reports/maven-script-verification/`.

Die AI-Prüfung ist im Vollprofil verpflichtend. Maven/JUnit verwendet die
öffentliche Originalengine des AI-Knowledge-Extractors aus der in
`config/quality/ai-knowledge-maven-policy.json` fixierten Version mit
Bytezahl und SHA-256. Ein GitHub-Packages-Login und
`AI_KNOWLEDGE_EXTRACTOR_ENABLED` sind für diesen Maven-Pfad nicht erforderlich.
Der versionierte Downloadcache liegt im konfigurierten lokalen Maven-Repository;
fehlende Offline-Artefakte oder abweichende Hashes lassen die Prüfung scheitern.
Frische Ausgaben und der Ausführungsbeleg liegen unter `target/ai-knowledge/`.
Die bestehenden Komplexitätsgrenzen und die versionierte Baseline bleiben
verbindlich.

Für die Supply Chain erzeugt Maven pro Modul einen ungefilterten
`dependency-tree.json`. Der letzte Reaktorbaustein bindet die vollständige
Modulliste, Quell-POMs und Originalgraphen und erzeugt daraus CycloneDX,
Inventar und `resolution-inputs.json`. Der anschließende echte OSV-Lauf verwendet
die eigene Maven-Vulnerability-Policy. Die Ergebnisse liegen unter
`regelsuche-quality-aggregate/target/reports/quality/supply-chain/`.
Die historischen Gradle-Policies und Scannerbelege behalten ihre frühere
Bedeutung; sie werden nicht zu aktuellen Maven-Messungen erklärt.

## Vollprofil und Reihenfolge der Entscheidungen

Der letzte Reaktorbaustein `regelsuche-quality-aggregate` erhält die bereits
erzeugten Produktberichte. Vor den langen unabhängigen Produktbauten entscheidet
er nacheinander:

1. qualifizierte Release-Readiness mit dem tatsächlichen App-Bericht;
2. Script- und Dokumentationsverträge;
3. native AI- und Maven-Supply-Chain-Prüfung;
4. Coverage gegen die eingefrorenen Modul- und Gesamtgrenzen;
5. Prüfung des installierten Python-Clients.

Diese Failsafe-Ausführungen binden jeweils `integration-test` und `verify`
zusammen in die Phase `integration-test`. Ein Fehler stoppt deshalb sofort.
Erst danach beginnt `MavenPublicReproductionIT` mit unabhängigen Maven-Produkten,
dem v5-Quellartefakt, dem tatsächlichen öffentlichen Docker-ENTRYPOINT und den
byteweisen Vergleichsprüfungen. Der normale Lebenszyklus ohne `full` behält
die verpflichtende qualifizierte Release-Readiness. Der Distributionsaudit
prüft die Archive bereits in `package`.

### Getrennte CI-Produzenten

Der Workflow startet die deklarierten Qualifikationen in unabhängigen Checkouts.
Dazu gehören die isolierten JMH- und SymPy-Aufrufe, der vollständige
Maven-Produktjob, der vollständige Git-freie Nachbau sowie die ausdrücklich
registrierten Proof-, SDK- und Forschungsprofile. Die Aufrufe sind in
[`.github/workflows/gradle.yml`](../.github/workflows/gradle.yml) sichtbar.
Der historische Dateiname bedeutet keine Gradle-Buildpflicht.

Der stabile Checkname `Checkout-local ciCheck` bleibt für Branch-Protection
erhalten. Er wird erst erfolgreich, wenn alle für das Ereignis erforderlichen
Maven-Produzenten und die abschließende Coverage-Prüfung erfolgreich waren.
Der CI-Produktjob endet nicht mit seinem oben genannten Produktreaktor:
Danach prüft er die tatsächlich ausgeführten Workbench-Image-Tests anhand
der ursprünglichen XML-Berichte, rendert die gesicherten Maven-Testberichte
und führt die gepinnte CAVA-Containerqualifikation mit `-Pcava-qualification`
aus. Diese nachfolgenden Prüfungen sind ebenfalls Teil seines Erfolgsvertrags.
Auch das autorisierte Showcase-Ereignis verlangt den vollständigen
Maven-Produktjob; dessen Showcase-Kommando läuft erst nach erfolgreicher
Produktverifikation. Die ereignisabhängigen zusätzlichen Forschungsjobs sind
im Workflow ausdrücklich abgegrenzt.

### Coverage aus tatsächlichen Maven-Messungen

Das Vollprofil bewertet die JaCoCo-XML-Dateien der in
`config/quality/coverage-policy.json` deklarierten Produktmodule. Ein fehlendes
Modul, ein veralteter Bericht oder eine unterschrittene Linien- oder Zweiggrenze
lässt die Prüfung scheitern. Maven entfernt die bisherigen lokalen
Ausführungsdaten vor jedem Modulbuild. Berichte liegen unter
`regelsuche-quality-aggregate/target/reports/coverage/`.

Für die spätere Veröffentlichung behält der Produzent die tatsächlichen
Klassen, Quellen und Ausführungsdaten unter
`<modul>/target/site/jacoco/inputs/`. Nach Übernahme des vollständigen
Maven-Artefakts nach `build/authority-evidence/maven` führt die Konvergenz aus:

```sh
mvn -B -ntp -pl regelsuche-quality -Pverify-maven-coverage -DskipTests verify
```

Dieses Profil erzwingt seine eigene Coverage-Prüfung trotz `-DskipTests`.
Eine fehlende Eingabewurzel oder fehlende Module erzeugen einen Fehler.
Der Renderer prüft die Messungen erneut und schreibt die normalen
JaCoCo-Seiten nach `public/coverage/`. Dabei werden echte Maven-Messungen
verwendet; ein alter Gradle-Bericht ersetzt keinen fehlenden Maven-Bericht.
Der isolierte SymPy-Lauf behält seinen eigenen Nachweis; die Vollreaktor-Coverage
enthält bereits den SymPy-Worker dieses Vollreaktors.

### Git-freier Maven-Vollnachbau

Der Job **Complete Git-free Maven lifecycle** baut dieselbe registrierte
Revision in einem frisch extrahierten Quellarchiv ohne Git-Metadaten. Er
verwendet das Profil `full`; es gibt dafür keinen erfundenen zweiten
Produktlebenszyklus. Die Source-Tree-Registrierung bindet Commit, Baum,
Dateien und Dateimodi. Das Archiv erhält diese Registrierung vor dem Build.

Nach erfolgreicher Registrierung und Archivprüfung läuft im Archiv:

```sh
export REGELSUCHE_PREPARATION_REVISION="<registrierter 40-stelliger Commit>"
mvn -B -ntp -Pfull verify
mvn -B -ntp -pl maven-build-contract \
  -Dregelsuche.sourceArchiveMode=true \
  -Dregelsuche.sourceArchiveContainerMode=true -DfailIfNoTests=true test
```

Der letzte Aufruf prüft die tatsächlich entstandenen Surefire- und
Failsafe-Nachweise der deklarierten Module und Containerprüfungen. Er startet
keinen zweiten Vollreaktor. Das vollständige Registrierungs- und
Extraktionsrezept steht beim Job im Workflow; ein beliebiges Verzeichnis ohne
Git-Metadaten ist noch kein verifiziertes Quellarchiv.

### Isolierte JMH-Qualifikation

Der erste Aufruf prüft Mess- und Auswertungsverträge, der zweite erzeugt die
frischen Messungen mit den unveränderten Grenzwerten. Beide müssen erfolgreich
sein. Die Faktorisierung läuft im gepinnten Container.

```sh
mvn -B -ntp -pl regelsuche-quality \
  -Dtest=JmhWarmupMigrationTest,JmhRegressionV3VerifierTest,JmhRegressionV3CliParityTest,JmhPublicationTest,JmhAllocationReportMainTest,SympyFactorizationReportTest verify && \
mvn -B -ntp --fail-at-end -Pjmh-qualification \
  -pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify
```

Die Messungen sind nacheinander und ohne weitere rechenintensive Prozesse auf
demselben Rechner auszuführen. Ein lokaler Lauf belegt keine unabhängige
Reproduktion auf einem separaten Runner. Die zugehörigen Failsafe-Messprüfungen
bleiben im zweiten Aufruf verpflichtend; `-DskipTests` ersetzt sie nicht.

## Externe Voraussetzungen

### Linux, native Dateiprüfung und GraalPy

Die Release-Evidence-Prüfung verwendet POSIX-Verzeichnisdeskriptoren mit
`O_NOFOLLOW` über die JDK-FFM-Schnittstelle. Ihr qualifizierter Pfad ist Linux
amd64 mit aktiviertem Native Access. Maven setzt das erforderliche Flag bei
den betroffenen Prüfungen. Fehlende Funktionen oder eine nicht unterstützte
Plattform führen zu `UNSUPPORTED_PLATFORM` beziehungsweise
`UNSUPPORTED_NATIVE_ACCESS`. Gewöhnliche portable Modultests sind davon
unabhängig. Details: [Release-Evidence-Integrität](release-evidence-task-reuse.md#evidence-integrity).

Die native GraalPy-SymPy-Laufzeit verwendet `python.IsolateNativeModules=true`
und benötigt unter Linux `patchelf`, um ELF-Bibliotheken für neue Kontexte zu
relokieren. Die geladenen Maven-Laufzeit- und Faktorisierungstests laufen im
Worker aus `Dockerfile.external-python`; dieser provisioniert seine gepinnte
Debian-Version selbst. Wer diese native Laufzeit ausdrücklich direkt auf dem
Host ausführt, muss dort eine passende `patchelf`-Installation bereitstellen.
Das ist eine Laufzeitanforderung dieses Pfads und keine pauschale Voraussetzung
für jeden Maven- oder App-Build. Technisches Bootstrap-Versagen ist kein
mathematisches Ergebnis.

### Docker und Python-Verifier

Docker muss für den aktuellen Benutzer erreichbar sein. Testcontainers baut
die tatsächlichen Dockerfiles und verwendet zufällige Ports. Für Imagebau und
Abhängigkeitsauflösung kann Netz benötigt werden; die ausgewerteten
öffentlichen Reproduktionsläufe sind anschließend ausdrücklich offline.

Die verbleibenden Python-Verifier laufen in den dafür gebauten Images mit
festgelegten Paketen. Ein Host-`build/verification-venv` gehört zum früheren
Gradle-Pfad und ist keine Maven-Gate-Voraussetzung. Eigenständige Aufrufe alter
Hilfsskripte können weiterhin deren separat dokumentierte Umgebung verlangen.

### Playwright direkt auf dem Host

Der reguläre Maven-Browserworker enthält seine Browserbibliotheken bereits.
Für bewusst direkt auf dem Host ausgeführte Aufnahmen oder Browsertests unter
Linux gibt es den eigenständigen Bootstrap:

```sh
mvn -B -ntp -f playwright-bootstrap/pom.xml \
  org.codehaus.mojo:exec-maven-plugin:3.5.0:java
```

Er installiert die Chromium-Hostbibliotheken der im POM festgelegten
Playwright-Version, ohne den Hauptreaktor zu kompilieren oder fachliche
Browserprüfungen auszuführen.

## Fokussierte Entwicklung

Surefire-Klassen und Methoden können gezielt ausgewählt werden:

```sh
mvn -B -ntp -pl regelsuche-core -am \
  -Dtest=StrategyCodeReferencesTest -Dsurefire.failIfNoSpecifiedTests=false test
```

Bei einem Reaktorfilter erlaubt `surefire.failIfNoSpecifiedTests=false` den
Abhängigkeitsmodulen, keine passende Testklasse zu besitzen. Im eigentlichen
Zielmodul muss der gewünschte Test wirklich ausgeführt werden. Für
verpflichtende Container- und Reproduktionsprüfungen sind die oben genannten
Maven-Module und Profile vorgesehen. Ein Unit-Testfilter kann sie nicht als
vollständig geprüft ausweisen.

## Testdaten, historische Befunde und saubere Checkouts

Fixtures gehören zum fachlichen Test oder zu einer versionierten
Experimentquelle. Zufallsbasierte Tests verwenden festgelegte Seeds und
strikte Grenzen. Kanonische Evidence enthält keine Wandzeit, temporären Pfade
oder Plattformadressen. Identische Eingaben müssen entsprechend ihrem Vertrag
semantisch gleiche oder byteidentische Ergebnisse liefern. Ein nicht
ausgeführter Fall bleibt `SKIPPED`, `UNSUPPORTED` oder `NOT_EVALUATED`.

Ein normaler Maven-Test-, Build- oder Verifikationslauf verändert keine
versionierten Quelldateien. Neue Build-Ausgaben gehören grundsätzlich unter
`target/`. Einige bestehende Java-Belegerzeuger und Benchmark-Verträge behalten
bewusst ihre benannten `build/reports`-Pfade; deren Name macht sie nicht zu
Gradle-Ergebnissen. Der Collector prüft die ausdrücklich registrierten
Eingaben und ihre Hashbindungen. Ein Dirty-Worktree-Gate wird nicht durch das
Ignorieren erzeugter Quelländerungen umgangen.

Der **historische Track-B-Replay** des früheren Tasks
`verifyComparativeBenchmarks` verwendet den exakten Validator mit konstanten
Nennern aus [Revision `c1f3a273`](https://github.com/carstenartur/Regelsuche/commit/c1f3a273d6d0a81e9862f8564729dfcf3cd35c89).
Beide Suchverfahren bestätigen 19 von 20 Fällen. Je 38 von 40 Negativprüfungen
werden ausgeführt, ohne eine falsche Regelanwendung zu finden. Die
v2-Zusammenfassung stellt diese Messung neben die beiden früheren eingefrorenen
Ergebnisse. Die erhaltenen 138.533 Bytes mit SHA-256
`1af25ae8e84e3d0e88d7fe1d3a8547b99bf35afb877e0318bfa95f0511801fdc`
bleiben ein historischer Reproduktionsvertrag. Die Maven-Reproduktion prüft
weiterhin diese ursprünglichen Bytes und erklärt sie nicht zu einer neuen
Messung des aktuellen Suchverfahrens.

## Reports und Fehlerdiagnose

| Inhalt | Aktueller Pfad |
| --- | --- |
| Unit-Tests | `<modul>/target/surefire-reports/` |
| Integrationstests | `<modul>/target/failsafe-reports/` |
| JaCoCo und zurückbehaltene Render-Eingaben | `<modul>/target/site/jacoco/` |
| Gesamt-Coverage | `regelsuche-quality-aggregate/target/reports/coverage/` |
| Qualifizierte Release-Readiness | `regelsuche-quality-aggregate/target/reports/release-readiness-qualified/` |
| Script-Assertions | `regelsuche-quality-aggregate/target/reports/maven-script-verification/` |
| Öffentliche Maven-/v5-Reproduktion | `regelsuche-quality-aggregate/target/reports/maven-public-reproduction/` |
| Native AI-Erzeugung | `target/ai-knowledge/` |
| Maven-SBOM und OSV-Läufe | `regelsuche-quality-aggregate/target/reports/quality/supply-chain/` |
| Gesammelte Qualitätsbelege | `build/reports/quality/acceptance-evidence/` |

Zuerst den ersten fachlichen Fehler und die konkrete Assertion prüfen. Danach
technische Nichtverfügbarkeit von einem mathematischen Ergebnis unterscheiden,
Inputs und Hashbindungen vergleichen und den kleinsten betroffenen Lauf
wiederholen. Ein erneuter Vollbuild ist nicht der erste Diagnoseschritt.

Bei Speicher- oder Platzproblemen die tatsächlich gestarteten JVMs und
Docker-Images messen. Maven-Abhängigkeiten liegen im konfigurierten lokalen
Repository und sollten zwischen Builds erhalten bleiben. `mvn clean` entfernt
Build-Ausgaben, nicht den Abhängigkeitscache. Die nativen AI-/Scannerdownloads
verwenden ebenfalls versionierte, hashgeprüfte Einträge im Maven-Repository.
Ein Offline-Lauf kann nur bereits vollständig vorhandene Eingaben verwenden.

## Dokumentationsaufnahmen

Aufnahmen sind ein bewusster Ausgabemodus vorhandener Browsertests. Der zu
zeigende Quellstand muss committed sein. Der normale Containerworker reicht
`regelsuche.recordDocs` nicht an seine JVM weiter und schreibt keine
versionierten Medien. Für eine ausdrückliche lokale Galerieaufnahme können
die mit Maven zusammengestellten Browserklassen direkt gestartet werden:

```sh
mvn -B -ntp -Pfull -pl regelsuche-browser-tests -am -DskipTests package
java --enable-native-access=ALL-UNNAMED \
  -Dregelsuche.recordDocs=true -Dregelsuche.repositoryRoot="$PWD" \
  -cp "regelsuche-browser-tests/target/test-classes:regelsuche-browser-tests/target/browser-lib/*" \
  org.junit.platform.console.ConsoleLauncher execute --fail-if-no-tests \
  --select-class=de.regelsuche.e2e.HistoricalConstructionBrowserTest \
  --select-class=de.regelsuche.e2e.PairReductionBrowserFlowTest \
  --select-class=de.regelsuche.e2e.PublicDiscoveryComparisonBrowserTest \
  --reports-dir=regelsuche-browser-tests/target/reports/documentation-capture
```

Dieser optionale Hostlauf benötigt zusätzlich Git, Chromium und dessen
Hostbibliotheken. Die Tests prüfen sichtbare Ergebnisse vor dem Schreiben nach
`docs/assets/screenshots/`. Jede PNG erhält eine JSON-Datei mit UTC-Aufnahmezeit,
Git-Revision, Szenario, Eingabe, Route, Viewport und PNG-Hash. Desktop- und
Mobilansicht sowie die Metadaten sind vor Übernahme gemeinsam zu prüfen.
`NativeReplaySelectionBrowserTest` besitzt zusätzliche Aufnahmen der
gebundenen Schritte und Kanten.

Die Algebra-Nachweise der Galerie haben einen eigenen Java-Generator. Nach
dem Maven-App-Package erzeugt dieser Aufruf die aktuelle exakte Suchvariante:

```sh
java --enable-native-access=ALL-UNNAMED \
  -cp "app/target/classes:$(cat app/target/runtime-classpath.txt)" \
  de.regelsuche.docs.DocsDiscoveryGalleryGenerator .
```

Er schreibt bewusst nach `docs/generated/discovery/`. Für die ursprünglichen
historischen Bytes ist stattdessen
`DocsDiscoveryGalleryGenerator --historical-application-history-v1 .` vorgesehen.
`GeneratedDiscoveryEvidenceReproducibilityTest` prüft die erhaltenen
historischen Bytes und zwei deterministische aktuelle Ausgaben getrennt.
Änderungen an sichtbaren Flows werden zusammen mit Browsertests, Handbuch und
gegebenenfalls neu aufgenommenen Medien gepflegt.

## GitHub-Grenze und weiterführende Dokumentation

`gradle.yml` ist der beibehaltene Workflow-Dateiname für Runner-Provisionierung,
Maven-Aufrufe, Zusammenführung und Veröffentlichung der erzeugten Ergebnisse.
`release.yml` bindet Maven Release Plugin sowie die GitHub-spezifischen
Tag-, Release- und Pull-Request-Schritte. Die Maven-Buildverträge prüfen diese
Grenzen; fachliche Assertions verbleiben im Checkout.

- [Aktueller Maven-Betrieb und Migrationsstand](maven-migration.md)
- [Testing-Strategie](testing-strategy.md)
- [Developer Guide](developer-guide.md)
- [Architektur](architecture.md)
- [Documentation Quality Checklist](documentation-quality-checklist.md)
