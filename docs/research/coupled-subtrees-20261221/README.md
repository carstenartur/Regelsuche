# Gekoppelte Teilbäume und numerische Stabilität · 21. Dezember 2026

Vergleich mit #1769 (`1cc3af5f57585235be303c3d8646c5d499fb75a5`). Zwei neue, einzeln zuschaltbare Kandidatenquellen liegen im Mathematikkern. Die Standardauswahl bleibt unverändert.

## Was bereits vorhanden ist

| Komponente | Bestehende Funktion und Grenze |
|---|---|
| RecursiveFormulaSearch, ScientificFragmentArchive | Mutation und Wiederverwendung von Teilbäumen. Das liefert keine systematische Paarprüfung. |
| NestedSeparableFits, NestedCoordinateSearch | Regression getrennter Blöcke und Suche nach inneren Koordinaten |
| NestedDecompositionCandidates | Rückwärtszerlegung, begrenzte Umkehrketten und Regression auf vordefinierten Merkmalen, darunter bereits einzelne Produkte mehrerer Funktionen |
| StableFormulaCandidates | Weitere, numerisch günstigere Darstellungen, etwa zum Vermeiden einer Exponentialfunktion |
| ScientificFormulaConditioning | Diagnose lokaler Fehlerverstärkung im nativen Ausdrucksbaum. Die Diagnose greift von sich aus nicht in die Modellwahl ein. |

## Ergänzungen

**Gekoppelte Teilbäume.** `coupled-subtrees` bildet bis zu 192 Zweige aus einzelnen Variablen und transformierten Paaren. Es prüft paarweise gewichtete Summen und skalierte Produkte unter fünf äußeren Funktionen (Identität, Sinus, Tanh, Exponentialfunktion, Arkustangens). Variablen dürfen in beiden Zweigen vorkommen. Für die Projektion werden 24 gleichmäßig über die Anpassungszeilen verteilte Werte auf euklidische Norm eins skaliert. Bei nahezu linear abhängigen Spalten entfällt die zweispaltige Regression. Jede zurückgegebene Formel wurde auf allen Anpassungspunkten geprüft. Die gemeinsame Pipeline kann ihre Parameter anschließend verändern.

Die Reihenfolge der Merkmale spielt unter der Breitenbegrenzung eine Rolle. Das Verfahren sucht ein Paar von Teilbäumen unter einer gemeinsamen äußeren Operation. Eine beliebige Anzahl rekursiv verschachtelter Verzweigungen deckt es damit nicht ab.

**Bereichsprüfung.** `guarded-decomposition` ersetzt im Vergleich die gemischte Zerlegung. Diese Variante und die gekoppelte Suche prüfen jeden Vorschlag vor der gemeinsamen Anpassung. Für jede veränderliche Achse werden die beiden extremen Trainingszeilen um jeweils 20 % der beobachteten Spannweite nach außen verschoben. Alle anderen Koordinaten bleiben erhalten. Nicht endliche Werte oder ein Betrag über dem Millionenfachen des maximalen Zielbetrags führen zur Ablehnung. Das Verfahren verwendet ausschließlich Anpassungsdaten.

Der Test ist eine Heuristik. Er kann bei korrektem steilem Wachstum oder einer Definitionsgrenze zu streng sein. Instabilitäten zwischen den Proben, nach der Anpassung und bei anderen Quellen bleiben möglich. Die Prüfung wurde mit Kenntnis des historischen Ausreißers entworfen. Seine Behebung ist deshalb ein Regressionstest.

## Versuchsaufbau

