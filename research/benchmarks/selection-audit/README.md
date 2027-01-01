# Auswahlentscheidungen in Regelsuche

**1. Januar 2027 · Ausgangsstand 3d8d472 · 30 Messreihen · 123 Aufteilungen · 2.415 angebotene Kandidaten**

Ein Vergleich zweier bereits ausgewählter Formeln anhand aller bekannten Zeilen verbessert den unabhängigen Testfehler auf 14 Reihen, lässt ihn auf 12 unverändert und erhöht ihn auf 4. Die mediane Änderung ist null. Eine Umstellung aller Ranglisten auf dieses Kriterium wäre schädlich. Im Versuch mit dem gesamten angebotenen Pool steigen die Testfehler auf 17 Reihen. Deshalb bleibt die gemeinsame Bewertung eine explizite Option am Ende der Suche.

## Vergleich mit der bisherigen Auswahl

Die Kontrolle wählt zuerst den bisherigen Portfoliosieger und anschließend zwischen ihm und einem separat gelernten Strukturmodell anhand der Validierungszeilen. Die Paarvariante ändert nur den zweiten Vergleich. Sie minimiert die Summe der quadrierten Fehler auf sämtlichen Fit- und Validierungszeilen in Einsatzeinheiten. Jede Zeile zählt gleich. Bei Gleichstand entscheidet die alte Wahl. Die Variante „Alle“ durchsucht stattdessen alle nach Bereichsprüfung, Zeitgrenze und Profilbegrenzung verfügbaren Kandidaten nach derselben Fehlersumme.

| Gruppe | Reihen | Paar besser / gleich / schlechter | Median des Vorteils | Alle besser / gleich / schlechter |
|---|---:|---:|---:|---:|
| Frühere Portfolioaufgaben | 16 | 4 / 10 / 2 | 0 % | 6 / 0 / 10 |
| Sieben Aufgaben der Strukturstudie | 7 | 5 / 2 / 0 | 1,23 % | 3 / 1 / 3 |
| Zusätzliche Aufgaben | 7 | 5 / 0 / 2 | 0,41 % | 3 / 0 / 4 |

Bei den 16 frühen Aufgaben enthielt der damalige Vergleich noch keine separate Struktursuche. Die Kontrolle hier wendet auf alle Reihen denselben späteren Zweiervergleich an. Gegen das reine Portfolio ohne Strukturwahl gewinnt die Paarvariante über alle 30 Reihen 13-mal, verliert 4-mal und bleibt 13-mal gleich.

## Ergebnisse auf den sieben zusätzlichen Reihen

Die Angaben sind gepoolte Test-RMSE je Messreihe. Ein kleinerer Wert ist besser. Die letzte Spalte bezieht sich auf den Zweiervergleich.

| Ziel | Kontrolle | Paar | Alle | Vorteil Paar |
|---|---:|---:|---:|---:|
| US-Flugverkehr | 4.060,12 | 1.900,32 | 1.588,32 | +53,20 % |
| Erdbebenbeschleunigung | 0,1043 | 0,0940 | 0,0937 | +9,82 % |
| Stammumfang von Orangenbäumen | 26,372 | 24,334 | 24,026 | +7,73 % |
| Gasverbrauch | 0,3208 | 0,3195 | 0,3357 | +0,41 % |
| Kiefernhöhe | 1,7826 | 1,7817 | 1,8069 | +0,05 % |
| Berglaufzeit | 19,5978 | 19,6041 | 21,2017 | −0,03 % |
| Stadtverbrauch in MPG | 2,6873 | 2,7330 | 2,9118 | −1,70 % |

Für die Flugverkehrsreihe gibt es nur neun Testjahre in drei Zeitfenstern. Bei der Kiefernhöhe und beim Berglauf sind die Unterschiede besonders klein. Die bekannten Reihen dienten der Entwicklung. Die zusätzlichen Reihen waren in diesen Versuchen zuvor unbenutzt. Die Aufteilungen innerhalb der Reihen teilen Trainingsdaten. Die Tabelle belegt keine allgemeine statistische Überlegenheit.

