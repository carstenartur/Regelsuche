# Minimale Rekurrenz für sechs Zeilen

Sei $a_n$ die sechste Zeile von [A181196](https://oeis.org/A181196) mit Anfangswerten
$1,1,32,5741$. Jede homogene lineare Breitenrekurrenz für diese Folge mit
Koeffizienten in $\mathbb Q(n)$ hat Ordnung mindestens **vier**. Das gilt auch
für Rekurrenzen, die erst ab einer beliebig großen Breite gelten sollen.
Unter den Rekurrenzen der Ordnung vier mit Polynomkoeffizienten ist **46**
der kleinste mögliche Maximalgrad. Grundlage ist der [Beweis des vollständigen
Operators](proof.md) für die Zählfolge. Die [vier Faktoren](factors.tsv) und
[die fünf Koeffizienten](operators.tsv) genügen für die folgende Untergrenze.

## Vier unabhängige Folgen

Schreibe $E f(n)=f(n+1)$, $b_0=a$ und $b_i=(E-q_i)b_{i-1}$ für
$i=1,2,3$. Die Faktorisierung ergibt $E b_3=q_4 b_3$. Aus den vier
Anfangswerten folgt $b_3(1)=841011016/4297$. Jeder Nenner und der Zähler
von $q_4$ haben nach der Ersetzung $n=1+t$ nur positive Koeffizienten.
Damit ist $b_3$ an jeder positiven Breite von null verschieden. Wir
betrachten Folgen bis auf Übereinstimmung an allen hinreichend großen Indizes,
sodass Multiplikation mit rationalen Funktionen wohldefiniert ist.

Die folgende Tabelle nennt drei rationale Differenzgleichungen, die keine
Lösung $r\in\mathbb Q(n)$ haben. Der Nachweis steht im nächsten Abschnitt.

| Gleichung | Grad des Universalnenners | Zeilenzahl der quadratischen Matrix | Determinante modulo $10^9+7$ |
|---|---:|---:|---:|
| $q_4 E r-q_3 r=1$ | 45 | 47 | 421973555 |
| $q_3 E r-q_2 r=1$ | 24 | 26 | 323658825 |
| $q_3 E r-q_1 r=-E s$ | 24 | 26 | 188483961 |

1. Aus $b_2=r b_3$ folgte nach Verschieben die erste Gleichung. Somit sind $b_2,b_3$ unabhängig.
2. Aus $b_1=r b_2+t b_3$ folgte durch Vergleich der Koeffizienten von $b_2$ nach Verschieben die zweite Gleichung. Damit sind $b_1,b_2,b_3$ unabhängig.
3. Aus $b_0=u b_1+r b_2+t b_3$ folgte nach Verschieben zunächst $q_2 E u-q_1 u=1$. Deren einzige rationale Lösung ist

$$
s(n)=\frac{5(n+1)(3n+1)(3n+2)(5n+1)(5n+2)(5n+3)(5n+4)(8n-3)}
{16(2n+1)(6n-1)(6n+1)(9584n^5+12658n^4+268n^3-5491n^2-2349n-270)}.
$$

Einsetzen zeigt die Identität. Die Differenz zweier Lösungen wäre eine
homogene Lösung $v$. Für eine rationale Funktion $v\ne0$ ist $E v/v\to1$.
Dagegen ist $q_1/q_2\to(46656/3125)/64\ne1$. Der Vergleich des
Koeffizienten von $b_2$ im dritten Schritt erzwänge jetzt die letzte
Gleichung der Tabelle mit $u=s$. Dies beweist die Unabhängigkeit
aller vier Folgen. Jede $b_i$ ist gleich $E^i a$ plus einer rationalen
Linearkombination niedrigerer Verschiebungen. Der Basiswechsel ist dreieckig
mit Einsen auf der Diagonalen. Daher sind $a,Ea,E^2a,E^3a$ unabhängig.

Normiert man den Führungskoeffizienten eines Operators der Ordnung vier auf
eins, so ist der Operator eindeutig. Die Differenz zweier verschiedener
normierter Operatoren wäre ein Annullator kleinerer Ordnung. Der gemeinsame
Polynom-ggT der fünf gespeicherten Koeffizienten ist eins. Jedes
polynomiale Koeffiziententupel der Ordnung vier ist folglich ein polynomiales
Vielfaches dieses Tupels. Alle fünf primitiven Polynome haben Grad 46.
Die Gradaussage bezieht sich auf die minimale Ordnung.

## Warum die drei endlichen Matrizen beliebige Nenner ausschließen

Für jede Tabellenzeile führt Nennerbeseitigung auf $A(n)r(n+1)+B(n)r(n)=C(n)$
mit $A,B,C\in\mathbb Q[n]$. Ihr gemeinsamer ggT wird gekürzt.
Betrachte den Verschiebungsorbit eines monischen irreduziblen Polynoms
$f$ über $\mathbb Q$. Sei $e_j$ die Polordnung von $r$ am Faktor
$f(n+j)$, jeweils null bei regulärem $r$. Setze
$\alpha_j=v_{f(n+j)}(A)$ und $\beta_j=v_{f(n+j)}(B)$.
Wenn $e_j>\beta_j$, hat $B r$ einen Pol, den $A E r$ in derselben
Ordnung aufheben muss, da $C$ polynomial ist. Entsprechend verfährt man
vom anderen Summanden aus. Damit gelten in jedem Fall
$e_j\le e_{j-1}+\beta_j$ und $e_{j-1}\le e_j+\alpha_j$.
Rationale Funktionen besitzen nur endlich viele Pole. Induktion von links und
rechts liefert

$$
e_j\le\min\left(\sum_{k\le j}\beta_k,\ \sum_{k>j}\alpha_k\right).
$$

Das Produkt der entsprechenden Faktoren mit diesen Obergrenzen als Exponenten
ergibt einen Universalnenner $D$. Für die Normalisierung des Orbits
subtrahiert der Prüfer beim Argument eines monischen Faktors vom Grad $m$
den ganzzahligen Anteil (Bodenfunktion) seines zweithöchsten Koeffizienten
geteilt durch $m$. Eine Verschiebung um $h$ ändert diesen Koeffizienten
um $mh$. Damit werden alle ganzzahligen Verschiebungen desselben Faktors
erkannt. Der Universalnenner wird durch Beseitigung seiner rationalen
Koeffizientennenner ganzzahlig skaliert.

Es bleibt $r=P/D$ mit $P\in\mathbb Q[n]$. Die Grenzwerte von
$q_1,q_2,q_3,q_4$ sind $46656/3125,64,-1728,46656$. Alle rechten Seiten
der Tabelle sind im Unendlichen beschränkt. Hätte $r$ positiven Grad
im Unendlichen, hätte wegen der verschiedenen Grenzwerte auch die linke
Seite diesen positiven Grad. Somit genügt $\deg P\le d=\deg D$.

Nach Multiplikation mit $D(n)D(n+1)$ ist die Gleichung polynomial.
Der Prüfer setzt $P(n)=\sum_{j=0}^d x_jn^j$ und wertet die Identität
bei $n=10,\ldots,10+d+1$ aus. Das ergibt $d+2$ Zeilen für $d+1$
Unbekannte. Fügt man die rechte Seite als letzte Spalte an, erhält man
die quadratische Matrix der Tabelle. Eine rationale Lösung hätte ihre
Spalten linear abhängig gemacht. Die angegebenen Determinanten sind nach
Reduktion modulo der Primzahl ungleich null, also auch über $\mathbb Q$.
Dieses Argument verlangt keinerlei Grundannahme über Nenner der gesuchten
Koeffizienten $x_j$.

## Reproduktion

Mit Python 3 und SymPy berechnet der Prüfer die Nennergrenzen und drei
Determinanten aus den gespeicherten Faktoren. Er prüft die spezielle Lösung
$s$, die Anfangswerte, die Grad- und ggT-Aussagen sowie das vollständige
nichtkommutative Faktorprodukt gegen die Operatortabelle.

~~~sh
python3 -I docs/research/shifted-strip-width/verify_minimal_order.py
~~~
