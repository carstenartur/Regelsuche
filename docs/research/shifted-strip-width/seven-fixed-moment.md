# Der Koeffizient des festen Moments bei 2n

Die [Pfaffian-Einsumme](seven-pfaffian-source.md) enthält den Beitrag
\(S_7(n)\sum_s c_s C_2(s/n)H_m(2n)H_m(2n+s)\). Nach Addition zweier
aufeinanderfolgender Breiten lässt sich das Produkt aus einem festen und
einem beweglichen Moment im Inneren der Summe eliminieren. Die folgenden
Formeln gelten für jedes ganze \(n\ge2\).

Mit \(m=n-1\) und \(S_7(n)=(7n)!n^2/[7!(n!)^7]\) setze
\[
 R_m(t)=H_m(t)-H_m(-t)
 =2(-1)^m(m!)^2\frac{(t-n)!}{(t+n-1)!},\qquad X_m(t)=H_m(t)/R_m(t)
 \quad (t\ge n).
\]
Die Formel für \(R_m\) folgt aus der bilateralen Binomialpartialbruchzerlegung.
Die beiden Nachbarrelationen für H aus der
[Momentenrechnung](linear-source.md#herleitung-der-momentenrelationen) ergeben
\[
 X_m(t+1)-X_m(t)=\frac{m}{t(t+1)(t-m)R_m(t)},\qquad
 X_{m+1}(t)-X_m(t)=-\frac1{(m+1)(2m+1)R_m(t)}\quad(t\ge m+2).
\]
Breiten- und Argumentverschiebung ändern X also um einen expliziten Summanden
ohne X. Bei den hier benötigten Argumenten \(2n+s\ge2n\) sind die Quotienten
regulär. Im Produkt der beiden um eine Breite verschobenen Momente hat
\(X_m(2n)X_m(2n+s)\) denselben Faktor eins wie im unverschobenen Produkt.

Schreibt man die beiden ursprünglichen H-Faktoren als RX, so liefert das
Kürzen der Fakultäten bei \(0\le s<n\) den folgenden Koeffizienten von
\(X_m(2n)X_m(2n+s)\):
\[
 F(n,s)=K(n)\frac{(-1)^s(s+n)s(s+2n)}{(s-4n)(s+6n)(n-s)!(3n+s)!},
 \qquad K(n)=\frac{-8(7n)!}{3n^2(3n-1)!}.
\]
Dabei ist \(C_2(y)=1680 y(y+2)/[(y-4)(y-1)(y+3)(y+6)]\). Bei \(s=0\)
verschwindet \(C_2\), weshalb die halbe Gewichtung des Ursprungs keinen
Zusatzterm erzeugt. Am oberen Rand liefert die Breite \(n+1\) einen separaten
Summanden bei \(s=n\).

## Exakte Antidifferenz

Auf dem gemeinsamen Bereich besitzt \(F(n,s)+F(n+1,s)\) eine diskrete
Stammfunktion. Setze
\[
 L=\prod_{i=0}^4(s-4n-i)\prod_{i=0}^6(s+6n+i),\qquad
 W=\frac{(-1)^s}{(n+1-s)!(3n+3+s)!\,L},\qquad
 D=(n+1)^2(3n)(3n+1)(3n+2).
\]
Das Polynom \(P=D[F(n,s)+F(n+1,s)]/[K(n)W]\) ist explizit die Summe
\[
\begin{aligned}
 P={}&D(s+n)s(s+2n)(n+1-s)(3n+s+1)_3
           \frac L{(s-4n)(s+6n)}\\
   &+ n^2(7n+1)_7(s+n+1)s(s+2n+2)
           \frac L{(s-4n-4)(s+6n+6)} ,
\end{aligned}
\]
mit steigender Fakultät. Da \(W(s+1)/W(s)=A(s)/B(s+1)\), mit
\[
 A=(s-n-1)(s-4n-4)(s+6n),\qquad B=(s+3n+3)(s-4n)(s+6n+6),
\]
genügt ein Polynom \(Z\in\mathbb Q(n)[s]\) mit
\(P=A(s)Z(s+1)-B(s)Z(s)\). Für \(s^d\) besitzt das Bild auf der rechten
Seite Grad \(d+2\) mit Leitkoeffizient \(d-4n-14\). Bei
\(d=0,\ldots,15\) und \(n\ge2\) ist er ungleich null. Weil \(\deg_s P=17\),
bestimmt absteigende Koeffizientenelimination Z eindeutig.

Nach 16 bruchfreien Eliminationsschritten bleiben zwei Koeffizienten.
In n hat P Grad höchstens 21. Jedes Bild hat n-Grad höchstens drei.
Die Ersetzung
\(Q\gets\operatorname{lc}_s(I_d)Q-\operatorname{lc}_s(Q)I_d\)
mit \(I_d=A(s)(s+1)^d-B(s)s^d\) erhöht den Grad in n um höchstens drei.
Beide verbleibenden Koeffizienten haben also Grad höchstens 69.
Der [ausführbare Prüfer](verify_seven_fixed_moment.py) rechnet sie in
den 70 Breiten von 20 bis 89 aus. Beide sind überall exakt null und damit
identisch null. Der Prüfer stellt außerdem sicher, dass eine Änderung des
konstanten Terms um eins erkannt wird.

Somit gilt für \(G=K(n)WBZ/D\) im gemeinsamen Bereich
\(F(n,s)+F(n+1,s)=G(n,s+1)-G(n,s)\). Partielle Summation über
\(s=0,\ldots,n-1\) liefert für das Produkt mit \(X_m(2n+s)\) die Randwerte
\(G(n,n)X_m(3n)-G(n,0)X_m(2n)\) und im Inneren nur
\(-G(n,s+1)[X_m(2n+s+1)-X_m(2n+s)]\). Nach Multiplikation mit dem festen
\(X_m(2n)\) bleibt dort kein beweglicher X-Faktor. Das gilt für den
beschriebenen Produktkoeffizienten. Einfach bewegliche Beiträge aus den
beiden ursprünglichen Breitenverschiebungen und die übrigen Quellterme
müssen bei einer Gesamtidentität zusätzlich bilanziert werden.

```sh
python3 -I docs/research/shifted-strip-width/verify_seven_fixed_moment.py
```

## Geschlossener Beitrag des gesamten C2-Terms

Der [zweite Prüfer](seven_source_constants.py) transportiert den vollständigen
C2-Term beider Breiten in die Basis bei Breite n. Er liefert ein Polynom
in den festen Momenten und einen bekannten einfach beweglichen Beitrag.
Dieser Abschnitt beschreibt die Komponenten, die für die Zusammenführung
mit den anderen Teleskopzertifikaten benötigt werden.

Setze \(t=2n,\ u=2n+s\). Die Nachbarrelationen definieren
\(H_{m+1}(v+2)=\rho(v)H_m(v)+\eta(v)\), mit
\(\rho(v)=-n^2(v-n+1)/(v+n)_3\).
Der Prüfer konstruiert \(\eta(v)\) durch eine Breitenverschiebung und zwei
Argumentverschiebungen. Nach Normierung durch \(S_7(n)\) und Ausklammern
des Gewichts \(2b_s\), mit \(b_s=(-1)^s\binom{2m}{m-s}/\binom{2m}{m}\), sei
\[
 A_1=\frac{(7n+1)_7 C_2(s/(n+1))}{(n+1)^5(n^2-s^2)}.
\]
Schreibe \(g(s)=G(n,s)/[S_7(n)2b_sR_m(t)R_m(u)]\) und
\(g^+(s)=G(n,s+1)/[S_7(n)2b_sR_m(t)R_m(u)]\).
Beide sind rational in n und s. Der exakte symbolische Rechenweg für Z,
g und \(g^+\) steht in `c2_data()`.

Nach der partiellen Summation beträgt der verbleibende einfach bewegliche
Term \(2b_s q_u H_m(u)\), mit \(q_u=A_1\eta(t)\rho(u)\). Die übrigen
inneren Terme lauten \(2b_s[q_f H_m(t)+q_0]\), wobei
\[
 q_f=A_1\rho(t)\eta(u)-g^+(s)\frac{m}{u(u+1)(u-m)},\qquad
 q_0=A_1\eta(t)\eta(u).
\]
Im rationalen Funktionenkörper hat \(q_f\) genau 21 und \(q_0\) genau elf
einfache affine Pole in s, jeweils ohne Polynomanteil. Für jede dieser beiden
Funktionen gilt daher
\[
 \sum_{s=0}^m 2b_s q(s)=q(0)+\sum_p \operatorname{res}_{s=p}q(s)\;H_m(-p).
\]
Der Prüfer rekonstruiert sämtliche Residuen. Die beiden Ränder der partiellen
Summation tragen nach Normierung bei
\[
 -2g(0)H_m(t)^2
 +\frac{(2n-1)(4n-1)}{2n}\,R_m(n)g^+(n-1)H_m(t)H_m(3n).
\]
Der zusätzliche Stützpunkt \(s=n\) der verschobenen Breite verwendet
\(2b'_{n}=-nR_m(n)/2\) und die beiden verschobenen Momente an \(2n+2\)
und \(3n+2\). Nach Addition aller drei Randbeiträge und der beiden
Polsummen ergeben sich 15 feste Monome. Als unabhängige Endpunktkontrolle
prüft das Programm die zwei ursprünglichen C2-Summen bei n=13,24,31 mit
exakten Brüchen gegen die gesamte reduzierte Darstellung.

Für den Vergleich mit der Quelle aus sechs Zeilen transportiert das
Programm zusätzlich die 24 statischen Tabellenzeilen der Siebener-Quelle
und die statischen Tabellenzeilen der Sechser-Quelle an jeder in der
Brücke vorkommenden Breite. Die Funktion `coefficients()` liefert die
Summe dieser statischen Beiträge und des geschlossenen C2-Teils im Ring
\(\mathbb Q(n)[H_2,\ldots,H_6,R_1,\ldots,R_6]\). Alle Gewichte beziehen
sich auf die durch \(S_7(n)\) geteilte Relation in
[seven-from-six.tsv](seven-from-six.tsv).
