# Verschachtelte mehrdimensionale Formeln · 21. Dezember 2026

Vergleich mit #1768 (`df331bf95cbb2ccaff19fe9b3daf1dc050432945`). Die 444 historischen Fehlschläge sind eine feste Teilmenge der 768 Entwicklungsfälle. Der neuere Vergleichsstand löst davon bereits fünf. Die Zielgröße ist die Vorhersage auf separaten Daten. Sie beweist keine symbolische Gleichheit.

## Bestand und Ergänzungen

| Vorhandene Implementierung | Abgedeckter Teil |
|---|---|
| RecursiveStructureCandidates | Zwei Ebenen mit Logarithmus, Faktoren, Quotienten und affinen bzw. quadratischen Ansätzen |
| BidirectionalEquationCandidates | Bidirektionale Suche mit inversen Operationen und begrenzter Tiefe |
| NestedCoordinateSearch und NestedSeparableFits | Projektionen und getrennte Regressionsblöcke |
| RecursiveFormulaSearch | Evolutionäre Suche in Ausdrucksbäumen |

Der neue Kandidatengenerator im Mathematikkern bietet zwei getrennt zuschaltbare Verfahren.

* `nested-decomposition` entfernt äußere Funktionen und arithmetische Verknüpfungen mit Eingangsmerkmalen. An den Zwischenstufen prüft er mehrere lineare Merkmalsräume mit orthogonalisierter Regression sowie rationale Ansätze über P = yQ. Er setzt die Operationen in umgekehrter Reihenfolge wieder zusammen und prüft die Formel auf den Anpassungsdaten. Bei Breite 8, Tiefe 8 und 1.536 Zuständen bleibt bis zu ein Drittel des Budgets für reine Funktionsketten reserviert.
* `nested-chains` durchsucht Folgen von sieben möglichen äußeren Funktionen per Tiefensuche. Ein linearer Kontrast filtert die inneren Ausdrücke vor der vollständigen Prüfung. So können Zwischenstufen überleben, deren unmittelbare Anpassung schlecht ist. Das CLI-Profil begrenzt die Tiefe auf 7 und den Suchraum auf 65.536 Zustände.

Beide liefern bis zu zwölf Vorschläge pro Quelle für die gemeinsame Anpassung und Auswahl. Die Java-Konfiguration erlaubt Tiefen von 0 bis 30. Das gemeinsame Formelbudget begrenzt sie zusätzlich. Mehrdeutige Umkehrungen, etwa bei Sinus oder Quadrat, ein begrenzter Vorrat an inneren Ausdrücken und die Suchgrenzen verhindern eine Garantie für beliebige Bäume. Die Standardauswahl bleibt unverändert.

## Gepaarte Ergebnisse

| Datensatz | Familien | Fälle | #1768 | Gemischt | Mit Reservierung | Zusätzlich Kettensuche |
|---|---:|---:|---:|---:|---:|---:|
| Entwicklung | 256 | 768 | 315 | 316 | 316 | 316 |
| Davon historische Fehlschläge | 171 | 444 | 5 | 6 | 6 | 6 |
| Neue ERBench-Familien | 96 | 192 | 64 | 65 | 65 | 65 |
| Zweite ERBench-Stichprobe | 64 | 128 | 49 | 50 | 50 | 50 |
| Konstruierte Formeln ohne Rauschen | 20 | 60 | 12 | 21 | 36 | 42 |
| Dieselben Familien mit Trainingsrauschen | 20 | 20 | 0 | 0 | 0 | 0 |
| Zufällige Kompositionen, Tiefe 1–6 | 24 | 48 | 3 | 7 | 15 | 24 |
| Vertiefende Stichprobe, Tiefe 3–7 | 40 | 80 | 2 | – | 14 | 55 |

Die letzte Variante verliert gegenüber #1768 keinen bisherigen Schwellentreffer. Auf den beiden neuen ERBench-Stichproben zusammen steigt die Zahl von 113 auf 115 bei 320 Ziehungen. Die zwei Zugewinne verteilen sich auf zwei der 160 Familien. Ohne Fälle, in denen bereits eine konstante Nullvorhersage die Schwelle erfüllt, bleiben 107 gegenüber 109 Treffern bei 312 Ziehungen. Die Kettensuche trägt auf ERBench keinen weiteren Treffer bei.

**Fehler und Auswahl bei den 444 Fällen.** Die gemeinsame Rangliste enthält in neun Fällen einen passenden Kandidaten, die Auswahl trifft sechsmal. Bei den übrigen 435 fehlt bereits in der Rangliste ein passender Ausdruck. Der zusätzliche Treffer lässt einen kleinen Summanden weg. Die relative L2-Abweichung bleibt 434-mal gleich, sinkt viermal und steigt fünfmal. Ein zuvor undefinierter Wert wird endlich. Das Maximum der Verschlechterungen übersteigt 100 Größenordnungen. Eine auf den Anpassungsdaten sehr kleine Exponentialfunktion erhält ein extremes Gewicht. Die Trefferzahl allein verdeckt dieses Risiko. Vor einem Standardeinsatz sollten Skalierung und Extrapolationsstabilität separat an neuen Familien geprüft werden.

