# Eine einzige Übertragung auf Pangs Gitter

Aus Pangs ursprünglichen 4.816.896 Höhen mit Nenner 10¹⁸ zieht das Java-SDK
89.197 ganzzahlige Einheiten von Zelle 3.207.249 ab und fügt sie zu Zelle
951.056 hinzu. Beide Indizes sind nullbasiert. Die Auswahl der beiden Zellen
erfolgt durch `MinimumOverlapSdk.proposeExchange` für die ursprüngliche
maximierende Verschiebung −1.083.676. Die übertragene Menge wurde danach
zwischen konkurrierenden Verschiebungen optimiert. Die Änderung erhält
die Masse. [Zwei Änderungen](pang-two-cell-delta.json) · [Ausgangswert und Konstruktion](README.md)

Die genaue neue obere Schranke lautet

$$\frac{30575699211573083780124203743950966397023}{80281600000000000000000000000000000000000}
=0{,}38085562833293162792126967753446576048\ldots.$$

Das ist eine Verbesserung um rund 7,16924 · 10⁻²⁰ gegenüber dem Original.
Die 384-Zellen-Verfeinerung derselben Quelle erreicht eine stärkere Schranke.
Die vollständige GMP-Rechnung liefert über alle 9.633.791 Verschiebungen
den eindeutigen Maximierer +770.548. Der Java-Prüfer mit NTT und chinesischem
Restsatz bestätigt den Bruch und die Verschiebung unabhängig. Sein ganzzahliger Überlappungszähler
ist 917270976347192513403726112318528991910690. Der rohe geänderte Zeuge
hat SHA-256 `90b2f76e87bb064846e5fc8d9698ad35c523306f6b2f0c09e367eaecf1dbd790`.

Für dieses Zellenpaar ist die ganzzahlige Menge sogar eindeutig optimal.
Bezeichnet s die verschobene Menge, ergeben sich für zwei Verschiebungen
die folgenden exakten Funktionen. Ihre quadratischen Koeffizienten
verschwinden, weil weder die Verschiebung null noch der Abstand der beiden
geänderten Zellen vorliegt.

| Verschiebung k | T(k,0) | Änderung pro Einheit s |
|---:|---:|---:|
| −1.083.676 | 917270976347192513576393630878036623190085 | −1935815463995756530 |
| +770.548 | 917270976347192513282185623817132656262253 | +1362607357886434921 |

Auch die Verbesserung gegenüber dem Original lässt sich direkt aus dessen
beiden größten Werten prüfen. Ihr Abstand beträgt 294208007060903966927832.
In jeder Verschiebung ist die Änderung höchstens 2Ds + 2s² im Betrag
(D = 10¹⁸). Die beiden linearen Terme der Überlappung ändern sich jeweils
höchstens um Ds, der quadratische Term höchstens um 2s². Bei s = 89.197
ergibt das 178394000000015912209618, weniger als den ursprünglichen Abstand.
Jeder frühere Verfolger bleibt somit unter dem alten Maximum, und der alte
Maximierer fällt gemäß der ersten Gerade.

Bei s = 89.196 übersteigt die erste Gerade das zertifizierte Maximum bei
89.197 um 522432942131829515 Einheiten. Für jedes kleinere s nimmt die erste
Gerade weiter zu. Bei s = 89.198 übersteigt die zweite Gerade dasselbe Maximum
um 1362607357886434921 Einheiten und steigt für jedes größere s weiter. Diese
beiden unteren Schranken und das zertifizierte Maximum bei 89.197 beweisen
die Optimalität für dieses Paar. Die von Feng übernommene feste Schrittweite
von einer Million Einheiten verschlechtert die Schranke auf Pangs Gitter um
rund 4,44 · 10⁻¹⁹.

Zur Reproduktion dienen dieselben Daten und Programme wie im Hauptbericht.

```sh
study=docs/research/compact-minimum-overlap
cp=regelsuche-optimization-sdk/target/classes:regelsuche-math-algorithms/target/classes:regelsuche-core/target/classes
python "$study/replay_witness.py" /tmp/pang.i64le.gz "$study/pang-two-cell-delta.json" --write-heights /tmp/pang-two-cell.i64le
java -Xmx448m -cp "$cp" "$study/LongOverlapReplay.java" /tmp/pang-two-cell.i64le 4816896 1000000000000000000 240353300
```
