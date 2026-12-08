# Algebraische Unabhängigkeit der ungeraden alternierenden Pfadmomente

Für ungerades $k$ setzen wir $a_0=0$, $a_k=1$ und integrieren die übrigen $a_i$ im Einheitsintervall mit $a_0\le a_1\ge a_2\le a_3\ge\cdots\le a_k$. Die nichtnegativen Kantenlängen sind $g_i=(-1)^{i-1}(a_i-a_{i-1})$. Mit nichtnegativem ganzzahligen Exponenten $q$ lautet das Pfadmoment

$$
J_k(q)=\int\prod_{i=1}^{k}g_i^q\, da_1\cdots da_{k-1},\qquad J_1(q)=1 .
$$

**Satz.** Die Folgen $J_3,J_5,J_7,\ldots$ sind über $\mathbb Q(q)$ algebraisch unabhängig. Eine polynomiale Relation mit endlich vielen dieser Folgen und rationalen Funktionen von $q$ als Koeffizienten kann schon dann nur das Nullpolynom sein, wenn sie für alle hinreichend großen ganzzahligen $q$ gilt.

## 1. Stokes-Rekursion

Als Hilfsintegral $I_k(e)$ verwenden wir dieselbe alternierende Kette mit Exponenten $\alpha_i=q+e_i$, $e_i\in\{0,1\}$. Der feste rechte Endpunkt $a_k$ ist bei ungeradem $k$ eins, bei geradem $k$ null. Der linke Endpunkt ist stets null. Ein nach einem Schnitt bei eins beginnendes Teilstück wird durch $a\mapsto1-a$ in diese Konvention gebracht.

Ist $k$ ungerade und $e_j=1$, setze $V_i=a_i-\mathbf 1_{i\ge j}$ für $i=0,\ldots,k$. Das Feld hat feste Endpunkte $V_0=V_k=0$. Seine Divergenz in den $k-1$ freien Variablen ist $k-1$. Es gilt $V\cdot\nabla g_i=g_i-\mathbf 1_{i=j}(-1)^{j-1}$. Auf den Gleichheitsflächen $g_i=0$ ist das Feld tangential, außer möglicherweise bei $i=j$. Dort verschwindet das Gewicht, da $\alpha_j\ge1$. Dies deckt auch $q=0$ ab. Die übrigen Randflächen mit nichtverschwindendem Fluss sind der obere Anschlag $a_i=1$ bei ungeradem $i<j$ und der untere Anschlag $a_i=0$ bei geradem $i\ge j$, jeweils mit äußerer Flussdichte eins. An einem solchen Anschlag zerfällt die Kette in zwei unabhängige Integrale. Der Divergenzsatz ergibt

$$
(k-1+\textstyle\sum_i\alpha_i)I_k(e)
 =(-1)^{j-1}\alpha_j I_k(e-\mathbf e_j)
 +\sum_{i\in C_j} I_i(e_1,\ldots,e_i) I_{k-i}(e_{i+1},\ldots,e_k).
$$

Hier umfasst $C_j$ die genannten inneren Schnitte. Bei geradem $k$ hat $V_i=a_i$ ebenfalls Nullwerte an beiden Enden. Auf den Gleichheitsflächen ist es überall tangential. Die gleiche Formel gilt ohne den Term mit $e-\mathbf e_j$ und mit allen ungeraden inneren Schnitten. Beide Teilketten eines geraden Blocks sind ungerade.

Für ungerades $k$ und $e_i=0$ ist das verbleibende Integral $J_k(q)$. Für $k=1$ gilt stets $I_1(e)=1$. Die Rekursion terminiert, da jeder Schritt entweder die Kettenlänge verkleinert oder die Anzahl der Einsen im Überschussvektor reduziert. Beginnend mit $e=(1,\ldots,1)$ liefert sie $J_k(q+1)$ als Linearkombination von Produkten $J_\lambda(q)=\prod_{a\in\lambda}J_a(q)$. Die positiven ungeraden Teile der Partition $\lambda$ summieren sich zu $k$. Die [Implementierung](fence_stokes.py) testet die Rekursion auch durch direkte Polynomintegration, unabhängig von den Randformeln.

