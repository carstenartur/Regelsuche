# Testing und Verifikation

Regelsuche besitzt einen repositoryweiten Verifikationsvertrag, der unabhängig
von GitHub Actions aus einem normalen Checkout ausführbar ist. Testauswahl,
Fixtures, Assertions, Evidence-Prüfung und Erfolgsentscheidung liegen in
Gradle, JUnit und den versionierten Skripten des Repositorys.

## Welcher Task ist der richtige?

| Ziel | Befehl | Typische Dauer und Voraussetzungen |
| --- | --- | --- |
| schneller Modultest | `./gradlew :<modul>:test` | JDK 25; für `regelsuche-math-sympy` unter Linux zusätzlich `patchelf` |
| Anwendungstests | `./gradlew :app:test` | JDK 25 |
| Browserfluss | `./gradlew :app:e2eTest` | JDK 25, Chromium/Playwright |
| Containerintegration | `./gradlew :app:dockerE2eTest` | JDK 25, Docker |
| alle Gradle-Testschichten | `./gradlew test` | JDK 25, je nach Tests Docker/Tools und unter Linux `patchelf` |
| Tests plus Vertragsprüfung | `./gradlew check` | JDK 25, Python-`venv`, unter Linux `patchelf` |
| strikte Reproduktion | `./gradlew fullCheck` | zusätzlich Docker, externe Solver und unter Linux `patchelf` |
| autoritativer CI-Lebenszyklus | `./gradlew --no-configuration-cache ciCheck` | vollständige CI-Toolchain einschließlich `patchelf` |

`allTests` ist ein expliziter Alias für `test`.

## Testschichten

### Modul- und Komponententests

Jedes Java-Modul besitzt JUnit-5-Tests für seine fachliche Verantwortung. Diese
Tests sollen schnell, deterministisch und frei von nicht benötigter
Infrastruktur sein.

Die portablen SymPy-Tests laufen mit
`mvn -pl regelsuche-math-sympy -am verify`. Das Vollprofil führt die gesamte
ursprüngliche Suite einschließlich GraalPy-Kaltstart, Timeout-Erholung und
CPython-Kontrolllauf in einem per Digest fixierten Linux-Container aus.

```bash
mvn -Pfull -pl regelsuche-math-sympy -am verify
```

Jede Testklasse erhält eine frische JVM mit JaCoCo-Instrumentierung. Maven
erhält je Klasse das JUnit-XML und beide Ausgabeströme unter
`regelsuche-math-sympy/target/reports/sympy-runtime/`. Die JaCoCo-Daten des
Workers fließen in den regulären Modulbericht unter `target/site/jacoco/` ein.
Im direkten Vergleich von CI-Lauf 44812027827 führten beide Produzenten alle
24 Testmethoden in neun Klassen ohne Skip aus. Die sechs JaCoCo-Zählerarten
waren identisch, einschließlich 638 erfasster Linien und 228 erfasster Zweige.
Der eigenständige CI-Job verwendet seither ausschließlich den Maven-Worker.

### Browser-E2E

`:app:e2eTest` startet eine reale lokale Workbench auf einem zufälligen Port und
steuert Chromium mit Playwright. Die Tests prüfen sichtbare Nutzerflüsse,
Zustände, Downloads und semantische Darstellung.

Das Maven-Vollprofil startet dieselben Browser- und Screenshot-Tests in dem
per Digest fixierten Playwright-Image aus der visuellen Richtlinie. Für einen
gezielten Lauf mit Docker, JDK 25 und Maven gilt

```bash
mvn -Pfull -pl regelsuche-browser-tests -am verify
```

Der Worker startet die echte Workbench und vergleicht sieben versionierte PNG-Baselines.
Vier Bilder zeigen Demo, Replay, Graph-Inspector und Graph-Overlay. Drei weitere
zeigen den gespeicherten Replay-Schritt, den Regelradar und die Beweisverpflichtung
für denselben Kandidaten und dieselbe Kante eines im Browser gestarteten nativen Laufs.
Der Host erhält JUnit-XML,
Screenshots, Standardausgabe und das vollständige Evidence-Archiv unter
`regelsuche-browser-tests/target/reports/browser/`. Eine fehlende Docker-Runtime,
fehlende Vergleichsbilder, abgebrochene Tests und Pixelabweichungen über der
versionierten Toleranz lassen den Lauf fehlschlagen.

