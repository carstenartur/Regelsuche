# Zertifikat für den Koeffizienten bei \(X(4n+s)\)

Für \(n\ge2\) besitzt der vorab festgelegte Operator \(L=\sum_{j=0}^4p_j(n)E^j\)
eine exakte Teleskopierung in einem der verbleibenden linearen Quellterme.
Die fünf Polynome sind vollständig gespeichert. [Operator](operators.tsv)

Bei der partiellen Summation beider Produkte verwende man die
folgende Form der Produktregel. [Vorgelagerte Reduktion](linear-source.md#die-beiden-produkte-beweglicher-transformierter)

\(\Delta(XY)=X\Delta Y+Y\Delta X+\Delta X\Delta Y\).
Der separate Term \(g_n(s)X(4n+s)\) aus der Spiegelung von \(H(-u)\)
liefert nach partieller Summation mit derselben Stammfunktion \(G_n\)
einen inneren Term mit der expliziten Differenz \(\Delta X\). Die halbe Gewichtung
am Ursprung wird in den Rändern behandelt. Der nun verbleibende Koeffizient
von \(X(4n+s)\) ist
\(-G_n(s+1)[X(2n+s+1)-X(2n+s)]\). Die Fakultäten ergeben

\[
 T(n,s)=(-1)^s K(n)
 \frac{(3n+s-1)!(4n+2s+1)}
 {(n-1-s)!(n+s+1)!(5n+s)!(2n+s)(2n+s+1)},\quad
 K(n)=\frac89(-1)^{n-1}\frac{n(n-1)(6n)!}{(6n-1)(n!)^2}.
\]

Wegen der Nachbarrelationen für \(H\) und der homogenen Relationen für
\(R\) ist bei einer Verschiebung von \(n\) die Differenz
\(X_{m+1}(4(n+1)+s)-X_m(4n+s)\) explizit durch hypergeometrische
Terme darstellbar. Der Koeffizient von \(X_m(4n+s)\) in der durch \(L\)
verschobenen Summe ist folglich \(\sum_jp_j(n)T(n+j,s)\). Für diesen
Koeffizienten folgt aus der nächsten Rechnung die rationale Identität
\[
 \sum_j p_j(n)T(n+j,s)=C(n,s+1)-C(n,s).
\]
Eine weitere Summation nach Teilen beseitigt damit das bewegliche \(X(4n+s)\)
aus dem Inneren dieses Operatorresiduums. Für die Randterme, die Terme
ohne beweglichen Transformierten und die beiden inneren Argumentfamilien
\(2n\pm s\) bleibt ein gemeinsamer Beweis offen.

Für das reproduzierbare Zertifikat setze \(J=4\) und wähle als gemeinsamen
Faktor von \(T(n+j,s)\)
\[
 W(n,s)=\frac{(-1)^sK(n)(3n+s-1)!}
 {(n+J-1-s)!(n+J+s+1)!(5n+5J+s)!(2n+s)_{2J+2}},
\]
mit steigendem Pochhammer-Symbol. Der Quotient \(W(n,s+1)/W(n,s)\)
ist \(A(s)/B(s+1)\), wobei
\[
 A(s)=(s-n-J+1)(s+3n)(s+2n),\quad
 B(s)=(s+5n+5J)(s+n+J+1)(s+2n+2J+1).
\]
Mit \(D(n)=n(n-1)\prod_{i=0}^J(6n+6i-1)\prod_{i=1}^J(n+i)^2\) ist
\(P=D(n)\sum_j p_j(n)T(n+j,s)/W(n,s)\) ein Polynom in beiden Variablen.
Es genügt, \(P=A(s)Z(s+1)-B(s)Z(s)\) in \(\mathbb Q(n)[s]\) zu lösen. Dann
erfüllt \(C(n,s)=W(n,s)B(s)Z(s)/D(n)\) die behauptete Gleichung.

Die Rechnung konstruiert \(Z\) durch absteigende Koeffizientenelimination.
Für \(s^d\) ist der Grad des Bilds \(d+2\), mit Leitkoeffizient
\(d-4n-9J-1\). Es treten \(0\le d\le35\) auf, sodass dieser Koeffizient
für jede Breite \(n\ge2\) ungleich null ist. Dort ist auch \(D(n)\ne0\).
Die Quelle an \(n=1\) wird gesondert direkt ausgewertet. Zum Beweis, dass die beiden
Restkoeffizienten verschwinden, genügt Bruchfrei-Rechnung. Bei jedem
Schritt ersetzt der Prüfer den bisherigen Rest \(Q\) durch
\(\operatorname{lc}(I_d)Q-\operatorname{lc}(Q)I_d\), wobei
\(I_d=A(s)(s+1)^d-B(s)s^d\). Der Anfangsgrad in \(s\) ist höchstens
\(1+9J=37\). Der Grad der Koeffizienten in \(n\) ist anfangs höchstens
\(15+(1+9J)+46=98\). Hierbei hat \(D K(n+j)/K(n)\) Grad höchstens
\(15+4j\), die übrigen linearen Faktoren haben Gesamtgrad \(1+9J-4j\).
Jeder der 36 Eliminationsschritte erhöht den Grad in \(n\) um höchstens
drei. Daher besitzen die finalen zwei Restkoeffizienten Grad höchstens
206. Bei allen **207 verschiedenen ganzen Breiten von 100 bis 306** sind
beide exakt null. Der Identitätssatz für Polynome schließt den Beweis.
Die Auswertung verwendet ganze Zahlen und den tatsächlichen Operator. Der Prüfer bestätigt außerdem die
Fakultätenform von \(T\) symbolisch und verwirft eine Änderung um eins am
konstanten Koeffizienten von `p_0`.

```sh
python3 -I docs/research/shifted-strip-width/verify_outer_sector.py
```

## Beide Ränder und der vollständige Rest dieses Quellterms

Sei \(S(n)=\sum_{s=0}^{n-1}T(n,s)X_m(4n+s)\). Für jede Breite
\(n\ge17\) lässt sich **der gesamte Wert \(LS(n)\)** durch eine rationale
Funktion von \(n\) und vier feste Momente berechnen. Die folgenden
Formeln konstruieren die Koeffizienten in \(\mathbb Q(n)\). Sie führen
auch die durch die Verschiebung der Summationsgrenze entstehenden Terme mit.

Mit \(M=n+J-1\) lassen sich alle verschobenen Summen bis \(M\) fortsetzen,
wenn \(1/k!\) für negative ganze \(k\) als null gelesen wird. So
verschwindet \(T(n+j,s)\) genau oberhalb seiner ursprünglichen Grenze und
\(W(n,M+1)=C(n,M+1)=0\). Nach partieller Summation bleibt am unteren Rand
\(-C(n,0)X_m(4n)\). Für den inneren Term seien \(t=4n+s\),
\(I_m(t)=m/[t(t+1)(t-m)]\) und
\[
 d_j=R_m(t)[X_{m+j}(t+4j)-X_m(t)],\qquad
 P_j=D(n)p_j(n)T(n+j,s)/W(n,s).
\]
Die beiden exakten Differenzen
\[
 X_{m+1}(t)-X_m(t)=-\frac{1}{(m+1)(2m+1)R_m(t)},\qquad
 X_m(t+1)-X_m(t)=\frac{I_m(t)}{R_m(t)}
\]
ergeben \(d_j\) mit je \(j\) Breiten- und \(4j\) Argumentverschiebungen.
Damit sind die \(d_j\) rational in \(n,s\).

Setze \(w_{M,s}=(-1)^s(M!)^2/[(M-s)!(M+s)!]\) und
\[
 F=\frac{K(n)}{2(-1)^m(M!)^2(m!)^2},\qquad
 V(s)=(3n+s)(n+J+s)(n+J+s+1)(5n+s)_{5J+1}(2n+s)_{2J+2}.
\]
Aus den Fakultäten folgt \(W(n,s)/R_m(t)=F w_{M,s}/V(s)\).
Der vollständige Rest des Quellterms erfüllt daher
\[
 LS(n)=\frac{F}{D(n)}\left[
 -\frac{B(0)Z(0)}{V(0)}H_m(4n)+\sum_{s=0}^{M} w_{M,s}Q(s)\right],
 \qquad
 Q(s)=\frac{\sum_j P_j(s)d_j-A(s)Z(s+1)I_m(t)}{V(s)} .
\]

Auch die letzte Summe lässt sich mit festen Momenten auswerten. Der
Polynomanteil von \(Q\) ist höchstens affin. In der Tat gilt
\(d_0=0\), \(d_j=O(s^{2j-2})\) für \(j\ge1\),
\(\deg_s P_j\le 37-4j\), \(\deg_s V=34\) und
\(A(s)Z(s+1)I_m(t)=O(s^{35})\).
Mögliche Pole \(s=-a\) sind in dieser Liste enthalten.

| Bereich von \(a\) | Herkunft |
|---|---|
| \(n+4,n+5\) | Zwei Nenner von \(V\) |
| \(2n,\ldots,2n+9\) | Pochhammer-Symbol von \(V\) |
| \(3n,\ldots,3n+12\) | \(3n+s\) und die Argumentverschiebungen in \(d_j,I_m\) |
| \(4n,\ldots,4n+16\) | Benachbarte Argumente \(t+h,t+h+1\) in \(d_j,I_m\) |
| \(5n,\ldots,5n+20\) | Pochhammer-Symbol von \(V\) |

Für die Polordnung verwendet man unmittelbar den Fakultätenquotienten
\[
 \frac{R_{m+i}(t+h)}{R_m(t)}
 =(-1)^i(m+1)_i^2\frac{(t-m)_{h-i}}{(t+m+1)_{h+i}}.
\]
Jeder Breitenbeitrag in \(d_j\) enthält im Nenner höchstens
\((t-m)_{3i}\) bei \(0\le i<j\). Beim Argumentbeitrag mit
\(0\le e<4\) entsteht aus dem Quotienten und dem letzten Faktor von
\(I_{m+i+1}(t+4i+e)\) genau \((t-m)_{3i+e}\), neben den beiden
benachbarten Faktoren \(t+4i+e,t+4i+e+1\). Dadurch bleiben alle Pole
einfach. Die fünf angegebenen Bereiche sind für \(n\ge17\) disjunkt.
Bei kleineren Breiten können spezialisierte Pole zusammenfallen. Der
ursprüngliche Koeffizientenbeweis gilt weiterhin für alle \(n\ge2\).

Ist \(q_a\) das Residuum von \(Q\) an \(-a\) und \(q_1^*\) der lineare
Koeffizient seines Polynomanteils, so gilt
\[
 \sum_{s=0}^M w_{M,s}Q(s)
 =\frac12\left[Q(0)-\frac{Mq_1^*}{2M-1}+\sum_a q_a H_M(a)\right].
\]
Dies folgt aus \(2w_{M,s}=c_{M,s}+\delta_{s0}\),
\(\sum_s c_{M,s}=0\) und \(\sum_s s c_{M,s}=-M/(2M-1)\).
Der Prüfer konstruiert den Zähler von \(Q\prod_a(s+a)\) als Polynom
vom Grad höchstens 64 durch exakte Newton-Interpolation. Damit erhält er
alle Residuen und den linearen Koeffizienten. Mit den bereits bewiesenen
Nachbarrelationen für \(H\) lassen sich sämtliche \(H_M(kn+h)\) für
\(2\le k\le5\) als affine Funktionen von \(H_m(kn)\) schreiben. Für
\(k=1\) genügt der rationale Anfangswert \(H_M(M+1)\). Somit ergibt
sich eine Darstellung
\[
 LS(n)=\frac{F}{D(n)}\left[r_0(n)+
              \sum_{k=2}^5r_k(n)H_m(kn)\right],\qquad r_k\in\mathbb Q(n).
\]
Die Umformungen zeigen diese Identität für den angegebenen Bereich.
Als getrennte Implementierungskontrolle vergleicht der Prüfer die Werte
bei 17, 23 und 51 mit fünf direkt ausgewerteten endlichen Summen in
rationaler Arithmetik. Der Rest des einzelnen Quellterms ist an allen
drei Stellen von null verschieden. Eine Auslöschung im Gesamtoperator
muss daher Beiträge mehrerer Teile der Pfaffianquelle enthalten.

```sh
python3 -I docs/research/shifted-strip-width/verify_outer_boundary.py
```
