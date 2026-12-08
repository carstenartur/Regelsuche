# Von der Pfaffianquelle zur Sieben-auf-sechs-Brücke

Schreibe $A_r(n)$ für die Zahl zur Höhe $r$ und Breite $n$, und $D,P_0,\dots,P_3$ für die mit konstantem Term zuerst gespeicherten Zeilen in [seven-from-six.tsv](seven-from-six.tsv). Der Prüfer bildet das Residuum

$$
\mathcal B(n)=D(n)\big(A_7(n+1)+A_7(n)\big)
 -\binom{7n}{n}\sum_{j=0}^3P_j(n)A_6(n+j).
$$

Alle sechs Achsen haben damit festgelegte Vorzeichen. Ihre Tabellen werden in [seven_linear_poles.py](seven_linear_poles.py), [verify_linear_poles.py](verify_linear_poles.py) und [verify_seven_source_inputs.py](verify_seven_source_inputs.py) mit den verwendeten rationalen Koeffizienten verglichen. Die folgende Rechnung beschreibt die Eliminierung des gemeinsamen Summationsindex aus diesen Quellen.

Die [Normierung aller sechs Ausgangsterme](seven-moving-normalization.md) schließt die Verschiebung der Breite und den Übergang zu Binomialgewichten ein. Für die Produkte beweglicher Momente sind die [Antidifferenzen](seven-quadratic.md), die [Randwerte der Siebenerquelle](seven-quadratic-edges.md) und die [Randwerte beider Höhen](seven-bridge-source-edges.md) einzeln nachrechenbar.

## Binomialgewichte und erster Summationsschritt

Für $m=n-1$, $-m\le s\le m$ setze
$$
 b_s=(-1)^s\frac{m!^2}{(m-s)!(m+s)!},\quad
 c_s=(2-\mathbf1_{s=0})b_s\quad(0\le s\le m),\quad
 H(t)=\sum_{s=0}^{m}\frac{c_s}{t+s}.
$$
Dann gelten $R(t)=H(t)-H(-t)=2(-1)^m m!^2/\prod_{i=-m}^m(t+i)$ und $X(t)=H(t)/R(t)$. Setze $u=2n+s, v=4n+s, w=2n-s$. Der bewegliche Anteil jeder Ausgangsbreite hat die Form
$$
 A(y)H(v)[H(u)+R(u)]+B(y)H(u)H(w)
 + C_1(y)H(n)H(u)+C_2(y)H(2n)H(u),\qquad y=s/n.
$$
Bei sechs Zeilen ist $C_2=0$. Jede Höhe verwendet ihre eigenen Koeffizienten. Der Ursprung erhält in der Zählformel halbes Gewicht relativ zur Fortsetzung $2b_s$. Alle Obergrenzen der verschobenen Summen oberhalb $m$ werden zuerst in [seven_bridge_source_edges.py](seven_bridge_source_edges.py) abgetrennt. Zur Behandlung von $C_2$ einschließlich seines eigenen oberen Randes siehe [seven-fixed-moment.md](seven-fixed-moment.md).

Für $h=1,3$ setze $z=v,w$ in dieser Reihenfolge und
$$
 t_h(s)=(-1)^s\binom{7n}{n}\binom{6n}{hn-s},\quad
 K=\frac{(7n)!}{4(n!)((n-1)!)^6},\qquad
 L_1=(n+s)(n-s)(3n+s)(5n+s),\quad
 L_3=(n+s)(n-s)(3n-s)(3n+s).
$$
Direkte Fakultätenkürzung ergibt $t_h/(b_s R(u)R(z))=K/L_h$. Bezogen auf das gemeinsame Gewicht $-32t_h/9$ ist der Koeffizient jeder Achse $g_i$ die Funktion aus `mixed` in [verify_seven_moving.py](verify_seven_moving.py). Ohne Breitenverschiebung und ohne den Achsenmultiplikator hat sie für jede Höhe den Faktor $(3n-k)/n$ mit $k=hn-s$. Bei Höhe sieben kommt $(n-k)(5n-k)/[(-n-k)(7n-k)]$ hinzu. Die Quotienten der verschobenen Binomialgewichte sind endliche aufsteigende Produkte. Insbesondere besitzt der äußere Sektor beim Übergang zu $X$ das Produkt $(X(u)+1)X(v)$, der innere das Produkt $X(u)X(w)$.

Für jedes Produkt berechnet der Prüfer eine rationale Funktion $G_h$ mit
$$
 \Delta_s[t_h(s)G_h(s)]=t_h(s)\sum_i g_i(s),\qquad
 \Delta_s F(s)=F(s+1)-F(s).
$$
Die Formel wird durch Substitution in $\mathbb Q(n,s)$ geprüft. Ein homogener Teil, der sich aus dem Ansatz zur Antidifferenz ergeben könnte, ändert die anschließende partielle Summation nicht. Für das Produkt $P=(X(u)+\epsilon)X(z)$, $\epsilon=1,0$, verwendet sie
$$
 \sum_{s=0}^{m}\Delta_s[t_hG_h]P(s)
 =[t_hG_hP]_{0}^{m+1}-\sum_{s=0}^{m}(t_hG_h)(s+1)\,\Delta_sP(s).
