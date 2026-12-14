# Feste Randränge in der Ordnungsstatistik

Für die Ordnungsstatistiken zweier fester Randabstände gilt die obere Ordnungsgrenze ebenfalls. Seien $a,b\ge1$ fest. Betrachte in einer Stichprobe der Größe $n\ge a+b$ das Paar $X=U_{(a)}$, $Y=U_{(n-b+1)}$ und für $m$ unabhängige Kopien das Vorzeichenfunktional $B_m=\mathbb E[s(X_1,\ldots,X_m)s(Y_1,\ldots,Y_m)]$. Dann gehört $n\mapsto B_m$ zum selben rationalen Raum ungerader Pfadprodukte mit $q=n-a-b$. Seine Rekurrenzordnung ist höchstens $p_{\rm odd}(m)$. Die [Ergänzung zur Minimalordnung](fixed-rank-minimality.md) beweist für jedes ungerade $m$ und alle festen $a,b$ sogar die exakte Ordnung $p_{\rm odd}(m)$. Für gerade $m$ liefert ihr gewichteter Projektor einzelne vollständige Quellenzertifikate; der allgemeine gewichtete Minimalitätsfall bleibt dort offen. [Definition und Dichte im Ausgangsmanuskript](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/manuscript.tex)

Die Dichte einer Kopie auf $0<x<y<1$ ist

$$
 \frac{n!}{(a-1)!\,q!\,(b-1)!}\,x^{a-1}(y-x)^q(1-y)^{b-1}.
$$

Der Vorfaktor ist für feste $a,b$ ein Polynom in $n$. Im [Quellintegral](odd-partition-theorem.md) tritt deshalb nur ein zusätzliches Polynom der Endpunktkoordinaten auf. Für dieses Gewicht funktioniert die Projektion wie folgt. Teile bereits getrennte Komponenten durch Ausmultiplizieren des Gewichts in Monome auf. Zerlege in jeder aktiven Komponente das Gewicht in homogene Teile $P_d$ der Abweichungen $z_i-c_i$ von den verwendeten Dilatationszentren. Das Eulerfeld wirkt auf $P_d$ durch $dP_d$. Der Divisor lautet jetzt $D+b' q+d$ mit $D$ freien Variablen und $b'$ Intervallkanten. Die Einschränkung von $P_d$ an einem Anker oder einer Vergleichsgleichheit ist wieder ein Polynom. Jeder Schritt senkt die Dimension. Die Vergleichsflüsse bleiben konstant.

Auf einem ungeraden Pfad ist jede freie Koordinate eine vorzeichenbehaftete Partialsumme der Kantenlängen. Polynomialgewichte ergeben daher Einzelintegrale mit ganzzahligen Exponenten $q+e_i$, $e_i\ge0$. Die [Absenkung mit dem Divergenzsatz](fence-algebra.md) wählt jeweils eine Kante mit $e_i>0$ und funktioniert unverändert, auch bei $e_i>1$. Der Innenbeitrag senkt die Summe der Überschüsse um eins. Die Randbeiträge haben kürzere Teilwege. Induktion über Weglänge und anschließend Überschusssumme beendet die Reduktion. Damit sind dieselben $J_\lambda(q)$ ausreichend. Ihre rationale Dreiecksmatrix liefert die Ordnungsschranke. Der Dichtevorfaktor besitzt Shiftquotient mit Grenzwert eins, sodass mögliche charakteristische Wurzeln die unskalierten Produkte $\prod_{k\in\lambda}(-1)^{(k-1)/2}/k^k$ sind.

## Zweiter und letzter Rang

Bei $m=2$, $a=2$, $b=1$ ergibt sich für Kendalls $\tau$ konkret

$$
 \tau(U_{(2)},U_{(n)})=\frac{3(n-1)}{(2n-3)(2n-1)},\qquad n\ge3 .
$$

Zum direkten Nachweis ordne die beiden unabhängigen Maxima. Ihr Verhältnis $Z$ ist $\mathrm{Beta}(n,1)$, weil die $n$-ten Potenzen der Maxima gleichverteilt sind. Innerhalb jeder Reihe ist der zweite Rang durch das Maximum geteilt eine unabhängige Variable mit Gesetz $\mathrm{Beta}(2,n-2)$, wie die bedingte Verteilung der übrigen $n-1$ Beobachtungen zeigt. Für zwei solche Variablen $T_1,T_2$ ist die Konkordanzwahrscheinlichkeit somit $\Pr(Z T_1<T_2)$. Die Betamomente liefern $ZT_1\sim\mathrm{Beta}(2,n-1)$. Die Verteilung ist auf dem Einheitsintervall durch ihre Momente festgelegt. Für $0\le w\le1$ gilt $\Pr(T_2>w)=(1-w)^{n-2}[1+(n-2)w]$. Einsetzen in $2\Pr(ZT_1<T_2)-1$ und Integrieren über die Betadichte ergibt die Formel. Der [Ganzzahlprüfer](verify_rank_example.py) berechnet dasselbe Funktional für $3\le n\le10$ unabhängig aus allen gleich wahrscheinlichen binären Reihenfolgen der gepoolten Stichprobe.
