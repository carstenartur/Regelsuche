# Dünn besetzte implizite Rekurrenzen

Der optionale Sucher hat aus 25 Werten die definierende Rekurrenz von Dana Scotts Folge A048736 gewonnen. Im vollständigen Vergleich kam genau eine richtige Zehnerprognose hinzu. Messung und Auswahl wurden vorab festgelegt. [Protokoll](protocol.md) · [Messwerte und SHA-256-Prüfsummen](results.json) · [Alle geänderten Entscheidungen](changes.tsv)

| 25 sichtbare und 10 zurückgehaltene Werte | Bisheriges Portfolio mit Differenzenprodukten | Zusätzlich implizite Rekurrenzen |
| --- | ---: | ---: |
| TM-OEIS, 10.000 | 2.617 richtig / 204 falsch / 7.179 Enthaltungen | 2.618 / 204 / 7.178 |
| Zufallsbits, 10.000 | 0 / 5 / 9.995 | 0 / 5 / 9.995 |
| Neue OEIS-Einträge, 128 | 5 / 0 / 123 | 5 / 0 / 123 |

Auf TM-OEIS entspricht der Zuwachs 0,01 Prozentpunkten. Die beiden Arme lieferten auf der neuen Stichprobe genau dieselben Prognosen. Die Auswahl setzte nach den bereits veröffentlichten 512 und anschließend 128 unabhängigen Fällen fort. Von weiteren 264 geprüften Einträgen wurden 125 wegen zu kurzer oder inaktiver Daten und elf wegen präfixübergreifender affiner Übereinstimmung ausgeschlossen. Die Java-Prozesse erhielten anonyme Schlüssel, Startindizes und die ersten 25 Werte. Der Vergleich mit einem getrennten Aufruf des früheren SDK reproduzierte dessen Prognosen auf allen 20.128 Fällen. [Stichprobe](selection.json)

## Die entdeckte Gleichung

Die drei gefundenen Monome ergeben für A048736 die Gleichung

$$a(n)\,a(n-4)=a(n-1)\,a(n-3)+a(n-2).$$

