# Entwicklung der Zählwerte bei fester Höhe

Sei \(g_{m,n}\) die Zahl der Füllungen des verschobenen Streifens mit \(m\) Zeilen
und Breite \(n\). Für jedes **feste** ganze \(m\ge 2\) gilt mit
\(M=m(m-1)/2\), \(\Phi_m=\prod_{i=0}^{m-1}i!\) und
\(K_m=\sqrt m\,\Phi_m/[(2\pi)^{(m-1)/2}4^M]\)

\[
 g_{m,n}=K_m m^{mn}n^{-(m^2-1)/2}
 \left(1+\frac{(m^2-1)^2}{12m n}
 +\frac{(m^2-1)(m^6+3m^2-1)}{288m^2 n^2}
 +O_m(n^{-3})\right).
\]

Das zitierte Manuskript gibt den Vorfaktor und den relativen Term in \(1/n\).
Die folgende Rechnung bestimmt den Term in \(1/n^2\) und liefert für jedes
feste \(m\) und jede feste Entwicklungstiefe ein endliches Verfahren.
Die [symbolische Auswertung mit freier Höhe](symbolische-hoehe.md) gibt die geschlossenen Koeffizienten auch in Ordnung drei bis fünf. Damit beträgt der relative Rest nach fünf Korrekturtermen für jede feste Höhe \(O_m(n^{-6})\). Eine [Folgerung für die Erzeugende](holomorphie.md) bestimmt ein Holomorphiegebiet der ursprünglichen Zählfolge. Für beliebige Tiefe heißt der allgemeine Satz jetzt $c_d(m)=P_d(m)/m^d$ mit $\deg P_d=4d$. Die [Herleitung und die zehn vollständigen Höhenpolynome](hoehenpolynome.md) machen jeden Koeffizienten durch endlich viele Höhen exakt rekonstruierbar. Die Entwicklungen verwenden die Ausgangszählung unmittelbar. [Manuskript, insbesondere Proposition 3.1, Theorem B(c) und Anhang A](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/manuscript.tex)

## Aus dem geordneten Integral zu endlich vielen Indexmengen

Die Determinantenformel für die beiden extremen Ordnungsstatistiken liefert,
nach Spiegelung der zweiten Variablen und Division durch \(m!\) beim Übergang
zur Streifenzählung, die folgende exakte Normierung. Schreibe
\(W=\{0<x_1<\dots<x_m<1\}\) und \(q=n-2\). Dann ist für \(n\ge3\)
\[
 \frac{g_{m,n}}{(mn)!/(n!)^m}
 =[n(n-1)]^m(-1)^M\int_{W\times W}
 \det[(1-x_i-y_j)_+^q]\,d\mathbf{x}\,d\mathbf{y}.
\]
Die Spiegelung kehrt die Reihenfolge der \(m\) Spalten um und erklärt das
Vorzeichen. Die gemeinsame Dichte eines Minimums und eines gespiegelten
Maximums von \(n\) unabhängigen Gleichverteilungen ist
\(n(n-1)(1-x-y)_+^{n-2}\).

Setze \(u_i=x_i/(1-x_i)\), \(v_j=y_j/(1-y_j)\). In einer Umgebung des
Ursprungs wird der Integrand nach Abspaltung der einvariablen Gewichte
\((1+u_i)^{-n}(1+v_j)^{-n}\) zur Determinante von
\((1-u_iv_j)^q\). In ihr liefert Cauchy–Binet für jeden streng aufsteigenden
Vektor \(k=(k_1,\ldots,k_m)\) mit \(0\le k_i\le q\) die beiden Alternanten
\(\det[u_i^{k_j}]\det[v_i^{k_j}]\) mit Gewicht
\((-1)^{\sum k_i}\prod_i\binom q{k_i}\). Für das geordnete Moment schreibe
\[
 I_k(n)=\int_{0<u_1<\cdots<u_m}
 \det[u_i^{k_j}]\prod_i (1+u_i)^{-n}\,d\mathbf u .
\]
Bei fester relativer Entwicklungstiefe \(D\) entsteht
\[
 \frac{g_{m,n}}{(mn)!/(n!)^m}=
 [n(n-1)]^m\!
 \sum_{\substack{k_1<\cdots<k_m\\ k_1\ge0,\ \sum k_i\le M+D}}
 (-1)^{\sum k_i-M}\prod_i\binom{n-2}{k_i}\, I_k(n)^2
 +O_{m,D}(n^{-M-D-1}).
 \tag{1}
\]
Der einzelne relative Beitrag beginnt in Ordnung
\(\delta=\sum k_i-M\), da die Skalierung \(u_i=O(1/n)\) das einzelne
Moment zu \(O(n^{-m-\sum k_i})\) macht.

