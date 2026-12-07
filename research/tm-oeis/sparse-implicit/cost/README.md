# Kosten der modularen Spaltenreduktion

Die Suche baut zunächst exakte Monomwerte auf und berechnet für den modularen Rangtest deren nichtnegative Reste modulo 65.521. Passt ein bereits bitgeprüfter Wert in einen vorzeichenbehafteten `long`, kann `Math.floorMod` den identischen Rest ohne die temporären Objekte der `BigInteger`-Division liefern. Dazu zählen `Long.MIN_VALUE`, null, negative Zahlen und positive Vielfache der Primzahl. Für größere Beträge außerhalb des `long`-Bereichs bleibt die exakte `BigInteger`-Reduktion erhalten. Die Regel für Bitlänge, die exakten Spaltenwerte und die Gebühren für die Arbeitsschritte liegen weiterhin vor diesem Austausch.

## Messergebnisse

| Umfang | CPU vorher → nachher | In wie vielen der fünf Paare schneller? | Allokation vorher → nachher |
|---|---:|---:|---:|
| Implizite Familie auf 20 Trainingsgliedern | 63,94 → 57,86 ms | 5/5 | 135,72 → 92,74 MB |
| Vollständiger SDK-Aufruf, 25 sichtbare → 10 neue Glieder | 193,57 → 187,09 ms | 3/5 | 446,98 → 408,04 MB |

Die isolierte Familie benötigte im Median 9,51 % weniger CPU-Zeit. Im vollständigen SDK sank die Allokation um 8,71 %. Der Zeitvergleich des vollständigen SDK schwankte zwischen den JVM-Paaren.

Gemessen wurde auf OpenJDK 25.0.1 mit einem fest zugeordneten logischen Kern je Messreihe, Thread-CPU-Zeit und den vom JVM-Zähler gemeldeten, auf diesem Thread allokierten Bytes. Die Daten stammen von derselben gemeinsam genutzten AMD-EPYC-9V74-Maschine. Die Java-Suche erhält in beiden Armen dieselben Grenzen. Die ersten 256 Fälle einer festen Hashreihenfolge dienten zur Untersuchung möglicher Vereinfachungen an modularen Minoren und Spaltenwerten. Der ausgewählte kleine Austausch wurde auf den unmittelbar folgenden 512 TM-OEIS-Präfixen gemessen. Beide Arme durchlaufen in jedem der fünf Paare ihre eigene JVM in abwechselnder Reihenfolge. Pro JVM wurden zwölf Aufwärmdurchgänge verworfen und für die nächsten sieben der Median verwendet. Die Tabelle zeigt den Median dieser fünf Fork-Werte. Jede Zelle bezieht sich auf einen vollständigen Durchgang über 512 Fälle. Der SDK-Lauf enthält die Ermittlung und Prüfung aller Modellfamilien, die Auswahl und die Berechnung von zehn Werten. Dateilesen und JVM-Start liegen außerhalb der Messschleife. Die Thread-Allokation ist ein Mengenmaß und misst keine Spitzenbelegung des Java-Heaps. [Einzelwerte je Fork](forks.tsv) · [Alle 380 Mess- und Aufwärmdurchgänge](rounds.tsv.gz)

Das ursprüngliche Java-Flight-Recorder-Profil lief über die 10.000 TM-Präfixe und 10.000 Bitkontrollen mit beiden Vergleichsarmen des Studien-Runners. Von insgesamt 1.200 CPU-Samples lagen 58 direkt in der modularen Pivotbestimmung. Die Allokationsstichprobe wies bei der BigInteger-Modulo-Zeile der Spaltenbildung ein hochgerechnetes Gewicht von rund 535 MB aus. Änderungen an der Pivotrechnung zeigten im Vorversuch keine beständige Beschleunigung. Die produktive Änderung beschränkt sich auf die Restberechnung in den Spalten.

## Gleichheit und Grenzen

