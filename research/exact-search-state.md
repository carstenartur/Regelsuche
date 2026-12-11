# Vollständige Zustände für die gewöhnliche BestFirst-Suche

## Hypothese und Fehlernachweis

Gleicher mathematischer Wert und dieselbe Menge angewandter Regeln bestimmen
noch keine identische Suchfortsetzung. Ein Quellenanbieter kann die genaue
Syntax unterscheiden; ein erlaubter BestFirst-Untertyp kann außerdem den
bisherigen Pfad bei der Sortierung auswerten.

Auf `main@e5b452111e1ed0d8057cc34e811ac760b6825235` verliert die gewöhnliche
BestFirst-Suche im neuen Regressionstest eine gültige Fortsetzung. Aus
`(a + b) + (c + 0)` führen zwei Anwendungsreihenfolgen zu `(a + c) + b` und
`a + (b + c)`. Beide Zustände haben denselben Wertschlüssel und dieselbe
Anwendungsmenge. Nur die zweite Schreibweise besitzt im deklarierten
Regelgraphen den nächsten Schritt nach `c + (a + b)`. Der frühere Index
verwirft diesen Zustand. Der bestehende zustandslokale Quotient erreicht
dagegen denselben vollständigen primitiven Pfad.

Der Gegenfall verwendet ausschließlich Assoziativität, Kommutativität und
das Entfernen der additiven Null. Er zeigt einen Fehler der Zustandsidentität
an einem offen deklarierten endlichen Graphen; er ist keine neue verblindete
Leistungsstudie.

## Umsetzung

Die normale Konstruktion wählt jetzt `EXACT_STATE_V1` (`exact-state/v1`).
Ihr lokaler Index verwendet die Wertgleichheit (`equals`) des unveränderlichen `SearchState`,
einschließlich genauer Syntax, Annahmen, Tiefe, Expansionszahl, geordnetem
Pfad und primitiver Belegfolge. Damit bleiben auch zwei Ankünfte an genau
derselben Schreibweise getrennt, wenn ihre Pfade für einen Controller
unterschiedliche nächste Schritte zulassen. Die Gleichheitsverträge eingebetteter
Belegobjekte bleiben unverändert: insbesondere ist dies keine Behauptung, alle
über beliebige Java-APIs beobachtbaren Objektdetails zu unterscheiden. Prüfung,
Herkunftsbindung und Freigabe von Belegen bleiben eigenständige Pflichten.

Identische bereits eingeplante Zustände werden zusätzlich in der Frontier
erkannt. Eine wiederholt gelieferte identische Transformation verbraucht
dadurch keinen weiteren Platz im Kandidatenbudget. Beim Entnehmen wird der
Zustand aus diesem temporären Index entfernt und in den bestehenden
Besuchsindex übernommen. Alle Tiefen-, Besuchs-, Expansions- und
Kandidatengrenzen gelten weiter.

Die beiden ausdrücklich ausgewählten historischen Richtlinien
`APPLICATION_HISTORY_V1` und `ARENA_APPLICATION_HISTORY_V1` behalten ihren
alten Ablauf. Der versionierte 96-Zeilen-Quotientenvergleich nennt seine drei
historischen Kontrollen fest, statt eine wachsende Enum-Liste zu verwenden.
Die öffentliche historische intrinsische Kalibrierung wählt außerdem ausdrücklich
`APPLICATION_HISTORY_V1`, damit ihre festgelegten Freeze- und Assessment-Dateien
bytegleich reproduzierbar bleiben. Die dort dokumentierten Befunde werden
nicht auf den neuen Standard übertragen.
Ebenso wählen die registrierte öffentliche Familientransfer-Reproduktion,
die gepinnte v2-Autopilot-Kampagne und deren Controller-Vergleich ihre
ursprüngliche `APPLICATION_HISTORY_V1` ausdrücklich. Damit reproduzieren auch
die darauf aufbauenden Fan-in- und Stage-Allocation-Vergleiche ihre
unveränderten Ergebnisdateien. Der allgemeine Aufruf `run(...)` verwendet
weiterhin `EXACT_STATE_V1`; `runPinned(...)` und `runHistorical(...)` bezeichnen
die registrierten historischen Kampagnen. Ein zusätzlicher Test vergleicht
alle zwölf Beobachtungen beider Varianten mit der direkt aufgerufenen Suche
unter ihrer ausdrücklich deklarierten Identität. Es werden keine alten
Resultate auf neue Suchbedingungen umetikettiert.
`CONTINUATION_QUOTIENT_V1` und die vorbereiteten beziehungsweise
tiefenorientierten Quotientenprofile behalten ihre eigenen deklarierten
Fortsetzungsverträge.

