# Rationale Unterscheidbarkeit der Diagonalfaktoren in allen Höhen

Für eine Partition $\lambda$ der Höhe $m$ in ungerade Teile sei $b_k$ die
Vielfachheit des Teils $k$. Beim Breitenübergang der Pfadprodukte lautet der
Diagonalfaktor

$$
r_\lambda(q)=\prod_k \left[(-1)^{(k-1)/2}
\frac{(q+1)^k}{\prod_{j=0}^{k-1}(k(q+1)+j)}\right]^{b_k}.
$$

Zwei Faktoren heißen hier rational verschiebungsäquivalent, wenn ihr Quotient
$f(q+1)/f(q)$ für ein von null verschiedenes $f\in\mathbb Q(q)$ ist. Für
jede feste Höhe gehören verschiedene Partitionen zu verschiedenen
Äquivalenzklassen. Die Aussage bleibt auch bei erlaubter Multiplikation mit
einer von null verschiedenen rationalen Konstante gültig.

Zum Beweis summiere für jedes ungerade $d>1$ die Nullstellenordnungen einer
rationalen Funktion in der Menge $-1/d+\mathbb Z$. Pole zählen mit negativem
Vorzeichen. Von den Summanden sind nur endlich viele von null verschieden.
Für $f(q+1)/f(q)$ ist diese Summe immer null, denn die Verschiebung permutiert
die Menge. In $r_k$ liegen die Nullstellen des Zählers in der ganzzahligen
Klasse. Genau dann, wenn $d$ den Teil $k$ teilt, trägt der Nenner einen
einfachen Pol aus der gesuchten Klasse bei, nämlich den Faktor mit $j=k/d$.
Für die gesamte Partition folgt

$$
v_d(r_\lambda)=-\sum_{k:\,d\mid k}b_k.
$$

Ausgehend vom größten ungeraden $d\le m$ bestimmt diese Gleichung durch
Abstieg alle $b_d$ für $d>1$. Die Anzahl der Einsen ergibt sich aus
$b_1=m-\sum_{k>1}k b_k$. Der gemeinsame Faktor der Umrechnung von
Pfadmomenten auf Tableaux-Zählwerte kürzt sich beim Quotienten zweier
Diagonalfaktoren weg.

Die führenden charakteristischen Wurzeln können dagegen zusammenfallen. Das
erste Beispiel ist $m=18$ mit $\lambda=(9,1^9)$ und $\mu=(3^6)$.
Beide Vorzeichen sind positiv, und $9^9=3^{18}$. Im Polorbit mit $d=9$
betragen die beiden Summen $-1$ und $0$. Durch Anfügen gleich vieler Einsen
entstehen solche Paare für jede größere Höhe. Die endliche Suche im [Prüfer](verify_odd_partition_signatures.py)
vergleicht alle ungeraden Partitionen der Höhen bis einschließlich 18. Sie
prüft so auch die Aussage über das erste Auftreten. Die rationale
Unterscheidbarkeit folgt für beliebige Höhe aus dem Orbitargument.

Das Kriterium unterscheidet die Diagonalgleichungen. Die Unabhängigkeit
der tatsächlich integrierten Pfadprodukte und die Minimalität der
Zählrekurrenz erfordern zusätzlich einen Beweis über ihre Kopplungen
und den Anteil der Quelle an den beteiligten Gleichungen.