$$
Die drei Differenzen $\Delta_sX(u),\Delta_sX(z),\Delta_sX(u)\Delta_sX(z)$ erzeugen zwei lineare Beiträge und einen skalaren Beitrag. Für den Transport von $P$ zwischen $n$ und den Ausgangsbreiten $n+j$ gilt dieselbe Produktentwicklung. Die benötigten Inkremente folgen aus
$$
 R_m(t)[X_m(t+1)-X_m(t)]=\frac{m}{t(t+1)(t-m)},\qquad
 X_{m+1}(t)-X_m(t)=-\frac{1}{(m+1)(2m+1)R_m(t)}.
$$
Die Rückwärtsverschiebung am Argument $w=2n-s$ verwendet
$R_m(w)[X_m(w-1)-X_m(w)]=-m/[(w-1)w(w+m)]$.
Der Term $+1$ im äußeren Produkt überträgt den zu $H(u)$ gehörigen äußeren Koeffizienten zusätzlich auf $R(u)$. Die beiden Ränder der ersten partiellen Summation und die oben genannten Quellränder bleiben während der weiteren Rechnungen erhalten.

## Zwei Faltungsidentitäten

In den folgenden Summen liegt $s$ zwischen $0$ und $m$, sofern keine andere Grenze angegeben ist. Die rationale Funktion $q$ sei echt gebrochen und habe einfache Pole $p$ mit Residuen $e_p$. Der Prüfer faktorisiert jeden Nenner und kontrolliert diese Voraussetzungen. Schreibe $q_*(s)=[q(s)+q(-t-s)]/2$. Dann gilt
$$
 \sum b_s(q-q_*)(s)H(t+s)
 =\tfrac12(q(0)-q_*(0))H(t)
  +\tfrac14\sum_p e_p H(-p)H(t+p).
$$
Zum Beweis zerlege $b_s=(c_s+\mathbf1_{s=0})/2$. Im doppelt gewichteten Anteil mit Faktoren $c_sc_r$ vertauscht man die Indizes im ersten der beiden Terme. Für jeden Pol bleibt die Identität
$$
 \frac{1/(r-p)-1/(-t-s-p)}{t+s+r}
  =\frac1{(r-p)(t+s+p)}.
$$
Sie trennt die beiden Cauchy-Summen. Wir verwenden diese Formel für $t=4n$ beim äußeren und $t=2n$ beim inneren Koeffizienten.

Das Argument $w=2n-s$ benötigt eine zusätzliche Faltung. Sei $t=2n$ und $\psi(-s)$ sein Koeffizient. Dann gilt
$$
\begin{aligned}
 \sum b_s\psi(-s)H(t-s)
 ={}&-\sum b_s\psi(s)H(t+s)
     +\sum b_s\psi(-t-s)R(t+s)\\
 &+\psi(0)H(t)-\tfrac12\psi(-t)R(t)
   +\tfrac12\sum_p e_p R(-p)H(t+p).
\end{aligned}
$$
Hier sind $e_p$ die Residuen von $\psi$. In der bilateralen Summe über $-m\le s\le m$ gilt $\sum b_s/(s+a)=R(a)/2$. Im Produkt des Pols mit dem Cauchy-Kern benutzt man
$$
 \frac1{(s-p)(s+t+r)}
 =\frac{1/(s-p)-1/(s+t+r)}{t+r+p}.
$$
Der erste Quotient ergibt $R(-p)H(t+p)/2$. Die Summe aller zweiten Quotienten ergibt $\sum_r c_r\psi(-t-r)R(t+r)/2$. Der doppelt gezählte Ursprung der Halbgewichte erklärt den positiven Term $\psi(0)H(t)$. Beim Umschreiben von $c_r/2$ auf $b_r$ entsteht der negative Term $-\psi(-t)R(t)/2$. Die verbleibende $R$-Summe erhält außerdem den schon hergeleiteten äußeren Anteil aus $X(u)+1$. [seven_fold_corrections.py](seven_fold_corrections.py) implementiert beide Formeln.

## Letzte partielle Summation und Nulltest

Es bleiben zwei Summen mit einem beweglichen $H(hn+s)$, $h=2,4$, und eine Summe mit $R(2n+s)$. Für jede berechnet der Prüfer ein rationales $T$, das punktweise
$$
 \Delta_s[b_s R(hn+s)T(s)]=b_s R(hn+s)q(s)
