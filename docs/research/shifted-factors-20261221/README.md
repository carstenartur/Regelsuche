# Unbekannte Faktoren, Verschiebungen und Rauschen · 21. Dezember 2026

Vergleich mit der lokalen Erweiterung `recursive-branches` auf #1770. Die neue Kandidatenquelle `shifted-factors` ist einzeln und in Kombination über den Java-Plan und die CLI erreichbar. Die Standardauswahl ist unverändert.

## Bestand

| Komponente | Bereits vorhandene Funktion |
|---|---|
| FactoredResponseSearch, PowerProductSearch und TwoPowerProductSearch | Gemessene Faktoren und spezielle Potenzprodukte |
| CoupledSubtreeCandidates | Produkte vorgegebener transformierter Zweige mit freier Gesamtskala |
| RecursiveBranchCandidates | Gemeinsame Schätzung innerer Koeffizienten additiver Zweige und ihrer Erweiterungen |
| TranslatedResponseSearch, InnerCoordinateSearch und ShiftedPowerSearch | Verschobene Zielgröße, Phasen, Skalen und spezielle Ursprünge |
| RobustCandidates und RobustEquationFit | Robuste Regression auf festen Merkmalen, unter anderem mit Huber-Gewichten |
| SpectralNoise und PooledRepeatNoise | Rauschschätzung für geordnete Signale bzw. wiederholte Messpunkte |

## Ergänzungen und Grenzen

1. Zwei unbekannte Funktionen werden über Summen oder Produkte verknüpft. Beide Argumente besitzen eigene Gewichte für eine Eingangsgröße und ein quadratisches Merkmal sowie eine freie Konstante. Sinus, Arkustangens und Tanh bilden die inneren Funktionen. Der additive Ansatz kann zusätzlich eine Eingangsgröße vor einer weiteren Tanh-Transformation aufnehmen. Die Verknüpfung erhält eine freie Konstante vor der optionalen äußeren Funktion.
2. Die Suche prüft Identität, Tanh, Sinus und Exponentialfunktion als äußere Abbildungen. Hauptzweige ihrer Umkehrungen liefern Hypothesen. Bis zu 160 Richtungen werden über ihre projizierten Fehler geordnet. Pro Verknüpfung und Antwortdarstellung bleiben höchstens drei Paare zur nichtlinearen Anpassung. Gedämpfte Gauß-Newton-Schritte verwenden analytische Ableitungen und die vorhandene pivotierte QR-Zerlegung.
3. Der Anbieter nimmt die ersten bis zu 48 Zeilen des internen Anpassungssatzes für die Parametersuche. Mindestens ein Viertel bleibt für die zusätzliche Prüfung zurück. Die strenge Variante verlangt an allen Anpassungszeilen einen kleinen skalierten Fehler. Die rauschfähige Variante lässt zusätzlich Näherungen zu, wenn deren Medianfehler auf den zurückgehaltenen Zeilen höchstens 12 % des Fehlers einer konstanten Medianvorhersage beträgt und die Schranke für den größten Fehler eingehalten wird.
4. Eine weitere Anpassung des besten geeigneten Starts pro Antwortdarstellung verringert das Gewicht großer Residuen nach dem Huber-Prinzip. Die Grenze ist das Doppelte des Medians der absoluten Residuen. Die ursprünglichen Kandidaten bleiben im Wettbewerb. Die Bereichsprüfung aus #1770 prüft auch die neuen Vorschläge. Der nachgelagerte gemeinsame Fitter passt die portablen Ausdrücke erneut mit gewöhnlichen kleinsten Quadraten an. Er übernimmt die robusten Gewichte nicht.

Die Suchgrammatik ist begrenzt. Ein verschobener Eingang innerhalb eines beliebigen Teilbaums ist nicht generell durch eine Konstante im Funktionsargument darstellbar. Die Vorauswahl hängt von der Spaltenreihenfolge und die interne Aufteilung von der Zeilenreihenfolge ab. Die Prüfung schätzt keine allgemeine Messunsicherheit.

## Versuchsaufbau

