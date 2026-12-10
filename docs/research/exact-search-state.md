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