Auf 10.000 TM-OEIS-Folgen und ihren 10.000 Bitkontrollen, 128 weiteren OEIS-Fällen und 1.000 Kontrollen mit vertauschten Werten stimmen die Dateien mit den beiden Prognosen und der jeweiligen Entscheidung vor und nach der Änderung byteweise überein. Die drei SHA-256-Werte beginnen mit `f7cd45f7`, `72f487db` und `3f6530ff`. Auf den 512 Zeitmessfällen lieferte die isolierte Suche in beiden Varianten insgesamt 520 auf den Trainingswerten passende Modelle und verbuchte 6.099.513 Arbeitseinheiten. Das vollständige SDK gab in beiden Armen auf 144 Fällen zehn Werte zurück.

Die separate Budgetprüfung enthält die ersten 24 dieser Präfixe und sechs synthetische Präfixe mit Vorzeichenwechseln, Primzahlvielfachen und Übergängen bei 2⁶³ und 2¹²⁷. Für jedes Präfix wurden neun Bitgrenzen mit sechs Arbeitsgrenzen kombiniert. Die 1.620 Ergebniszeilen enthalten 618 abgeschlossene und 1.002 begrenzte Durchläufe. Der Abbruchstatus, die tatsächlich verbuchte Arbeit und die Beschreibung jeder gefundenen Regel stimmen zum früheren Stand byteweise überein. Hash der Vergleichsdatei ist `f68041c8a5effe5364d7d9141111872d47f56dc5c3bb50eb1b5bdf71c7772273`. Der Java-Regressionstest vergleicht die Restberechnung direkt mit `BigInteger.mod` an den vorzeichenbehafteten Grenzen, bei positiven und negativen Primzahlvielfachen sowie auf bis zu 4.096 Bit breiten Werten.

## Reproduktion

Zwei getrennte Maven-Checkouts werden benötigt. Für `BEFORE` ist der [veröffentlichte Vergleichsstand](https://github.com/carstenartur/Regelsuche/commit/305f4e9585188c28a1160e5a5b81a6bf29a9d078) verwendbar. Gegenüber dem ursprünglich gemessenen lokalen Stand `80d9c966` unterscheiden sich nur der LODA-Exporter und sein Test. Beide liegen außerhalb des Messpfads. Für einen byteidentischen Vergleichsbaum kann man nach dem Checkout dieser Revision `git restore --source 6e1e0bd59e80730e19bbb9da33fea403a8243917 -- ':(glob)**/LodaRecurrences.java' ':(glob)**/LodaRecurrencesTest.java'` ausführen. `AFTER` bezeichnet den Checkout mit der neuen Restberechnung. `TM_INPUT` ist die nach der [Vorschrift der Hauptstudie](../README.md) vorbereitete Präfixdatei mit 20.000 Fällen. `OUT` ist ein leeres Ausgabeverzeichnis und `CORE` ein verfügbarer logischer CPU-Kern.

```bash
for checkout in "$BEFORE" "$AFTER"; do
    (cd "$checkout" && mvn -pl regelsuche-discovery-sdk -am -DskipTests test-compile)
done
cp_before=$(find "$BEFORE" -type d -path '*/target/classes' | paste -sd: -)
cp_after=$(find "$AFTER" -type d -path '*/target/classes' | paste -sd: -)
study="$AFTER/docs/research/tm-oeis/sparse-implicit/cost"
mkdir -p "$OUT/classes"
javac -cp "$cp_after" -d "$OUT/classes" "$study/SparseLagCost.java" "$study/SparseLagBudgetReplay.java"
for mode in kernel sdk; do
    python "$study/measure.py" "$TM_INPUT" "$OUT/$mode" "$mode" --core "$CORE" \
        --before "$OUT/classes:$cp_before" --after "$OUT/classes:$cp_after"
done
for arm in before after; do
    if [ "$arm" = before ]; then cp="$cp_before"; else cp="$cp_after"; fi
    java -Xmx128m -cp "$OUT/classes:$cp" de.regelsuche.math.algorithms.sequence.SparseLagBudgetReplay \
        "$OUT/kernel/panel.tsv" > "$OUT/budget-$arm.tsv"
done
cmp "$OUT/budget-before.tsv" "$OUT/budget-after.tsv"
sha256sum "$OUT/budget-after.tsv"
```