## Prüfung und Grenzen

Die neuen Kontrollen prüfen die verlorene Syntaxfortsetzung, die explizite
historische Reproduktion, unterschiedliche pfadabhängige Sortierungen bei
gleichem Ausdruck und gleiche noch ausstehende Kandidaten. Bestehende
Policy-Telemetrie unterscheidet weiterhin tatsächliche Aufnahmen und durch
das Kandidatenbudget nicht mehr betrachtete Vorschläge. Eine frühere
Kontrolle behandelt zwei verschiedene Pfade jetzt folgerichtig als zwei
Aufnahmen; eine zusätzliche Kontrolle prüft echte identische Dubletten.

Die Produktionsklasse und alle geänderten Suchtests werden zusätzlich mit
`-Xlint:all -Werror` kompiliert. Der bestehende öffentliche Quotientenvergleich
prüft seine ursprünglichen drei Kontrollen einschließlich unabhängigem
primitivem Replay weiter. Die vollständige Suchmodul-Suite berichtet 822 Tests:
821 erfolgreich, ein bestehender optionaler Tiefenstudientest übersprungen,
keine Fehler. Ein zusätzlicher Maven-Lauf prüft die historischen
Quotienten- und Kalibrierungsartefakte gegen ihre unveränderten SHA-256-Werte.
Die nachgelagerte Maven-Prüfung besteht mit 55 Experimenttests und zwei
historischen Discoverytests; alle 57 ohne Fehler oder Skips.
Die drei zusätzlichen historischen Vergleiche und der Live-Autopilot-Nachweis
bestehen ebenfalls. Danach wurden alle 1.423 Learning-Tests über die drei
Paketgruppen geprüft: 1.406 erfolgreich, 17 bestehende optionale Skips.
Alle 29 Autopilot-Tests bestehen ohne Skips. Auch die geänderten
Vergleichsklassen und der neue Autopilot-Test kompilieren mit
`-Xlint:all -Werror`; Daten, Hash-Vorgaben, Budgets und Assertions der
historischen Replays bleiben unverändert.

Der aktuelle Produktionsatlas bleibt bei der aktuellen Standardsuche. Sein
öffentlicher Sophie-Germain-Brückenfall zeigt die konkrete Budgetgrenze:
bei unverändert höchstens 1.000 Zuständen erreicht `EXACT_STATE_V1` nach
1.000 Zuständen die Faktorform nicht. Die historische Anwendungsidentität
findet sie in einem Lauf mit 890 Zuständen, der ausdrücklich gewählte
zustandslokale Quotient in einem Lauf mit 1.000 Zuständen; beide positiven
Pfade haben Tiefe zwei. Die strukturelle Diversität bleibt ebenfalls positiv.
Ein eigener Dreiarmtest führt alle Verfahren ohne Zielinformation aus,
spielt die positiven Pfade mit einem separat aufgebauten Referenzmatcher
nach und prüft die Endidentität mit exakten rationalen Polynomen. Das ist
ein offener Entwicklungskontrollfall, kein unabhängiger Transfernachweis.
Die laufende Atlasdiagnose wird nicht auf die frühere Identität zurückgesetzt.

