# Beide inneren Argumente zusammenführen

Die im [Einfachsummenbeweis](linear-source.md) verwendeten Größen sind hier \(m=n-1\), \(b_s=(-1)^s\binom{2m}{m-s}/\binom{2m}{m}\) für \(-m\le s\le m\), \(c_s=(2-\delta_{s0})b_s\) für \(s\ge0\), \(H(t)=\sum c_s/(t+s)\), \(R(t)=H(t)-H(-t)\) und \(X=H/R\). Schreibe \(u=2n+s,v=4n+s,w=2n-s\), \(y=s/n\) und \(S=(6n)!n^2/[720(n!)^6]\).

## Die Spiegelung der endlichen Halbsumme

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

## Austausch der beiden Cauchy-Indizes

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

## Zertifikat für das verbleibende bewegliche Argument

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

Die [äußere Teleskopierung](outer-sector.md) und dieses Zertifikat eliminieren zusammen alle mit dem Summationsindex beweglichen \(H\)-Faktoren aus dem inneren Operatorresiduum. Die anschließende vollständige Auswertung führt auch ihre Randterme zusammen.

```sh
python3 -I docs/research/shifted-strip-width/verify_fold.py
python3 -I docs/research/shifted-strip-width/verify_inner_sector.py
```

## Vollständige Auswertung der verbleibenden Ränder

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
