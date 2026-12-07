# Wertbildende Ziffernregeln und kürzere ausführbare Folgenprogramme

Das zusätzliche Profil `withRadixValues()` prüft gewichtete Summen erster bis dritter Ziffernpotenzen, übertragslose Addition mit einem gelernten Summanden, Umkodierung in eine zweite Basis und Verkettung eines Index mit seinem Nachfolger. Es untersucht Basen 2 bis 16, mindestens 20 Trainingswerte und mindestens fünf getrennte Validierungswerte. Die Trainingsdaten müssen einen Stellenwechsel enthalten. Der Sucher prüft die aus den Daten bestimmten Konstanten an jeder Trainingsposition. Bisher erfolgreiche Prognosen und bestehende Konflikte behalten ihren Vorrang.

| Datensatz, 25 sichtbare und zehn gesuchte Werte | Bisher richtig / falsch / Enthaltung | Mit Ziffernregeln |
|---|---:|---:|
| TM-OEIS (10.000) | 2.618 / 204 / 7.178 | 2.651 / 204 / 7.145 |
| Zufallsbits (10.000) | 0 / 5 / 9.995 | 0 / 5 / 9.995 |
| Frühere OEIS-Panels (512, 128, 128) | 28 / 4 / 480, 6 / 0 / 122, 5 / 0 / 123 | jeweils identisch |
| Weitere 1.000 OEIS-Folgen | 61 / 5 / 934 | 62 / 5 / 933 |
| 75 erzeugte Kontrollen | 25 / 6 / 44 | 68 / 6 / 1 |

A004505 war der einzige zusätzliche Treffer im neuen Panel. Die OEIS-Definition verwendet übertragslose Addition von 16 zur Basis drei. Eine andere Instanz dieser Familie war bereits aus der Entwicklungsdiagnose bekannt. Die Hash-Reihenfolge setzte nach den drei früheren Panels fort. IDs und affine Präfixüberschneidungen wurden ausgeschlossen. Bei den erzeugten Kontrollen waren die Familien vorgegeben. Die sechs Fehler der bisherigen Verfahren blieben bestehen. [Protokoll](protocol.md) · [Auswahl](transfer-selection.json) · [1.000 neue Folgen](rs-transfer-dec6-1000.json) · [Kontrollen je Familie](controls.json) · [TM und Zufallsbits](tm.json)

Für dieselben 1.000 anonymen Präfixe wurden die Positionen 64, 128 und 256 vor dem Öffnen der Fernreferenzen prognostiziert. Im gepinnten Datenstand waren dafür 744, 556 beziehungsweise 526 Referenzwerte verfügbar. Gemeinsam über alle drei Positionen stieg die Zahl vollständig richtiger Prognosen von 39 auf 40. Die drei Fehler blieben bestehen, 483 der 526 Fälle erhielten vom erweiterten Profil keine vollständige Prognose. A004505 war an jeder der drei Positionen der einzige zusätzliche Treffer. [Fernprotokoll, Einzelentscheidungen und Datenherkunft](long-protocol.md)

## Prüfindizes und Nachweis der Programmsemantik

`SequenceMeasurementPlanning.radixBoundaryQueries` schlägt Indizes vor, an denen die Zahl der Stellen wechseln kann. Der bestehende Messplaner bewertet diese über die Modellfamilien hinweg und verwendet die vom Aufrufer angegebenen Kosten. Bei A001704, der Verkettung von n und n+1, trennt der Index 99 die noch plausiblen Hypothesen. Die bisher bevorzugte Rekurrenz liefert 10.000, die Verkettung 99.100. Bei der Prüfung einer bereits vollständig beobachteten, singulären Rekurrenzzeile verifiziert der Planer die Gleichung einschließlich des beobachteten Zielwerts. Für eine zukünftige singuläre Gleichung bleibt der Zielwert unbestimmt.

Der native Definitionsprüfer bindet das vollständige Programm an die deklarierte Anfangsbedingung und die Ziffernrekurrenz oder die benannte übertragslose Summe. Bei der Ziffernquadratsumme A003132 sinkt der Index pro Schleifendurchlauf auf seinen Quotienten zur Basis zehn. Jeder Rest wird genau einmal quadriert und addiert. Die Basis bleibt ein positiver konstanter Divisor. Beim generischen Programm für A004505 entfernt der Code aus der gewöhnlichen Summe der beiden Zahlen genau den Übertrag aus jeder Stelle. Für A004463 lässt sich dieselbe Operation als binäres XOR ausdrücken. Die Zahl nativer Schritte über 256 Indizes sinkt hier von 26.124 auf 256, die Anweisungszahl von 18 auf eins. Alle drei Programme sind für sämtliche nichtnegativen Indizes gegen die Originaldefinition geprüft. [Native Ergebnisse und Prüfsummen](native-programs.json)

## Gleichwertige lineare Rekurrenzen für implizite Folgen