Vollständige Zustände können mehr Pfade und Speicher behalten. Der Wechsel
behauptet weder allgemeine Beschleunigung noch Vollständigkeit unter den
endlichen Suchbudgets. Veränderliche versteckte Zustände eines Quellenanbieters
sind weiterhin kein durch diesen Index zertifizierter Fortsetzungsvertrag.
Ein kompakterer Quotient für weitere Controller benötigt eine eigene
Begründung seiner Beobachtungsrelation; die allgemeinen Aufgaben in #661
und #696 bleiben damit größer als diese Korrektur.

```bash
mvn -pl regelsuche-search -am test \
  -Dtest=BestFirstSyntaxContinuationTest,BestFirstContinuationQuotientTest,PolicyAwareBestFirstSearchStrategyTest,GoalAwareSearchTest,BestFirstMemoryContinuationTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Die historischen Vergleiche und der reguläre Autopilot lassen sich getrennt prüfen:

```bash
mvn -Ppublic-lifecycle-comparisons -pl regelsuche-autopilot -am test \
  -Dtest=PublicFamilyTransferComparisonTest,MiningFanInComparisonTest,StageAllocationComparisonTest,AutonomousProductionGenerationRunnerTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```


Die eingefrorene Track-F-Qualifikation wählt ebenfalls ausdrücklich ihre
historische Anwendungsidentität. Der öffentliche Qualifikationsaufruf und
`ReleaseReadinessRunner` verwenden weiterhin den aktuellen Suchstandard.
Ein direkter Vergleich aller zwölf Basissuchen und ein eigener historischer
Aufruf sichern diese Trennung. Die aktuelle [Walkthrough-Galerie v4](../autonomous-discovery-walkthrough.md#versioned-gallery-references)
wurde aus dem unveränderten öffentlichen Quellstand `eae0ce5b` in zwei neuen
JVMs erzeugt; alle 54 Ausgabedateien stimmen bytegenau überein. Frühere
Galerien und die eingefrorenen Track-F-Dateien behalten ihre Originalbytes.

Nach dieser Trennung bestehen sämtliche 186 gemeldeten Release-Tests:
180 erfolgreich, sechs bestehende bedingte Auslassungen, keine Fehler.
Alle drei geänderten Produktionsklassen und alle drei geänderten Tests,
einschließlich des Docker-Vergleichstests, kompilieren mit
`-Xlint:all -Werror`. Der Docker-Aufruf verwendet die nicht veraltete
Build-Command-Erweiterung mit demselben Dockerfile-Pfad und Baukontext.
Ein weiterer frischer JVM-Lauf nach der API-Trennung reproduziert alle
54 Dateien des sauberen Ausgangslaufs bytegleich. Der historische Track-F-
Vergleich und alle 14 bisherigen Galerie- und Referenzdateien behalten ihre
ursprünglichen Bytes. Die vollständige Container-Reproduktion bleibt eine
zusätzliche erforderliche CI-Prüfung.

## Nachgelagerte App-Verbraucher

Der vollständige Produktlauf auf `84ce7da8` deckte acht weitere Verbraucherklassen
auf: fünf fehlgeschlagene Assertions und neun fehlende Replay-Ergebnisse. Eine
lokale Java-25-/Maven-Reproduktion erhält genau diese 14 Fehler. Die Ursache ist
jeweils explizit getrennt vom ursprünglichen Fehler der Zustandsidentität:

- Die historischen Sophie-Germain-Galerie- und Macro-Replays erwarten einen
  positiven Pfad innerhalb von 160 Zuständen. Ihre Replay-Einstiege wählen nun
  `APPLICATION_HISTORY_V1`. Ein eigener aktueller Suchlauf mit demselben Budget
  erreicht weiterhin keine Folge aus Vorbereitung und Quadratdifferenz-Faktorisierung.
  Der historische positive Pfad wird mit einem separat aufgebauten Referenzmatcher
  und exakter Polynomgleichheit erneut geprüft.
- Der historische binomische Mining-Vergleich erwartet eine bestimmte bekannte
  Endform. Mit unverändertem Standardbudget von 400 Zuständen entstehen unter
  dem exakten Controller äquivalente Kandidaten mit `x*x`; die alte Form mit
  `x^2` wird nicht gefunden. Der positive Replay-Test und eine ausdrückliche
  aktuelle Negativkontrolle erhalten beide Befunde. Der allgemeine
  `RuleDiscoveryService` und der syntaxbasierte Known-Rule-Klassifikator bleiben
  unverändert.
- Der fest registrierte Track-C-Vergleich wählt seine ursprüngliche Identität
  ausdrücklich. Der allgemeine `CandidateIndependentReusableMacroAdapter` und
  sein Utility-Evaluator verwenden weiterhin `EXACT_STATE_V1`. Ein separat
  aufgebauter Referenzmatcher prüft beide Suchläufe; im rationalen Kontrollfall
  werden aktuell 24 Zustände und 42 Kandidaten statt historisch 13 und 25 besucht,
  ohne dass eine der Varianten das Ziel erreicht. Ein wiederverwendetes
  Baseline-Ergebnis ist auch an seine Suchidentität gebunden. Beide Modi stoppen
  in einer zusätzlichen Kontrolle bei unverändert fünf Zuständen.
- `DocsDiscoveryGalleryGenerator.historicalReplay()` reproduziert die bereits
  veröffentlichte Algebra-Galerie bytegleich. Die gewöhnliche Konstruktion und
  `DiscoveryBenchmarkExecutor` bleiben aktuell; zwei neue Generierungen sind
  untereinander bytegleich und unterscheiden sich von den historischen Belegen.
  Die CLI wählt den alten Modus ausschließlich mit
  `--historical-application-history-v1`. Der README-Vertrag folgt der bereits
  veröffentlichten aktuellen Walkthrough-Galerie v4.

Die historischen Artefakte, ihre Assertions und sämtliche Suchbudgets bleiben
unverändert. Die geänderten App-Quellen und Tests werden zusätzlich mit
`-Xlint:all -Werror` übersetzt. Dabei wurden die bereits vorhandenen
package-private Typen `ScenarioRule` und `ScenarioRuleStatus` mit unveränderten
Deklarationen in gleichnamige Quelldateien verschoben; ihre Zugriffe erzeugen
damit keine `auxiliaryclass`-Warnungen mehr.

## Eingefrorene Vergleichspublikation

Der unveränderte Publikationsprüfer lehnt mit dem neuen normalen Suchcontroller
zunächst `comparative-v2/legacy.json.gz` ab. Bei vollständiger Ausführung aller
71 Ergebniszeilen unterscheiden sich vier interne Simplifikationsmessungen:
`constant-fraction` besucht 17 statt 15 Zustände, `identity-collapse` 80 statt
64; die gezählten Kosten ändern sich außerdem bei `factor-cancellation` und
`square-folding`. Nach ausdrücklicher historischer Reproduktion dieses Teils
weist derselbe Prüfer auch den geänderten Shared-Fragment-Bericht zurück.
Hier unterscheiden sich ausschließlich Arbeitszähler in drei BestFirst-Zeilen:
`neutral-composition` besucht 16 statt 8 Zustände, `ordered-subtraction` und
`square-folding` jeweils 5 statt 4. Die Ergebnisformen, primitiven Replays und
sämtliche EqSat-Zertifikate bleiben gleich. Diese Unterschiede sind erwartete
Folgen verschiedener Suchidentitäten; sie werden nicht durch neue Budgets
oder geänderte Soll-Dateien verdeckt.

`ComparativeBenchmarkRunner.historicalPublication()` und
`SharedFragmentRewriteBenchmark.canonicalHistoricalReport()` benennen nun
die ursprünglichen Verträge. Nur der eingefrorene `--public`-Writer verwendet
sie. `system()`, der normale Shared-Fragment-Aufruf und der parameterlose
AStar-Konstruktor behalten ihre aktuellen Standards. Ein ausdrücklicher
AStar-Konstruktor erlaubt die historische Richtlinie; der Syntaxgegenfall
bleibt im aktuellen Modus positiv und im historischen Modus negativ.

Die vier betroffenen aktuellen Vergleichskonfigurationen binden ihre
Suchidentität in die Backendversion und damit in den Konfigurationshash.
Ihre vollständigen Informations- und Budgetmanifeste stimmen mit den
historischen Kontrollen überein. Der aktuelle Shared-Fragment-Bericht nennt
`pathIdentity: exact-state/v1`; der historische Bericht behält die bisherigen
Bytes ohne neues Feld. Der Regressionstest vergleicht seinen vollständigen
Inhalt mit den dekomprimierten Originalbytes. Normale BestFirst-, AStar- und
Beam-Vergleiche werden zusätzlich gegen separat konstruierte Standardcontroller
geprüft. Historische Messungen sind weiterhin keine Leistungsbehauptung über
die heutigen Standards.

Die gezielte Java-25-/Maven-Prüfung besteht mit 49 Tests ohne Fehler oder
Auslassungen. Zwei frische produktive `--public`-Aufrufe mit SymPy 1.14.0 und
Z3 4.8.12 führen alle 71 Ergebniszeilen aus, prüfen sämtliche eingefrorenen
Bindungen und erzeugen dieselben 152 Dateien bytegenau. Alle ursprünglichen
Eingabedateien bleiben unverändert. [Gebundene Quittung und Originalfehler](../../ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-publication/README.md)
enthalten Quellen, Befehle und Werkzeugversionen; der zusätzliche Hosted-Lauf
bleibt ein eigener Integrationsnachweis.

## Aktuelle Capability-Bindungen

Bei der Integration mit Main `b0a98fea417a5e3e7d73899ae745179faea1abea`
wird die laufende Capability-Matrix erneut aus den tatsächlichen Release- und
Domain-Erzeugern abgeleitet. Der ursprüngliche `--check` lehnt ihre veralteten
Release-Bindungen ab. Ein frischer Hidden-Rule-Pilot, die qualifizierte
Release-Ausführung und drei saubere Domain-Läufe liefern die Eingaben; der
unabhängige Java-Release-Prüfer und die Prüfung der ursprünglichen
Domain-Exporte akzeptieren diese Artefakte.

Der neu erzeugte Release-Run hat den Content-Hash
`sha256:ca0eb8a7493743fd2d4da0afed825f77d180d9844dc47dfdc22b057f4c594cf7`.
Er stimmt mit der bereits unabhängig protokollierten
[Hosted-Ausführung von #1645](https://github.com/carstenartur/Regelsuche/actions/runs/48710071288/job/149731535917)
überein. `scripts/generate-capability-status.py` erneuert ausschließlich die
beiden Release-Roots, deren abgeleitete Bindungen und den Inhaltshash in den
aktuellen generierten Dateien. Alle 14 Status-, Claim-, Notiz- und
Blocker-Angaben, die Domain-Roots und die Implementierungsverträge bleiben
unverändert. Der anschließende Generatoraufruf mit `--check --check-docs`
und `scripts/verify-capability-status.py` mit `jsonschema==4.25.1` bestehen.

Die gezielte Java-25-/Maven-Prüfung dieses integrierten Quellstands umfasst
51 erfolgreiche Tests ohne Auslassungen: 45 Such-, Controller-, Autopilot-,
Release- und historische Publikationskontrollen sowie sechs App- und
Hidden-Rule-Kontrollen. Die eingefrorenen Vergleichsdateien werden nicht
regeneriert. Die Capability-Regeneration begründet keine neue
Leistungsbehauptung; ein vollständiger Hosted-Lauf bleibt ein eigener
Integrationsnachweis.