### Container-E2E

`:app:dockerE2eTest` baut und startet die tatsächlichen Projektimages über
Testcontainers. PostgreSQL-, Proof- und Runtime-Integration werden mit
zufälligen Host-Ports und ohne GitHub-Service-Container geprüft.

### Externe Solver

Solver-Tests verwenden echte ausführbare Backends, wenn der jeweilige Vertrag
dies verlangt. Technische Nichtverfügbarkeit bleibt von mathematischer
Refutation oder Bestätigung getrennt.

Für die reale Lean- und SMT-Prüfung startet das Maven-Vollprofil einen
Linux-amd64-Worker mit Lean 4.19.0, Z3 4.8.12 und cvc5 1.0.3. Darin laden
zwei unabhängige Lake-Projekte denselben fixierten Mathlib-Commit. Die
16 bisherigen Proof-Testklassen laufen gegen die gepackte Java-Anwendung.
Die Solver beantworten zusätzlich je eine erfüllbare und unerfüllbare
SMT-LIB-Eingabe. Die eigenständige Qualifikation läuft mit

```bash
mvn -Pchecked-proofs -pl regelsuche-proof-tests -am verify
```

`regelsuche-proof-tests/target/reports/checked-proof/` enthält die beiden
Lake-Manifeste, die JUnit-Nachweise, Solver-Eingaben und -Antworten sowie
Archive der Proof-Versuche beider Module. Das CI führt die gepinnte
Docker-Qualifikation neben der bisherigen Solver-Qualifikation aus.

### Evidence- und Vertragsverifier

Gradle-Tasks und Skripte prüfen unter anderem:

- JSON-Schemas, strikte Codecs und kanonische Serialisierung;
- Hashbindungen, Lineage und Manifestvollständigkeit;
- Ressourcenbilanzen und mandatory evaluations;
- Split-, Leakage- und Informationsparitätsregeln;
- Capability- und Claim-Konsistenz;
- Plugin-Artefakt-, Index- und Trust-State-Verträge;
- byteidentische Gradle-/Container-Reproduktion;
- Dokumentationslinks, Mathematik und generierte Seiten;
- die semantische Schlankheit der GitHub-Workflows.

## Die vier Repository-Lebenszyklen

### `test`

```bash
./gradlew test
```

Führt alle Gradle-`Test`-Tasks aus. Dazu gehören je nach Modul auch Browser- und
Container-Testquellen. Bedingte Infrastruktur wird innerhalb der JUnit-Verträge
klassifiziert.

### `check`

```bash
./gradlew check
```

Ergänzt Tests um checkout-lokale Konsistenz- und Evidence-Prüfungen. Dieser Task
ist der normale Merge-Gate für Änderungen ohne vollständige externe
Reproduktionspflicht.

### `fullCheck`

```bash
./gradlew fullCheck
```

Ergänzt `check` um strikte Docker-, Solver-, Benchmark- und
Reproduktionsverträge. Er darf externe Infrastruktur voraussetzen und soll bei
fehlender Pflichtinfrastruktur nicht stillschweigend erfolgreich sein.

### `ciCheck`

```bash
./gradlew --no-configuration-cache ciCheck
```

Ist der vollständige autoritative Verifikationsaufruf eines normalen Checkouts.
Er führt den gesamten Repositoryvertrag aus und erzeugt zusätzlich die
veröffentlichbaren Coverage-, Test-, Benchmark- und Dokumentationsartefakte.

Ein roter GitHub-Lauf muss vom selben Commit mit diesem Befehl reproduzierbar
sein. GitHub-spezifische Veröffentlichungsjobs dürfen das Ergebnis nicht
verändern.

### Parallele CI-Autoritäten ohne reduzierte Aussagekraft

Bei normalen `push`- und `pull_request`-Läufen verkürzt GitHub Actions
 ausschließlich die Wandzeit des vollständigen Checkout-Vertrags. Vier
unabhängige, frische Checkouts beginnen gleichzeitig:

1. die checkout-lokale Gradle-Korrektheitsautorität ohne doppelte JMH- und
   geladene SymPy-Laufzeitarbeit;