Der reguläre Export versucht bei einer impliziten Gleichung zusätzlich, unter einem eigenen Arbeitsbudget aus den beobachteten Werten eine lineare Rekurrenz mit fester Schrittweite zu gewinnen. Die ursprüngliche Fassung bleibt über `model.genericLodaProgram()` zugänglich. Die neue Variante kann der Aufrufer zusammen mit dem Zertifikat über `model.certifiedStride()` beziehen. Die automatische Wahl vergleicht eine feste statische Kostenschätzung beider bewiesener Darstellungen.

Bei A048736 fand das SDK aus 25 Zahlen die Schrittweite drei und die Koeffizienten 1, −10 und 10, vom ältesten zum jüngsten Vorgänger. Die Methode verwendet keine A-Nummer. Jede Restklasse hat einen dreidimensionalen Zustand. In der Basis aus Wert, erster und zweiter Vorwärtsdifferenz hat die letzte Übergangszeile die Einträge 0, 7 und 8. Die übrigen Zeilen addieren benachbarte Komponenten. Alle anfänglichen Differenzen sind nichtnegativ, der erste Wert jeder Restklasse strikt positiv. Der Nenner der ursprünglichen Gleichung bleibt dadurch an jedem Index positiv.

Der zusammenhängende Zustand aller neun vorigen Werte entwickelt sich linear. Die Konstante eins, neun lineare und 45 quadratische Monome bilden daher einen Raum der Dimension höchstens 55, der unter dem Übergang abgeschlossen ist. Das Residuum der ursprünglichen quadratischen Gleichung ist eine lineare Auswertung dieses Zustands. Der Satz von Cayley-Hamilton sichert, dass 55 aufeinanderfolgende Nullwerte ab dem ersten vollständig definierten Zustand alle weiteren Nullwerte implizieren. Der Prüfer kontrollierte einschließlich des Anfangsbereichs die 59 Residuen an den Indizes 4 bis 62. Die Anfangswerte stimmen mit der Originaldefinition überein. Daraus folgen eindeutige Fortsetzung und Gleichheit für jeden Index ab null.

Über die Indizes 0 bis 255 lieferte der native Interpreter in jeder Fassung alle erwarteten Werte. Die neue Ausgabe benötigt **27 Anweisungen und 114.862 Schritte**, der bisherige generische Export 29 und 676.862, das bereits im LODA-Katalog vorhandene Programm 28 und 212.273. Der unabhängige Python-Prüfer bindet die Gleichung an die gepinnte Originaldefinition, prüft die lineare Übergangsmatrix in Differenzkoordinaten und führt den Schleifenkörper auf affinen Formen aus. Damit erfasst er auch Änderungen an Koeffizienten oder Registern. [Ausführbares Programm](programs/A048736.asm) · [Maschinenlesbares Zertifikat](programs/A048736.json) · [Beleg und Hashes](native-programs.json) · [Zertifikatsprüfer](verify_stride.py)

## Lokale Reproduktion

Java 25, Maven, Python und für die nativen Ergebnisse loda-cpp 26.8.1. Die Datenstände und die Herstellung der früheren Vergleichsgruppen sind im [Vorgängerversuch](../sparse-implicit/README.md) beschrieben. TM_INPUT enthält die mit `step-products/run.py prepare-tm` erzeugten öffentlichen und zufälligen Eingaben. OUT bezeichnet einen freien Ausgabeordner. Sämtliche Versuche laufen ohne Onlinezugriff, sobald die gepinnten Datenobjekte lokal verfügbar sind.

```bash
LODA_BIN=/path/to/loda mvn -pl regelsuche-discovery-sdk -am test -Dtest=RadixValueTest,CertifiedStridedRecurrencesTest,SequenceGeneratorsTest,SequenceMeasurementPlanningTest,SparseLagCompetitionTest -Dsurefire.failIfNoSpecifiedTests=false
python3 -m unittest discover -s scripts -p test_loda_definition.py
study=docs/research/tm-oeis/radix
python3 -m unittest discover -s "$study" -p test_verify_stride.py
cp=$(find "$PWD" -type d \( -path '*/target/classes' -o -path '*/target/test-classes' \) | paste -sd: -)
python3 "$study/panel.py" prepare "$OUT/controls"
python3 docs/research/tm-oeis/independent-panel/run.py prepare --tm "$TM" --oeis "$OEIS" --loda "$LODA" --sdk "$BASE" --continue-after "$PANEL512" --continue-after-products "$PRODUCT128" --continue-after-implicit "$IMPLICIT128" --output "$OUT/fresh"
for panel in "$OUT/controls" "$TM_INPUT" "$PANEL512" "$PRODUCT128" "$IMPLICIT128" "$OUT/fresh"; do
  java -Xmx256m -cp "$cp" de.regelsuche.sdk.discovery.StepProductCompetition "$panel/inputs.tsv" "$panel/radix-predictions.tsv" --radix-values
  python3 "$study/panel.py" score "$panel" "$panel/radix-predictions.tsv"
done
python3 "$study/programs.py" "$cp" "$OEIS" "$LODA" "$OUT/programs" --loda /path/to/loda > "$OUT/native-programs.json"
diff "$study/native-programs.json" "$OUT/native-programs.json"
```
