# Die Höhe als freier Parameter

Die [Entwicklung aus den geordneten Momenten](README.md) erlaubt, jeden festen
Koeffizienten auch vor der Wahl der Höhe zu bestimmen. Sei \(c_d(m)\) der
Koeffizient von \(n^{-d}\) nach Ausklammern des dort angegebenen führenden Terms.
Für alle ganzen Höhen \(m\ge 2\) erhält man zusätzlich
\[
c_3(m)=\frac{(m^2-1)(5m^{10}+20m^8-94m^6+571m^4+169m^2+139)}
                    {51840m^3}.
\]
Bei Höhe zwei ist dies \(105/1024\), bei Höhe sieben \(5622195/1372\).
Die folgenden zwei Koeffizienten lauten mit \(z=m^2\)
\[
\begin{aligned}
c_4(m) &= \frac{z-1}{2488320m^4}\left(5z^7+55z^6-336z^5-5458z^4
                   +32503z^3+1713z^2-541z+571\right),\\
c_5(m) &= \frac{z-1}{209018880m^5}\left(7z^9+147z^8-819z^7-50421z^6-301047z^5
                   +2430675z^4-766428z^3-159882z^2-171873z-163879\right).
\end{aligned}
\]
Der relative Fehler nach dem fünften Term ist für jede feste Höhe
\(O_m(n^{-6})\). Eine gleichmäßige Schranke bei mitwachsendem \(m\)
erfordert eine weitere Analyse.

## Reduktion auf die Länge einer Partition

Für Entwicklungstiefe \(D\) benötigt die Ausgangsformel nur Partitionen
\(\lambda\) mit \(|\lambda|\le D\). Schreibe ihre positiven Teile absteigend,
sei \(L\) ihre Anzahl und zunächst \(m\ge D\). Von den Grundindizes
\(0,\ldots,m-1\) werden nur die obersten \(L\) verändert. In absteigender
Reihenfolge seien dies \(a_i=m-i\) für \(1\le i\le L\), also sind
\(a_i+\lambda_i\) die neuen Indizes. Setze \(U=m-L\), \(N=n-1\) und
\((x)_k=x(x+1)\cdots(x+k-1)\).

Im Verhältnis \(R_\lambda=J_{b+\lambda}/J_b\) der geordneten
Momente aus (2) fallen die Paare zweier unveränderter Indizes weg.
Für jeden veränderten Index \(a=a_i\), \(s=\lambda_i\), multipliziert man
\[
 \frac{N-a}{N-a-s}\,
 \frac{(a+1)_s}{(a-U+1)_s}
 \frac{(2N-a-s+1)_s}{(2N-a-U-s+1)_s}.
\]
Die letzten beiden Quotienten entstehen durch Teleskopieren der Produkte
über die unveränderten Indizes \(0,\ldots,U-1\).
Für jedes Paar veränderter Indizes \(i<j\) kommt
\[
 \frac{a_i+\lambda_i-a_j-\lambda_j}{a_i-a_j}
 \frac{2N-a_i-a_j}{2N-a_i-a_j-\lambda_i-\lambda_j}
\]
hinzu. Das Produkt dieser endlich vielen Faktoren ist \(R_\lambda\).

Für \(I_{b+\lambda}/J_b\) summiert man die
\(R_\mu\) über Unterpartitionen \(\mu\subseteq\lambda\).
Das Gewicht ist \((-1)^{|\lambda|-|\mu|}\) mal
\[
 \det_{1\le i,j\le L}
 \binom{m-j+\lambda_j}{i-j+\lambda_j-\mu_i}.
\]
Fehlende Teile von \(\mu\) werden mit Nullen ergänzt. Diese kleine Determinante
ist genau der Binomialminor aus (2). In aufsteigender Indizierung ist der
unveränderte Block der Pascalmatrix unitriangulär, der Block darunter ist
null. In der verbleibenden Determinante werden Zeilen und Spalten gemeinsam
umgekehrt. Bei negativem unterem Index ist der Eintrag null. Jeder andere
Eintrag ist ein Polynom in \(m\), da der untere Index fest ist.

Für den Beitrag zu (1) wird das Quadrat dieses normierten Moments mit
\[
 (-1)^{|\lambda|}\prod_{i=1}^{L}\prod_{j=1}^{\lambda_i}
 \frac{n-1-a_i-j}{a_i+j}
\]
multipliziert. Nach Addition des Grundterms und Multiplikation mit dessen
Stirling-Entwicklung erhält man die oben angegebenen rationalen Funktionen
durch Reihenentwicklung in \(1/n\). Jeder Schritt erfolgt über
\(\mathbb Q(m)\). Damit ist für jede feste Tiefe \(D\) ein einziger rationaler
Ausdruck pro Koeffizient für sämtliche Höhen \(m\ge\max(2,D)\) berechenbar.
Für kleinere Höhen ist nur eine endliche Zahl von Fällen gesondert zu prüfen.

Für \(D=5\) berechnet der Prüfer die Ausnahmen \(m=2,3,4\) unabhängig aus
den vollständigen Kammermomenten der jeweiligen Höhe und vergleicht jeden der
sechs Koeffizienten genau. Zusätzlich kontrolliert er die Höhen fünf bis sieben.
Damit gelten die angegebenen ersten fünf Formeln für sämtliche \(m\ge2\).

```sh
python3 -I symbolic_height.py --degree 5
```