2. den isolierten Maven-JMH-Lauf für 29 Latenzmessungen, sechs Allokationsmessungen und 42 Faktorisierungsfälle;
3. die vollständige SymPy-Laufzeit- und JaCoCo-Prüfung im gepinnten Maven-Worker
   auf einem eigenen Runner;
4. der vollständige Maven-Produkt- und Docker-Vertrag.

Der Showcase-Train-Freeze-Lauf über das `create`-Ereignis verwendet dagegen
nur Gradle, JMH und SymPy. Der Maven-Produkt-/Docker-Job ist für dieses Ereignis
bewusst nicht erforderlich; der Konvergenzcheck behandelt diese Ausnahme
explizit und weiterhin fail-closed.

Die Delegation der SymPy-Laufzeittests ist doppelt fail-closed: Sowohl die
Gradle-Property als auch der Workflow-Autorisierungsmarker müssen vorhanden
sein. Ein normaler lokaler `ciCheck` besitzt keinen solchen Marker und bleibt
deshalb vollständig.

Der stabile erforderliche Check `Checkout-local ciCheck` wird erst erfolgreich,
wenn alle für das Ereignis erforderlichen Produzenten erfolgreich waren. Danach
führt ein eigener Konvergenzschritt den isolierten SymPy-JaCoCo-Bericht mit der
projektparallelen Coverage zusammen und wendet den unveränderten
repositoryweiten Coverage-Verifier an. Kein Benchmark, Test, Threshold oder
negativer Ausgang wird durch die Parallelisierung entfernt. Zwischen den
Produzenten werden keine Build-Ausgaben wiederverwendet; nur abgeschlossene
Evidence-Artefakte gelangen in die Konvergenz.

### Native Coverage im Maven-Vollprofil

Der letzte Reaktorbaustein wertet die JaCoCo-XML-Dateien der 23 Produktmodule
gegen `config/quality/coverage-policy.json` aus. Maven entfernt die lokalen
Ausführungsdaten vor jedem Modulbuild. Ein fehlendes Modul, ein veralteter
Bericht, ein zusätzlicher erfasster Produktbaustein oder eine unterschrittene
Linien- oder Zweiggrenze lässt die Verifikation fehlschlagen. Der native
Bericht liegt unter `regelsuche-quality-aggregate/target/reports/coverage/`.
Die aus Gradle und isolierter SymPy-Ausführung zusammengeführten Vergleichsdaten
bleiben zur laufenden Qualifikation gesondert verfügbar.

### Git-freier Maven-Vollprofil-Nachbau

Der CI-Job **Complete Git-free Maven lifecycle** startet parallel zu
**Complete Maven product and Docker authority** auf einem eigenen Runner.
Er registriert dieselbe CI-Revision und extrahiert sie mit `git archive` in
ein frisches Verzeichnis **ohne `.git`**. Dort wird der ungefilterte Maven-Reaktor mit
`mvn -Pfull verify` geprüft; nicht nur eine ausgewählte `-pl`-Teilmenge.
Die tatsächliche Checkout-Revision wird für die vorhandenen
Vorbereitungstests ausdrücklich mit `REGELSUCHE_PREPARATION_REVISION`
übergeben, statt sie im Archiv zu erfinden.

Erst **nach** der Maven-Ausführung prüft ein getrennter JUnit-Lauf die
Surefire-Berichte der fünf deklarierten Kernmodule und die ausgeführten
PostgreSQL-/Neo4j-/Docker-Tests aus Failsafe. Fehlende, ausschließlich
übersprungene oder fehlgeschlagene Nachweise gelten nicht als Erfolg.
Die Repository-Vertragsprüfung lehnt eine Rückkehr zum selektiven
Quellarchiv-Replay und das Abschalten der Prüftests ab. Der Pflichtcheck
`Checkout-local ciCheck` wartet bei regulären Läufen auf beide Maven-Jobs
und verlangt für beide einen erfolgreichen Abschluss.

Dieser Nachbau ist ein **zusätzlicher Reproduktionsnachweis**: Die
verbleibenden Gradle-, Python-/Shell- und Host-Autoritäten sind noch nicht
entfernt. Solange diese bestehen, ist `mvn -Pfull verify` noch **nicht**
die alleinige autoritative CI-/Release-Lifecycle-Entscheidung.

