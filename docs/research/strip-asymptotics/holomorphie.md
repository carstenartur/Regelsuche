# Holomorphie der Zählerzeugenden außerhalb des positiven Strahls

Für feste Höhe \(m\ge2\) sei \(g_{m,n}\) die ursprüngliche Zählfolge von A181196. Ihr bei null definierter erzeugender Funktionskeim besitzt eine eindeutige holomorphe Fortsetzung auf
\[
 \Omega_m=\mathbb C\setminus[m^{-m},\infty).
\]
Insbesondere ist dieser Zweig bei **jedem negativen reellen Argument** holomorph. Das gilt unabhängig von einem vermuteten Rekurrenzoperator.

**Beweis.** Setze \(W=\{0<x_1<\cdots<x_m<1\}\), \(M=m(m-1)/2\) und \(q=n-2\ge1\).
Aus der Determinantenformel für die extremen Ordnungsstatistiken folgt
\[
 \frac{g_{m,n}}{[n(n-1)]^m((mn)!/(n!)^m)}
 =(-1)^M\sum_{\sigma\in S_m}\operatorname{sgn}(\sigma)
 \int_{W\times W}\left[\prod_{i=1}^{m}(1-x_i-y_{\sigma(i)})_+\right]^q d\mathbf x\,d\mathbf y .
\]
Somit ist die rechte Seite das Moment \(\int r^q\,d\mu_m(r)\) eines von \(n\) unabhängigen endlichen signierten Maßes auf \([0,1]\). Die Variation ist höchstens \(m!\operatorname{vol}(W)^2=1/m!\).
[Zählidentität und Determinantenformel](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/manuscript.tex)

Der Multinomialfaktor passt ebenfalls in ein Moment. Für unabhängige \(U_j\) mit Beta-Verteilungen der Parameter \(j/m,1-j/m\), \(1\le j<m\), setze \(Y=\prod_j U_j\). Das Betaintegral und die Gruppierung der Faktoren von \((mn)!\) nach Restklassen modulo \(m\) geben
\[
 \mathbb E[Y^n]=\prod_{j=1}^{m-1}\frac{(j/m)_n}{(1)_n}
 =m^{-mn}\frac{(mn)!}{(n!)^m}.
\]
Dabei bezeichnet \((a)_n=a(a+1)\cdots(a+n-1)\) das steigende Produkt.

Das Bild von \(Y^2\,d\Pr_Y\,d\mu_m(r)\) unter \((Y,r)\mapsto Yr\) ist also ein endliches signiertes Maß \(\nu_m\) auf \([0,1]\), für das
\[
 \frac{g_{m,q+2}}{m^{m(q+2)}[(q+2)(q+1)]^m}=
 \int u^q\,d\nu_m(u)\qquad(q\ge1).
\]
Die erzeugende Funktion dieser normierten Folge lautet
\[
 H_m(w)=\int\frac{wu}{1-wu}\,d\nu_m(u).
\]
Bei \(|w|<1\) folgt dies durch Summation der geometrischen Reihe. Auf jeder kompakten Teilmenge von \(\mathbb C\setminus[1,\infty)\) ist der Nenner gleichmäßig von null getrennt, sodass das Integral dort eine holomorphe Funktion definiert. Mit \(\theta=w\,d/dw\) ist die ursprüngliche Erzeugende
\[
 G_m(z)=g_{m,1} z+g_{m,2}z^2+
 m^{2m} z^2\left.((\theta+1)(\theta+2))^m H_m(w)\right|_{w=m^m z}.
\]
Differenzieren erhält die Holomorphie. Damit folgt der Satz. Die bekannte führende Asymptotik ergibt den Konvergenzradius \(m^{-m}\).

Für \(m=7\) gehören zu den fünf charakteristischen Wurzeln des Kandidaten die beiden negativen reziproken Stellen \(-1\) und \(-27/823543\). Der Satz schließt dort Singularitäten der durch das Integral definierten Fortsetzung der Zählfunktion aus. Andere Lösungen eines Differentialoperators und Fortsetzungen entlang Wegen, die den Schnitt kreuzen, können sich anders verhalten. Über die positive Seite des Schnittes und über die Gültigkeit des Sieben-Zeilen-Operators für alle Breiten entscheidet dieser Satz nicht.