## Wo Fehlentscheidungen entstehen

- 121 Aufteilungen zählen zur Hauptauswertung. Die beiden älteren NOₓ-Fenster sind Zusatzkontrollen. Beim Paarwechsel nimmt der Fehler auf bekannten Zeilen 30-mal ab. 20-mal sinkt dabei der Testfehler, zehnmal steigt er. Beim Wechsel über den gesamten Pool sinkt der Fehler auf bekannten Zeilen in allen 91 geänderten Fällen. Auf Testdaten sinkt er aber nur 37-mal und steigt 54-mal.
- Baumvolumen illustriert das Risiko. In der Aufteilung trees-3 bevorzugt die gesamte Rangliste ein lokales Modell, dessen quadrierte Testfehler sich auf 5.211 summieren. Der ursprüngliche Kandidat liegt bei 61,68, der neue Finalist bei 48,23. Über die Reihe steigt der RMSE bei der Gesamtauswahl von 2,94 auf 13,24. Der Paarvergleich erreicht 2,87.
- Bei der Gesteinsdurchlässigkeit sinkt der RMSE im Paarvergleich von 409,05 auf 319,43. Die zuvor beanstandete Konstante wird in rock-2 ersetzt. In rock-4 verschlechtert sich die Wahl.
- Die reine Trainingsauswahl verschlechtert 17 Reihen. Die Rangfolge innerhalb des Portfolios komplett umzustellen und danach die Strukturwahl wegzulassen verschlechtert gegenüber dem reinen Portfolio 16 Reihen. Diese Varianten begründen keinen Standardwechsel.
- Eine Suche mit mehr Auswahlmöglichkeiten kann Trainingsrauschen besser erklären. Das ist eine plausible Erklärung der Rückschritte. Die Messung belegt die Rückschritte selbst, aber keine eindeutige Ursache für jeden Einzelfall.

## Implementierte Korrekturen

1. GroupedFormulaSearch prüft die Zulässigkeit jeder Einzelachse vor ihrem Vergleich. Ein Überlauf auf einer Spalte warf bisher das gesamte Rezept aus der Wahl. Im konstruierten Gegenbeispiel verdrängte ein Mittelwert eine exakte Gerade.
2. ApproximateStructure prüft die vollständige Formel einschließlich Skalierung und Offset. Scheitert sie an der Bereichsprüfung, wird der nächste zulässige Kandidat in stabiler Reihenfolge geprüft. Zuvor konnte die beste Rohstruktur den ganzen Zweig unbrauchbar machen. Beide Regressionstests scheitern am Ausgangsstand. Sie betreffen numerische Grenzfälle.
3. PredictivePortfolio.Selection.compareWith und FinalistSelection.choose stellen den paarweisen Vergleich als Option bereit. Die Fehler für Training, Validierung und die gemeinsame Datenmenge bleiben getrennt sichtbar. Eingangsdaten sind zwei eingefrorene Formeln, getrennte Fit- und Validierungsmengen, ein Betriebsbereich und die Rücktransformation in Zieleinheiten. Kein Testziel wird benötigt. Bei einem Abbruch gibt es keine Auswahl aus einer unvollständigen Summe. Die bisherigen Vorhersage-APIs behalten ihre Auswahlregel.

Die beiden Korrekturen sind von der neuen Auswahlregel zu unterscheiden. Die angegebenen Vorteile des Paarvergleichs sind keine Schätzung des Nutzens der Überlaufkorrekturen.

## Prüfgrenzen und Kosten