## 2. Drei Eigenschaften der Übergangsmatrix

Fixiere ein Gesamtgewicht $h$ und sortiere die Partitionen von $h$ in ungerade Teile nach absteigender Teilzahl. Gleichstände dürfen beliebig aufgelöst werden. Die Stokes-Rekursion und Multiplikation liefern eine untere Dreiecksmatrix $A(q)$ für die Verschiebung $q\mapsto q+1$. Jeder Nebenübergang zerlegt mindestens einen Teil in mehrere kleinere ungerade Teile.

**Alle Pole der Einträge liegen in $(-2,-1]$.** Bei jeder Division im Stokes-Verfahren hat der Nenner die Form $mq+m-1+d$, wobei $m$ die aktuelle Länge und $d$ die Zahl ihrer überschüssigen Einsen ist. Ein ungerader Block wird nur bei $d\ge1$ dividiert. Ein gerader Block entsteht beim Schnitt eines ungeraden Blocks. Liegt der Schnitt links von $j$, dann enthält sein rechter, gerader Teil die ausgezeichnete Kante $j$. Bei einem Schnitt rechts von oder an $j$ liegt sie im linken, geraden Teil. Auch jeder durch die Rekursion erzeugte gerade Block hat also $1\le d\le m$. Damit liegen alle Nennernullstellen bei $-1-(d-1)/m$.

**Die Diagonale ist explizit.** Nur die Schritte ohne Schnitt können den ursprünglichen Teil erhalten. Mit $d$ von $k$ absteigend bis eins ergeben ihre $k$ Faktoren für $k\ge3$

$$
r_k(q)=\frac{(-1)^{(k-1)/2}}{k^k}
       \frac{(q+1)^{k-1}}{\prod_{t=1}^{k-1}(q+1+t/k)} .
$$

Denn jede der ursprünglichen Kanten wird genau einmal als $j$ ausgewählt, und das Produkt aller Vorzeichen ist $(-1)^{k(k-1)/2}$. Die Formel ergibt auch $r_1=1$. Für die Partition $\lambda$ gilt $r_\lambda=\prod_{k\in\lambda}r_k$. Insbesondere haben alle Diagonalzähler ihre Nullstellen höchstens bei $-1$.

**Alle Nebenübergänge gehen für $q\to+\infty$ gegen null.** Jeder Schnitt liefert einen Faktor $O(1/q)$. Die Schritte ohne Schnitt haben jeweils einen Quotienten aus höchstens linearem Zähler und linearem Nenner und sind $O(1)$. Für feste Länge gibt es nur endlich viele Zweige. Die Behauptung gilt deshalb auch nach Multiplikation der Übergänge für alle Teile einer Partition.

Jede Zeile außer derjenigen für ausschließlich Einsen besitzt mindestens einen nichtverschwindenden Nebenübergang. Anderenfalls würde $J_\lambda(q+1)=r_\lambda(q)J_\lambda(q)$ wegen $|r_\lambda(\infty)|=\prod_{k\in\lambda}k^{-k}<1$ eine exponentielle obere Schranke für $J_\lambda(q)$ liefern. Dagegen ist $J_k(q)\ge e^{-4k}q^{-(k-1)}$ bei $q\ge4$: beschränke jeden freien Gipfel auf $[1-1/q,1]$ und jedes freie Tal auf $[0,1/q]$. Jede Kante hat dort Länge mindestens $1-2/q$, und $\log(1-2/q)\ge -4/q$. Die Multiplikation dieser unteren Schranken ergibt den Widerspruch.

## 3. Rationale Verschiebungen und Unabhängigkeit