**Restabschätzung.** Beschränke zuerst \(x_m,y_m\) auf \(B\log n/n\).
Außerhalb dieser Box ist jeder Term der ursprünglichen Determinante wegen
\((1-x-y)_+^q\le e^{-q(x+y)}\) für \(q\ge n/2\) von beliebig hoher
inverser Potenzordnung, sobald \(B=B(m,D)\) groß genug ist. Innerhalb der Box
ist \(n m u_m v_m=O((\log n)^2/n)=o(1)\). Die Summe der Absolutwerte der
Cauchy–Binet-Terme mit Gesamtgrad mindestens \(H=M+D+1\) ist durch
\((m!)^2 \sum_{d\ge H}(nm u_m v_m)^d/d!\) beschränkt. Für die Integration
dieser Schranke liefern die einvariablen Gewichte bei \(u,v\le1\)
höchstens \(e^{-n(\sum u_i+\sum v_i)/2}\). Skalierung aller \(2m\)
Integrationsvariablen mit \(n\) ergibt nach Multiplikation mit
\([n(n-1)]^m\) einen Rest \(O(n^{-H})\). Die endlich vielen beibehaltenen
Polynomterme lassen sich einzeln auf die volle positive Kammer erweitern.
Zwischen Boxrand und eins gilt dieselbe Exponentialschranke. Oberhalb eins
folgt für jedes feste \(r\) aus
\((1+u)^{-n}\le 2^{-n/2}(1+u)^{-n/2}\), dass auch das Integral mit \(u^r\)
exponentiell klein ist. Diese Erweiterung der Integrationskammer erfolgt einzeln für die endlich vielen ausgewählten Momente. Damit ist (1) für jede feste Tiefe gerechtfertigt.

## Das geordnete Moment als rationale Funktion

Setze \(N=n-1\). Entwickle jede Potenz \(u^{k_j}\) nach Potenzen
\((1+u)^{h_i}\) und wende Cauchy–Binet auf den Basiswechsel an:
\[
 I_k(n)=\sum_{0\le h_1<\cdots<h_m,\ h_i\le k_i}
 (-1)^{\sum(k_i-h_i)}
 \det\!\left[\binom{k_j}{h_i}\right]J_h(n),\qquad
 J_h(n)=\prod_i\frac1{N-h_i}
 \prod_{i<j}\frac{h_j-h_i}{2N-h_i-h_j}. \tag{2}
\]
Alle Nenner sind für \(n>k_m+1\) positiv. Zum Beweis von (2) setze
\(z=\log(1+u)\). Das Integral zu den Monomen \((1+u)^{h_j}\) wird zum
geordneten Determinantenintegral der Exponentialfunktionen
\(e^{-a_j z_i}\), \(a_j=N-h_j\). Verschiebe alle \(z_i\) um das Minimum
\(z_1\) und entwickle nach der ersten Zeile. Das ergibt die Rekursion
\((\sum_j a_j)J=\sum_j(-1)^{j-1}J_{\widehat j}\), mit Anfangswert
\(1/a_1\). Die Produktform in (2) erfüllt sie, denn
\[
 \sum_j a_j\prod_{i\ne j}\frac{a_j+a_i}{a_j-a_i}=\sum_j a_j .
\]
Dies folgt durch Vergleich der \(1/z\)-Koeffizienten von
\(\prod_i(z+a_i)/(z-a_i)\) in der Laurent- und Partialbruchentwicklung.

## Geschlossener Koeffizient für jede Höhe