Der Syntaxscan umfasst 2.846 Produktionsdateien in Java und 44.749 potenzielle Entscheidungsstellen. Dazu gehören allgemeine Verzweigungen und Hilfsfunktionen. Detaillierte Prüfung und Messung betreffen die numerische Formelsuche und den Vorhersagepfad. Nicht jeder fachfremde Algorithmus und jede hypothetische verworfene Zwischenformel wurde experimentell geprüft. Die Übersicht in map.md benennt die Stufen.

Ein Kern und maximal 45 Prozess-CPU-Sekunden je Aufteilung und Variante. Jede Regel erhält den identischen Kandidatenpool. Die gemessene Zeit der Erzeugung einschließlich des Exports und der gemeinsamen Gegenrechnung wird jeder Regel vollständig angerechnet. Der längste abgeschlossene Lauf brauchte 43,27 s. Ein Prozess für NOₓ 2015 wurde beim ersten Versuch nach 33,73 CPU-Sekunden vom System beendet. Die vollständige Wiederholung unter derselben Grenze gelang. Der abgebrochene Versuch ist zusätzlicher Aufwand und liefert keine gewertete Vorhersage.

Eine zweite Erzeugung prüfte die Java-Entscheidung an allen 123 Aufteilungen, maximal 40,45 CPU-Sekunden. Alle 121 abgeschlossenen Paarentscheidungen stimmen mit der Nachrechnung aus ihren Fehlersummen überein. Bei NOₓ 2014 und 2015 war die Zeit für die Zusatzsuche aufgebraucht. Der bisherige Sieger blieb erhalten. Abweichende Laufzeitentscheidungen änderten den RMSE der Iris-Reihe um rund 0,0061, aber keine der drei Gruppenbilanzen. Der zweite Durchlauf enthielt die Achsenkorrektur. Die spätere Absicherung der skalierten Rohstruktur ergab bei erneuter Prüfung auf allen 123 Fitmengen identische zertifizierte Formeln. 111 gezielte Tests bestanden.

## Nachrechnung

Die Dateien selections.csv und pool.csv enthalten 861 Auswahlprotokolle und 2.415 Kandidateneinträge. results.csv enthält die 30 Gesamtvergleiche. Negative Prozentwerte in den CSV-Dateien bedeuten geringere Fehler. control steht für die bisherige Validierungswahl mit Zusatzmodell, portfolio für das bisherige Portfolio alleine, pair für den Paarvergleich, pool für die Gesamtauswahl ohne zusätzliches Strukturmodell, allrows für alle angebotenen Kandidaten, first für den ersten zertifizierten internen Rang und fitonly für die reine Trainingswahl. Die Testfehler in diagnostics.csv wurden erst nach der Auswahl ergänzt. java.csv und java_results.csv dokumentieren die zweite Erzeugung.

Mit Python, NumPy und pandas im Tabellenverzeichnis nachrechnen.

```sh
python3 verify.py
python3 java_verify.py
python3 audit.py
```

Der Java-Stand baut auf dem lokalen Commit 3d8d472 auf. Der vollständige Patch im Archiv enthält für den GitHub-Stand 9f60b263 auch die vorherige experimentelle Struktursuche. Für die bisherigen Aufteilungen gelten die Protokolle grouped-formulas, predictive-portfolio und learned-structures unter research/benchmarks. Die sieben neuen Dateien kommen aus [Rdatasets](https://github.com/vincentarelbundock/Rdatasets). Unter csv/datasets liegen Orange, Loblolly, attenu und airmiles, unter csv/MASS liegen hills, Cars93 und whiteside. sources.sha256 enthält Prüfsummen. Aus prepare.py sind alle Zielspalten und Gruppierungen ersichtlich. Die Baumreihen wurden nach Baum beziehungsweise Saatgutkennung, Autos nach Hersteller, Erdbeben nach Ereignis und Gasverbrauch nach Temperatur getrennt. Beim Flugverkehr folgen die Testjahre zeitlich auf Training und Validierung. Die Bergläufe werden zeilenweise getrennt. Die Rohdaten sind separat zu beziehen.
