# Exakte Zeugen für das Minimum-Overlap-Problem von Erdős

Der Java-25-Kern findet kompakte symmetrische Dichten aus wenigen Stützwerten. Ein zweiter Versuch verfeinert zwei veröffentlichte rationale Zeugen. Die verbesserte Konstruktion auf dem Gitter aus [Pangs Einreichung #605](https://github.com/teorth/optimizationproblems/pull/605) liefert

$$C_{1b}\leq \frac{131038710906741777483298262819099651543069}{344064000000000000000000000000000000000000}
= 0{,}38085562833293159843313529697701489125\ldots .$$

Gegenüber Pangs exaktem Bruch beträgt die Verbesserung rund 2,956 · 10⁻¹⁷. Der nach oben gerundete 18-stellige Dezimalwert ist 0,380855628332931599. Die maximale Überlappung liegt bei der Zellverschiebung +1.700.704 in der unten angegebenen Vorzeichenkonvention. Diese Aussage vergleicht konkrete Konstruktionen. Die hier veränderten Zeugen wurden von Regelsuche nicht beim Katalog eingereicht.

## Die exakte Aussage

Die Höhen sind qᵢ/D auf N gleichen Intervallen der Länge 2/N, mit 0 ≤ qᵢ ≤ D und 2 Σqᵢ = ND. Außerhalb des Trägers werden sowohl die Dichte als auch ihr Komplement mit null fortgesetzt. Für eine ganzzahlige Verschiebung k ergibt sich

$$T(k)=\sum_{i=\max(0,-k)}^{\min(N-1,N-1-k)} q_i(D-q_{i+k}).$$

Die längenbezogene Überlappung ist 2T(k)/(ND²). Zwischen benachbarten Gitterverschiebungen hängen alle Schnittlängen affin von der Verschiebung ab. Das Maximum über alle reellen Verschiebungen ergibt sich deshalb bereits auf dem Gitter. Die Bedingung der festen Masse und die Beschränkung aller Höhen gehören zur Prüfung. [Problem und katalogisierte Schranken](https://teorth.github.io/optimizationproblems/constants/1b.html)

| Ausgangszeuge | Nachgerechnete Verschiebungen | Veränderte Zellen | Neuer nach oben gerundeter Wert | Exakte Ergebnisse |
| --- | ---: | ---: | ---: | --- |
| Feng, N = 2.408.448 | 4.816.895 | 2 | 0,380855629031502487 | [Zwei Änderungen](two-cell-delta.json) · [Beleg](two-cell-replay.txt) |
| Feng, N = 2.408.448 | 4.816.895 | 384 | 0,380855629031502182 | [Änderungen](feng-delta.json) · [GMP](refined-replay.txt) · [C-NTT](refined-ntt.json) |
| Pang, N = 4.816.896 | 9.633.791 | 384 | 0,380855628332931599 | [Änderungen](pang-delta.json) · [GMP](pang-refined.txt) · [C-NTT](pang-refined-ntt.json) · [Java](pang-refined-java.txt) · [Java-Ausgangswert](pang-original-java.txt) |

Fengs gespeicherte Ausgangshöhen ergeben [diesen exakten Bruch](feng-replay.txt). Die kurze Java-Austauschregel nimmt beim maximalen Lag 780.144 eine Million ganzzahlige Höheneinheiten von Zelle 1.571.695 und gibt sie an Zelle 1.975.264 (nullbasierte Indizes, D = 10¹⁸). Diese Wahl verwendet die Ableitungen des betreffenden Lags und die beiden verfügbaren Höhenreserven. Die unabhängige Prüfung untersucht wieder alle Lags.

Für die 384 Änderungen werden 384 innere Zellen per festem Seed ausgewählt. Ein begrenztes lineares Programm minimiert die linearisierte größte Überlappung an den aktiven Verschiebungen. Anschließend werden die Änderungen gerundet und die exakte Massensumme wiederhergestellt. Die Suchheuristik arbeitet mit Gleitkommazahlen. Die Zertifizierung berechnet die quadratische Zielfunktion des tatsächlich gerundeten Zeugen. Das an Feng erprobte Verfahren wurde mit identischen Einstellungen auf Pang angewandt. Es benötigt beide vollständigen Ausgangszeugen. Die komprimierte Änderungsliste beschreibt allein keinen vollständigen Zeugen.

Die Java-SDK-Prüfung verwendet Zahlentheorie-Transformationen und wählt so viele Primmoduli, dass deren Produkt N·D² übersteigt. Der größte Koeffizient wird aus gemischten Radixziffern ermittelt und am entscheidenden Lag mit BigInteger direkt erneut summiert. Ein getrenntes Python-/GMP-Verfahren berechnet alle Lags durch eine übertragsfreie ganzzahlige Multiplikation. Der unveränderte C-Prüfer von Feng führt eine dritte Rechnung mit drei 59-Bit-Primzahlen durch.

## Kompakte Regeln ohne vorgegebenen Zeugen

Im [vorab fixierten Versuch](protocol.md) beschreibt eine Regel die halbe Dichte durch gleichmäßig angeordnete Stützwerte in Einheiten von 1/1024. Zwischen ihnen wird linear interpoliert, anschließend gespiegelt, auf ganzzahlige Höhen in Einheiten von 1/65536 gebracht und unter Erhaltung der Schranken auf Masse eins gestellt. Eine FFT sortiert die Vorschläge. Das Java-SDK prüft die jeweilige Endkonstruktion exakt.

| Stützwerte | Suchgitter mit 128 Zellen | Prüfgitter mit 1.022 Zellen |
| ---: | ---: | ---: |
| 4 | 0,38447101 | 0,38447236 |
| 6 | 0,38370915 | 0,38371013 |
| 8 | 0,38315478 | 0,38315910 |
| 12 | 0,38388978 | 0,38389588 |

Alle vier Regeln erreichen die vorher gesetzte Schwelle 0,385 auf den drei unabhängigen Gittergrößen 250, 510 und 1.022 ohne Nachanpassung. Die kürzeste getestete Regel lautet [1024, 528, 325, 0]. Die Acht-Punkte-Regel ist in dieser Suche am besten. Je Kontrollzahl wurden 20.000 Vorschläge ausgewertet. Hauglands 15-Zellen-Konstruktion mit der oberen Schranke 0,38153155 bleibt stärker. Der unabhängige Unit-Test rekonstruiert diese Schranke aus seinen veröffentlichten Dezimalhöhen. [Alle Regeln und exakten Brüche](results.tsv) · [Haugland, 2016](https://arxiv.org/abs/1609.08000)

Eine [explorative Anschlussstudie mit kleinen ganzzahligen Stufenhöhen](short-witness.md) liefert ohne Ausgangszeugen die exakte Schranke 1031/2704 auf 23 Zellen. Zwölf Höhenzähler und der Nenner 104 beschreiben die gesamte Konstruktion. Dieser Zeuge übertrifft Hauglands 15-Zellen-Beispiel. Seine 51-Zellen-Schranke ist stärker.

Auch auf [Pangs Ausgangszeugen genügt ein einziger Massentransfer](pang-two-cell.md) für eine strenge Verbesserung. Bei dem vom SDK gefundenen Zellenpaar ist die Übertragung von 89.197 Höheneinheiten unter allen ganzzahligen Beträgen optimal. Für die bessere Großschranke oben werden 384 Zellen geändert.

## Reproduktion

Vom Repository-Stamm mit Java 25 und Maven:

```sh
mvn -pl regelsuche-optimization-sdk -am -Dtest=MinimumOverlapTest,LongOverlapVerifierTest -Dsurefire.failIfNoSpecifiedTests=false test
study=docs/research/compact-minimum-overlap
cp=regelsuche-optimization-sdk/target/classes:regelsuche-math-algorithms/target/classes:regelsuche-core/target/classes
java -Xmx384m -cp "$cp" "$study/CompactStudy.java"
```

Für die Großstudie werden Python, NumPy, SciPy und gmpy2 verwendet. Die Daten bleiben an ihre gepinnten Revisionen und Prüfsummen gebunden. Jeder Installation steht die Auswertung über Java allein offen, sobald die geänderten Höhen als i64le vorliegen. Der LP-Sucher dient zur optionalen Wiederholung der Entdeckung; für eine Prüfung genügen der Ausgangszeuge und die mitgelieferte Änderungsliste.

```sh
curl -fL https://raw.githubusercontent.com/kelvinfkr/erdos-min-overlap-certificate/74a3f1404629d5185744bf67c9871e7ada2cdcc9/tao1b-auto8/c1b_n2408448_lp_auto8.i64le.gz -o /tmp/feng.i64le.gz
curl -fL https://raw.githubusercontent.com/pangjiea/erdos-1b-record/951e7bbc1b571485b3967b04f7a6edc15d26d576/heights_4816896_D1e18_u64.bin.gz -o /tmp/pang.i64le.gz
OPENBLAS_NUM_THREADS=1 python "$study/refine_witness.py" /tmp/pang.i64le.gz /tmp/new-pang-delta.json
python "$study/replay_witness.py" /tmp/pang.i64le.gz "$study/pang-delta.json" --write-heights /tmp/pang-refined.i64le
java -Xmx448m -cp "$cp" "$study/LongOverlapReplay.java" /tmp/pang-refined.i64le 4816896 1000000000000000000 240353300
curl -fL https://raw.githubusercontent.com/kelvinfkr/erdos-min-overlap-certificate/74a3f1404629d5185744bf67c9871e7ada2cdcc9/verify_ntt_crt.c -o /tmp/verify_ntt_crt.c
cc -O3 -std=gnu99 /tmp/verify_ntt_crt.c -o /tmp/verify_ntt_crt
/tmp/verify_ntt_crt 1b /tmp/pang-refined.i64le 1000000000000000000
```

Der SHA-256-Wert der geänderten rohen Pang-Höhen ist `bbcd0ede7f651a2f3a1e35bf2ddacb6431c466871b20cb79af325693f6fc46dc`; für Feng mit 384 Änderungen lautet er `426928737275bd65e6483118bf5187e4922e6695bb3e25c28f0d0922db0a60a2`. Die Gegenstände sind obere Schranken für das Minimum. Der Abstand zum unbekannten Optimum bleibt offen.
