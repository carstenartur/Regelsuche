# Ein Höhenpolynom für jede Ordnung der Streifenasymptotik

Sei $c_d(m)$ der relative Koeffizient von $n^{-d}$ der [Entwicklung bei fester Höhe](README.md), mit $c_0=1$. Für **jede** ganze Tiefe $d\ge1$ gibt es ein Polynom $P_d\in\mathbb Q[m]$ vom Grad genau $4d$, für das

$$
 c_d(m)=\frac{P_d(m)}{m^d}\qquad(m=1,2,3,\ldots).
$$

Die ersten drei Potenzen bei großer Höhe sind durch $d$ allein bestimmt:

$$
 c_d(m)=\frac{m^{3d}}{12^d d!}
 \left(1+\frac{d(3d-7)}{2m^2}+O_d(m^{-3})\right).
 \tag{1}
$$

Auch die drei niedrigsten Koeffizienten von $P_d$ sind bekannt. Bezeichnet $\gamma_j$ den gewöhnlichen Stirling-Koeffizienten der Fakultät mit $\gamma_0=1$, dann gilt

$$
 P_d(0)=\gamma_d,\qquad [m]P_d=0,\qquad
 [m^2]P_d=-\gamma_{d-1}/6.
 \tag{2}
$$

Damit bestimmen $4d+1$ verschiedene ganzzahlige Höhen das gesamte Polynom durch exakte Interpolation. Die Aussage über $m\to\infty$ in (1) betrifft die bereits bei fester Höhe gewonnenen Koeffizienten. Eine gleichzeitige Fehlerabschätzung in $m$ und der Breite $n$ ist eine eigene Frage.

## Warum der Nenner nur eine Potenz der Höhe ist

Schreibe $t=1/n$, $r=|\lambda|$ und $C_\lambda(m)=\prod_{(i,j)\in\lambda}(m+j-i)$. In der [komprimierten Kammerformel](symbolische-hoehe.md) enthält das normierte Moment $T_\lambda=I_{b+\lambda}/J_b$ für jede Unterpartition $\mu\subseteq\lambda$ einen Binomialminor. Durch Ausklammern der Fakultäten in Zählern und Nennern wird dieser Minor zu

$$
 \frac{C_\lambda(m)}{C_\mu(m)}
 \det_{1\le i,j\le L}
 \frac{1}{(i-j+\lambda_j-\mu_i)!},\qquad L=\ell(\lambda).
$$

Eine negative Fakultät im Nenner steht für den Wert null. Im Kammerverhältnis $J_{b+\mu}/J_b$ liefert das Produkt über die unveränderten Indizes den Faktor $C_\mu(m)$. Alle weiteren Faktoren des Vandermonde-Verhältnisses hängen nur von $\mu$ ab. Die übrigen Faktoren sind Quotienten von Produkten in $n$. Bei der Entwicklung in $t$ haben sie konstante Leitnenner, und jede zusätzliche Potenz $t$ erhöht den möglichen Grad in $m$ um höchstens eins. Das folgt direkt aus den dort angegebenen Faktoren $1-at$ und $2-bt$ mit affinen $a,b$.

Somit gilt $T_\lambda=C_\lambda(m)\sum_{k\ge r} t^k U_{\lambda,k}(m)$ mit $\deg U_{\lambda,k}\le k$. Die Kammerabschätzung erzwingt das Verschwinden der früheren Terme bei jeder hinreichend großen ganzzahligen Höhe. Ihre Polynomialität macht das Verschwinden zu einer Identität.

Der volle Partitionsbeitrag zum Korrekturfaktor des Grundterms lautet

$$
 (-1)^r\,t^{-r}\,
 \frac{\prod_{(i,j)\in\lambda}(1-(1+m+j-i)t)}
      {C_\lambda(m)}\,T_\lambda^2.
 \tag{3}
$$

Es bleibt also ein Faktor $C_\lambda(m)$ im Zähler. In Stufe $t^j$ hat (3) höchstens Grad $j+2r$ in $m$ und setzt frühestens bei $j=r$ ein. Für $1\le m<L$ verschwindet dieser Partitionsbeitrag wegen der Zelle $(m+1,1)$. Für $m\ge L$ gilt die komprimierte Kammerformel direkt. Bei Höhe eins entfallen sämtliche Paarprodukte, und die zugrunde liegende Zählung ist $g_{1,n}=1$. Dadurch enthält ein einziges Polynom für jede Höhe genau die zulässigen Partitionen.

Die logarithmischen Grundtermkoeffizienten ohne Stirling sind nach der [Doppelsummenformel](README.md) Polynome vom Grad höchstens $j+2$ und verschwinden bei $m=0$. Der Stirling-Term in der logarithmischen Stufe $j$ ist $B_{j+1}(m^{-j}-m)/(j(j+1))$. Die Potenzreihenmultiplikation zeigt daher $m^d c_d(m)\in\mathbb Q[m]$ mit Grad höchstens $4d$.