* Die historische Teilmenge enthält 444 Fälle aus 171 Familien. Zusätzlich wurden 64 neue Strukturgruppen aus dem [öffentlichen ERBench-Trainingskorpus](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f) mit je zwei Ziehungen verwendet. Die Gruppierung schließt die sechs früheren Gruppenmengen aus. Alle 128 Ein- und Ausgabepaare wurden gegen den Generator geprüft. Mehrere Ziehungen derselben Familie sind abhängig.
* 16 vorab festgelegte Zweigkombinationen liefern je zwei saubere und eine im Training verrauschte Ziehung (Gaußrauschen mit Standardabweichung 0,0001). Acht weitere Gruppen mit veränderten inneren Koeffizienten und zusätzlichen Verknüpfungen liefern 24 Fälle außerhalb der direkten Schablonen. Die erste Koordinate liegt extern außerhalb des Trainingsintervalls. Acht weitere Gruppen mit je drei Ziehungen testen stark negative Eingaben und eine deutliche Bereichsverschiebung. Diese gezielten Tests messen die Abdeckung der gewählten Konstruktionen.
* Alle Varianten nutzen dieselben Eingaben, dieselbe Auswahl `parsimonious().or(result::best)` und dieselben Obergrenzen. Pro Aufruf gelten 30 Sekunden kooperative Frist, 20 Millionen Generierungs- und 20 Millionen Anpassungseinheiten, bis zu 768 Kandidaten und 63 Knoten pro Formel. Jede JVM verwendet einen aktiven Prozessor und maximal 768 MiB Heap. Die Laufzeit wurde nicht als Zielgröße bewertet.
* Ein Treffer verlangt auf jedem externen Punkt eine endliche Vorhersage und `abs(pred-y) <= 1e-8 + 1e-6 * abs(y)`. Der relative L2-Fehler ist die Fehlernorm geteilt durch die Zielnorm. Nicht endliche Fehler werden getrennt gezählt. Treffer belegen keine algebraische Identität. Die isolierte Diagnose in Probe.java gibt jeder Quelle ein eigenes Budget und prüft Rohformeln. Die vergleichende Hauptmessung verwendet nur das ausgewählte Modell unter gemeinsamem Budget.

## Überarbeitung nach dem ersten Belastungstest

Die Prüfung der verschobenen Randpunkte allein verhinderte den bekannten Ausreißer. Auf der ersten Stichprobe mit Bereichsverschiebung entstand jedoch eine neue extreme Abweichung. Der maximale endliche relative Fehler stieg von rund 0,00035 auf 2,43 × 10⁸⁸. Eine sehr kleine Exponentialspalte konnte ein extrem großes Gewicht erhalten.

Deshalb entfernt die geprüfte Zerlegung zusätzlich direkte Exponentialmerkmale und die entsprechenden gemischten Sinusprodukte, wenn auf sämtlichen Anpassungszeilen die betreffende Koordinate unter `log(ulp(1.0))` liegt. Auf der Skala eines konstanten Eins-Terms sind solche Exponentialwerte kleiner als der Abstand zur nächstgrößeren darstellbaren Zahl. Die Regel ist skalenabhängig. Sie greift nur im Merkmalsvorrat der geprüften Zerlegung. Nach dieser Diagnose wurden acht weitere Gruppen mit je drei Ziehungen erzeugt. Sechs Gruppen enthalten keine Exponentialfunktion, zwei enthalten echtes exponentielles Wachstum.

Die erste Auswertung umfasst 668 Fälle. Bei 25 unvollständigen oder fehlenden Ergebniszeilen wurde die Stabilitätsvariante nachgerechnet. Für zehn Fälle mit Zeitlimit wurden alle drei Varianten mit gleicher Frist wiederholt. Nach der Überarbeitung wurden beide betroffenen Varianten auf allen 170 Fällen mit mindestens einer entsprechend kleinen Exponentialspalte erneut ausgeführt. Die übrigen 498 Fälle behalten die bisherigen Entscheidungen, da der geänderte Zweig dort nicht greift. Die isolierten Diagnosen wurden für alle Fälle neu ausgeführt und stimmten außerhalb der betroffenen Menge überein. Die abschließenden 24 Belastungsfälle wurden in allen drei Varianten gerechnet.

## Ergebnisse der endgültigen Modellauswahl

| Stichprobe | Fälle | #1769 | Stabilitätsprüfung | Mit Teilbaumsuche |
|---|---:|---:|---:|---:|
| Historische Problemfälle | 444 | 6 | 6 | 6 |
| Neue ERBench-Ziehungen | 128 | 57 | 58 | 58 |
| Gezielte Zweigkombinationen | 32 | 7 | 7 | 28 |
| Verrauschte Anpassungswerte | 16 | 0 | 0 | 0 |
| Komplexere innere Strukturen | 24 | 0 | 0 | 0 |
| Erste Bereichsverschiebung | 24 | 20 | 20 | 20 |
| Zusätzliche Belastungsfälle | 24 | 17 | 17 | 17 |

