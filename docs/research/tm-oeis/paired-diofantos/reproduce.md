# Reproduktion unter Linux

Der Lauf verwendet OpenJDK 25.0.1, Python 3.12.16, pandas 2.2.3, SymPy 1.14.0 und Diophantine 0.2.0 auf einem AMD EPYC 9V74. Der Java-Heap ist auf 256 MiB begrenzt. Python verwendet sein reguläres Speichermodell. Zeitbudget und CPU-Affinität gelten für beide Laufzeitumgebungen.

Vorausgesetzt sind die [TM-OEIS-Datei der Autoren](https://github.com/B0Gec/Diofantos/blob/f4811522bf85a2ab841a0424c75d7ab5d201ced9/julia/urb-and-dasco/OEIS_easy.txt), ein lokaler Ordner mit den unveränderten Dateien [exact_ed.py](https://github.com/B0Gec/Diofantos/blob/f4811522bf85a2ab841a0424c75d7ab5d201ced9/exact_ed.py) und [diophantine_solver.py](https://github.com/B0Gec/Diofantos/blob/f4811522bf85a2ab841a0424c75d7ab5d201ced9/diophantine_solver.py) sowie eine Python-Umgebung mit den oben genannten drei Paketen. Die Vorbereitung prüft den Datenhash, der Worker prüft die Hashes beider Quelldateien. Die Vergleichsgrenzen für Diofantos stammen aus dem [archivierten Autorenlauf](https://github.com/B0Gec/Diofantos/blob/f4811522bf85a2ab841a0424c75d7ab5d201ced9/results/good/transfoeis_acc2/00002_A000004.txt).

Der [veröffentlichte Java-Vergleichsstand](https://github.com/carstenartur/Regelsuche/commit/305f4e9585188c28a1160e5a5b81a6bf29a9d078) enthält den gemessenen Suchcode. Für den gesonderten Vergleichsstand liegen die folgenden Studienskripte im aktuellen Studienordner.

Aus der Wurzel des Regelsuche-Checkouts. `TM` bezeichnet die Datendatei, `DIO` den Ordner mit beiden Python-Dateien, `OUT` ein leeres Arbeitsverzeichnis und `CORE` einen für alle drei Prozesse zulässigen logischen CPU-Kern.

```bash
mvn -pl regelsuche-discovery-sdk -am -DskipTests test-compile
study=docs/research/tm-oeis/paired-diofantos
cp=$(find "$PWD" -type d -path '*/target/classes' | paste -sd: -)
mkdir -p "$OUT/classes"
javac -cp "$cp" -d "$OUT/classes" "$study/SequenceWorker.java"
python "$study/compare.py" prepare "$TM" "$OUT/panel"
python "$study/compare.py" fit sdk "$OUT/panel/inputs.tsv" "$OUT/sdk.tsv" --core "$CORE" --classpath "$OUT/classes:$cp"
python "$study/compare.py" fit diofantos "$OUT/panel/inputs.tsv" "$OUT/dio.tsv" --core "$CORE" --source "$DIO"
python "$study/compare.py" fit implicit "$OUT/panel/inputs.tsv" "$OUT/implicit.tsv" --core "$CORE" --classpath "$OUT/classes:$cp"
python "$study/compare.py" score "$OUT/panel/answers.tsv" "$OUT/results.tsv" "$OUT/sdk.tsv" "$OUT/dio.tsv" "$OUT/implicit.tsv"
```

Beide SDK-Profile verwenden die dokumentierten Grenzen für Rekurrenzen und Generatoren. Für jeden Solver startet der Worker ohne Verbindung zu einer OEIS-Datenbank. Nur der Prozess für die spätere Auswertung öffnet `answers.tsv`. Der Diofantos-Adapter ruft die ursprüngliche Suchfunktion mit 25 Werten auf und setzt in der anschließenden unabhängigen Rekonstruktion zehn Platzhalter für die Ausgabelänge. Die Originalfunktion baut alle Werte selbst aus den Anfangswerten auf. Die Kontrollrechnung mit Fibonacci und den Platzhaltern 0 und −937 ergibt dieselben zehn richtigen Prognosen.

Der zweite Lauf verwendet denselben Java-Klassenpfad. Das verkleinerte Panel wird erneut aus derselben Datei bestimmt.

```bash
python "$study/compare.py" prepare "$TM" "$OUT/eight" --count 8
python "$study/compare.py" fit sdk "$OUT/eight/inputs.tsv" "$OUT/eight/sdk.tsv" --core "$CORE" --seconds 30 --classpath "$OUT/classes:$cp"
python "$study/compare.py" fit diofantos "$OUT/eight/inputs.tsv" "$OUT/eight/dio.tsv" --core "$CORE" --seconds 30 --source "$DIO"
python "$study/compare.py" fit implicit "$OUT/eight/inputs.tsv" "$OUT/eight/implicit.tsv" --core "$CORE" --seconds 30 --classpath "$OUT/classes:$cp"
python "$study/compare.py" score "$OUT/eight/answers.tsv" "$OUT/eight/results.tsv" "$OUT/eight/sdk.tsv" "$OUT/eight/dio.tsv" "$OUT/eight/implicit.tsv"
```

Die nach Abschluss des Fünfsekundenvergleichs ausgeführte Diagnose berechnet für die zwei exklusiven Treffer weitere 128 Glieder und vergleicht sie mit der anschließend herangezogenen Katalogdefinition.

```bash
python "$study/digits.py" "$OUT/panel" "$DIO" "$OUT/digits.tsv" --classpath "$OUT/classes:$cp"
cmp "$OUT/digits.tsv" "$study/digits.tsv"
```
