# Feste Momente und Randterme der vollständigen Quelle

Für \(n\ge100\) sei \(S=(6n)!n^2/[720(n!)^6]\),
\(m=n-1\), \(u=2n+s,v=4n+s,w=2n-s\). Der Ausgangspunkt ist die
[aus den 90 signierten Pfaffian-Verschachtelungen hergeleitete
15-Zeilen-Tabelle](linear-source.md). Zwei Anwendungen partieller
Summation, Spiegelung und Austausch der Cauchy-Indizes geben eine
Zerlegung in den äußeren beweglichen Term \(S_v\), den symmetrisierten
inneren Term \(S_u\) und einen festen Ausdruck \(S P\). Dabei ist \(P\)
ein Polynom in den neun formalen Variablen
\[
 H(2n),H(3n),H(4n),H(5n), R(n),R(2n),R(3n),R(4n),R(5n)
\]
mit Koeffizienten in \(\mathbb Q(n)\). In dieser Notiz ist \(H=H_m\)
und \(R=R_m\). Die Herleitung von \(S_v,S_u\) und die jeweiligen
Teleskopierer stehen in den beiden vorangehenden Beweisen.
[Äußerer Term](outer-sector.md) · [Innerer Term](inner-sector.md)

## Konstruktion des festen Ausdrucks

Schreibe \(C=180(1+y)^3/D(y)\), \(y=s/n\),
\(M_v=A(y)T(n-s)\), \(M_w=B(y)T(3n-s)\), mit \(A,B,D,T,J_+,J_-\)
aus den vorangehenden Herleitungen. Die folgenden fünf Beiträge bestimmen
\(P\). Bei einfachen Polen bezeichnet \(\operatorname{res}_p\) stets
das Residuum im Summationsindex \(s\).

1. Für jede Tabellenzeile \((a,0,c,0,P_i)\) erbringt die ursprüngliche
   \(c_s\)-Summe
   \[
      H(an)H(cn)\sum_{h\in I}\frac{nP_i(-h)H(hn)}
           {\prod_{j\in I\setminus\{h\}}(j-h)},\quad I=\{-3,-1,1,3,5\}.
   \]
   Dies ist die einfache Partialbruchzerlegung von \(P_i(y)/D(y)\).
2. Die anderen Ursprungsterme werden beim Übergang zu \(2b_s\)
   abgezogen. Sie ergeben den negativen Wert von
   \(CH(n)H(u)+A[H(u)H(v)+R(u)H(v)]+BH(u)H(w)\) bei \(s=0\).
3. Die drei Teleskopierränder sind
   \[
   S^{-1}\big[G_n(s)X(u)X(v)+G_{3n}(s)X(u)X(w)+G_n(s)X(v)\big]_{s=0}^{n}.
   \]
   Für \((h,z,A_h,M_h)=(n,v,A,M_v)\) bzw. \((3n,w,B,M_w)\) gilt
   \(G_h(s+1)/S=2b_s M_h(s)R(u)R(z)\). Am oberen Rand verwendet man
   diese Formel bei \(s=n-1\) und \(2b_{n-1}=(2n-1)R(n)\).
   Am unteren Rand ist \(G_h(0)/S=2[M_h(0)-A_h(0)]R(2n)R(z(0))\).
   Bei \(M_w(0)\) ist das Produkt bereits gekürzt. Die Quotienten der
   benachbarten \(R\)-Werte sind rational.
4. Die skalare Produktdifferenz liefert die \(2b_s\)-Summe der echten
   rationalen Funktion \(q=-M_vJ_+(u)J_+(v)-M_wJ_+(u)J_-(w)\).
   Als feste Momente ist sie genau
   \(q(0)+\sum_p (\operatorname{res}_p q)H(-p)\).
