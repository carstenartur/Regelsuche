# Feste Randwerte der quadratischen Sektoren

Die [erste partielle Summation](seven-quadratic.md) erzeugt je Produkt
vier Randbeiträge, einschließlich der Halbgewichtung bei null und des
zusätzlichen Summanden bei der neuen Breite. Alle acht Beiträge lassen
sich für jedes ganze \(n\ge2\) in denselben festen Momenten ausdrücken.
Das folgende Format kann mit weiteren festen Quelltermen addiert werden.

Schreibe \(S_n=(7n)!n^2/[7!(n!)^7]\),
\(H_j=H_{n-1}(jn)\), \(R_j=R_{n-1}(jn)\). Insbesondere ist
\(H_1=1/[n(2n-1)]\). Die Buchstaben \(P,D,F,V\) bezeichnen die Funktionen
der partiellen Summation und \(h=1,3\) das betreffende Produkt. Setze

\[
\begin{aligned}
L_h &=D_h(n,hn)/V_{n,6n}(hn),&
L'_h&=D_h(n,hn-1)/V_{n,6n}(hn),\\
U_h &=D_h(n,k)/V_{n,6n}(k),&
T_h&=F_{n+1}(k+h)/V_{n,6n}(k), \qquad k=(h-1)n.
\end{aligned}
\]
Das sind rationale Funktionen von \(n\). Zur Auswertung ersetzt der
Prüfer jeden Faktor durch seine Quotientenform. Bei \(a=0,1\) gilt
\[
\frac{V_{n+a,6n+j}(k+i)}{V_{n,6n}(k)}
=(-1)^i\frac{(7n+1)_{a+j}}{(n+1)_a}
 \frac{k!}{(k+i)!}\frac{(6n-k)!}{(6n+j-k-i)!}.
\]
Die Quotienten mit negativen Verschiebungen sind fallende Fakultäten.
Somit ergibt auch eine außerhalb des Trägers liegende Stelle unmittelbar
null. Bei Spiegelung gilt
\(V_{n+a,6n+j}(6n-k+i)=(-1)^jV_{n+a,6n+j}(k+j-i)\).

Für \(t=jn\) bezeichne
\(d(t,l)=R_{n-1}(t)[X_n(t+l)-X_{n-1}(t)]\).
Der Prüfer führt zuerst die \(l\) positiven Argumentverschiebungen und
dann die Breitenverschiebung aus. Dieser Weg bleibt auch bei \(t=n\)
regulär. Für \(m=n-1\) und
\(q_i=\prod_{j=0}^{i-1}(t+j+m+1)/(t+j-m)\) ist
\[
d(t,l)=\sum_{i=0}^{l-1}\frac{q_i m}{(t+i)(t+i+1)(t+i-m)}
       -\frac{q_l}{n(2n-1)} .
\]

Zur Normierung der festen Randprodukte dient
\(B_h(n,s)=(-1)^s\binom{7n}{n}\binom{6n}{hn-s}\). Das Kürzen der
Fakultäten in beiden R-Faktoren ergibt die folgende Tabelle. Bei \(s=n\)
verwendet man \((-1)^n/\binom{2n}{n}=-nR_1/4\).

| \(h\) | rechter Index bei \(s=0\) | rechter Index bei \(s=n\) | rechte Argumentverschiebung \(l\) | \(B_h/(S_n R_{n-1}(u)R_{n-1}(v\text{ bzw. }w))\) bei \(s=0\) | derselbe Quotient bei \(s=n\) |
|---:|---:|---:|---:|---:|---:|
| 1 | \(4n\) | \(5n\) | 4 | 84 | \(-105nR_1/8\) |
| 3 | \(2n\) | \(n\) | 2 | 140 | \(-315nR_1/8\) |

Schreibe \(b_0 n\) und \(b_1 n\) für die beiden rechten Indizes der
Tabelle sowie \(A_0\) und \(A_1 R_1\) für die beiden Quotienten. Die
Summe der vier Randteile für dieses \(h\), geteilt durch \(S_n\), ist

\[
\frac{16}{9}A_0 (L_h+L'_h) H_2 H_{b_0}
+\frac{32}{9} A_1 R_1
\left[T_h (H_3+d(3n,2))(H_{b_1}+d(b_1 n,l))-U_h H_3 H_{b_1}\right].
\]

Der Prüfer erzeugt die rationalen Koeffizienten aus den Verschiebungen,
zeigt durch gleichsignierte Polynomkoeffizienten nach \(n\mapsto n+2\)
die Polfreiheit der gekürzten Nenner auf \([2,\infty)\) und vergleicht
36 Randwerte mit der ursprünglichen Formel in X-Momenten. Mit
`edge_polynomial()` erhält man die Beiträge beider Sektoren als
Potenztupel in der Reihenfolge \((H_2,H_3,H_4,H_5,R_1)\). Andere
Endpunkte und die inneren Summen gehören zur weiteren Quellbilanz.

```sh
python3 -I docs/research/shifted-strip-width/verify_seven_quadratic_edges.py
```
