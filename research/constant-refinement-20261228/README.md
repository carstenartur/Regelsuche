# Symbolische Nachbearbeitung, 28. Dezember 2026

Ausgangspunkt ist der lokale Quellstand von [PR 1813](https://github.com/carstenartur/Regelsuche/commit/4a8b3475e033a68af15abb6b1e64d9dcd2efbf2d). Der Patch ergänzt die optionale Java-Nachbearbeitung von ScientificFormula. Der Aufrufer behält Original und Vorschlag. Die Standardsuche und die CI bleiben unverändert.

## Gepaarte Auswertung

| Gespeicherter Lauf | Symbolisch bisher | Symbolisch neu | Gewonnen | Verloren | Numerisch bisher und neu |
|---|---:|---:|---:|---:|---:|
| 1 | 3457 | 3466 | 9 | 0 | 4515 |
| 2 | 3456 | 3465 | 9 | 0 | 4514 |
| 3 | 3453 | 3462 | 9 | 0 | 4513 |

Die neun zusätzlichen Treffer betreffen dieselben IDs in jeder Wiederholung. Die lokale ERBench-Recovery steigt im Mittel von 34,553 % auf 34,643 %. Alle neun Formelpaare ergeben nach symbolischer Vereinfachung die Differenz null. Das ist eine Kontrolle der Ausdrücke auf ihrem gemeinsamen Definitionsbereich und keine Zertifizierung der Gleitkommaausführung. Die externe numerische Prüfung wurde für alle Änderungen wiederholt. Bei den 1152 bereits verwendeten internen Blindaufgaben gab es keine Änderung. Aussagen zur Wirkung bei neuen unbekannten Aufgaben oder bei exakt gleicher CPU-Zeit sind damit offen.

## Verfahren und Grenzen

1. ConstantDictionary indiziert kleine rationale, algebraische und transzendente Ausdrücke einschließlich Logarithmen. Pi ist durch viermal atan(1) im vorhandenen Operatorvorrat darstellbar. Die relative Suchweite beträgt 5 mal 10 hoch −12. Mehrdeutige Treffer außerhalb einer kleinen Rundungsspanne werden verworfen.
2. Unter den 1111 wiederholt numerisch richtigen, symbolisch fehlgeschlagenen Aufgaben enthalten im ersten Lauf 602 eine Zahl mit mindestens sieben Nachkommastellen. Bei zwölf davon gibt es einen bestätigten Vorschlag im Training. Acht gewinnen symbolisch. Die übrigen 590 bleiben unverändert. Von den anderen 509 ändert sich ein Fall mit einem weiteren Treffer.
3. SymbolicRefinement.propose prüft den typisierten Baum, das Zeitlimit und jede einzelne Trainingszeile. Jede fünfte Zeile dient als zusätzliche Kontrolle der Umformung. Die ursprüngliche Formelsuche kannte diese Zeilen bereits. Im Experiment gilt eine Sekunde als Schutzgrenze pro Nachbearbeitung. Die breiteren Modi ABSOLUTE und OBSERVED_HALF_AXIS sind nur zur Diagnose vorgesehen. Die Umformung von log(x²) in 2 log(|x|) kostete bei srds_18 einen symbolischen Treffer. Die Annahme eines dauerhaft negativen Eingangs scheiterte bei syneq_2572 extern. Auch exp(x log(y)) als y hoch x verlor bei nguyen_2 einen Treffer. Die konservative Auswahl behält daher unabhängige Exponenten und die Schreibweise von Quadraten bei.
4. OmittedInputAudit prüft separat die Referenz auf den Trainingsdaten und verschiebt jeweils eine fehlende Spalte zyklisch um eine Zeile. Die 264 Einzelproben auf 177 Aufgaben ergeben nach Einordnung je Aufgabe 12 sichtbare Änderungen, 60 messbare Änderungen innerhalb der Toleranz, 97 ohne sichtbare Änderung in double und acht mit konstanten fehlenden Spalten. Je Aufgabe zählt das stärkste Signal. Eine solche Verschiebung kann Zusammenhänge zwischen Spalten verletzen. Ein negatives Ergebnis beweist keine Unlösbarkeit.
5. Die Regressionstests prüfen 1111 archivierte Einträge gegen einen festgeschriebenen Stand und 13 separate Testfälle. Vier der 1111 Formeln verwenden vom Adapter nicht unterstützte Ausdrücke. Diese vier Tests prüfen den unveränderten Rückfall. Über die vollen ERBench-Läufe blieben 80, 80 und 81 Ausgaben außerhalb des Adapterumfangs unverändert.
6. Zunächst wurden nur die Fehlschläge untersucht. Anschließend wurden die drei vollständigen gespeicherten Tabellen über alle 10000 Aufgaben und die Kontrolltabellen verarbeitet. Identische Eingaben und Formeln werden einmal berechnet. Von 35 Änderungen pro ERBench-Lauf betreffen 13 die 1111 Fälle. Die bisherige symbolische Wertung jeder geänderten Formel wurde geprüft und die neue zweimal mit der lokal vorhandenen ERBench-Funktion ermittelt. Für unveränderte Ausgaben wird die archivierte Wertung übernommen. Keine neue Formelsuche, kein Komplettbuild. Die Wahl der konservativen Regeln berücksichtigt beobachtete Fehler, deshalb handelt es sich um explorative Ergebnisse.

Der [aktuelle Vergleich](../inverse-refinement-20261229/README.md) prüft die nächste Ausbaustufe mit individuellen CPU-Grenzen.
