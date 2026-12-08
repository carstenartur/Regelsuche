# Normierung der beweglichen Quellterme

Für Höhe $\ell\in\{6,7\}$ und Breite $t$ verwende
$$
 S_\ell(t)=\frac{(\ell t)!t^2}{\ell!(t!)^\ell},\qquad
 b_t(s)=(-1)^s\frac{((t-1)!)^2}{(t-1-s)!(t-1+s)!}.
$$
Die volle Gewichtsfortsetzung der Quellsumme enthält $2b_t(s)$. Der halbe Beitrag bei $s=0$ und die zusätzlichen Indizes $n\le s<n+j$ werden in den Quellrändern verrechnet. Die Poltabellen der beiden Höhen liefern direkt die vier Ausdrücke
$$
 A(H_u+R_u)H_v+B H_uH_w+(C_1H_t+C_2H_{2t})H_u,
 \quad u=2t+s,\quad v=4t+s,\quad w=2t-s .
$$
Hier ist $C_2=0$ bei Höhe sechs. In jeder Tabelle hat $H(-u)H(v)$ genau den negativen Koeffizienten von $(H_u+R_u)H_v$, denn $H(-u)=H_u-R_u$.

Für die Referenzbreite $n$ seien
$$
 K=\frac{(7n)!}{4(n!)((n-1)!)^6},\qquad
 t_h(s)=(-1)^s\binom{7n}{n}\binom{6n}{hn-s}\qquad(h=1,3).
$$
Setze $z=4n+s$ für $h=1$ und $z=2n-s$ für $h=3$. Die explizite Fakultätendarstellung von $R$ kürzt sich zu
$$
 \frac{t_h(s)}{K b_n(s)R(2n+s)R(z)}=\frac1{L_h(s)},\quad
 L_1=(n-s)(n+s)(3n+s)(5n+s),\quad
 L_3=(n-s)(n+s)(3n-s)(3n+s).
$$
Es gilt $(-32/9)K/S_7(n)=-4480n^4$ und
$\binom{7n}{n}S_6(n)=7S_7(n)$.
Für eine Achse $(\ell,j,c)$ der Brücke bezeichne $\rho_{q,e,j}$ das Verhältnis des R-Moments bei Breite $n+j$, Argument $q(n+j)+es$, zu dem bei Breite $n$, Argument $qn+es$. Mit $\alpha_7=1,\alpha_6=7$ ergibt der ursprüngliche Quellsummand in der Einheit $(-32/9)t_h(s)$ genau den Koeffizienten
$$
 g_{\ell,j,h}=\frac{-\alpha_\ell c L_h}{2240n^4}
  \frac{S_\ell(n+j)}{S_\ell(n)}
  \frac{b_{n+j}(s)}{b_n(s)}
  \rho_{2,1,j}\rho_{q,e,j}
  \begin{cases} A(s/(n+j)),&(h,q,e)=(1,4,1),\\
  B(s/(n+j)),&(h,q,e)=(3,2,-1).
  \end{cases}
$$
Der Prüfer setzt die aus der jeweiligen Poltabelle gewonnenen Koeffizienten ein und vergleicht alle zwölf Ausdrücke direkt in $\mathbb Q(n,s)$ mit den Eingaben der ersten partiellen Summation. Er vergleicht zudem unabhängig alle affinen H- und R-Transporte sowie die verbleibenden C1/C2-Beiträge.

Bei der äußeren Faltung steht das Produkt $(X_u+1)X_v$, weil $X=H/R$ ist. Sein zu $X_u$ linearer Term liefert durch die Eins einen zusätzlichen Summanden mit $R_u$ und demselben Koeffizienten. Genau dieser Summand gehört zur skalaren bilateralen Teilsumme.

## Austausch der beiden Cauchy-Indizes

Für $T=hn$, $q^*(s)=(q(s)+q(-T-s))/2$ und einfache Pole $p$ des echt gebrochenen $q$ gilt
$$
 \sum_{s=0}^{n-1}b_n(s)(q(s)-q^*(s))H(T+s)
 =\tfrac12(q(0)-q^*(0))H(T)
 +\tfrac14\sum_p\operatorname{res}_{p}(q)H(-p)H(T+p).
$$
Nach Abzug des halben Ursprungsterms enthalten die beiden summierten Cauchy-Indizes dieselben Gewichte. Man vertauscht sie im ersten Term und benutzt für jede Partialbruchkomponente
$$
 \frac{1/(r-p)-1/(-T-s-p)}{T+s+r}
  =\frac1{(r-p)(T+s+p)} .
$$
Für die innere Spiegelung ergibt die Ausdehnung auf $-(n-1)\le s\le n-1$
$$
 \sum_{s=0}^{n-1} b_n(s)
 \bigl[\psi(-s)H(2n-s)+\psi(s)H(2n+s)-\psi(-2n-s)R(2n+s)\bigr]
 =\psi(0)H(2n)-\tfrac12\psi(-2n)R(2n)
 +\tfrac12\sum_p\operatorname{res}_p(\psi)R(-p)H(2n+p).
$$
Dies folgt aus Partialbruchzerlegung des Produkts $1/((s-p)(s+2n+r))$ und der bilateralen Darstellung $\sum_{s=-m}^m b_n(s)/(t+s)=R(t)/2$. Der Prüfer `seven_fold_corrections.py` bildet die beiden unilateralen Korrekturen und die bilaterale Korrektur aus genau diesen Formeln.