* Die historische Teilmenge enthält 444 Fälle aus 171 Familien. Vom Vorgängerversuch kommen weitere 40 Konstruktionen mit Produkten, Verschiebungen oder verrauschten Trainingswerten. Zu diesen 484 Fällen wurden die gespeicherten Entscheidungen der Referenz mit denselben Eingabedateien wiederverwendet.
* Aus dem [öffentlichen ERBench-Trainingskorpus](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f) wurden 48 bisher ungenutzte Strukturgruppen mit je zwei Ziehungen ausgewählt. Die Eingangs- und Zielwerte wurden gegen einen zweiten Generatorlauf geprüft.
* 24 neue Konstruktionen werden jeweils mit identischen Eingaben und sauberen externen Zielwerten geprüft. Die Trainingswerte sind entweder sauber, mit Gaußrauschen der Standardabweichung 0,0001 oder 0,01 gestört oder mit Rauschen von 0,001 und acht zusätzlichen Fehlern von ±0,16 auf 160 Zeilen versehen. Die Konstruktionen dienen zur Entwicklung. Die Fallzahlen der vier Teilgruppen ohne Rauschen sind in der Gesamtzahl von 24 enthalten.
* Nach Festlegung des Verfahrens wurden zwölf weitere Konstruktionen mit gemeinsam verwendeten Variablen und anderen Wertebereichen erzeugt. Je Familie gibt es einen sauberen Lauf, einen mit Gaußrauschen der Standardabweichung 0,003 und einen mit zusätzlich sechs Störungen von ±0,23 auf 176 Trainingszeilen. Die unterschiedlichen Rauschbedingungen einer Familie sind keine unabhängigen Wiederholungen.
* Die Referenz verwendet `structure-reconstruction,recursive-structure,guarded-decomposition,nested-chains,coupled-subtrees,recursive-branches` und die Suchoptionen aus Compare.java. Das Budget bleibt bei 20 Millionen Generierungs- und 20 Millionen Anpassungseinheiten, 63 Knoten, zwölf Parametern, höchstens 20 Anpassungsschritten und einer kooperativen Frist von 30 Sekunden. Das Budget ist eine Obergrenze. Ein Laufzeitvergleich war nicht Gegenstand der Messung.
* Die Auswahl verwendet `parsimonious().or(result::best)` vor dem Zugriff auf externe Prüfpunkte. Ein numerischer Treffer verlangt überall endliche Vorhersagen und `abs(pred-y) <= 1e-8 + 1e-6 * abs(y)`. Die Fehlerkennzahl ist die euklidische Fehlernorm geteilt durch die Zielnorm. Mediane und Maxima verwenden endliche Werte. Die Zahl nicht endlicher Fehler wird separat ausgewiesen. Ein numerischer Treffer beweist keine symbolische Äquivalenz.

## Auswahl und Reihenfolge

Die Spalte „Spät“ fügt die neue Quelle am Ende an. „Früh“ setzt sie direkt vor recursive-branches. „Mehr Budget“ erhöht allein die Generierungsgrenze auf 40 Millionen und behält die späte Platzierung bei. Dieser Zusatzversuch umfasst nur synthetische Fälle. „Roh“ zählt Fälle mit mindestens einem passenden Vorschlag der isolierten neuen Quelle bei vollem Budget. Die anderen Spalten zählen ausgewählte Treffer.

| Stichprobe | Fälle | Referenz | Roh | Spät | Früh | Mehr Budget |
|---|---:|---:|---:|---:|---:|---:|
| Historische ERBench-Fälle | 444 | 6 | 0 | 6 | 6 | – |
| Neue ERBench-Ziehungen | 96 | 37 | 0 | 37 | 37 | – |
| Frühere Produkte | 8 | 0 | 7 | 0 | 7 | 7 |
| Frühere verschachtelte Verschiebungen | 8 | 0 | 0 | 0 | 0 | 0 |
| Frühere Rauschfälle | 24 | 0 | 0 | 0 | 0 | 0 |
| Neue saubere Fälle | 24 | 0 | 15 | 0 | 15 | 15 |
| Separate saubere Prüfung | 12 | 0 | 5 | 0 | 5 | 5 |
| Bisherige synthetische Treffer | 47 | 47 | – | – | 16 | 47 |

Bei früher Platzierung gelingen ohne Rauschen sechs von sechs Produkten, fünf von sechs verschobenen Summen, drei von sechs verschobenen Produkten und eine von sechs zusätzlichen Verschachtelungen. Bei den älteren Verschiebungen kommt eine weitere Tanh-Stufe mit einem variablen Term im Argument hinzu. Die acht Fälle bleiben ungelöst.

Ein nachträglich untersuchter erfolgreicher Produktfall zeigt die Abhängigkeit von der Reihenfolge. Spät bleiben 1.016 Generierungseinheiten und keine Anpassung beginnt. Früh stehen 12.679.568 Einheiten zur Verfügung. 71 Anpassungen liefern sechs Vorschläge. Mit größerem Budget bleiben bei später Position 10.912.888 Einheiten. Auch hier entstehen sechs Vorschläge. Diese Einzelmessung erklärt einen Mechanismus, ihre Kosten sind kein Mittelwert.

## Vorhersage bei gestörten Messungen

Median des relativen Fehlers auf sauberen externen Daten. In diesen Gruppen erreicht keine Variante die strenge Trefferschwelle.