## Externe Voraussetzungen

### Playwright auf Linux

```bash
mvn --batch-mode --no-transfer-progress -f playwright-bootstrap/pom.xml \
  org.codehaus.mojo:exec-maven-plugin:3.5.0:java
```

Der eigenständige, auf Playwright 1.65.0 festgelegte Maven-Bootstrap installiert
Chromium-Hostbibliotheken, ohne den Hauptreaktor zu kompilieren. Das ist nur
eine Vorbereitung; die fachlichen Tests und Qualitätsentscheidungen bleiben
separat. Bis zur vollständigen Migration ist die CI weiterhin gemischt.

### GraalPy-Isolation nativer Module auf Linux

Der eingebettete SymPy-Adapter setzt `python.IsolateNativeModules=true`, damit
ein nach Timeout verworfener GraalPy-Context innerhalb derselben JVM sicher
durch einen neuen Context ersetzt werden kann. GraalPy kopiert und relokiert
dazu native ELF-Bibliotheken und startet hierfür das Hostwerkzeug `patchelf`.

Unter Ubuntu 22.04 entspricht die von CI und Release verwendete Toolchain:

```bash
sudo apt-get update
sudo apt-get install -y --no-install-recommends \
  patchelf=0.14.3-1 \
  python3-venv \
  z3=4.8.12-1
```

Diese Installation provisioniert nur die Hostwerkzeuge. Die Testauswahl,
Erfolgsentscheidung und mathematische Prüfung bleiben vollständig im Checkout.
Fehlt `patchelf`, muss der GraalPy-Bootstrap technisch fehlschlagen; der Fall
darf nicht als mathematische Nichtzerlegbarkeit umgedeutet werden.

### Docker

Der Docker-Daemon muss für den aktuellen Benutzer erreichbar sein. Tests
verwenden Testcontainers, bauen die realen Dockerfiles und vergeben zufällige
Ports.

### Python-Verifier

Die gepinnte Umgebung wird unter `build/verification-venv` erzeugt. Verifier
starten Gradle nicht rekursiv, sondern prüfen die im selben Taskgraphen erzeugten
Artefakte.