Die nächsten zehn vom SDK berechneten Werte stimmen mit sämtlichen Prüfwerten überein. Die nach der Auswertung eingesehene OEIS-Definition enthält genau diese Rekurrenz und die vier beobachteten Startwerte 1,1,1,1. Positive Anfangswerte und der positive Zähler sichern bei jedem weiteren Schritt einen von null verschiedenen Nenner. Der Vergleich identifiziert hier dieselbe Regel über den Prüfblock hinaus. [Eingefrorener OEIS-Eintrag](https://github.com/oeis/oeisdata/blob/bad7b4f6390ba97a8a74ae5622c6dd7da5606216/seq/A048/A048736.seq)

## Suche und Abbruch

`SequenceGenerators.Limits.withSparseImplicitRecurrences()` schaltet die zusätzliche Familie ein. Aus Index, Ziel und vier Verzögerungen bildet sie Monome bis Grad zwei. Sie prüft Träger aus zwei oder drei Monomen, die einen unbekannten Wert, eine Verzögerung und ein nichtlineares Glied enthalten. Modulare Minoren verwerfen vollrangige Träger. Bei einem verschwundenen modularen Pivot prüft der Sucher die beiden Spalten zusätzlich exakt. Die ganzzahlige Elimination verwendet den vorhandenen `IntegerRowKernel` und das gemeinsame Arbeitsbudget. Die Richtung des eindimensionalen Kerns liefert teilerfremde Koeffizienten mit Betrag höchstens 256.

Der Sucher prüft ab dem ersten möglichen Index jeden Trainingswert. Eine lineare Gleichung muss sich ohne Rest lösen lassen. Bei einer quadratischen Gleichung muss die Diskriminante ein exaktes Quadrat und genau eine der verschiedenen Wurzeln ganzzahlig sein. Eine doppelte ganzzahlige Wurzel gilt als eindeutig. Bei einer singulären Gleichung, zwei ganzzahligen Wurzeln oder einer nichtganzzahligen Fortsetzung enthält sich das Modell. Mindestens fünf getrennte Beobachtungen müssen ohne zwischenzeitliche Korrektur vorhergesagt werden. Die neue Familie greift nur nach einer Enthaltung aller früheren Portfolioentscheidungen einschließlich der optional zugeschalteten Differenzenprodukte. Frühere Konflikte behalten Vorrang.

## Diagnose nach dem Hauptversuch

Eine reproduzierbar gezogene Entwicklungsstichprobe aus 256 früheren TM-Enthaltungen ergab 219 Fälle ohne tragfähige Trainingsrelation und 36 Fälle mit weniger als sechs verschiedenen Trainingswerten. In einem Fall scheiterte der einzige auf den Trainingsdaten passende Kandidat an der inneren Validierung. Für einen Ausbau sprechen hier die fehlenden Kandidaten. Eine andere Reihenfolge bestehender Modelle hätte keinem dieser Fälle geholfen. Die 219 Fälle können mehrere Ursachen haben, etwa Monomwahl, Ordnung, Koeffizientengrenze oder fehlende Eindeutigkeit. [Diagnose je Eintrag](diagnosis.tsv)

Die Bitkontrolle erreicht die Mindestzahl unterschiedlicher Trainingswerte prinzipiell nicht. Als zusätzliche Gegenprobe wurden deshalb die ersten 35 Werte realer TM-Folgen jeweils deterministisch permutiert. Von der mengenunabhängigen Hash-Reihenfolge gingen die ersten 1.000 Fälle mit mindestens sechs verschiedenen Werten unter den ersten 20 ein. Alle 1.000 blieben für beide Verfahren ohne Prognose. Diese Zusatzkontrolle wurde nach dem Hauptversuch auf dem unveränderten Sucher ausgeführt. [Zahlen](shuffle.json)

## Reproduktion mit Java 25 und Maven

`TM`, `OEIS` und `LODA` bezeichnen die eingefrorenen Quellen des [Vorgängerversuchs](../step-products/README.md). `BASE` ist ein separater Checkout von `6e1e0bd59e80730e19bbb9da33fea403a8243917`. Alle folgenden Befehle laufen vom Projektstamm aus. `OUT` ist ein neues Arbeitsverzeichnis.

```bash
set -eu
mkdir -p "$OUT"
study=docs/research/tm-oeis/sparse-implicit
worker=de.regelsuche.sdk.discovery.StepProductCompetition
sample=docs/research/tm-oeis/independent-panel/run.py
classpath() { find "$1" -type d \( -path '*/target/classes' -o -path '*/target/test-classes' \) | paste -sd: -; }
(cd "$BASE" && mvn -pl regelsuche-discovery-sdk -am test-compile)
mvn -pl regelsuche-discovery-sdk -am test -Dtest=SparseLagRootTest,SparseLagCompetitionTest,SequenceGeneratorsTest,SequencePortfolioTest,DelayedLinearRecurrenceTest,StepDifferenceProductTest -Dsurefire.failIfNoSpecifiedTests=false
CP=$(classpath "$PWD")
CP0=$(classpath "$BASE")
python3 docs/research/tm-oeis/step-products/run.py prepare-tm "$TM" "$OUT/tm"
python3 "$sample" prepare --tm "$TM" --oeis "$OEIS" --loda "$LODA" --sdk "$BASE" --output "$OUT/first"
python3 "$sample" prepare --tm "$TM" --oeis "$OEIS" --loda "$LODA" --sdk "$BASE" --continue-after "$OUT/first" --output "$OUT/second"
python3 "$sample" prepare --tm "$TM" --oeis "$OEIS" --loda "$LODA" --sdk "$BASE" --continue-after "$OUT/first" --continue-after-products "$OUT/second" --output "$OUT/fresh"
for panel in tm fresh; do
  java -Xmx256m -cp "$CP0" "$worker" "$OUT/$panel/inputs.tsv" "$OUT/$panel/product-predictions.tsv"
  java -Xmx256m -cp "$CP" "$worker" "$OUT/$panel/inputs.tsv" "$OUT/$panel/implicit.tsv" --sparse-implicit
done
python3 "$study/score.py" --tm "$OUT/tm" --fresh "$OUT/fresh" --tm-predictions "$OUT/tm/implicit.tsv" --fresh-predictions "$OUT/fresh/implicit.tsv" --output "$OUT/report"
cmp "$study/results.json" "$OUT/report/results.json"
cmp "$study/changes.tsv" "$OUT/report/changes.tsv"
python3 "$study/diagnose.py" "$OUT/tm" "$OUT/diagnose.tsv"
mkdir "$OUT/classes"
javac -cp "$CP" -d "$OUT/classes" "$study/SparseLagDiagnostics.java"
java -cp "$OUT/classes:$CP" de.regelsuche.math.algorithms.sequence.SparseLagDiagnostics "$OUT/diagnose.tsv" > "$OUT/diagnosis.tsv"
cmp "$study/diagnosis.tsv" "$OUT/diagnosis.tsv"
python3 "$study/shuffle.py" prepare "$TM" "$OUT/shuffle"
java -Xmx256m -cp "$CP" "$worker" "$OUT/shuffle/inputs.tsv" "$OUT/shuffle/implicit.tsv" --sparse-implicit
python3 "$study/shuffle.py" score "$OUT/shuffle" > "$OUT/shuffle.json"
cmp "$study/shuffle.json" "$OUT/shuffle.json"
```
