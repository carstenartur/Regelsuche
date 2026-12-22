# Adaptive Teilbaumsuche und Erhalt ursprünglicher Formeln

21. Dezember 2026

**Empfehlung** Die Kombination bleibt optional. Sie löste vier weitere historische Fälle ohne Verlust eines bisherigen Treffers. Alle vier Gewinne stammen aus dem Erhalt der ursprünglichen Formel. Auf 120 neuen Aufgaben gab es keine zusätzlichen Treffer. Bei einzelnen historischen Extrapolationen stieg der Fehler deutlich.

| Gruppe | Referenz | Feste Anteile | Mit Weitergabe | Mit Originalen |
|---|---:|---:|---:|---:|
| 444 historische Aufgaben | 10 | 9 | 10 | 14 |
| 80 neue Aufgaben | 64 | 64 | 64 | 64 |
| 40 spätere Kontrollaufgaben | 21 | – | – | 21 |

Bei festen Anteilen fehlte in Aufgabe `235ac8c6b1b9f30cf5d59e1e` die Lösung der inversen Baumsuche. Die Weitergabe ungenutzter Einheiten stellte diesen Treffer wieder her. In der letzten Variante bestanden alle 14 Aufgaben mit einem Treffer in der Rangliste auch nach der endgültigen Auswahl. In 430 Aufgaben enthielt die Rangliste keinen Treffer.

| Historische Aufgabe | Beobachtung vor dem Erhalt des Originals |
|---|---|
| 15f154c9d17a318ba32e91f6 | Fitter meldete INVALID_FORMULA |
| 5c4400328dc5aeb4a58ed7de | Fitter meldete INVALID_FORMULA |
| a70c0a02c7d9bee643b92621 | Anpassung verfehlte die externe Schwelle |
| d695bb0c06cd82113ad40395 | Anpassung verfehlte die externe Schwelle |

Die finale Variante lieferte 6.892 Vorschläge der optionalen Anbieter. 6.592 angepasste Modelle und 2.564 unveränderte Vorschläge erreichten die Rangliste. Mehrere Vorschläge können dieselbe Aufgabe lösen. Die gesonderte Diagnose zählt deshalb Treffer pro Aufgabe. Die ersten drei Erweiterungen sind gemeinsam untersucht. Aus den Ergebnissen lässt sich ihr jeweiliger Einzelbeitrag nicht ableiten.

Bei den 80 neuen Aufgaben lösten beide Verfahren acht Familien vollständig. Die verschachtelte Exponentialfunktion und die verrauschten Aufgaben blieben ohne Treffer. Der Median des relativen Normfehlers bei Rauschen blieb bei 0,00919. In der späteren Kontrollgruppe erreichten beide Verfahren je 8 von 8 bei Wurzeltermen und Sättigungsfunktionen, 5 von 8 bei zusammengesetzten Phasen und 0 von 8 bei verschobenen Logarithmen und gedämpften Schwingungen.

## Rechenaufwand und Risiken

| Historische Aufgaben | Referenz | Finale Variante |
|---|---:|---:|
| Generierungseinheiten | 6.853.256.365 | 5.139.803.004 |
| Anpassungseinheiten | 492.620.006 | 666.511.673 |
| Median des relativen Normfehlers | 0,02413 | 0,02510 |
| 95. Perzentil des relativen Normfehlers | 10,16 | 10,75 |
| Nicht endlicher relativer Normfehler | 10 | 11 |

Die Generatoren verbrauchten rund 25 % weniger Einheiten, die Anpassung rund 35 % mehr. Die Läufe nutzten unterschiedlich viele parallel ausgeführte Einzel-JVMs. Daraus folgt keine belastbare Aussage zur Geschwindigkeit. Die Referenz erreichte zweimal die Grenze der Anpassung. Beide Fälle zählen mit. Bei drei Fällen erreichte die Variante mit festen Anteilen während hoher Systemlast die Zeitgrenze. Beide Seiten dieser Paare wurden erneut gemessen. In den ausgewerteten 2.176 Suchläufen gab es keine Fristüberschreitung und keinen protokollierten Anbieterfehler.

