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
