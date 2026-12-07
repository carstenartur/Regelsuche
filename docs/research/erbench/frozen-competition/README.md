# Offizieller ERBench-Lauf und öffentliche Probe

## Offizielle Wettbewerbswertung am 7. Dezember 2026

Der Veranstalter stellte 4.000 private numerische Aufgaben bereit. Der zuvor eingefrorene Java-Solver erzeugte für jede Trainingsmatrix eine Formel mit dem Profil `joint`, einem CPU-Kern und 45 Sekunden Höchstzeit je Aufgabe. Bei allen 4.000 Einträgen bestand die Zuordnung zur Eingabematrix. Die Formeln wurden in der ursprünglichen Reihenfolge übertragen. Das Portal bestätigte das Format und den Abschluss der offiziellen Wertung.

| Kennzahl vom Veranstalter | Regelsuche | Rang unter den 9 gelisteten Einträgen |
| --- | ---: | ---: |
| Recovery | 0,10825 (433/4.000) | 2 |
| Recovery, normalisierte Variante | 0,108 | 2 |
| Pareto-Score | 54.868,9720 | 7 |
| Pareto-Score, normalisierte Variante | 1,071872 | 4 |

PySR liegt mit 15,625 % Recovery vorn, UDFS erreicht 10,575 %. Jede Einreichung erhält ihr eigenes Aufgabenpaket. Der Originalauswerter zählt u. a. eine konstante Differenz oder einen konstanten Quotienten ungleich null als Recovery. Im Rohmaß fällt das aggregierte RMSE von Regelsuche mit 1,012 × 10¹⁴⁹ sehr groß aus. Das normalisierte RMSE beträgt 0,335916. Die öffentliche Rangfolge ist eine Momentaufnahme.

[Offizielles Leaderboard](https://equation-discovery.ti2.fmi.uni-jena.de/leaderboard/leaderboard.html) · [Aggregierte Vergleichswerte am Auswertungstag](leaderboard-2026-12-07.tsv) · [Definition der Recovery-Metrik](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/blob/95bf15c27de68c3f170ca6140d2e4a811c60344f/src/metrics.py)

## Öffentliche Probe des Wettbewerbsformats

Das vor der Aufgabenauswahl festgelegte [Protokoll](protocol.md) verwendet den Java-Solver aus Produktcommit b5b450ace959abe4892fc4694d846d8ddae694df. Der Adapter verarbeitete alle 16 anonymen Aufgaben im Format des Veranstalters. Die 16 importierten Binärmatrizen waren bytegleich mit den vorbereiteten Trainingsdaten. Die Reihenfolge der Antworten und die Zuordnung der SHA-256-Werte zu jedem Fit wurden erneut geprüft. [16 Formeln](public-submission.json) · [Einzelbefunde](scores.tsv)

| Kriterium | Erfolg |
| --- | ---: |
| Vollständige, zu den Eingaben passende Vorhersagen | 16/16 |
| Recovery des Originalauswerters | 2/16 |
| Bestätigte strenge Identität | 2/16 |
| Alle externen Extrapolationspunkte bestanden | 4/16 |

Beide Identitäten gehören zu eponymous_118. Die beiden zusätzlichen Extrapolationen stammen aus syneq_912. Bei beiden Ziehungen von syneq_4211 erreichte die getrennte symbolische Identitätsprüfung das Viersekundenlimit. Die beiden Ziehungen je Familie teilen dieselbe Struktur. Die öffentliche Probe liefert eine Vergleichsbasis für einen gesonderten, vom Veranstalter bereitgestellten Lauf.

## Reproduktion

Java 25, Maven 3.9.9+, Python mit NumPy, SciPy, pandas, scikit-learn, SymPy, tqdm und zss. Als numerisches Backend für die symbolische Wertung wird Python im getrennten Auswerterprozess verwendet. In der hier vorhandenen Kombination brach die automatische GMP-Auswahl im Originalauswerter bei einem Ausdruck mit SIGABRT ab. Die Vorhersagen wurden vor der Wertung eingefroren. Jeder Fall läuft in einem eigenen Auswerterprozess.

```sh
git clone https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark /tmp/erbench-data
git -C /tmp/erbench-data checkout 95bf15c27de68c3f170ca6140d2e4a811c60344f
mvn -pl regelsuche-discovery-sdk -am test-compile
python scripts/erbench/prepare.py /tmp/erbench-data /tmp/erbench-panel --skip-families 304 --families 8
python docs/research/erbench/frozen-competition/rehearse.py /tmp/erbench-data /tmp/erbench-panel /tmp/erbench-rehearsal
```

Für die geheime Wertung siehe die [Veranstalteranleitung](https://equation-discovery.ti2.fmi.uni-jena.de/submission/submission.html) sowie die drei bestehenden [Adapteraufrufe](../README.md). Als Solver wird das festgelegte Profil `joint` verwendet. Die lokal erzeugten Dateien eines geheimen Laufs gehören außerhalb des Repositorys.
