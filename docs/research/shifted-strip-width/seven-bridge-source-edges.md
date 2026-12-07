# Feste Ränder der beiden gemischten Schichten und der C1-Schicht

Die Funktionen `mixed` im Prüfer der beweglichen Terme liefern für die beiden Produktsektoren
\(h=1,3\) die Koeffizienten \(g_j\) relativ zum Gewicht
\[
 t_h(s)=(-1)^s\binom{7n}n\binom{6n}{hn-s}
\]
sowie \(G_h(s+1)/t_h(s)\), wobei
\(G_h(s+1)-G_h(s)=t_h(s)\sum_jg_j(s)\).
Subtraktion von \(\sum_jg_j(s)\) ergibt \(G_h(s)/t_h(s)\); dieser Quotient
ist bei \(s=0,n\) regulär als Element von \(\mathbb Q(n)\).
Für das äußere Produkt lautet die erste partielle Summation
\[
 [G_1(s)(X(2n+s)+1)X(4n+s)]_0^n.
\]
Das innere Produkt liefert \([G_3(s)X(2n+s)X(2n-s)]_0^n\).
Beide Ausdrücke sind mit \(-32/9\) zu multiplizieren.

Die Werte werden auf die Normierung \(S_7(n)=(7n)!n^2/(7!(n!)^7)\)
gebracht. Mit \(u=2n+s\), \(z=4n+s\) für \(h=1\) bzw. \(z=2n-s\)
für \(h=3\) gilt durch Fakultätenkürzung

| \(h\) | \(t_h(0)/(S_7R(u)R(z))\) | \(t_h(n)/(S_7R(u)R(z))\) |
|---|---:|---:|
| 1 | \(84\) | \(-105nR(n)/8\) |
| 3 | \(140\) | \(-315nR(n)/8\) |

Für jede der sechs Quellachsen wird außerdem ihr ursprünglicher Summand
bei \(s=0\) mit halbem Gewicht abgezogen und für eine Achse mit
Breitenverschiebung \(j\) bei \(s=n+i\), \(0\le i<j\), mit vollem Gewicht
hinzugefügt. Dazu dienen unmittelbar die Funktionen \(A,B,C_1\) der beiden
Quellen und die H-Momente vor der Einführung von \(X\). Der zusätzliche
Gewichtsfaktor lautet mit \((a)_i=a(a+1)\cdots(a+i-1)\)
\[
 \frac{2b_{n+j-1}(n+i)}{R_{n-1}(n)}
  =\frac{(-1)^{i+1}(n)_j^2}{(2n)_{j+i}(j-i-1)!}.
\]
Die Referenzbreite der H- und R-Momente wird mit den Breiten- und
Argumentschritten des Prüfers der festen Terme hergestellt.

`seven_bridge_source_edges.py` erzeugt die 13 resultierenden Monome
als Wörterbuch zugehöriger Koeffizienten in \(\mathbb Q(n)\).
`check_bridge_edges.py` berechnet die Quellenrandwerte direkt und bestimmt
die G-Ränder unabhängig durch Aufsummieren der ursprünglichen
Binomialkoeffizienten ab dem linken Trägerrand.
