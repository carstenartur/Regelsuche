# Beweis der Breitenrekurrenz für sechs Zeilen

Für die in [operators.tsv](operators.tsv) angegebenen fünf Polynome gilt die Rekurrenz der Ordnung vier für jeden positiven Startindex. Grundlage ist die Pfaffian-Zählformel für Breiten ab zwei. Der Anfangswert bei Breite eins folgt der Konvention von A181196. Der [ausführbare Beweis](verify_width_recurrence.py) leitet die benötigten Identitäten aus den signierten Anordnungen und den 235 Operatorkoeffizienten her. Die [Herleitung der einfachen Summe](linear-source.md) enthält die Definitionen der verwendeten Momente.

## Äußerer Summand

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
\(2n\pm s\) folgt die Rechnung im Abschnitt zur inneren Summe.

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

### Beide Ränder und der vollständige Rest dieses Quellterms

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

## Feste Quellterme und Randwerte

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
[Äußerer Term](proof.md#äußerer-summand) · [Innerer Term](proof.md#innerer-summand-und-schluss-des-beweises)

### Konstruktion des festen Ausdrucks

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
   [Spiegelungs- und Austauschbeweis](proof.md#innerer-summand-und-schluss-des-beweises) geben die beiden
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

### Anwendung des Operators

Für jedes \(0\le j\le4\) werden die zwölf Koeffizienten bei \(n+j\)
eingesetzt. Das Verhältnis \(S(n+j)/S(n)\) ist rational. Die
Argument-/Breitenübergänge stellen \(H_{m+j}(k(n+j))\) affin in
\(H_m(kn)\) dar, während \(R_{m+j}(k(n+j))\) ein rationales Vielfaches
von \(R_m(kn)\) ist. Für den Randfall \(k=1\) gilt gesondert
\(R_{m+j}(n+j)/R_m(n)=(-1)^j(n)_j^2/(2n)_{2j}\).

Der zweite Teil des Prüfers rekonstruiert die äußere Teleskopierung
**direkt über \(\mathbb Q(n)\)**. Der Zähler des rationalen Integranden
aus der [äußeren Randrechnung](proof.md#äußerer-summand)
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

### Geltungsbereich und Replay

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

## Innerer Summand und Schluss des Beweises

Die im [Einfachsummenbeweis](linear-source.md) verwendeten Größen sind hier \(m=n-1\), \(b_s=(-1)^s\binom{2m}{m-s}/\binom{2m}{m}\) für \(-m\le s\le m\), \(c_s=(2-\delta_{s0})b_s\) für \(s\ge0\), \(H(t)=\sum c_s/(t+s)\), \(R(t)=H(t)-H(-t)\) und \(X=H/R\). Schreibe \(u=2n+s,v=4n+s,w=2n-s\), \(y=s/n\) und \(S=(6n)!n^2/[720(n!)^6]\).

### Die Spiegelung der endlichen Halbsumme

Nach der partiellen Summation der beiden Produkte erhält man für die Koeffizienten von \(H(u)\) und \(H(w)\), bis auf \(S\cdot2b_s\) und die gesonderten Ursprungsbeiträge,

\[
 a_u=\frac{180(y+1)^3}{D(y)n(2n-1)}
       -A(y)T(n-s)J_+(v)-B(y)T(3n-s)J_-(w),\qquad
 a_w=-B(y)T(3n-s)J_+(u).
\]

Dabei sind \(A,B,D\) die rationalen Funktionen des Einfachsummenbeweises und

\[
 T(k)=\frac{k(6n+1-2k)}{2(6n-1)(3n-k)},\quad
 J_+(t)=\frac{n-1}{t(t+1)(t-n+1)},\quad
 J_-(t)=-\frac{n-1}{(t-1)t(t+n-1)}.
\]

Der Quotient \(T(h-s)=G_h(s+1)/g_h(s)\) und die Identitäten \(J_\pm(t)=R(t)[X(t\pm1)-X(t)]\) liefern diese Formeln durch Ausmultiplizieren der inneren Produktdifferenzen. Der direkte lineare Quellterm \(180(y+1)^3H(n)H(u)/D(y)\) verwendet am Ursprung \(c_0=1\). Beim Übergang zu \(2b_0=2\) wird sein Wert dort einmal abgezogen.

Setze \(t_0=2n\), \(P=\{-n,n,n+1,2n,2n+1,3n\}\) und
\[
 \psi(s)=a_w(n,-s)=
 \frac{160n^3(n-1)(2s-1)}{(6n-1)\prod_{p\in P}(s-p)}.
\]
Ihre sechs einfachen Pole liegen für \(n\ge2\) außerhalb des Trägers. Für jedes \(0\le t<n\) sind sie außerdem verschieden von \(-t_0-t\). Mit \(r_p=\operatorname{res}_{s=p}\psi(s)\) ergibt sich
\[
\begin{split}
 \sum_{s=0}^m2b_s\psi(-s)H(t_0-s)
 ={}&-\sum_{s=0}^m2b_s\psi(s)H(t_0+s)+2\psi(0)H(t_0)\\
 &+\sum_{t=0}^m c_t\psi(-t_0-t)R(t_0+t)
 +\sum_{p\in P}r_p R(-p)H(t_0+p).
\end{split}
\]
Zum Beweis erweitert man die negative Halbsumme auf beide Seiten des Ursprungs und zieht die positive Halbsumme ab. Die gemeinsame Nullstelle des Indexbereichs wird einmal zurückaddiert. In der bilateralen Summe expandiert man \(H\) und zerlegt \(\psi(s)/(s+t_0+t)\) in einfache Partialbrüche. Dann gilt \(\sum_{s=-m}^m b_s/(s+v)=R(v)/2\) durch die bilaterale Binomialidentität.

Die neue Summe mit \(R(t_0+t)\) hebt sich bis auf den Ursprung auf. Im linearen Quellterm \(g_n(s)X(v)\) erzeugt partielle Summation den Skalar \(-G_n(s+1)\Delta X(v)\). Seine rationale Funktion ist das Negative der obigen, denn exakt gilt \(\psi(-t_0-s)=A(y)T(n-s)J_+(v)\). Aus dem Unterschied zwischen \(c_s\) und \(2b_s\) bleibt \(-S\psi(-t_0)R(t_0)\).

### Austausch der beiden Cauchy-Indizes

Im verbliebenen Term sei \(f(s)=a_u(n,s)-\psi(s)\). Mit \(f^\#(s)=[f(s)+f(-t_0-s)]/2\) gilt
\[
\sum_{s=0}^m c_s f(s)H(t_0+s)=
\sum_{s=0}^m c_s f^\#(s)H(t_0+s)
+\frac12\sum_{p}\operatorname{res}_{s=p}f(s) H(-p)H(t_0+p).
\]
Für \(n\ge3\) besitzt das echte rationale \(f\) nur einfache Pole. Diese sind außer Reichweite der ausgewerteten Argumente, wie seine im Prüfskript vollständig faktorisierten Nenner zeigen. Bei \(n=2\) können Pole zusammenfallen. Die Originalzählung prüft diese Breite direkt. Für den Beweis werden die beiden ursprünglichen nichtnegativen Summationsindizes \(s,t\) mit identischen Gewichten vertauscht. Die Differenz eines einfachen Polterms und seiner Spiegelung liefert
\[
\frac{1/(t-p)-1/(-t_0-s-p)}{t_0+s+t}
=\frac1{(t-p)(t_0+s+p)} .
\]
Beide Summen separieren. Zurück bei \(2b_s\)-Gewichten ist zusätzlich der feste Ursprung \([f(0)-f^\#(0)]H(t_0)\) zu berücksichtigen. Nach beiden Substitutionen existiert in diesem Teil nur noch das eine bewegliche Argument \(2n+s\).

### Zertifikat für das verbleibende bewegliche Argument

Nach Herausziehen von \(X_m(2n+s)\) lautet der vollständige innere Koeffizient, einschließlich \(S\cdot2b_s\),
\[
 U(n,s)=K(n)\frac{(-1)^s \Phi(n,s)}
 {(n-1-s)!(3n+s-1)!},\qquad
 K(n)=\frac{(-1)^{n-1}(6n)!}{180n^2(n!)^2},\quad
 \Phi(n,s)=(n+s) f^\#(s).
\]
Dies folgt, indem \(R_m(2n+s)\) und die Gewichte als Fakultäten eingesetzt werden. Für den zuvor rekonstruierten Operator \(L=\sum_{j=0}^4p_j(n)E^j\) gilt **über den rationalen Funktionen** die Teleskopidentität
\[
 \sum_{j=0}^4 p_j(n) U(n+j,s)=C(n,s+1)-C(n,s).
\]
Die Breitenverschiebung von \(X\) hat homogenen Koeffizienten eins. Daher beseitigt eine letzte partielle Summation den inneren beweglichen Transformierten des vollständigen Operatorresiduums. Die Breitenverschiebungen von \(X\) und die Differenzen von \(X\) erzeugen explizite hypergeometrische Terme. Beim Summieren auf dem gemeinsamen inneren Bereich \(0\le s<n\) sind der Teleskopierrand und die höchstens vier Zusatzindizes \(n\le s<n+j\) der verschobenen Quellsummen mitzunehmen. Sie enthalten nur feste Argumente, etwa \(3n+k\).

Für die ausdrückliche Konstruktion von \(C\) sei \(J=4\). Der Nenner von \(\Phi\) besteht aus \((2n-1)(6n-1)\) und 14 verschiedenen affinen Faktoren in \(s\). Der Zähler hat Gesamtgrad 15 und Grad 13 in \(s\). Für jeden auftretenden Koeffizienten \(a\) nehme sämtliche aufeinander folgenden Verschiebungen \(l_a\le k\le h_a\) auf, die den Nennern \(s+an+k\) bei \(n+j\) entsprechen.

| \(a\) | \(-3\) | \(-2\) | \(-1\) | \(3\) | \(4\) | \(5\) |
|---|---:|---:|---:|---:|---:|---:|
| \(l_a\) | −12 | −9 | −5 | 0 | −1 | −1 |
| \(h_a\) | 1 | 1 | 0 | 13 | 17 | 20 |

Der gemeinsame Faktor \(W\) ist \(K(n)(-1)^s\) dividiert durch \((n+J-1-s)!(3n+3J+s-1)!\prod_a\prod_{k=l_a}^{h_a}(s+an+k)\). Setze
\[
 A_0(s)=(s-n-J+1)\prod_a(s+an+l_a),\qquad
 B_0(s)=(s+3n+3J-1)\prod_a(s+an+h_a).
\]
Dann gilt \(W(s+1)/W(s)=A_0(s)/B_0(s+1)\). Mit \(D_0=\prod_{k=0}^{J}(n+k)^4(2n+2k-1)(6n+6k-1)\) ist \(P_0=(D_0/W)\sum_jp_j(n)U(n+j,s)\) ein Polynom. Der Prüfer löst \(P_0=A_0(s)Z(s+1)-B_0(s)Z(s)\) durch absteigende Elimination. Das Zertifikat ist \(C=W B_0 Z/D_0\). Für \(0\le s\le n\) ist es regulär. Der mögliche Pol bei \(s=n\) wird durch den Faktor \(s-n\) von \(B_0\) entfernt. Die Rekurrenz für den Zähler verwendet als Pivot bei \(s^d\) den von null verschiedenen Ausdruck \(d-4n-94\), mit \(0\le d\le95\) und \(n\ge2\).

Anfangs besitzt \(P_0\) Gesamtgrad höchstens 177 und Grad höchstens 101 in \(s\). Die 86 Faktoren der Intervalltabelle liefern nach Abzug der 14 vorhandenen Faktoren und Addition von bis zu \(4J-4j\) Fakultätsfaktoren die Schranke \(15+72+16-4j\). Der skalare Nennerausgleich liefert weitere \(28+4j\), der Operator 46. Jedes Bild \(I_d=A_0(s)(s+1)^d-B_0(s)s^d\) hat Gesamtgrad höchstens \(d+7\) und Grad \(d+6\) in \(s\). Beim bruchfreien Update \(Q\gets\operatorname{lc}_s(I_d)Q-\operatorname{lc}_s(Q)I_d\) wächst der Gesamtgrad deshalb höchstens um eins. Nach den 96 Schritten haben alle sechs verbleibenden Koeffizienten Grad höchstens 273 in \(n\). Der Prüfer stellt ihr exaktes Verschwinden an allen 274 Breiten von 100 bis 373 fest. Damit verschwinden diese sechs Polynome identisch.

Die [äußere Teleskopierung](proof.md#äußerer-summand) und dieses Zertifikat eliminieren zusammen alle mit dem Summationsindex beweglichen \(H\)-Faktoren aus dem inneren Operatorresiduum. Die anschließende vollständige Auswertung führt auch ihre Randterme zusammen.

```sh
python3 -I docs/research/shifted-strip-width/verify_fold.py
python3 -I docs/research/shifted-strip-width/verify_inner_sector.py
```

### Vollständige Auswertung der verbleibenden Ränder

Für die Sechs-Zeilen-Folge aus der Pfaffian-Formel in Proposition 6.4 gilt für jede ganze Breite \(n\ge2\)
\[
 \sum_{j=0}^4p_j(n)a_{6,n+j}=0,
\]
mit den fünf primitiven Polynomen aus [operators.tsv](operators.tsv). Mit der OEIS-Konvention \(a_{6,1}=1\) gilt die Rekurrenz auch am Index eins. Der Wert bei Breite eins gehört zur Fortsetzung der Folge. Das zugrunde liegende Manuskript formuliert sein Zählresultat für beide Dimensionen ab zwei.

Die Aussage folgt aus einer Identität in \(\mathbb Q(n)\). Der [vollständige Prüfer](verify_width_recurrence.py) konstruiert die drei Bestandteile des durch \(L\) verschobenen Pfaffian-Ausdrucks. Zuerst sammelt er die bereits vor Anwendung von \(L\) festen Momente und die Endwerte der ersten partiellen Summation. Hinzu kommen die vollständigen Resultate für \(X_m(4n+s)\) und \(X_m(2n+s)\) einschließlich ihrer Randbeiträge. Alle drei Rechnungen verwenden den gemeinsamen Normierungsfaktor \(S(n)\).

Für den inneren Teil wird für \(0\le s<n\) die Differenz
\[
 d_j=R_m(t)\bigl[X_{m+j}(t+2j)-X_m(t)\bigr],\qquad t=2n+s,
\]
durch vier Breitenübergänge und je zwei Argumentübergänge rational dargestellt. Der obere Summationsrand hängt von \(j\) ab. Die zusätzlichen \(j\) Summanden werden einzeln weitergeführt. Für den gemeinsamen Bereich setze \(P_j=D_0p_j(n)U(n+j,s)/W\). Die letzte partielle Summation ergibt exakt
\[
\begin{split}
 &C(n,n)X_m(3n)-C(n,0)X_m(2n)\\
 &\quad +\sum_{s=0}^{n-1}\frac{W}{D_0 R_m(t)}
 \left[\sum_jP_j d_j-A_0(s)Z(s+1) J_+(t)\right].
\end{split}
\]
Dabei gilt
\[
 \frac{W}{S\,2b_s R_m(t)}
 =\frac{1}{(n+s)(n-s)_J(3n+s)_{3J}
       \prod_a\prod_{i=l_a}^{h_a}(s+an+i)}.
\]
Hier bezeichnet \((x)_k\) die steigende Faktorielle. Der Prüfer eliminiert die 96 Leitkoeffizienten unmittelbar über dem Polynomring \(\mathbb Z[n]\). Nach dem Kürzen benötigt das Zertifikat \(Z\) einen gemeinsamen Nenner vom Grad drei. Der gesamte rationale Summand bei \(S\cdot2b_s\) hat vor dem Kürzen Zählergrad 112 und Nennergrad 116 in \(s\). Durch exakte Polynomdivision bleiben 80 einfache affine Pole. Der polynomiale Anteil verschwindet. Ein einzelner Pol liefert
\[
   \sum_{s=0}^{n-1}\frac{2b_s}{s+a}=H_m(a)+1/a.
\]
Diese zusätzliche Konstante berücksichtigt die doppelte Gewichtung von \(s=0\). Bei den Zusatzindizes \(s=n+d,0\le d<j\) verwendet der Prüfer
\[
   2b_{m+j,n+d}=R_m(n)\frac{(-1)^{d+1}(n)_j^2}
              {(j-1-d)!(2n)_{j+d}} .
\]
Am ersten nicht gemeinsamen Index \(s=n\) wird der Faktor \(s-n\) im oberen Zertifikatsrand **vor** der Spezialisierung gekürzt.

Die Argument- und Breitenübergänge stellen die verbleibenden Werte über \(H_k=H_{n-1}(kn)\) und \(R_k=R_{n-1}(kn)\) dar. Der Prüfer behandelt diese Werte als formale Variablen. Die Summe der festen und äußeren Terme ist genau das Negative des inneren Terms. Für jeden der neun auftretenden Koeffizienten prüft er diese Gleichheit durch rationale Polynomarithmetik. Die Tabelle nennt die Grade der gekürzten Komponenten vor ihrer Auslöschung.

| Formales Monom | Zählergrad | Nennergrad |
|---|---:|---:|
| \(1\) | 83 | 41 |
| \(H_2\) | 65 | 22 |
| \(H_3\) | 58 | 14 |
| \(H_4\) | 68 | 24 |
| \(H_5\) | 52 | 9 |
| \(R_1\) | 70 | 26 |
| \(R_2\) | 58 | 15 |
| \(R_3\) | 58 | 15 |
| \(R_1 H_3\) | 61 | 15 |

Für \(n\ge100\) sind alle verwendeten affinen Polstellen mit verschiedenen Steigungen getrennt. Die Verschiebungen in den Poltabellen liegen zwischen −12 und 20. Die regulären Momentenargumente liegen außerhalb von \([-m,0]\). Bei \(k=1\) beginnt der Breitenwechsel am expliziten Wert \(H_{n-1+j}(n+j)\). Die Fakultätsquotienten haben positive Argumente beziehungsweise nichtnegative ganzzahlige Fakultätsindizes. Nach der Kürzung von \(s-n\) im oberen inneren Rand sowie den im äußeren Zertifikat bewiesenen Randübergängen sind auch die Ränder regulär. Der innere Gosper-Pivot ist \(d-4n-94\) für \(0\le d\le95\), der äußere Pivot ist \(d-4n-37\) für \(0\le d\le35\). Damit gilt die Funktionenkörperidentität an allen diesen ganzen Breiten. Die restlichen Rekurrenzfenster mit Startindizes 1 bis 99 prüft derselbe Lauf vollständig in \(\mathbb Q\), direkt aus der Zählformel für die Breiten 2 bis 103 und dem konventionellen Anfangswert eins.

Der vollständige symbolische Beweis wurde unter Python 3.12.16 mit SymPy 1.14.0 und python-flint 0.9.0 ausgeführt. Das Skript erzeugt alle rationalen Koeffizienten aus dem Operator und der signierten Quellform. Eine mitgelieferte Tabelle der neun Endergebnisse ist dafür entbehrlich.

```sh
python3 -I docs/research/shifted-strip-width/verify_width_recurrence.py
```