Für (2) klammere die Stirling-Reihe $\sum_{k\ge0}\gamma_k (t/m)^k$ aus. Die Koeffizienten $v_j(m)$ des verbleibenden Faktors sind Polynome mit $v_0=1$ und $v_j(0)=0$ für $j>0$. Jeder nichtleere Partitionsbeitrag enthält die Zelle $(1,1)$, und die logarithmischen Grundtermkoeffizienten des verbleibenden Faktors verschwinden bei null. Aus $c_1=(m^2-1)^2/(12m)$ ergibt sich $v_1=m^3/12-m/6$. In $P_d=\sum_{k=0}^d\gamma_k m^{d-k}v_{d-k}$ folgen die drei Behauptungen unmittelbar.

## Die beiden höchsten Partitionsgrößen genügen

Für den Koeffizienten von $t^d$ im Partitionsfaktor $B$ können nach der Gradschranke nur $r=d$ und $r=d-1$ zu den drei höchsten Potenzen von $m$ beitragen. Zur Auswertung dieser beiden Größen skaliere $x=nu$ in den Kammermomenten. Mit $\Delta(x)=\prod_{i<j}(x_j-x_i)$ sei $\mathbb E$ der normierte Erwartungswert auf $0<x_1<\cdots<x_m$ mit Dichte proportional zu $\Delta(x)e^{-\sum x_i}$. Aus der Quotientenform der Schurpolynome und der ersten Entwicklung von $(1+x/n)^{-n}$ folgt

$$
 T_\lambda=t^r\left(\mathbb E s_\lambda+
 \tfrac12 t\,\operatorname{Cov}(s_\lambda,p_2)+O_m(t^2)\right),
 \qquad p_j=\sum_i x_i^j .
$$

Die [Lokalisierung der Kammerintegrale](README.md) erlaubt diese endliche Entwicklung unter dem Integral. Schreibe $T=p_1$ und $\alpha=m(m+1)/2$. Die Trennung von Radius und normierten Koordinaten zeigt, dass $T$ gammaverteilt mit Formparameter $\alpha$ und Rate eins ist und von $(x_i/T)$ unabhängig ist. Setze $A_r=\mathbb E T^r=(\alpha)_r$.

Partielle Integration von $\sum_i\partial_i(x_i^2 f\Delta e^{-T})$ liefert

$$
 \mathbb E[p_2 f]=(m+1)\mathbb E[T f]+
 \mathbb E\!\left[\sum_i x_i^2\partial_i f\right].
 \tag{4}
$$

Am Kollisionsrand verschwindet die Vandermonde-Determinante, am Ursprung der Faktor $x_i^2$. Für $f=1$ folgt $q_2:=\mathbb E[p_2/T^2]=(m+1)/(\alpha+1)=2/m+O(m^{-2})$. Dieselbe Rechnung mit $x_i^3$ ergibt $\mathbb E p_3=(m+3/2)\mathbb E p_2+\mathbb E T^2/2=O(m^4)$, also $\mathbb E[p_3/T^3]=O(m^{-2})$. Produkte normierter Potenzsummen mit einem Zyklus der Länge mindestens drei oder zwei nichttrivialen Zyklen sind durch $p_3/T^3$ beschränkt. Für den zweiten Fall benutzt man $(p_2/T^2)^2\le p_3/T^3$.

### Beitrag bei $r=d$

Sei $f^\lambda$ die Dimension der irreduziblen Darstellung von $S_r$ und $\langle\cdot\rangle$ der Mittelwert mit Gewichten $(f^\lambda)^2/r!$. Setze $C=\sum_{(i,j)\in\lambda}(j-i)$, $D=\sum_{(i,j)\in\lambda}(j-i)^2$ und $b=\binom r2$. Die Frobenius-Entwicklung von $s_\lambda$ in Potenzsummen und die Charakterorthogonalität ergeben

$$
 F_\lambda:=\frac{r!\,\mathbb E s_\lambda}{f^\lambda A_r}
 =1+Cq_2+Z_\lambda,\qquad
 Z_\lambda=O_r(m^{-2}),\quad \langle Z\rangle=0,
 \quad \langle C\rangle=0,\quad \langle C^2\rangle=\langle D\rangle=b .
$$

