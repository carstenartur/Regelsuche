# Koeffizienten der Windungsdeterminante für beliebige Ordnung

Die [ursprüngliche Zählformel](README.md) liest die Anzahlen der Tableaux aus drei Determinanten ab. Für acht Zeilen wird erstmals der Koeffizient der vierten Windung benötigt. Für neun Zeilen benötigen auch die beiden Randdeterminanten diesen Koeffizienten. Eine logarithmische Ableitung der Determinante führt jede Windungsordnung auf Matrix-Vektor-Produkte mit einem Cauchy-Kern zurück. Der Mathematikkern berechnet die Anzahlen für acht und neun Zeilen mit diesem Verfahren.

## Lagrange-Interpolation der verschobenen Zeilen

Seien $x_i$ die verschiedenen ganzzahligen Positionen der Zeilen einer der drei Determinanten, $S=2n$ für die Breite $n$ und $P(t)=\prod_i(t-x_i)$. Nach Ausklammern der Fakultäten sind die ursprünglichen Spalten fallende Fakultätspolynome der Grade $0,1,\ldots$. Eine um $qS$ verschobene Zeile wird durch die unverschobenen Zeilen interpoliert. Ihre Koeffizienten sind

$$
\frac{x_i!}{(x_i+qS)!}
\frac{P(x_i+qS)}{(x_i+qS-x_j)P'(x_j)} .
$$

Für $q=0$ ist die Matrix die Identität. Durch diagonalen Basiswechsel mit $\operatorname{diag}(P'(x_i))$ erhält jede positive Windung die Matrix

$$
(C_q)_{ij}=\frac{u_{q,i}}{qS+x_i-x_j},\qquad
u_{q,i}=\frac{x_i! P(x_i+qS)}{(x_i+qS)!P'(x_i)}.
$$

Mit $M(z)=I+\sum_{q\ge1}C_q z^q$ zählt $d(z)=\det M(z)$ durch Multilinearität genau die Zuweisungen von Windungen an die einzelnen Zeilen. Der vorher ausgeklammerte Grundwert ist $\prod_{i<j}(x_j-x_i)/\prod_i x_i!$. Hinzu kommt der bereits in der ursprünglichen Quelle enthaltene Faktor $[4(-1)^{n-1}]^q$ für Gesamtwindung $q$. Alle Aussagen gelten auch für endliche formale Potenzreihen mit der gewünschten Abschneideordnung.

## Rang eins und Koeffizientenrekursion

Für $X=\operatorname{diag}(x_i)$ hat die Matrix $[X,C_q]+qS C_q$ in jeder Spalte denselben Vektor $u_q$. Daraus folgt

$$
[X,M]+Sz M'=u(z)\mathbf 1^T,\qquad u(z)=\sum_{q\ge1}u_q z^q .
$$

Die Spur von $M^{-1}[X,M]$ ist null. Jacobis Determinantenformel liefert

$$
Sz\,d'(z)=d(z)\mathbf 1^T g(z),\qquad g(z)=M(z)^{-1}u(z).
$$

Für $q\ge1$ berechnet der Kern also zuerst $g_q=u_q-\sum_{t=1}^{q-1} C_t g_{q-t}$. Nach Summation seiner Einträge zu $T_q=\mathbf 1^T g_q$ erhält er $d_q=\sum_{t=1}^{q}T_t d_{q-t}/(qS)$ mit $d_0=1$. Die Windung vier erfordert sechs Cauchy-Matrix-Vektor-Produkte. Die Identität gilt für jede gewünschte Ordnung $k$, solange die verwendeten Fakultäten und $qS$ im Rechenkörper invertierbar sind.

Die Positionsmengen der Tableaux bestehen jeweils aus einer oder zwei Folgen benachbarter ganzer Zahlen. Deshalb lassen sich $P(x_i+qS)$, $P'(x_i)$ und die Vandermonde-Produkte durch Fakultätenquotienten in $O(kn)$ Körperoperationen vorbereiten. Mit direkten Cauchy-Produkten benötigt das gesamte Verfahren $O(k^2n^2)$ Körperoperationen und $O(kn)$ Zusatzspeicher. Die früheren Quellen bis sieben Zeilen bleiben als unabhängige Gegenrechnung verfügbar. Für die neuen Höhen verlangt der Kerneinstieg $p>9n$ bzw. $p>10n$. Damit liegen alle Fakultätsargumente und die ganzzahligen Beträge aller benötigten Nenner unter $p$.

## Faltung auf dem Positionsgitter

Auf einem Gitter mit Spannweite $w=x_{max}-x_{min}$ hängt der Cauchy-Kern nur von der Differenz $d=x_i-x_j$ ab. Die Implementierung wählt die kleinste Zweierpotenz $L>2w$. Sie setzt $v_j$ an Position $x_j-x_{min}$, füllt die Lücken mit null und speichert $1/(2nt+d)$ für alle $-w\le d\le w$ am Index $d$ modulo $L$. In der zyklischen Faltung tragen an den abgefragten Positionen genau die ursprünglichen Matrixeinträge bei.

Für $L\mid(p-1)$ gibt es eine primitive $L$-te Einheitswurzel im Primkörper. Eine Zahl mit Legendre-Symbol $-1$, potenziert mit $(p-1)/L$, hat genau diese Ordnung. Zwei Vorwärtstransformationen, punktweise Multiplikation und die skalierte Rücktransformation berechnen ein Matrix-Vektor-Produkt in $O(n\log n)$ Körperoperationen. Für $k$ Windungen kostet die Rechnung auf diesen Gittern insgesamt $O(k^2n\log n)$. Die direkte Auswertung übernimmt kurze Gitter oder ungeeignete Primzahlen. Die Ganzzahlrekonstruktion wählt ab Breite 256 für die neuen Höhen bevorzugt passende Primzahlen.

Der Test vergleicht denselben Vektor mit der direkten Produktsumme an drei Primzahlen, mit einer Lücke im Gitter und bei Breiten beiderseits einer Längenschwelle. [Implementierung](../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/CauchyGridConvolution.java) · [Test](../../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/CauchyGridConvolutionTest.java)

Die folgenden lokalen Laufzeiten erfassen den ganzen Vektor der Zählwerte bis zur angegebenen Höhe bei $p=998244353$. Beide Java-25-Ausführungen verwenden die logarithmische Ableitung. Im Vergleichslauf wurde jedes Matrix-Vektor-Produkt direkt berechnet. Nach drei Warmläufen wurden die Verfahren in wechselnder Reihenfolge fünfmal aufgerufen, jeweils mit identischem Ergebnisvektor. Angegeben ist der Median in Millisekunden.

| Höhe | Breite | Direkte Produkte | Mit Faltung |
|---:|---:|---:|---:|
| 8 | 1024 | 211,10 | 22,89 |
| 8 | 2047 | 840,21 | 41,06 |
| 9 | 1024 | 323,92 | 24,39 |
| 9 | 2047 | 1337,37 | 63,20 |

## Unabhängige Kontrollen

Der [Windungstest](../../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/WindingLogDerivativeTest.java) zählt für fünf Positionsmengen und drei Primzahlen jede Zuweisung bis zur sechsten Gesamtwindung einzeln auf. Der [SDK-Test](../../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ShiftedStripDiscoveryTest.java) berechnet die exakten Zählwerte für jede Höhe bis neun und jede Breite bis zehn durch schrittweises Füllen des ursprünglichen Tableaus. Die beiden neuen Höhen wurden zusätzlich mit der unveränderten Implementierung der Pfaffianformel verglichen.

| Höhe | Breite | Unabhängig bestätigte ganze Zahl |
|---:|---:|---:|
| 8 | 11 | 19631008297993737912988860823306053588480 |
| 9 | 7 | 1562998915785444034816 |

[Quellstand des externen Prüfers](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/code/strip_counts.py)

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=WindingLogDerivativeTest,ShiftedStripDiscoveryTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```
