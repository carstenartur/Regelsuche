# Erste Breitendifferenz der beiden quadratischen Momentensektoren

Sei \(E a_n=a_{n+1}\). Bei sieben festen Zeilen verwandelt \(E+1\) beide
Summen mit zwei beweglichen Momenten in feste Randwerte und Summen mit
höchstens einem beweglichen Moment pro Summand. Das gilt bei jeder Breite
\(n\ge2\). Die folgenden Zertifikate stammen aus der Zählformel und
benötigen die rekonstruierten Operatorkoeffizienten nicht.

## Ausgangssummen

Setze \(m=n-1\), \(y=s/n\), \(u=2n+s\), \(v=4n+s\), \(w=2n-s\).
Für die Momente aus der [Sechs-Zeilen-Herleitung](linear-source.md) gelten
\(X_m(t)=H_m(t)/R_m(t)\) und \(H_m(-t)=H_m(t)-R_m(t)\).
Nach dieser Spiegelung enthält die [Sieben-Zeilen-Poltabelle](seven-poles.tsv)
genau die beiden quadrierten bzw. gemischten beweglichen Produktsektoren
\(H_m(u)H_m(v)\) und \(H_m(u)H_m(w)\). Die jeweilige Koeffizientenfunktion
\(A_7,B_7\) ergibt sich durch Addition der entsprechenden Tabellenzeilen.
Ihre Quotienten mit den dort hergeleiteten Sechs-Zeilen-Koeffizienten sind

\[
\frac{A_7(y)}{7A_6(y)}=\frac{y(y+4)}{(y-2)(y+6)},\qquad
\frac{B_7(y)}{7B_6(y)}=\frac{(y-2)(y+2)}{(y-4)(y+4)} .
\]

Der gemeinsame Vorfaktor der Sieben-Zeilen-Summe relativ zu sechs Zeilen
ist \(\binom{7n}{n}/7\), weil die Quellnormierung
\((rn)!/[r!(n!)^r]\) lautet. Definiere \(h=1\) für das Paar \((u,v)\)
und \(h=3\) für \((u,w)\). Mit \(k=hn-s\) führen die beiden Quotienten
zu derselben Funktion von \(n,k\). Der nach der Umwandlung von \(H\) in
\(X\) resultierende Koeffizient ist

\[
g(n,s;h)=-\frac{32}{9}(-1)^n F_n(k),\qquad
F_n(k)=\frac{(-1)^k}{n}\binom{7n}{n}\binom{6n}{k}
        \frac{(3n-k)(n-k)(5n-k)}{(-n-k)(7n-k)}.
\]

An der Stelle \(s=0\) steht zusätzlich der Faktor \(1/2\), wie bei der
Sechs-Zeilen-Zählung. Der symbolische Prüfer leitet die beiden Quotienten
direkt aus der Poltabelle ab.

## Elementare Antidifferenzen

Schreibe \(\nabla_k C(k)=C(k)-C(k-1)\). Für positive ganze \(a,b\) setze

\[
V_{a,b}(k)=\binom{a+b}{a}(-1)^k\binom{b}{k},\qquad
W_{a,b}(k)=\frac{a}{a+k}V_{a,b}(k).
\]

Beide Funktionen werden außerhalb \(0\le k\le b\) mit null fortgesetzt.
Die vollständige Summe von \(W\) ist eins, wie die Integration von
\(a\binom{a+b}{a}x^{a-1}(1-x)^b\) auf \([0,1]\) zeigt. Die
zertifizierten Übergänge verwenden die stärkeren *punktweisen* Identitäten

\[
\begin{aligned}
W_{a+1,b}-W_{a,b}&=\nabla_k\bigl(W_{a+1,b}-V_{a,b}\bigr),\\
W_{a,b+1}-W_{a,b}&=\nabla_k\left(\frac{a}{b+1}V_{a,b}\right).
\end{aligned}
\]