| Isolierte Quelle auf den 444 Fällen | Fälle mit Vorschlag | Rohformel trifft | Nach Anpassung trifft |
|---|---:|---:|---:|
| Ohne äußere Zerlegung | 40 | 0 | 0 |
| Nur unäre Umkehrungen | 50 | 2 | 1 |
| Gemischt ohne rationalen Block | 75 | 7 | 5 |
| Gemischt mit rationalem Block | 79 | 7 | 5 |
| Mit Reservierung | 79 | 7 | 5 |
| Separate Kettensuche | 6 | 0 | 0 |

Jede Zahl zählt Fälle mit mindestens einem entsprechenden Kandidaten. Der rationale Block erzeugt hier mehr Vorschläge ohne zusätzliche Treffer. Die Reservierung wurde nach der ersten synthetischen Auswertung ergänzt. Die separate Tiefensuche folgte auf ausbleibende Treffer ab Tiefe vier in den zufälligen Kompositionen. Die letzte Stichprobe prüft gezielt die unterstützte Grammatik. Bei jeweils 16 Fällen von Tiefe drei bis sieben erreicht die kombinierte Suche 16, 11, 12, 10 und 6 Treffer. Die früheren Zufallskompositionen bei Tiefe vier bleiben dagegen bei 0 von 8. Die Struktur des inneren Ausdrucks beeinflusst das Ergebnis. Diese adaptiven Versuche erlauben keine allgemeine Erfolgsprognose.

## Versuchsaufbau

* Die ERBench-Stichproben verwenden öffentliche Trainingsaufgaben aus [Revision 95bf15c](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f). Die Gruppierung nach normalisierter Baumstruktur trennt die beiden frischen Stichproben voneinander sowie von den bisherigen Panels. Mehrere Ziehungen je Familie sind abhängig. Es handelt sich um lokale Messungen ohne Wettbewerbswertung.
* Der Fit sieht nur Trainingsdaten. Die Pipeline verwendet interne Prüfgruppen und wählt `parsimonious().or(result::best)`. Erst danach prüft Compare.java jeden externen Punkt auf endliche Vorhersage und `abs(pred-y) <= 1e-8 + 1e-6 * abs(y)`. Die Fehlerkennzahl ist die euklidische Norm des Fehlers geteilt durch die Zielnorm. Bei den 20 Rauschfällen trägt nur das Training Gaußrauschen mit Standardabweichung 0,0001. Null Treffer bedeuten, dass die strenge Schwelle verfehlt wurde.
* Gleiche Suchoptionen, Standardbudget, 30 Sekunden kooperative Frist je Aufruf, ein aktiver Prozessor und 768 MiB maximaler Heap je JVM. Sechs Entwicklungsfälle erreichen das Auswertungslimit, davon zwei in der Teilmenge. Ohne diese beiden bleibt es bei 5 gegenüber 6 aus 442. Kein Zeitabbruch. Die Gesamtbudgets sind Obergrenzen. Die Laufzeit wurde nicht als Zielgröße verglichen.
* Für die ersten 1.216 Fälle wurde die Kettensuche separat ausgeführt. Nur bei den 74 Fällen mit Vorschlägen wurde die kombinierte Auswahl erneut berechnet. Die übrigen 1.142 übernehmen das Ergebnis mit Reservierung. Das setzt voraus, dass die zusätzliche Arbeit einer leeren Quelle die Auswahl nicht verändert. Für die letzten 80 Fälle wurden alle drei ausgewiesenen Varianten vollständig ausgeführt.

## Reproduktion

Mit JDK 25, Maven, Python 3.12, NumPy 2.3.5 und den Abhängigkeiten des ERBench-Generators aus dem Repository-Stamm ausführen. ERBENCH bezeichnet das lokale Verzeichnis mit train.csv und src aus der verlinkten Revision. Das Zielverzeichnis muss neu sein.

```sh
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
python3 docs/research/nested-decomposition-20261221/reproduce.py NEW_OUT "$ERBENCH"
```

Eine optionale dritte Eingabe nach dem Datenverzeichnis ist die private historische cases.tsv mit der Spalte id. Ohne diese Datei entfällt die separate Auswertung der Teilmenge. Die Skripte prüfen Eingabedateien per SHA-256 und führen die Ergebnisse über eindeutige Schlüssel zusammen. final-summary.tsv enthält die Aggregate. Einzelfälle, Matrizen und Vorhersagen verbleiben lokal.