$$
erfüllt. Der jeweils verwendete $q$ ist der symmetrische lineare Koeffizient oder der soeben bestimmte $R$-Koeffizient. Für $h=4$ verwendet die Polynomrechnung die Gleichung für $L_1T$ mit rechter Seite $L_1q$. Das Gewicht $b_sR(4n+s)/L_1(s)$ hat den Quotienten $(s-n)(s+3n)/[(s+n+1)(s+5n+1)]$ unter $s\mapsto s+1$. Für $h=2$ verwenden beide Rechnungen die Gleichung für $(n+s)T$ mit rechter Seite $(n+s)q$. Das dazugehörige Gewicht $b_sR(2n+s)/(n+s)$ hat den Schrittquotienten $(s-n+1)/(s+3n)$. Für die Gleichung im Definitionsbereich $0\le s<m$ ist die Substitution eine rationale Identität, nachdem der gemeinsame hypergeometrische Faktor gekürzt wurde. Zum Summieren setzt man $t=hn+s$ und
$$
 B_h(s)=\frac{s-n+1}{s+n}\frac{t-n+1}{t+n}\,
 T(s+1)\frac{m}{t(t+1)(t-m)}.
$$
Auf der verkürzten Strecke $0\le s<m$ summiert man partiell und fügt den letzten Summanden bei $s=m$ hinzu. Damit erhält man ohne unmittelbare Auswertung von $T(n)$
$$
 \sum b_s q(s)H(hn+s)
 = b_m\{[q(m)+T(m)]H(hn+m)+B_h(m)\}
 - T(0)H(hn)-\sum b_s B_h(s).
$$
Für die Summe mit $R$ ergibt sich direkt
$b_m R(3n-1)[q(m)+T(m)]-R(2n)T(0)$.
Dabei ist $b_m=(2n-1)R(n)/2$.
Die acht Randbeiträge stehen in [seven_final_edges.py](seven_final_edges.py).

Schließlich sammelt man die anfänglichen skalaren Produktinkremente und subtrahiert $B_2+B_4$. Die verbleibende rationale Funktion $f$ ist echt gebrochen. Aus $2b_s=c_s+\mathbf1_{s=0}$ folgt für ihre einfachen Pole
$$
 \sum b_s f(s)=\tfrac12 f(0)+\tfrac12\sum_p (\operatorname{Res}_{s=p} f) H(-p).
$$
Das bewegliche Residuum ist bis hierhin durch $(-32/9)K$ geteilt. Die statischen Quellbeiträge sind durch $S_7(n)=(7n)!n^2/[7!(n!)^7]$ geteilt. Vor dem Addieren multipliziert der Prüfer deshalb sämtliche beweglichen Rand-, Faltungs- und Skalarbeiträge mit $(-32/9)K/S_7=-4480n^4$.

Alle auftretenden $H(kn+j),R(kn+j)$ werden mittels der Momentenrekurrenzen auf
$H(2n),\ldots,H(6n),R(n),\ldots,R(6n)$ zurückgeführt. Der abschließende Test sammelt die Koeffizienten jedes Monoms als exakte rationale Funktionen der unbestimmten Breite $n$. Ein übrig gebliebener von null verschiedener Zähler bricht die Rechnung ab. Damit setzt der Test keine algebraische Unabhängigkeit der Momentenwerte voraus.

Der symbolische Lauf liefert nach den acht letzten Randtermen 24 verbleibende
Monome. Nach den 159 Faltungsbeiträgen sind es zehn. Die letzte Partialbruchsumme
enthält 112 einfache Pole und den halben Ursprungswert. Nach diesen 113 Beiträgen
verschwinden sämtliche Koeffizienten in $\mathbb Q(n)$. Eine Gegenrechnung kehrt
nur das Vorzeichen des unteren Randes der letzten inneren partiellen Summation
um. Dann bleibt genau der Koeffizient von $H(2n)$ von null verschieden. Sein gekürzter Zähler hat Grad 89, sein Nenner Grad 48.

Die [Prüfung der Definitionsbereiche](seven-specializations.md) umfasst die
ursprünglichen Summanden, alle Verschiebungen und die gefalteten Argumente.
Ein [zweiter Prüfer](seven_pole_domain.py) rekonstruiert die Nenner der
Endrechnung an zwei weiteren Breiten und bestätigt die vorgeschlagenen Faktoren
durch exakte Division in zwei Variablen. Zusätzlich sind alle [24 festen
Quellnenner](verify_seven_fixed_domains.py) für $n\ge257$ regulär.
Die [exakten kleinen Breiten](seven-small-widths.md) und der
[algebraische Strukturbeweis](seven-structure.md) vervollständigen den
[Schluss für alle Breiten](seven-rows.md).

```sh
python3 -I docs/research/shifted-strip-width/verify_linear_poles.py
python3 -I docs/research/shifted-strip-width/seven_linear_poles.py
python3 -I docs/research/shifted-strip-width/verify_seven_source_bridge.py
python3 -I docs/research/shifted-strip-width/verify_seven_small_widths.py 256
python3 -I docs/research/shifted-strip-width/verify_seven_structure.py
```

Der Nachlauf benötigt SymPy und python-flint. Der Brückenprüfer baut die Antidifferenzen aus den Operatorkoeffizienten auf und liest die beiden Quelltabellen direkt aus dem Projekt.