Sie folgen durch Division durch \(V_{a,b}\) und Kürzen rationaler
Funktionen. An den Trägergrenzen folgen sie direkt aus Pascals Identität
mit den genannten Nullwerten. Die partielle Bruchzerlegung des rationalen
Faktors von \(F_n\) ist
\[
3n-k-\frac{6n^2}{n+k}+\frac{6n^2}{7n-k}.
\]
Daher ist
\[
F_n(k)=\nabla_k P_n(k)-6W_{n,6n}(k)+6W_{n,6n}(6n-k),
\quad
P_n(k)=(-1)^k\binom{7n}{n}
       \left[3\binom{6n-1}{k}-6\binom{6n-2}{k-1}\right].
\]

Für \(0\le h\le6\) akkumuliert ein n-Schritt einen a-Schritt, sechs
b-Schritte und h Indexschritte. Seine Antidifferenz für die W-Funktion
ist mit \(b=6n\)
\[
C_h(n,k)=W_{n+1,b}(k)-V_{n,b}(k)
 +\sum_{j=0}^5\frac{n+1}{b+j+1}V_{n+1,b+j}(k)
 +\sum_{i=1}^{h}W_{n+1,b+6}(k+i).
\]
Damit gilt \(\nabla_k C_h=W_{n+1,b+6}(k+h)-W_{n,b}(k)\).
Der reflektierte Term verwendet den Index \(b-k\), der bei diesem Schritt
um \(6-h\) wächst. Es folgt
\[
D_h(n,k)=P_{n+1}(k+h)-P_n(k)
          -6C_h(n,k)-6C_{6-h}(n,6n-k-1),\qquad
\nabla_k D_h=F_{n+1}(k+h)-F_n(k).
\]
Wegen \(k=hn-s\) ist
\[
G_n(s)=-\tfrac{32}{9}(-1)^n D_h(n,hn-s),\qquad
G_n(s+1)-G_n(s)=g(n+1,s;h)+g(n,s;h).
\]

## Eliminierung im Summeninnern

Sei \(Q_n(s)\) das betreffende Produkt normierter \(X\)-Momente und
\(e_s=1-\frac12\mathbf1_{s=0}\). Für den Beitrag
\(S_n=\sum_{s=0}^{n-1}e_s g(n,s;h)Q_n(s)\) setzt man im gemeinsamen
Summenbereich \(Q_{n+1}=Q_n+(Q_{n+1}-Q_n)\). Partielle Summation ergibt

\[
\begin{aligned}
S_{n+1}+S_n
={}&g(n+1,n;h)Q_{n+1}(n)+G_n(n)Q_n(n)-G_n(0)Q_n(0)\\
 &-\tfrac12[G_n(1)-G_n(0)]Q_n(0)\\
 &+\sum_{s=0}^{n-1}e_s g(n+1,s;h)[Q_{n+1}(s)-Q_n(s)]\\
 &-\sum_{s=0}^{n-1}G_n(s+1)[Q_n(s+1)-Q_n(s)].
\end{aligned}
\]

Die Unterschiede einzelner X-Momente in beiden Summen sind
explizit hypergeometrisch. Das folgt durch wiederholte Anwendung von

\[
X_{m+1}(t)-X_m(t)=-\frac1{(m+1)(2m+1)R_m(t)},\qquad
X_m(t+1)-X_m(t)=\frac{m}{t(t+1)(t-m)R_m(t)}.
\]

Die Argumente im gemeinsamen Bereich erlauben diese Verschiebungen ohne
Polstelle. Für den s-Schritt mit abnehmendem Argument verwendet man die
zweite Gleichung rückwärts. Nach Ausmultiplizieren der Produktdifferenzen
verbleibt höchstens ein bewegliches X je Summand. Die vier Terme außerhalb
der Summen sind feste Randwerte. Um eine Rekurrenz der siebten Zeile zu
beweisen, sind zusätzlich sämtliche linearen, festen und Randbeiträge unter
dem verbleibenden Operator zu prüfen.

Der Prüfer kontrolliert symbolisch die Partialbruchidentitäten und die
elementaren Antidifferenzen. Er prüft zusätzlich die zusammengesetzte
Antidifferenz an 2.592 Gitterstellen einschließlich beider Trägergrenzen
und die vollständige Summation nach Teilen an 36 rationalen Beispielen.

```sh
python3 -I docs/research/shifted-strip-width/verify_seven_quadratic.py
```