| Trainingsstörung | Fälle | Referenz | Früh | Mehr Budget | Früh besser / schlechter als Referenz |
|---|---:|---:|---:|---:|---:|
| Frühere Rauschfälle | 24 | 0,07093 | 0,02766 | 0,03158 | 11 / 0 |
| Gauß 0,0001 | 24 | 0,1529 | 0,0003664 | 0,0003664 | 17 / 0 |
| Gauß 0,01 | 24 | 0,1506 | 0,07918 | 0,07918 | 14 / 0 |
| Mit Ausreißern | 24 | 0,2465 | 0,0926 | 0,0926 | 15 / 0 |
| Separate Prüfung 0,003 | 12 | 0,1485 | 0,05469 | 0,05469 | 6 / 0 |
| Separate Prüfung mit Ausreißern | 12 | 0,1806 | 0,0927 | 0,0927 | 6 / 0 |

## Einordnung

Bei gleichem Budget bringt die späte Position keinen zusätzlichen Treffer. Die frühe Position gewinnt 27 synthetische Fälle und verliert 31 der 47 früheren Treffer. Mit doppeltem Generierungsbudget bleiben alle 47 erhalten und die 27 kommen hinzu. Da auch die bisherigen Anbieter mehr Budget nutzen können, ist das kein isolierter Nachweis für die neue Quelle bei gleichen Kosten.

Auf ERBench bleiben die ausgewählten Fehler bei beiden Positionen unverändert. Die isolierte rauschfähige Quelle bietet für 48 der 444 und sechs der 96 Fälle Vorschläge an. Kein Vorschlag trifft. Die gesamte Rangliste enthält in neun bzw. 39 Fällen eine passende Lösung. Zwölf bzw. fünf Fehlerwerte sind nicht endlich. Das gemeinsame Anpassungslimit greift in drei der 712 Fälle bei der Referenz und bei später Position, in sechs Fällen bei früher Position. Nach der Wiederholung bleibt keine Zeitüberschreitung.

Die Quelle bleibt optional. Als nächster Versuch bietet sich eine Aufteilung des vorhandenen Budgets anhand der Anpassungsfehler der ersten Kandidaten an. Vor einer Standardaktivierung müssen dabei die bisherigen Treffer erhalten bleiben und unabhängige ERBench-Familien profitieren.

### Anteil der robusten Gewichtung

Für die isolierte Gegenprobe blieb die Zulassung von Näherungen aktiv. Nur der zusätzliche Huber-Schritt wurde abgeschaltet. Verglichen wird jeweils der erste Vorschlag in interner Reihenfolge, ohne Auswahl nach externem Fehler.

* Bei den 24 neuen Fällen mit Ausreißern gibt es 16 Paare mit beidseitig endlicher Vorhersage. Der Median fällt von 0,10575 auf 0,05191. 13 verbessern sich, einer verschlechtert sich und zwei bleiben gleich. In drei weiteren Fällen gibt es nur mit Gewichtung einen endlichen Vorschlag.
* In der separaten Prüfung mit Ausreißern sind sechs von zwölf Paaren vergleichbar. Drei verbessern sich, eines verschlechtert sich und zwei bleiben gleich. Der Median fällt von 0,03220 auf 0,00748. Die kleine und selektive Teilmenge lässt keine allgemeine Aussage zu.
* Bei schwachem Gaußrauschen verbessern sich fünf von 20 vergleichbaren Fällen und sieben verschlechtern sich. Bei stärkerem Gaußrauschen sind es je drei von 17. In der separaten Prüfung bleiben sieben von sieben vergleichbaren Fällen unverändert.

### Nachvollziehbarkeit

Für die strenge Variante ohne Näherungszulassung wurden 33 Fälle mit isoliertem Vorschlag vollständig ausgewertet. Für die übrigen wurde die Referenz übernommen, unter der Annahme, dass eine leere letzte Quelle die Auswahl nicht durch Zeitverbrauch ändert. Bei Zeitüberschreitungen wurden alle vier Varianten erneut gerechnet. Die beiden Positionen der rauschfähigen Quelle wurden auf allen 712 Fällen ausgeführt. Die 47 zusätzlichen Kontrollfälle sind die Treffer der Referenz aus 116 früheren synthetischen Fällen. Sie prüfen nur den Erhalt bisheriger Lösungen.

Zur Neuberechnung aller vier Varianten ohne Abkürzung werden JDK 25, Maven, Python 3.12, NumPy 2.3.5 und die Abhängigkeiten des verlinkten ERBench-Generators benötigt. ERBENCH bezeichnet das lokale Verzeichnis mit train.csv und src. NEW_OUT muss ein neuer Pfad sein. Ohne die optionale dritte Eingabe cases.tsv mit der Spalte id entfällt die historische Teilmenge.

```sh
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
python3 docs/research/shifted-factors-20261221/reproduce.py NEW_OUT "$ERBENCH" cases.tsv
```

In summary.tsv steht recursive für die Referenz, strict für die strenge Kontrolle, adaptive für die späte und before für die frühe Position. Die Spalten offered, raw und rawLimit beschreiben isolierte Vorschläge. budget.tsv enthält den Zusatzversuch expanded und die Kontrolle früherer Treffer. noise.tsv vergleicht die ersten Vorschläge mit und ohne robuste Gewichtung.