Tatsächlich entspricht der Term mit genau einer Transposition dem zentralen Charakter $b\chi^\lambda(2,1^{r-2})/f^\lambda=C$. Dies sieht man auch durch Vergleich von $m^{r-1}$ in $s_\lambda(1^m)=f^\lambda C_\lambda(m)/r!$ mit der Frobenius-Formel. Die Inhaltsproduktform bei Eins folgt aus dem Vandermonde-Quotienten, mit führender Konstante $f^\lambda/r!$ aus der Frobenius-Formel. Jede weitere nichttriviale Zyklenklasse hat den zuvor abgeschätzten Erwartungswert. Die reguläre Darstellung hat auf jeder nichttrivialen Klasse Spur null. Die Spaltenorthogonalität liefert $\langle C^2\rangle=b$. Aus $\sum f^\lambda s_\lambda(1^m)=m^r$ folgt $\langle C^2-D\rangle=0$. Für $r=1$ fehlen die Transpositionsterme. [Borodin und Olshanski, Kapitel 2, Propositionen 2.20–2.21](https://storage.lpetrov.cc/courses/ART2022/Borodin-Olshanski-book.pdf#page=30)

Setzt man $m^r/C_\lambda(m)=1-C/m+(C^2+D)/(2m^2)+O_r(m^{-3})$ ein, erhält man

$$
 \left\langle F_\lambda^2\,m^r/C_\lambda(m)\right\rangle
 =1+b/m^2+O_r(m^{-3}).
$$

Hier heben sich $q_2^2\langle C^2\rangle$ und $-2q_2\langle C^2\rangle/m$ in Ordnung $m^{-2}$ auf. Der Beitrag der Größe $r$ in ihrer ersten Stufe ist also $(-1)^r A_r^2/(r!m^r)$ mal diesen Faktor. Nach Entwicklung von $A_r=(\alpha)_r$ sind die relativen Koeffizienten $1$, $2r$ und $(9r^2-7r)/2$ in den ersten drei Höhenpotenzen.

### Beitrag bei $r=d-1$

Für jedes homogene $f$ vom Grad $r$ gilt $\mathbb E[Tf]=(\alpha+r)\mathbb E f$. In (4) wirkt die Ableitung $\sum_i x_i^2\partial_i$ auf den Identitätsterm $T^r$ als $r p_2 T^{r-1}$. Auf den anderen Zyklenprodukten entsteht jeweils mindestens ein Dreierzyklus oder ein Produkt von zwei nichttrivialen Zyklen. Die obige Schranke liefert dafür $O_r(A_{r+1}m^{-2})=O_r(A_r)$. Folglich ist

$$
 \operatorname{Cov}(s_\lambda,p_2)
 =(2rm+O_r(1))\,\mathbb E s_\lambda .
$$

Der Zähler des Gewichts in (3) trägt in seiner nächsten Stufe $-rm+O_r(1)$ bei. Das Quadrat von $T_\lambda$ steuert in derselben Stufe $2rm+O_r(1)$ bei. Damit beträgt die nächste Stufe das $(rm+O_r(1))$-Fache der ersten. Relativ zum führenden Beitrag der Größe $d$ ist dies $-4d(d-1)/m^2+O_d(m^{-3})$. Für $d=1$ hat die leere Partition keine Zusatzstufe.

## Zusammensetzen

Für $b_d=[t^d]B$ ergeben beide Beiträge zusammen

$$
 b_d=\frac{(-1/4)^d m^{3d}}{d!}
 \left(1+\frac{2d}{m}+\frac{d(d+1)}{2m^2}+O_d(m^{-3})\right).
$$

Setze jetzt formal $t=x/m^3$ und rechne in jeder festen Potenz von $x$ einzeln. Für den normalisierten Grundterm $U$ liefert dessen Doppelsummenformel

$$
 \log U=\frac x3+\frac{x}{2m}+
 \frac{x/12+5x^2/48}{m^2}+O(m^{-3}).
$$

Die lineare Stufe folgt aus dem exakten Grundkoeffizienten. In der zweiten logarithmischen Stufe liefern die beiden Doppelsummen die führenden Beiträge $-m^4/12$ und $7m^4/24$ vor der Division durch zwei. Höhere logarithmische Stufen haben Grad höchstens $j+2$. Für $z=-x/4$ folgt durch Summation des Ausdrucks für $b_d$

$$
 \log B=z+2z/m+(z-3z^2/2)/m^2+O(m^{-3}).
$$

Damit hat das Produkt $UB$ die Form $e^{x/12}(1+(-x/6+x^2/96)/m^2+O(m^{-3}))$. Koeffizientenvergleich ergibt (1), insbesondere den exakten Grad $4d$ von $P_d$.

## Reproduktion

Die [Koeffiziententabelle für $d=1,\ldots,10$](hoehenpolynome.tsv) enthält die vollständigen Polynome in aufsteigender Potenzreihenfolge. Für jede feste Höhe ist damit die relative Entwicklung bis einschließlich $n^{-10}$ bestimmt, mit Rest $O_m(n^{-11})$. Beispielsweise ergibt die sechste Korrektur bei Höhe zwei $50765/4194304$ und bei Höhe sieben $13333385673885/13176688$.

Der [Prüfer](height_interpolation.py) wertet bei $4d+1$ aufeinanderfolgenden Höhen die komprimierten endlichen Kammermomente mit exakten Brüchen aus und interpoliert in Newton-Form. Zwei weitere Höhen bleiben für die Gegenprobe zurückgehalten. Für kleine Höhen verwendet er zusätzlich die vollständigen Pascalminoren der [ursprünglichen Kammerrechnung](verify_strip_asymptotics.py). Der Lauf kontrolliert beide Enden des Höhenpolynoms nach (1) und (2) und vergleicht jeden Koeffizienten mit der hinterlegten Tabellenzeile, sofern sie vorhanden ist. Bei Tiefe zehn verwendet er 41 Interpolationshöhen, zwei zusätzliche Kontrollhöhen und die ursprünglichen Kammern der Höhen 2 bis 11. Er benötigt die Python-Standardbibliothek.

```sh
python3 -I docs/research/strip-asymptotics/height_interpolation.py --degree 6
```