Für Tiefe zwei genügen die Erhöhungen \(\lambda=\varnothing,(1),(2),(1,1)\)
der Grundindizes \(b=(0,\ldots,m-1)\). Eine einzelne Erhöhung betrifft den
größten Index. Für \((1,1)\) steigen die beiden größten um eins. Setze
\(J=J_b=I_b\) und \(R_\lambda=J_{b+\lambda}/J\), wobei die benannten
Erhöhungen aufsteigend in \(b+\lambda\) stehen. Aus (2) folgt
\[
\begin{aligned}
 R_1&=\frac{m(2n-m-1)}{2(n-m-1)},\\
 R_2&=\frac{m(m+1)(2n-m-1)(2n-m-2)}
              {4(n-m-2)(2n-2m-1)},\\
 R_{11}&=\frac{m(m-1)(2n-m)(2n-m-1)}
              {4(n-m-1)(2n-2m-1)} .
\end{aligned}
\]
Die drei Quotienten \(T_\lambda=I_{b+\lambda}/J\) sind entsprechend
\(R_1-m\), \(R_2-(m+1)R_1+\binom{m+1}{2}\) und
\(R_{11}-(m-1)R_1+\binom{m}{2}\). Die Verhältnisse der Binomialprodukte
zum Grundterm sind
\[
 Q_1=\frac{n-m-1}{m},\quad
 Q_2=\frac{(n-m-1)(n-m-2)}{m(m+1)},\quad
 Q_{11}=\frac{(n-m)(n-m-1)}{m(m-1)} .
\]
Der Faktor \(1-Q_1T_1^2+Q_2T_2^2+Q_{11}T_{11}^2\) aus (1) hat mit
\(t=1/n\) die ersten beiden Korrekturen
\[
 b_1=-\frac{m(m+1)^2}{4},\qquad
 b_2=\frac{m^2(m-1)(m+1)(m+2)^2}{32}.
\]

Für den schon mit der Stirling-Entwicklung des Multinomialkoeffizienten
multiplizierten Grundterm sei \(u_j\) der Koeffizient von \(t^j\) nach
Division durch den führenden Wert. Aus den endlichen Produkten in (1) und (2)
ergeben sich die logarithmischen Koeffizienten \(s_d\) des Teils vor
Stirling:
\[
 d s_d=-m-\sum_{i=0}^{m-1}\sum_{h=2}^{i+1}h^d+
 2\sum_{i=0}^{m-1}(i+1)^d+
 2\sum_{0\le i<j<m}\left(\frac{2+i+j}{2}\right)^d .
\]
Es gilt \(u_1=s_1+(1/m-m)/12\), \(u_2=s_2+u_1^2/2\). Insbesondere ist
\(u_1=(m+1)^2(4m^2-2m+1)/(12m)\). Die beiden Koeffizienten im Satz ergeben
sich durch Ausmultiplizieren als \(u_1+b_1\) und \(u_2+u_1b_1+b_2\).
[Symbolische Kontrolle der allgemeinen Identitäten](verify_asymptotic_second.py)

## Vergleich mit dem Sieben-Zeilen-Kandidaten

Für \(m=7\) ergibt (1) aus der Zählung
\[
 1+\frac{192}{7n}+\frac{39265}{98n^2}
 +\frac{5622195}{1372n^3}+\frac{621888615}{19208n^4}+O(n^{-5})
\]
als Korrekturfaktor zu \(K_7\,823543^n n^{-24}\). Der Prüfer berechnet
die zehn nichtkonstanten Koeffizienten bis einschließlich \(n^{-10}\) zuerst
aus (1) und (2). Setzt man sie in den zuvor gefundenen Operator ein, sind
alle zwölf rationalen Residuen der Stufen 0 bis 11 null. Ein um eins
veränderter Leitkoeffizient wird verworfen. Der führende Term eines noch
unbekannten Koeffizienten der Ordnung elf würde von der charakteristischen
Gleichung ebenfalls ausgelöscht. Für die formale Stufe elf genügt daher der
aus der Quelle ermittelte Vektor bis Stufe zehn. Dieser Vergleich prüft den
dominanten asymptotischen Zweig. Der erfolgreiche Test betrifft genau den [eingefrorenen Operator aus Regelsuche](https://github.com/carstenartur/Regelsuche/blob/8bd1267d57c2dc4b77a7a6eb138f902296e8fba9/docs/research/shifted-strip-width/seven-operator.tsv). Kleinere exponentielle Beiträge bleiben
für eine solche Entwicklung unsichtbar. Für Gleichheit an jeder Breite ist
ein Nachweis für die vollständige Zählfunktion erforderlich.

```sh
python3 -I verify_asymptotic_second.py
python3 -I symbolic_height.py --degree 5
python3 -I verify_strip_asymptotics.py
```

Die beiden symbolischen Prüfer benötigen SymPy. Der Prüfer für numerisch festgelegte Höhen (`verify_strip_asymptotics.py`) läuft mit der Python-Standardbibliothek. Alle drei Programme arbeiten offline. Für den zusätzlichen Operatorvergleich die oben verlinkte TSV lokal bereitstellen und `python3 -I verify_strip_asymptotics.py --seven-operator /pfad/zu/seven-operator.tsv` ausführen. Das Skript kontrolliert vor dem Einlesen SHA-256 und Lag-Reihenfolge.