Der Release-Readiness-Verifier benötigt zusätzlich POSIX-Verzeichnisdeskriptoren
mit `O_NOFOLLOW`; diese Dateigrenze ist unter Linux kontrolliert. Ohne die
erforderlichen Funktionen endet er ausdrücklich mit `UNSUPPORTED_PLATFORM`,
auch im aggregierten `check`-Pfad. Ein nicht unterstütztes System erhält keine
erfolgreiche Qualifikation. Gewöhnliche Java-Modultests sind davon unabhängig;
Windows und andere nicht ausgeführte Plattformen sind für diesen Verifier nicht
qualifiziert. Details stehen bei der
[Release-Evidence-Integrität](release-evidence-task-reuse.md#evidence-integrity).

### AI-Knowledge-Vertrag

Der optionale Vertrag wird explizit aktiviert:

```bash
GITHUB_ACTOR=<github-user> \
GITHUB_TOKEN=<package-read-token> \
AI_KNOWLEDGE_EXTRACTOR_ENABLED=true \
  ./gradlew --no-configuration-cache ciCheck
```

Für die gemeinsame Entwicklung kann ein lokaler Checkout eingebunden werden:

```bash
AI_KNOWLEDGE_EXTRACTOR_ENABLED=true \
  ./gradlew --no-configuration-cache \
  -PuseLocalAiKnowledgeExtractor=true \
  -PaiKnowledgeExtractorCheckout=../ai-knowledge-extractor \
  ciCheck
```

## Fokussierte Ausführung

Einzelne Klassen oder Methoden lassen sich mit dem normalen Gradle-Filter
starten:

```bash
./gradlew :app:dockerE2eTest \
  --tests de.regelsuche.dockere2e.ScientificDiscoveryPostgresE2ETest

./gradlew :regelsuche-solver-portfolio:test \
  --tests de.regelsuche.solver.portfolio.Z3SmtSolverBackendTest.systemZ3ReturnsRealProofObject
```

Repositoryweite JUnit-Tags:

```bash
./gradlew test -PincludeTestTags=external-prover
./gradlew test -PexcludeTestTags=external-prover
./gradlew test -PexcludeTestTags=external-prover,slow
```

Die JMH-Qualifikation erfolgt direkt über die beiden Maven-Aufrufe des
isolierten CI-Jobs. Beide Aufrufe müssen erfolgreich sein; der erste prüft die
Mess- und Auswertungsverträge, der zweite führt die frischen Messungen mit
unveränderten Grenzwerten aus. JDK 25 und Maven 3.9 werden vorausgesetzt.

```bash
mvn --batch-mode --no-transfer-progress -pl regelsuche-quality -Dtest=JmhWarmupMigrationTest,JmhRegressionV3VerifierTest,JmhPublicationTest,JmhAllocationReportMainTest,SympyFactorizationReportTest verify &&
mvn --batch-mode --no-transfer-progress --fail-at-end -Pjmh-qualification -pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify
```

Die Aufrufe sind nacheinander und ohne weitere rechenintensive Prozesse auf
demselben Rechner auszuführen. Ein lokaler Lauf belegt keine unabhängige
Reproduktion auf einem separaten Runner. Der bisherige JMH-Shell-Wrapper
wird nicht mehr benötigt. Der Gradle-Kompatibilitätstask bleibt bis zur
vollständigen Migration in #749 erhalten.

Weitere fokussierte Verträge (noch Gradle-Kompatibilitätspfade):

```bash
./gradlew verifyPluginArtifactIndexEvidence
./gradlew verifyPluginArtifactTrustEvidence
./gradlew verifyPluginTrustStoreRevisionEvidence
./gradlew verifyComparativeBenchmarks
./gradlew verifyDiscoveryChallengeDevelopmentPilots
```

Convenience-Skripte dürfen lediglich an diese checkout-eigenen Tasks delegieren.

Der Track-B-Replay von `verifyComparativeBenchmarks` verwendet den exakten
Validator mit konstanten Nennern aus [Revision `c1f3a273`](https://github.com/carstenartur/Regelsuche/commit/c1f3a273d6d0a81e9862f8564729dfcf3cd35c89).
Beide Suchverfahren bestätigen 19 von 20 Fällen. Je 38 von 40 Negativprüfungen
werden ausgeführt, ohne eine falsche Regelanwendung zu finden. Die v2-Zusammenfassung
führt diese Messung neben den beiden früheren eingefrorenen Ergebnissen auf.
Checkout und gepinnter Container müssen die 138.533 Bytes des neuen Berichts
mit SHA-256 `1af25ae8e84e3d0e88d7fe1d3a8547b99bf35afb877e0318bfa95f0511801fdc`
bytegleich reproduzieren.

## Testdaten und Determinismus

- Fixtures gehören zum fachlichen Test oder zu einer versionierten
  Experimentquelle im Repository.
- Zufallsbasierte Tests verwenden retained Seeds und strikte Grenzen.
- Kanonische Evidence enthält keine Wandzeit, temporären Pfade oder
  Plattformadressen.
- Wiederholte Läufe mit identischen Eingaben müssen semantisch identische,
  bei entsprechendem Vertrag byteidentische Ergebnisse liefern.
- Ein nicht ausgeführter Fall bleibt `SKIPPED`, `UNSUPPORTED` oder
  `NOT_EVALUATED`; er wird nicht aus einer Gesamtzahl entfernt.

## Checkout-Sauberkeit

Ein normaler Test-, Build- oder `ciCheck`-Lauf darf keine tracked Quelldatei
verändern. Abhängigkeitsabgeleitete Ressourcen, generierte Reports und
Zwischenergebnisse gehören unter `build/` oder in einen ausdrücklich
versionierten, separat geprüften Generierungsworkflow.

Ein Dirty-Worktree-Gate darf nicht durch Ignorieren erzeugter Änderungen
umgangen werden. Zuerst ist zu klären, warum ein Build in den Source Tree
schreibt.

## Reports und Diagnoseartefakte

Bei einem Fehler zuerst den kleinsten fehlschlagenden Task und dessen Artefakte
prüfen:

- JUnit XML und HTML unter `<modul>/build/test-results` und
  `<modul>/build/reports/tests`;
- JaCoCo unter `<modul>/build/reports/jacoco`;
- Verifier-Ausgaben und Manifeste unter `build/` beziehungsweise den
  modulspezifischen Reportverzeichnissen;
- Containerlogs in den Testreports;
- zentralen CI-Log unter `build/logs/ci-check.log`.

### Triage-Reihenfolge

1. erster fachlicher Fehler;
2. fehlgeschlagener Task und konkrete Assertion;
3. technische Infrastruktur oder mathematisches Ergebnis unterscheiden;
4. kanonische Inputs, Hashes und Ressourcenbilanz vergleichen;
5. erst danach einen Fix an Test oder Implementierung vornehmen.

## Dokumentationsaufnahmen

Screenshots und Videos sind ein bewusster Ausgabemodus derselben Browser-Tests:

```bash
./gradlew :app:e2eTest -Pregelsuche.recordDocs=true
```

Die Desktop- und Mobilaufnahmen der [Galerie](demo-gallery.md) lassen sich
gezielt mit den folgenden Tests erneuern. Der getestete Quellstand muss als Commit
vorliegen. Die Tests prüfen sichtbare Ergebnisse in der laufenden Workbench,
bevor sie die PNG-Dateien unter `docs/assets/screenshots/` schreiben.

```bash
./gradlew --no-configuration-cache :app:e2eTest -Pregelsuche.recordDocs=true \
  --tests de.regelsuche.e2e.HistoricalConstructionBrowserTest \
  --tests de.regelsuche.e2e.PairReductionBrowserFlowTest \
  --tests de.regelsuche.e2e.PublicDiscoveryComparisonBrowserTest
```

Zu jeder Galerie-PNG gehört eine gleichnamige JSON-Datei mit Aufnahmezeit in
UTC, Git-Revision, Szenario, Eingabe, Route, Viewport und SHA-256 der PNG-Datei.
Prüfe nach der Aufnahme die Desktop- und schmale Ansicht sowie die Zuordnung
der Metadaten zu den Bildern.

`NativeReplaySelectionBrowserTest` prüft zusätzlich das Auswählen gebundener
Schritte und Kanten im nativen Dossier. Der optionale Aufnahmemodus zeichnet
diese Bedienkontrollen separat auf.

Ein normaler `ciCheck` aktualisiert keine Dokumentationsmedien. Änderungen an
sichtbaren Flows müssen UI, Browser-E2E, Handbuch und gegebenenfalls Screenshots
gemeinsam aktualisieren.

Die Algebra-Nachweise der Galerie haben einen eigenen Generierungsschritt.
`./gradlew :app:generateDiscoveryGallery` schreibt die Detailseite und ihre
Artefakte unter `docs/generated/discovery/`. Der Regressionstest prüft, dass
der Lauf die redaktionelle [Workbench-Galerie](demo-gallery.md) erhält.
Die dort erhaltenen ursprünglichen Nachweise werden ausdrücklich mit
`DocsDiscoveryGalleryGenerator.historicalReplay()` beziehungsweise dem CLI-Flag
`--historical-application-history-v1` reproduziert. Die gewöhnliche Generierung
verwendet die aktuelle exakte Suchidentität. Der Maven-Test
`GeneratedDiscoveryEvidenceReproducibilityTest` prüft sowohl die unveränderten
historischen Bytes als auch zwei deterministische aktuelle Ausgaben und ihre
abweichenden Suchbelege.

## GitHub-Grenze

Unter `.github/workflows/` verbleiben nur Plattformadapter:

- `gradle.yml` provisioniert unabhängige Runner, ruft ausschließlich
  checkout-eigene Autoritäten auf, konvergiert deren Evidence und veröffentlicht
  bereits erzeugte Ergebnisse;
- `release.yml` führt GitHub-spezifische Tag-, Release- und Pull-Request-
  Operationen aus.

`verifyWorkflowSemantics` blockiert workfloweigene Assertions, alternative
Testauswahl und fachliche Parallelpipelines.

## Siehe auch

- [Testing-Strategie](testing-strategy.md)
- [Developer Guide](developer-guide.md)
- [Architektur](architecture.md)
- [Documentation Quality Checklist](documentation-quality-checklist.md)