5. Mit \(t_0=2n\) sowie \(\psi,f,f^\#\) aus dem
   [Spiegelungs- und Austauschbeweis](inner-sector.md) geben die beiden
   Indexumformungen die Korrektur
   \[
   \begin{aligned}
     &(2\psi(0)+f(0)-f^\#(0))H(t_0)-\psi(-t_0)R(t_0)\\
     &\quad+\sum_p (\operatorname{res}_p\psi)R(-p)H(t_0+p)
       +\tfrac12\sum_p(\operatorname{res}_p f)H(-p)H(t_0+p).
   \end{aligned}
   \]
   Das Vorzeichen vor \(\psi(-t_0)R(t_0)\) berücksichtigt die halbe
   Gewichtung am Ursprung nach Auslöschung der beiden beweglichen
   skalaren Terme.

Das Symbolprogramm holt die 15 Zeilen aus derselben Java-Datei, die der
[signierte Polprüfer](verify_linear_poles.py) aus der Pfaffianquelle
über \(\mathbb Q(x,y,z)\) verifiziert. Es führt die fünf Schritte in
\(\mathbb Q(n)[H_2,\ldots,H_5,R_1,\ldots,R_5]\) durch. Für negative
Argumente nutzt es \(H(-t)=H(t)-R(t)\), für verschobene Argumente die
beiden Nachbarrelationen und für \(H(n)\) den rationalen Startwert.
Die Sammlung ergibt **12 Monome**. Ihre Zähler haben Grad höchstens
fünf und ihre Nenner Grad höchstens acht. Die Separierung setzt keine
algebraische Unabhängigkeit der tatsächlichen Momentenwerte voraus.

## Anwendung des Operators

Für jedes \(0\le j\le4\) werden die zwölf Koeffizienten bei \(n+j\)
eingesetzt. Das Verhältnis \(S(n+j)/S(n)\) ist rational. Die
Argument-/Breitenübergänge stellen \(H_{m+j}(k(n+j))\) affin in
\(H_m(kn)\) dar, während \(R_{m+j}(k(n+j))\) ein rationales Vielfaches
von \(R_m(kn)\) ist. Für den Randfall \(k=1\) gilt gesondert
\(R_{m+j}(n+j)/R_m(n)=(-1)^j(n)_j^2/(2n)_{2j}\).

Der zweite Teil des Prüfers rekonstruiert die äußere Teleskopierung
**direkt über \(\mathbb Q(n)\)**. Der Zähler des rationalen Integranden
aus der [äußeren Randrechnung](outer-sector.md#beide-ränder-und-der-vollständige-rest-dieses-quellterms)
wird nach Kürzung der bekannten Pochhammer-Faktoren an jeder der 63
möglichen Polstellen ausgewertet. Die Nenner der Residuen sind die
Produkte der übrigen Polabstände. Für \(Q(s)\) ist der lineare
Polynomkoeffizient \(-m[s^{35}]Z(s)\), da die anderen Summanden in
\(Q(s)\) bei \(s\to\infty\) gegen null gehen. Der Vorfaktor
\(F/[D(n)S]\) beträgt
\(320n(n-1)/[(6n-1)(n+1)_3^2D(n)]\).
Dies ergibt sämtliche Koeffizienten von \(LS_v/S\) in demselben Ring.

Die Summe \([L(SP)+LS_v]/S\) hat neun von null verschiedene
Koeffizienten. Ihre Zählergrade sind höchstens 83 und ihre Nennergrade
höchstens 41. Ihre Monome sind \(1,H_2,H_3,H_4,H_5,R_1,R_2,R_3,R_1H_3\).
Der getrennte innere Prüfer kann sie dadurch einzeln als rationale
Funktionen mit den Koeffizienten von \(LS_u/S\) vergleichen.

## Geltungsbereich und Replay

Die äußeren Polfamilien sind bereits bei \(n\ge17\) disjunkt. Die
Gosper-Pivots sind \(d-4n-37\) für \(0\le d\le35\). Für den
gemeinsamen Beweis gilt die konservative Schranke \(n\ge100\). Für jede
Partialbruchzerlegung der festen Quelle prüft das Programm den Leitfaktor
des Nenners und sämtliche Polabstände auf Nullstellen ab 100. Dasselbe
geschieht für jeden rationalen Skalar der festen Konstruktion. Ein
Polynom mit nichtverschwindendem konstanten Koeffizienten und durchgehend
gleichsignierten Koeffizienten nach der Substitution \(n=100+t\) hat
für \(t\ge0\) keine Nullstelle. Alle dort benutzten absoluten
Momentargumente sind \(kn+d\) mit \(1\le k\le5\), \(|d|\le2\) und
\(d\ge0\) bei \(k=1\). Beim anschließenden Breitentransport liegen für
\(2\le k\le5,0\le j\le4\) sämtliche Argumente strikt oberhalb der
ansteigenden Ordnung \(m+j\). Für \(k=1\) greift die gesonderte
Randformel. Diese Prüfungen gelten auch, wenn zwei Zähler zufällig
denselben Zahlenwert annehmen.

Die Wiedergabe benötigt Python mit SymPy und python-flint. Das Skript
erzeugt die neun Koeffizienten im Speicher aus den versionierten
Polynomen. Eine zusätzliche rationale Gegenrechnung setzt die feste
Quelle und beide beweglichen Summen bei Breite 5 und 17 wieder zusammen
und vergleicht sie mit allen 15 ursprünglichen Tabellenzeilen.

```sh
python -I docs/research/shifted-strip-width/verify_terminal_fixed.py
```