Verschiedene Partitionen $\lambda,\mu$ desselben Gewichts liefern niemals $r_\lambda/r_\mu=t(q+1)/t(q)$ für ein rationales $t\ne0$. Wähle das größte $k\ge3$, dessen Vielfachheiten sich unterscheiden. Ein solches $k$ existiert, da sich bei gleichem Gewicht die Partitionen nicht allein in der Zahl der Einsen unterscheiden können. Auf dem Verschiebungsorbit $-1/k+\mathbb Z$ stimmen die Beiträge größerer Teile auf beiden Seiten des Quotienten überein. Jeder Teil $k$ liefert einen einfachen Pol bei $-1-1/k$. Kleinere Teile können auf diesem Orbit keinen Pol liefern: Aus $t'/a=1/k$ mit $1\le t'<a<k$ folgte $a=t'k\ge k$. Diagonalzähler haben auf diesem Orbit keine Nullstelle. Die Summe aller Nullstellen- und Polordnungen von $r_\lambda/r_\mu$ auf dem Orbit ist somit von null verschieden. Für $t(q+1)/t(q)$ ist sie wegen Teleskopierens immer null.

Beweise nun die lineare Unabhängigkeit der tatsächlichen Produktfolgen durch Induktion über die sortierte Liste. Die erste Folge ist $1$. Angenommen, eine spätere Folge $J_\lambda$ sei Linearkombination der früheren Folgen mit rationalen Koeffizienten $t_i$. Sei $j$ der größte frühere Index mit $A_{\lambda j}\ne0$. Es gibt ihn nach Abschnitt 2. Verschiebe die angenommene Gleichung und vergleiche die Koeffizienten der bereits unabhängigen Folgen, beginnend beim größten Index. Für alle $i>j$ lautet die jeweilige Gleichung nach Entfernung der höheren Koeffizienten $r_i\,t_i(q+1)=r_\lambda\,t_i(q)$. Der Orbitnachweis erzwingt $t_i=0$. An Position $j$ bleibt

$$
r_j(q)t_j(q+1)-r_\lambda(q)t_j(q)=A_{\lambda j}(q)\ne0.
$$

Beseitigt man die Nenner, erhält man $F(q)t_j(q+1)+G(q)t_j(q)=C(q)$ mit polynomialer rechter Seite. Sämtliche Nullstellen von $F$ und $G$ liegen in $(-2,-1]$: Nur Nenner der drei ursprünglichen rationalen Funktionen sowie die Zähler von $r_j,r_\lambda$ gehen ein. Hätte $t_j$ einen Pol, seien $z$ und $z+d$ der erste und letzte Pol auf demselben ganzzahligen Verschiebungsorbit, $d\ge0$. Bei $q=z-1$ müsste $F(z-1)=0$ und bei $q=z+d$ müsste $G(z+d)=0$ gelten. Zwei Nullstellen aus $(-2,-1]$ können keinen solchen ganzzahligen Abstand $d+1\ge1$ haben. Also wäre $t_j$ polynomial.

Da der Übergang von $\lambda$ zu $j$ eine echte Verfeinerung ist, gilt $|r_j(\infty)|>|r_\lambda(\infty)|$. Für jede Zerlegung $k=a_1+\cdots+a_s$, $s\ge2$, ist nämlich $\prod_i a_i^{a_i}<\prod_i k^{a_i}=k^k$. Für ein von null verschiedenes polynomiales $t_j$ hat die linke Seite der ursprünglichen Gleichung im Unendlichen damit denselben Grad wie $t_j$. Die rechte Seite geht gegen null. Für $t_j=0$ wäre die rechte Seite identisch null. Beides widerspricht der Gleichung. Dies schließt die Induktion ab. Alle Koeffizientenvergleiche betreffen rationale Funktionen und bleiben gültig, wenn eine Ausgangsrelation lediglich für alle hinreichend großen ganzen $q$ angenommen wird.

Schließlich enthält eine hypothetische algebraische Relation der Folgen $J_3,J_5,\ldots$ nur endlich viele Monome. Wähle als $h$ das größte darin auftretende Gesamtgewicht und ergänze die leichteren Monome durch Faktoren $J_1=1$. Verschiedene ursprüngliche Monome entsprechen verschiedenen Partitionen des Gewichts $h$. Die bewiesene lineare Unabhängigkeit schließt die Relation aus. Der [zweite Prüfer](fence_independence.py) rekonstruiert die einzelnen Hindernisse für acht und neun Zeilen auch unmittelbar durch Faktorisierung der konkreten Polynome.

~~~sh
python3 -I fence_stokes.py
python3 -I fence_independence.py 8 9
~~~