Bei `51139771f9724f1b55a5f4dd` ergab die zusätzlich zugelassene Originalformel einen nicht endlichen Normfehler. Bei `1d996c32a33ef63074016767` stieg der relative Fehler von 0,00205 auf 0,113. Vor einem Standardeinsatz sollte eine separate Prüfung des Definitionsbereichs und der Extrapolationsstabilität folgen. Die vier zusätzlichen Treffer auf bekannten Entwicklungsdaten begründen keine neue ERBench-Einreichung.

## Verfahren

Der Versuch verwendet den Forschungsstand [4e53c8a4](https://github.com/carstenartur/Regelsuche/commit/4e53c8a4225cc3dde4d606b205854eff1347a28b) aus PR #1774. Die bisherige Suche bleibt der Standard. Zum Aktivieren im Java-Kern pro Aufruf genau eine neue Instanz von `AdaptivePortfolio` als einzigen Anbieter an `ScientificEquationSearch.discoverWithEvidence` übergeben. Die abschließende Auswahl erfolgt über `FamilyShortlist.from(run.result())`. Das ausführbare Beispiel steht in Compare.java.

1. Aus früher verifizierten Aufgaben stammen 24 Regeln für gekoppelte Produkte und Quotienten. Train.java erzeugt neun separate Lernaufgaben mit getrennten Anpassungs- und Prüfdaten. ResidualBlocks lernt daraus drei Operatorpaare. Übertragen werden nur die Operatoren und ihre Häufigkeit. Die Erweiterung lernt innerhalb einer vorgegebenen Grammatik. Bei der Auswertung bleiben die Regeln unverändert.
2. Die Suche schätzt einen ersten Teilbaum, bildet den Restfehler und prüft weitere Terme auf einen Beitrag zu diesem Rest. Eine gemeinsame QR-Zerlegung schätzt Achsenabschnitt und beide Gewichte neu. Die Suche variiert die inneren Skalen von Sinus, Kosinus, Exponentialfunktion, Tangens hyperbolicus, Arkustangens und linearen Termen. Der gemeinsame Fitter verfeinert die Parameter. Die bisherigen Phasen-, Produkt- und Quotientenverfahren laufen weiter.
3. Neun bestehende Suchstufen übernehmen Rekonstruktion, rekursive Zerlegung, gekoppelte Ausdrücke, Nenner und inverse Suche. Die acht besten verschiedenen additiven Strukturen gehen in eine lokale Suche mit abnehmender Schrittweite. Nach jedem Durchgang halbiert sich die Zahl der aktiven Strukturen. Mindestens fünf Prozent relativer Fehlerfortschritt erlauben bis zu zwei zusätzliche Schritte je Durchgang.
4. Die optionale Pipeline gibt alle erfolgreichen Anpassungen im Rahmen von maximal 768 Kandidaten an die bestehende Innen- und Randvalidierung weiter. Die frühere Kürzung auf 32 angepasste Formeln entfällt in diesem Modus. Die familienweise Auswahl bleibt bestehen. Generatorinterne Filter und die Begrenzung auf acht additive Ansätze bleiben aktiv.
5. Die letzte Variante lässt zusätzlich das unveränderte Original konkurrieren, wenn es die Strukturgrenzen einhält und auf allen Anpassungspunkten die Toleranz erfüllt. Die Auswertung verbraucht Knotenbudget und jeder erhaltene Kandidat einen Platz im selben Gesamtbudget. Diese Entscheidung kennt keine externen Zielwerte.

## Gleiche Obergrenzen

Jede Suche erhält 20 Millionen Generierungseinheiten, 20 Millionen Knotenbesuche für die Anpassung, höchstens 768 Kandidaten, 63 Knoten, Tiefe 12, zwölf Parameter, 20 Iterationen und eine kooperative Frist von 30 Sekunden. Das allgemeine Grundverfahren ist identisch. Die Zähler für Generierung und Anpassung messen unterschiedliche Operationen. Die interne Validierung erfolgt separat. Die Grenzen garantieren weder identische CPU-Zeit noch identische Auslastung.

| Variante | Einstellung |
|---|---|
| base | Bisherige Kombination einschließlich PhaseBlockCandidates und FamilyShortlist |
| new | 5 % für gelernte Regeln, 25 % für gemeinsame Gleichungen, 35 % für rekursive und inverse Verfahren, 25 % für Vertiefung. Die übrigen 10 % bleiben als Reserve ungenutzt. |
| carry | Wie new. Freie Anteile der ersten beiden Stufen gehen ab der inversen Baumsuche an spätere Verfahren. |
| raw | Wie carry. Passende Originale konkurrieren mit ihren Anpassungen. |

Die 10 % sind eine Reserve beim Generieren, keine gemessene Quote der Validierungszeit. Der Kern führt die Validierung auch bei ausgeschöpfter Suche zu Ende. Grenzen für einzelne Anbieter, etwa 120.000 Einheiten für die gelernte Produktgrammatik, bleiben bestehen.

## Auswertung und Reproduktion

Die historische Gruppe umfasst 444 bekannte Fehlschläge aus einem früheren Portfolio. Die ersten 80 neuen Aufgaben verwenden zehn Familien mit je acht unabhängigen Parametersätzen, 112 Trainings- und 144 externen Punkten. Die Familien wave, decay und mixed ähneln den Lernaufgaben. In noise sind nur die Trainingswerte verrauscht. Im zweiten Durchgang kamen nach Festlegung der letzten Variante fünf weitere Familien mit je acht Fällen hinzu. Diese verwenden 128 Trainings- und 144 externe Punkte. Für beide Gruppen liegt die erste externe Koordinate außerhalb des Trainingsbereichs.

Ein Treffer erfordert an jedem externen Punkt eine endliche Vorhersage mit absolutem Fehler höchstens 1e-8 + 1e-6 mal dem Betrag des Zielwerts. Die Auswahl ist vor dem Lesen der externen Matrix abgeschlossen. Eine Übereinstimmung ist kein Beweis einer symbolischen Identität. Die externen Vergleiche der Rohformeln sind nachträgliche Diagnosen. Die Diagnose der historischen Aufgaben motivierte die letzten beiden Änderungen. Diese Aufgaben sind somit Entwicklungsdaten.

Für die Wiederholung Java 25 und Python 3 verwenden. Zuerst im Repository mit Maven die benötigten Module kompilieren, etwa mit `mvn -pl regelsuche-math-algorithms -am test-compile`. Danach aus einem leeren Arbeitsverzeichnis `bash /absoluter/Pfad/zu/adaptive-portfolio-20261221/experiment.sh /absoluter/Pfad/zu/adaptive-portfolio-20261221` ausführen. Für die historischen Aufgaben den Ordner history aus den privaten Nachweisen bereitstellen. Ohne diesen Ordner laufen nur die synthetischen Familien. Bei fehlender rules.tsv werden die älteren Quellaufgaben mit NumPy erzeugt. Die Wiederholung läuft seriell. Abweichungen durch Zeitgrenzen sind zu prüfen.

Spalte 18 in den TSV-Dateien enthält den Erfolg der ausgewählten Formel, Spalte 22 den Ausdruck. Die Spalten 7 und 9 zeigen, ob irgendein Treffer in der Rangliste bzw. der gekürzten Liste existiert. Die Spalten 3 und 4 dokumentieren Erzeugung und Anpassung. Spalte 25 misst Nanosekunden vom Start der Suche bis zur Auswahl einschließlich der Zusatzdiagnose. Spalte 27 enthält Anbieterfehler. Ab Spalte 28 folgen bei den neuen Varianten die einzelnen Vorschläge und Zähler.

Die Dateien mit der Endung -paths.tsv unterscheiden Vorschlag, Anpassungsstatus, Rang, Aufnahme in die Kurzliste und direkte Auswahl. Rang 0 bedeutet kein Eintrag. Dezimal vereinfachte Folgemodelle sind eigenständige Modelle. Sie zählen als Treffer ihrer Aufgabe, aber nicht als direkte Auswahl des Elternmodells. AdaptivePortfolio.variants kann sie über den Vergleich der Koeffizienten dem Elternmodell zuordnen. Diese zusätzliche Abfrage wurde nach den Läufen ergänzt. Die Diagnose beginnt bei den von Anbietern ausgegebenen Vorschlägen. Interne Suchzustände, die nie zu Vorschlägen wurden, sind nur in aggregierten Zählern enthalten.
