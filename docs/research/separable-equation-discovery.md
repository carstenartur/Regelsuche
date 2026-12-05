# Zerlegbare Gleichungen und Auswahl bei kleinen Zielbeträgen

## Versuchsplan

Die Suche soll aus Zahlenwerten zusammenhängende Teilfunktionen schätzen. Die alternative Modellwahl soll mit relativen Vorhersagefehlern in zwei internen Validierungsbereichen arbeiten. Die Messung trennt den Beitrag zusätzlicher Formeln vom Beitrag der Modellwahl. Ausgangsstand ist [Commit 36592ea](https://github.com/carstenartur/Regelsuche/tree/36592ea16cb1c090c4e8605597e5628e14189450).

Für jede Aufgabe werden vier Entscheidungen auf denselben übergebenen Trainingszeilen festgelegt.

| Bezeichnung | Formelbestand | Auswahl |
|---|---|---|
| bisher | Bisherige Familien | Bisherige Rangfolge |
| zerlegt | Zusätzlich zerlegbare Modelle | Bisherige Rangfolge |
| relativ | Bisherige Familien | Relativer Validierungsfehler |
| kombiniert | Zusätzlich zerlegbare Modelle | Relativer Validierungsfehler |

Es gelten der [Datenstand und die Vorbereitung des ursprünglichen Versuchs](scientific-equation-discovery.md#reproduktion). Alle Modelle aller vier Trainingsziehungen (41871, 121, 2025, 777) werden vor der Bewertung auf den externen Testpunkten festgelegt. Zehn Prozent relativer Fehler müssen für jeden Testpunkt eingehalten werden. Jede Synth-Aufgabe verlangt dieselbe Formel für den inneren und äußeren Bereich. Der Datenstand enthält 111 Transform- und 129 Synth-Aufgaben. Die vier Ziehungen teilen sich die externen Testpunkte.

Zur Auswertung nach Ausgangsgesetz ordnen wir die 56 Transform-Familien nach dem SHA-256-Hash ihres kleingeschriebenen Namens in UTF-8, etwa `i.12.2`, und wählen beginnend beim ersten Element jede vierte Familie. Sämtliche Varianten einer Familie gehören zur gleichen Gruppe. Die so vor der neuen Messung festgelegte Gruppe umfasst 14 Familien mit 33 Aufgaben. Sie wird zusätzlich zur vollständigen Auswertung berichtet. Frühere Projektversuche haben alle diese Aufgaben bereits vermessen. Der Gruppenvergleich auf diesem Benchmark ist damit eine rückblickende Kontrolle. Neue analytische Kontrollfunktionen prüfen den Transfer mit getrennten Stichproben.

## Suchverfahren

Der Kern bildet aus einzelnen Koordinaten und Koordinatenpaaren elementare Funktionen. Auf bis zu 48 Zeilen des Anpassungsteils prüft er die gemeinsame Erklärungskraft zweier Blöcke mit disjunkten Eingangsgrößen. Er betrachtet Summen und Produkte sowie Produkte mit einem verschobenen Faktor. Die Suche läuft bei 2 bis 6 übergebenen Eingangsgrößen und mindestens 24 Anpassungszeilen. Eine Formel kann bis zu vier Koordinaten benutzen. Neben dem direkten Ziel sind die logarithmische Transformation für positive Werte und die reziproke Transformation für von null verschiedene Werte verfügbar. Pro Transformation gehen höchstens je acht additive und acht multiplikative Vorschläge in die Anpassung aller Koeffizienten auf dem vollständigen Anpassungsteil ein. Die gemeinsame Rangfolge bewertet die Vorhersagen anschließend in den ursprünglichen Einheiten.

Im Ergebnis liefert `best()` die reguläre Auswahl. Für `relativeErrorSelection()` berechnet der Kern auf jeder der beiden internen Validierungsmengen den Fehler jedes Punktes als Betrag der Differenz geteilt durch den größeren Betrag von Vorhersage und Beobachtung. Sind beide null, beträgt der Fehler null. Der Mittelwert der größten aufgerundet √n Punktfehler einer Menge beschreibt deren ungünstigsten Teil. Gewählt wird die Formel mit dem kleinsten schlechteren der beiden Werte. Die externen Testdaten verwenden weiterhin die vom Benchmark vorgegebene relative Zehnprozentgrenze. [Öffentliche API und gemeinsame Bausteine](../java-discovery-sdk.md#wissenschaftliche-gleichungen-aus-messreihen-suchen)

## Numerische Ergebnisse

| Trainingsziehung | Bisher | Zusätzliche Formeln | Relative Auswahl allein | Zusätzliche Formeln und relative Auswahl |
|---|---:|---:|---:|---:|
| 41871 | 128 | 132 | 132 | 135 |
| 121 | 121 | 125 | 130 | 133 |
| 2025 | 125 | 128 | 129 | 133 |
| 777 | 124 | 128 | 129 | 132 |

Im Hauptlauf steigt Transform mit den zusätzlichen Formeln von 57 auf 60. Dieselben drei Varianten aus den zwei Ausgangsgesetzen II.15.4 und II.15.5 kommen in allen vier Ziehungen hinzu. Alle drei liegen in der vorab festgelegten Gruppe von 33 Aufgaben. Deren Ergebnis steigt damit jeweils von 13 auf 16, in der restlichen Gruppe ergibt die größere Formelsuche allein keine weiteren Transform-Treffer. Bei Synth steigt der Hauptlauf von 71 auf 72 mit `best()` und auf 75 mit `relativeErrorSelection()`. Über beide Aufgabengruppen gewinnen die kombinierten Verfahren im Hauptlauf neun Aufgaben und verlieren zwei. Schon die zusätzlichen Formeln alleine verlieren in Ziehung 2025 eine zuvor bestandene Synth-Aufgabe. [Summen für alle vier Varianten](scientific-equation-discovery/composition/summary.tsv) · [Hinzugekommene und verlorene Aufgaben](scientific-equation-discovery/composition/changes.tsv)

## Algebraisch bestätigte Transform-Formeln

Der [bestehende unabhängige Prüfer](../../scripts/audit-scientific-equation-benchmark.py) wertet die ausgegebenen Dezimalzahlen exakt aus. Er prüft nur die jeweils numerisch erfolgreichen Formeln unter den aus der Datenrevision abgeleiteten Vorzeichenannahmen. Eine Identität verlangt den exakten Vorfaktor. In der weiteren Spalte zählt auch ein konstanter endlicher Faktor ungleich null.

| Auswahl im Hauptlauf | Numerisch erfolgreich | Bis auf einen Faktor bestätigt, einschließlich Identitäten | Davon exakte Identitäten |
|---|---:|---:|---:|
| Bisher | 57 | 39 | 15 |
| Zusätzliche Formeln | 60 | 38 | 15 |
| Relative Auswahl allein | 57 | 27 | 5 |
| Zusätzliche Formeln und relative Auswahl | 60 | 23 | 5 |

Die neu gelösten Physikvarianten enthalten reziproke Modelle mit einem Kosinus und kleinen frei geschätzten Konstanten. Sie erfüllen die numerische Toleranz. Der Prüfer bestätigt für sie keine Identität oder Proportionalität. Alle 15 zuvor identischen Formeln bleiben bei der regulären Auswahl exakt. Bei den beiden relativen Varianten bleibt jeweils ein zusätzlicher Fall nach 20 Sekunden symbolischer Prüfung unbestätigt. Bei I.43.43 wird eine früher als proportional bestätigte Formel durch eine andere numerisch erfolgreiche Formel ersetzt. Wer Struktur oder Vorfaktoren untersucht, kann die normale, die sparsame und die relative Auswahl getrennt einsehen und ihre Ausdrücke vergleichen. [Algebraische Einstufung je Aufgabe und Auswahl](scientific-equation-discovery/composition/symbolic.tsv)

## Kontrollfunktionen außerhalb von LLM-SRBench

Acht vor der Messung festgelegte Funktionsgesetze verwenden je 18 Trainingsserien und je acht neue innere und äußere Serien mit jeweils 32 Punkten. Ganze Trainingsserien bleiben innerhalb einer Falte. Die normale Auswahl auf dem bisherigen Bestand besteht drei der acht Gesetze, mit den zusätzlichen Formeln besteht sie vier. Die relative Auswahl ergibt jeweils dieselbe Trefferzahl. Für das neu bestandene Gesetz ergibt sich auf allen 512 unabhängigen Testpunkten dasselbe Gleitkommaergebnis wie für die folgende erzeugende Funktion.

```text
x0**2 + sin(x1+x2)
```

Beim bisherigen Sieger betrug der größte relative Fehler rund 20,86. Beide Kontrollen mit stärker gekoppelten Schwingungen bleiben ungelöst. [Gesetze, Messreihenziehung und ausführbarer SDK-Vergleich](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificCompositionTransferTest.java)

## Reproduktion mit Java 25

Die vier vorbereiteten Ordner im Beispiel heißen `llm-srbench-data`, `llm-srbench-data-121`, `llm-srbench-data-2025` und `llm-srbench-data-777`. Die öffentliche [Datenrevision und Downloadanleitung](scientific-equation-discovery.md#reproduktion) nennt die erforderlichen Pakete. Die vier Pfade für das Maven-Property werden mit dem Pfadtrenner des Betriebssystems verbunden (unter Linux und macOS mit Doppelpunkt).

```bash
daten="$PWD/target/llm-srbench-data"
ausgabe="$PWD/target/scientific-composition"
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificCompositionBenchmarkTest,ScientificCompositionTransferTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -DscientificCompositionData="$daten:$daten-121:$daten-2025:$daten-777" \
  -DscientificEquationOutput="$ausgabe"
python3 scripts/summarize-scientific-composition.py "$ausgabe/vergleich" \
  "$ausgabe/llm-srbench-data" "$ausgabe/llm-srbench-data-121" \
  "$ausgabe/llm-srbench-data-2025" "$ausgabe/llm-srbench-data-777"
```

Für die algebraische Auswertung des Hauptlaufs den folgenden Befehl für die Varianten `bisher`, `zerlegt`, `relativ` und `kombiniert` ausführen.

```bash
variante=zerlegt
python3 scripts/audit-scientific-equation-benchmark.py \
  --data-dir target/llm-srbench-source \
  --models "$ausgabe/llm-srbench-data/models.tsv" \
  --scores "$ausgabe/llm-srbench-data/scores.tsv" \
  --variant "$variante" --seconds 20 --output "$ausgabe/struktur-$variante.tsv"
```
