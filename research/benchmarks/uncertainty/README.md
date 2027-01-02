# Wann reicht die Evidenz für eine Formel?

Die Prüfung bleibt optional. Auf 30 Temperaturfühlern sinkt die Zahl der falschen Freigaben von 14 auf eine. Zugleich gehen netto sechs richtige Ergebnisse verloren. Auf 100 ERBench-Aufgaben bleiben nur acht Freigaben, davon fünf mit Fehlern auf den unabhängigen Prüfzeilen.

## Was die Prüfung entscheidet

Das Verfahren übernimmt Ideen aus [Zhang et al., SR-Cert](https://arxiv.org/abs/2612.46862). Die Suche liefert fertige Formeln. Die Prüfung verwendet weder Referenzformeln noch Textbeschreibungen. Jeder Messpunkt hat eine eigene absolute Fehlergrenze in der Einheit der Zielgröße. Eine Standardabweichung allein liefert dafür keine Garantie.

1. `FormulaValidation.check` verlangt für jede Messung eine endliche Prognose innerhalb der geschlossenen Fehlergrenzen. Das Protokoll enthält je Vorschlag den Index des ersten Verstoßes oder −1 sowie die Anzahl der Kürzungen.
2. Bei portablen Ausdrücken mit höchstens 63 Knoten und Tiefe 12 versucht die Prüfung, einzelne Summanden oder Subtrahenden zu entfernen. Sie übernimmt die erste zulässige Kürzung in Baumreihenfolge und beginnt dann von vorn. Koeffizienten bleiben fest. Größere und undurchsichtige Modelle durchlaufen die Prüfung unverändert.
3. Der Anwender gibt zusätzlich erreichbare Eingaben ohne Zielwerte und ihre erwarteten Messfehler vor. Auf jeder Eingabe müssen die Vorhersageintervalle aller passenden Vorschläge einschließlich der Zwischenstufen einer Kürzung einen gemeinsamen Punkt haben. Eine Definitionslücke führt zu `DOMAIN`. Bei Widerspruch liefert `AMBIGUOUS` den Index der Messstelle mit der größten Lücke zwischen den äußeren Intervallen. Der Rundungsschutz aus `CoefficientMeasurement` unterdrückt eine Messempfehlung bei Abständen bis 32 ULP. Dann bleibt der Index −1. Ein Abbruch der Prüfung gibt keine Formel frei.
4. Bei Übereinstimmung gewinnt die Formel mit den wenigsten Rechenoperationen, bei Gleichstand die erste. Wer sie einsetzen will, prüft diese festgelegte Wahl mit `Report.confirm` genau einmal auf reservierten Beobachtungen. Ein Verstoß ergibt `HOLDOUT_FAILED`. Die Auswahl erhält keinen zweiten Versuch. Der Aufrufer trennt diese Beobachtungen von der Suche und bewahrt weitere Daten für die endgültige Auswertung auf.

Die Freigabe gilt für die geprüften Punkte und Grenzen. Auch eine einzelne passende Formel kann an anderer Stelle scheitern. Die [DLMF-Korrekturen 1.2.9](https://dlmf.nist.gov/errata/) liefern dafür Kontrollfälle in `FormulaValidationTest`. Bei 4.7.13 trennt ein zusätzlicher Wert additive und multiplikative Konstanten. Bei 4.20.13 unterscheidet er eine konstante und eine oszillierende Lösung. Bei 4.26.9–10 widerlegt die Gegenfrequenz eine unzulässige Verallgemeinerung.

## Gepaarter Blindversuch

| Aufgaben | Entscheidung | Richtig | Falsch | Enthaltung |
| --- | --- | ---: | ---: | ---: |
| 100 ERBench | Niedrigster Anpassungs-RMSE | 3 | 97 | 0 |
| 100 ERBench | Prüfung mit Freigabe | 3 | 5 | 92 |
| 30 DS18B20 | Niedrigster Anpassungs-RMSE | 16 | 14 | 0 |
| 30 DS18B20 | Prüfung mit Freigabe | 10 | 1 | 19 |

**Richtig** verlangt auf jeder äußeren Prüfzeile einen absoluten Fehler innerhalb der dortigen Toleranz. Gemessen wird eine numerische Einsatzentscheidung. Die zusätzliche symbolische Prüfung durch `metrics.recovery` des ERBench-Autorenpakets erkennt bei beiden Verfahren **keinen einzigen Treffer** an. Die Suche liefert frei angepasste Gleitkommakoeffizienten ohne nachträgliche Rationalisierung. Auch Zeitüberschreitungen im Originalauswerter gelten als Misserfolg. Ein Vorteil bei der symbolischen Rekonstruktion ist damit unbelegt.

Für ERBench sinkt die Zahl falscher numerischer Freigaben bei gleicher Trefferzahl um 94,8 %. Die geringe Zahl von drei Treffern und die 92 Enthaltungen begrenzen die Aussage. Bei den Sensoren bleiben fünf bisher richtige Entscheidungen richtig. Fünf neue Treffer stehen einem direkten Rückschritt und zehn Enthaltungen bei bisher richtigen Entscheidungen gegenüber. Die angestrebte Reduktion um 30 % bei mindestens gleicher Trefferzahl wird dort verfehlt.

**Aufgaben.** Der [ERBench-Originalgenerator](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f) erzeugt für 100 verschiedene syntaktische Familien des öffentlichen Trainingskorpus neue Messungen. Die Auswahl folgt einer festen Hash-Reihenfolge über Gleitkommaaufgaben, mit 32 Proben je Dimension, α = 0,5 und ohne Rauschen. Frühere Versuche können ähnliche oder dieselben Familien enthalten. Die Toleranz beträgt 10⁻⁸ + 10⁻⁶ · |y|. Die [30 Temperaturkurven](../../../browser/formellabor/calibration-study/data/README.md) stammen von Janne Erik Torvela, University of Oulu, CC BY 4.0. Die äußere Prüfung verwendet die Indizes 4, 8, 12 und 16 ab null. Für diesen Versuch gilt 0,03 °C + 0,0005 · |x| mit x in °C. Beide Toleranzregeln sind Versuchsvorgaben. Für die Sensoren liegen keine bestätigten Unsicherheiten pro Stufe vor. Alle Fühler stammen aus derselben Kammer.

**Trennung und Zeitbudget.** Pro Aufgabe bleiben die ersten ⌊4n/5⌋ der verfügbaren Zeilen für die Anpassung, die übrigen für die einmalige Kontrolle der gewählten Formel. Beide Varianten erhalten dasselbe einmal erzeugte Archiv aus `structure` und `polynomial` mit je 750 ms und höchstens 31 direkten Operationen pro Vorschlag. Die Ausgangswahl ist `FormulaLeaders.bestKnown()`. Die zusätzliche Prüfung erhält bis zu 1.200 ms. Sie vergleicht bis zu zwölf Mittelpunkte benachbarter Anpassungszeilen bei maximalem Fehlerradius dieser Zeilen. Alle 19 Enthaltungen bei den Sensoren entstehen erst in der Prüfung auf zurückbehaltenen Zeilen. Die äußeren Prüfzeilen und die Referenzformeln liegen getrennt. Das Java-Programm öffnet nur den Trainingsordner.

Beide Varianten haben dieselbe Obergrenze von 3.000 ms Prozess-CPU pro Aufgabe einschließlich Archiv, Entscheidung und Formelexport. Die gemeinsame Suche wird beiden voll angerechnet. Der Höchstwert betrug 1.510 bzw. 1.520 ms. Insgesamt waren es 5,21 bzw. 5,47 CPU-Sekunden. Kurze Abschnitte unterhalb der Uhrenauflösung können als null erscheinen. Die Zeiten sind Einzelmessungen und hängen unter anderem vom JIT ab. Verbleibende Zeit wurde nicht für weitere Suchen verwendet. Der Vergleich isoliert die Auswahl aus demselben Archiv.

## Nachvollziehen

[Ergebnistabelle](paired.csv) · [vor der Auswertung gespeicherte Entscheidungen](choices.csv) · [Experiment](experiment.py) · [Java-Auswahl](UncertaintyTrial.java)

Die Tabelle enthält Aufgabe, Archivgröße, angerechnete CPU-Nanosekunden, Prüfstatus und je zwei äußere numerische bzw. symbolische Entscheidungen. Leere Felder kennzeichnen Enthaltungen oder ein fehlendes symbolisches Ziel. Die vor der Auswertung gespeicherte Tabelle enthält die ersten fünf Spalten sowie die beiden exportierten Formeln.

In einem leeren Verzeichnis die Dateien `train.csv`, `src/benchmark.py`, `src/utils.py` und `src/metrics.py` obiger ERBench-Revision unter `author/` bereitstellen. Gemessen mit Temurin 25.0.5, Python 3.12.16, NumPy 2.3.5, SymPy 1.14.0, pandas 2.2.3, SciPy 1.17.0, scikit-learn 1.8.0, zss 1.2.0 und tqdm. `ROOT` verweist auf Regelsuche und `CP` enthält den absoluten Klassenpfad des mathematischen Kerns samt Abhängigkeiten.

```bash
B="$ROOT/research/benchmarks/uncertainty"
cp "$ROOT/browser/formellabor/calibration-study/data/curves.csv" .
export OPENBLAS_NUM_THREADS=1
python3 "$B/experiment.py" generate
tr ',' '\t' < "$B/choices.csv" > choices.tsv
sha256sum choices.tsv
python3 "$B/experiment.py" score > replay.csv
diff "$B/paired.csv" replay.csv
```

Der SHA-256-Wert der vor Öffnen der Prüfwerte gespeicherten Entscheidungen ist `2f0f710714a3f0f71a40f55896d146dd396d7e3c0699e1a7d01d5546b974adc1`. Für eine neue Suche anstelle der Rückwandlung von `choices.csv` folgende Befehle verwenden. Zeitabhängige Grenzen können zu anderen Archiven führen.

```bash
mkdir classes
javac -proc:none -Xlint:all -Werror -cp "$CP" -d classes "$B/UncertaintyTrial.java"
java -XX:ActiveProcessorCount=1 -Xmx1g -cp "classes:$CP" UncertaintyTrial > choices.tsv
```
