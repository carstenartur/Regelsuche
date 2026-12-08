# Paarweise Höhenänderungen auf Pangs Gitter

Pangs 65.537 höchste exakt ausgewertete Überlappungen treten bei geraden Zellverschiebungen auf. Das legt nahe, Höhe innerhalb jedes benachbarten Zellenpaars zu übertragen. Die einfachste getestete Regel verwendet dieselbe rationale Stärke im gesamten Gitter. Für die stärkere Konstruktion unterscheiden sich die Koeffizienten in 64 aufeinanderfolgenden Bereichen. Beide Regeln gehen direkt von Pangs Original mit N = 4.816.896 und D = 10¹⁸ aus. [Originaldaten und Prüfer von Pang](https://github.com/pangjiea/erdos-1b-record/tree/951e7bbc1b571485b3967b04f7a6edc15d26d576) · [Katalogeinreichung #605](https://github.com/teorth/optimizationproblems/pull/605)

| Regel | Verbesserung gegenüber Pangs exaktem Bruch | Obere Schranke, auf 18 Nachkommastellen aufgerundet | Maximierende Verschiebung |
| --- | ---: | ---: | ---: |
| [384 Einzeländerungen](pang-delta.json) | 2,95598 · 10⁻¹⁷ | 0,380855628332931599 | +1.700.704 |
| [1 Koeffizient](pang-pairs-1.csv) | 8,87570 · 10⁻¹⁷ | 0,380855628332931540 | −1.929.624 |
| [64 Koeffizienten](pang-pairs-64.csv) | 2,66845 · 10⁻¹⁶ | 0,380855628332931362 | +1.764.011 |

Für ein Paar mit ganzzahligen Höhen a und b sei m = min(a, b, D−a, D−b). Bei Koeffizient c und Skala S wird δ = sgn(c)⌊m|c|/S⌋ von der rechten in die linke Zelle übertragen. Damit bleiben beide Höhen in [0,D] und die Summe bleibt paarweise exakt erhalten. Die einfache Regel setzt c = 1 und S = 500.000.000. Die Regel mit 64 Koeffizienten setzt S = 10¹¹. Bereich j beginnt beim nullbasierten Paarindex ⌊j(N/2)/64⌋.

Die stärkste obere Schranke in der Tabelle beträgt exakt

$$\frac{4777453001808290994241133673420847330283}{12544000000000000000000000000000000000000}.$$

Für die Ein-Koeffizienten-Regel lautet der Bruch 305756992115730766603261848284044681935113 / 802816000000000000000000000000000000000000. Die exakten Ganzzahlmaxima und SHA-256-Werte sind unten aufgeführt. Die unbekannte Minimum-Overlap-Konstante kann noch kleiner sein.

## Suche und vollständige Prüfung

Die numerische Suche berechnet die Abstände zum Maximum aus den exakten Ganzzahlüberlappungen des Ausgangszeugen. Aus dem Höhenübertrag jedes Bereichs ergibt sich per FFT eine lineare Änderung für jeden berücksichtigten Lag. Ein lineares Programm mit nachträglich ergänzten verletzten Nebenbedingungen passt die Koeffizienten an. Eine eindimensionale Suche nutzt anschließend auch den quadratischen Term. Gerundet wird erst beim Erzeugen der endgültigen Höhen. Der Suchfilter lässt Verschiebungen mit größerem Ausgangsabstand aus. Die exakte Zertifizierung berücksichtigt alle 9.633.791 Verschiebungen. Zwischen den Gitterstellen ist die Überlappung affin. [Definition und Herleitung](README.md#die-exakte-aussage)

| Bereiche | Ganzzahliges Maximum | SHA-256 der geänderten i64le-Höhen |
| ---: | ---: | --- |
| 1 | 917270976347192299809785544852134045805339 | `82178e7426c983dc3f472c452b34f7c8ecd0443eb74ee3cb0791f29f0741a382` |
| 64 | 917270976347191870894297665296802687414336 | `7f1555f6c902cea5cae622a4b03133dec686138b575720c3600c94f7f9e85797` |

GMP und Pangs unabhängiger C-Prüfer mit drei Primmoduli bestätigen beide Maxima. Der C-Prüfer verwendet die entgegengesetzte Lag-Konvention und bestätigt auch seine drei Negativkontrollen. Der Java-25-Prüfer bestätigt den Bruch der 64-Bereiche-Regel über das öffentliche Regelsuche-SDK. [Prüfprotokolle](pair-verification.txt)

```sh
study=docs/research/compact-minimum-overlap
base=https://raw.githubusercontent.com/pangjiea/erdos-1b-record/951e7bbc1b571485b3967b04f7a6edc15d26d576
curl -fL "$base/heights_4816896_D1e18_u64.bin.gz" -o pang.i64le.gz
python "$study/replay_pairs.py" pang.i64le.gz 100000000000 "$study/pang-pairs-64.csv" --write-heights pairs.i64le
curl -fL "$base/verify_exact_ntt.c" -o verify_exact_ntt.c
cc -O3 -fopenmp verify_exact_ntt.c -o verify_exact_ntt
./verify_exact_ntt pairs.i64le 4816896 1000000000000000000 --negative-controls
mvn -pl regelsuche-optimization-sdk -am -Dtest=MinimumOverlapTest,LongOverlapVerifierTest -Dsurefire.failIfNoSpecifiedTests=false test
cp=regelsuche-optimization-sdk/target/classes:regelsuche-math-algorithms/target/classes:regelsuche-core/target/classes
java -Xmx448m -cp "$cp" "$study/LongOverlapReplay.java" pang.i64le.gz 4816896 1000000000000000000 240353300 100000000000 "$study/pang-pairs-64.csv"
```

Für die optionale Suchwiederholung werden NumPy 2.3.5, SciPy 1.17.0 und gmpy2 2.3.2 verwendet. Die Zertifizierung mit gespeicherten Koeffizienten benötigt keinen Optimierer.

```sh
OPENBLAS_NUM_THREADS=1 python "$study/search_pairs.py" pang.i64le.gz 64
```