Kein früherer Schwellentreffer geht verloren. Die Teilbaumsuche liefert alle 21 neuen Treffer der gezielten Konstruktionen. Die vier verbleibenden Fehler betreffen zwei Gruppen mit umgekehrter Differenz im Exponenten. Die Prüfung deckt nur eine Operandenreihenfolge pro Achsenpaar ab. Bei den komplexeren Strukturen und bei Rauschen reicht die Abdeckung nicht aus. Der einzelne ERBench-Gewinn stammt aus der Stabilitätsvariante. Er ist eine numerische Näherung. Ein allgemeiner Vorteil ist nicht belegt.

Unter den 444 Fällen lieferte die isolierte Teilbaumsuche elfmal Vorschläge ohne externen Treffer. Die geprüfte Zerlegung erzeugte in 78 Fällen Vorschläge, davon sieben mit mindestens einem passenden Rohkandidaten. In der gemeinsamen Rangliste gab es in neun Fällen einen passenden Ausdruck. Die Auswahl traf sechsmal. Unter den neuen ERBench-Ziehungen erfüllten sieben Rohvorschläge der Teilbaumsuche auf Fallebene die Toleranz. #1769 löste diese Fälle bereits.

**Numerische Grenzen.** Bei den 444 Fällen sinkt der größte endliche relative Fehler von 1,61 × 10¹⁰⁹ auf rund 16.890. Fünf endliche Fehler sinken und zwei steigen. Zwölf bleiben nicht endlich. Auf den 128 neuen Ziehungen sinkt ein Fehler und zwei steigen. Drei bleiben nicht endlich. Der Rückgang des historischen Maximalfehlers bedeutet keine allgemeine Stabilitätsgarantie.

Auf der ersten Bereichsverschiebung beträgt das Maximum nach der Überarbeitung 1 gegenüber 0,00035 bei #1769. Bei den zusätzlichen Belastungsfällen sinkt das endliche Maximum von 9,79 auf 1. Die Zahl nicht endlicher Fehler sinkt dort von zwei auf einen. In allen drei Varianten erreichen fünf Fälle das Anpassungslimit, nach den Wiederholungen keiner das Zeitlimit. Die Ergebnisse begründen weder eine Änderung des Standardprofils noch eine Wettbewerbseinreichung.

## Reproduktion

Voraussetzungen sind JDK 25, Maven, Python 3.12, NumPy 2.3.5 und die Python-Abhängigkeiten des verlinkten ERBench-Generators. ERBENCH bezeichnet das lokale Verzeichnis mit train.csv und src. Aus dem Projektstamm in ein neues Zielverzeichnis starten.

```sh
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
python3 docs/research/coupled-subtrees-20261221/reproduce.py NEW_OUT "$ERBENCH"
```

Als drittes Argument kann der private historische Index cases.tsv mit der Spalte id übergeben werden. Ohne die Datei entfällt die Auswertung der 444 Fälle. Die Hashwerte des öffentlichen Korpus sind im Generator festgelegt. Die Skripte rechnen alle drei Varianten mit dem aktuellen Stand und prüfen Schlüssel und Dateihashes. Die Laufzeit hängt von der verfügbaren Rechenleistung ab. Für Fälle mit Zeitlimit wird jede Variante einmal erneut ausgeführt.

Die Tabelle summary.tsv bezeichnet #1769 als `chain`, die Stabilitätsvariante als `guard` und die Kombination als `both`. Die Spalten offered, raw und veto stammen aus den isolierten Läufen der ursprünglichen Zerlegung, der geprüften Zerlegung bzw. der gekoppelten Teilbaumsuche. Die übrigen Spalten beziehen sich auf die gemeinsame Auswahl. Median und Maximum verwenden nur endliche relative Fehler. Die Spalte invalid zählt die übrigen Fälle. Es werden keine Einzelfalldaten veröffentlicht.
