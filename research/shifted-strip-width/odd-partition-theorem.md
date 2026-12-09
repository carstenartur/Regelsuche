# Breitenrekurrenzen für jede feste Höhe

Für die Tableauzahlen $A_m(n)$ der verschobenen Streifen in A181196 sei $m\ge1$ fest. Bezeichne mit $p_{\rm odd}(m)$ die Anzahl der Partitionen von $m$ in ungerade Teile. Für die Höhenfamilie gelten folgende Aussagen.

1. Die Folge in der Breite hat eine homogene lineare Rekurrenz über $\mathbb Q(n)$ mit Ordnung höchstens $p_{\rm odd}(m)$.
2. Ihr minimaler monischer Operator zerfällt über $\mathbb Q(n)$ vollständig in rationale Faktoren erster Ordnung.
3. Das charakteristische Polynom aus den führenden Koeffizienten eines primitiven minimalen Operators teilt bis auf einen konstanten Faktor

$$
   \prod_{\lambda\vdash_{\rm odd}m}
     \left(z-m^m\prod_{k\in\lambda}\frac{(-1)^{(k-1)/2}}{k^k}\right).
$$

Die drei Aussagen gelten auch für die minimale Ordnung ab einem beliebig späten Start. Die Konstruktion berechnet die ursprünglichen Zählwerte für $n\ge2$. Bei $n=1$ gibt A181196 den Wert eins vor. Jede Behauptung über einen **bestimmten** Operator am zusätzlichen Startindex eins ist gesondert prüfbar.

Der allgemeine D-Finitheitssatz im anonym publizierten Vorabdruck liefert bereits die Existenz eines polynomialen Operators. Der folgende Beweis konstruiert eine explizite endliche Basis für alle Breitenverschiebungen, mit der Ordnungsgrenze und den möglichen Wurzeln. Ausgangspunkt sind die Zählidentität und das Vorzeichenfunktional des Manuskripts. Der [Beweis der exakten Mindestordnung](exact-height-order.md) zeigt anschließend, dass die Schranke für jede Höhe erreicht wird. [Quellenrevision](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/manuscript.tex)

## 1. Vom Tableau zu offenen Wegen und Kreisen

Setze $q=n-2$. Für die ersten und letzten Ordnungsstatistiken einer Reihe ist die gemeinsame Dichte $n(n-1)(y-x)^q$ auf $0<x<y<1$. Schreibe $s(x)$ für das Vorzeichen des Vandermondeprodukts. Dann gilt

$$
 A_m(n)=G_m(n) I_m(q),\qquad G_m(n)=\frac{(mn)!}{m!\,(q!)^m},
$$

wobei $I_m(q)$ das Integral von $s(x)s(y)\prod_i(y_i-x_i)^q$ über die $m$ Intervalldreiecke bezeichnet. Für eine gerade Anzahl Variablen ist $s(x)$ der Pfaffian mit Einträgen $\operatorname{sgn}(x_j-x_i)$ oberhalb der Diagonalen. Bei ungerader Anzahl wird eine letzte Spalte aus Einsen ergänzt. Beide Seiten alternieren bei einer Vertauschung. Auf streng aufsteigenden Koordinaten ist der Pfaffian eins, wie die Entwicklung nach der ersten Zeile per Induktion zeigt. Geraden gleicher Koordinaten haben im ursprünglichen Integral Maß null.

Nach Entwicklung beider Pfaffiane besitzt jede Variable genau eine Intervallkante $W$ mit Gewicht $(y-x)^q$ und höchstens eine Vergleichskante $S$ zu einer Variablen derselben Seite. Die Orientierung einer Vergleichskante legt das Vorzeichen des nächsten minus des vorherigen Wertes fest. Jede Zusammenhangskomponente ist daher ein Kreis oder ein offener Weg. Ein Kreis benutzt eine gerade Anzahl von Intervallkanten. Bei ungerader Höhe bleibt je ein freies Ende auf der $x$- und der $y$-Seite. Sie bilden genau einen offenen Weg mit ungerader Anzahl $d$ von Intervallkanten. Bei gerader Höhe setzen wir $d=0$.

Orientiere jeden Kreis so, dass beim Start zunächst eine Intervallkante von $x$ zu $y$ durchlaufen wird. Orientiere einen offenen Weg vom freien $x$-Ende zum freien $y$-Ende. Für $c_k$ Kreise mit $k$ Intervallkanten und $d+\sum k c_k=m$ ist ihr gemeinsames signiertes Gewicht in der Pfaffianentwicklung

$$
 (-1)^{\sum c_k}\,\frac{m!}{\prod_{k\text{ gerade}} k^{c_k}\,c_k!}.
$$

Zum Zählen beschrifte die nacheinander durchlaufenen Intervallkanten mit einer Permutation der $m$ Reihen. Ein Kreis hat $k$ mögliche Startkanten. Nach Wahl dieser Kante ist die Richtung durch $x\to y$ festgelegt. Kreise gleicher Länge sind vertauschbar. Der offene Weg hat genau einen zulässigen Start. Das Vorzeichen bleibt bei gleichzeitiger Umnummerierung der Reihen konstant, da beide Pfaffiane dieselbe Permutationsparität aufnehmen. Bei aufeinanderfolgender Beschriftung jeder Komponente und zuletzt des offenen Weges kreuzen sich die Paare innerhalb jedes Matchings nicht. Genau ein Vergleich pro Kreis weist entgegen der aufsteigenden Beschriftung, im offenen Weg keiner. Das erklärt den angegebenen Faktor. Das Integral über verschiedene Komponenten faktorisiert.

## 2. Die Quellprojektion mit dem Divergenzsatz

Verwende auf einer zusammenhängenden Komponente deren Durchlaufrichtung. Zwischen den freien Koordinaten stehen Intervallkanten und Vergleichsvorzeichen. Beim sukzessiven Integrieren können Vergleichspartner zu einer gemeinsamen Koordinate werden. Diese Identifikation entfernt ihre Vergleichskante und lässt zwei Intervallkanten an derselben Koordinate anliegen. Jede feste untere Koordinate hat den Wert null, jede feste obere den Wert eins. Eine am festen Ende anliegende Vergleichskante hat im relativen Inneren konstantes Vorzeichen und wird mit diesem Vorzeichen entfernt. Setzt man eine innere Koordinate fest, zerfällt ein offener Weg in zwei unabhängige Wege. Ein Kreis wird dabei geöffnet. Lebesguemaß wird jeweils in den verbleibenden **freien** Koordinaten genommen.

Trenne vorübergehend alle Vergleichskanten. Eine so erhaltene $W$-Komponente dehnt ihre freien Koordinaten über das Feld $V_i=z_i-c$ um das Zentrum $c=1$, wenn ein oberer Anker vorliegt, sonst um $c=0$. Das Zentrum stimmt an jedem festen Ende mit diesem überein, es sei denn, eine reine $W$-Komponente reicht bereits vom unteren zum oberen Anker. So eine Komponente ist unmittelbar eine der unten definierten Basisfunktionen. Sie ist vom restlichen Integral unabhängig, denn jeder an zwei Intervallkanten liegende freie Knoten ist bereits ein zusammengefallenes Vergleichspaar und hat keine weitere Vergleichskante. An einem festen Knoten verbliebene Vorzeichen wurden bereits entfernt.

Mit $D$ freien Variablen und $b$ Intervallkanten in der betrachteten Komponente ergibt die Divergenz den regulären Faktor $D+bq$. Entlang jeder Intervallkante haben die Endvariablen dasselbe Zentrum und die Feldwirkung auf $y-x$ ist daher $y-x$, auch bei einem festen Ende. Der Fluss an $x=0$ beträgt $c$, an $y=1$ beträgt er $1-c$. Die anderen Würfelränder können nur bei einem Intervall der Länge null erreicht werden. An $y=x$ ist der Normalfluss selbst null. Dies gilt auch bei $q=0$, wenn das Gewicht am Rand noch nicht verschwindet. Endpunkte mit $x=1$ oder $y=0$ liegen auf einer zusätzlichen Intervallgleichheit und tragen keinen weiteren Fluss. Identisch verschwindende Intervalle auf Volumenflächen treten bei diesen Randoperationen nicht auf.

Für eine Vergleichskante von $i$ nach $j$ kommt nach Verschieben der inneren Randterme auf die rechte Seite der Beitrag

$$
 2(c_j-c_i)\,I_{z_j=z_i}.
$$

Tatsächlich springt $\operatorname{sgn}(z_j-z_i)$ dort um zwei, und $V_j-V_i=c_i-c_j$ bei gleichen Koordinaten. Dieselbe Rechnung folgt durch Aufteilen in die beiden Halbgebiete und Addieren ihrer entgegengesetzt orientierten Flächenintegrale. Der Koordinatenfaktor an der Diagonalen hebt den Faktor aus ihrem Einheitsnormalen auf. Mehrere gleichzeitig neu eintretende Randbedingungen sind Ecken höherer Kodimension. Sie erscheinen erst auf den rekursiv behandelten Randflächen. Mehrere schon feste Koordinaten werden durch eine Festsetzung weder als frei gezählt noch durch eine neue Vergleichsbedingung gekoppelt.

Alle erhaltenen Integrale haben weniger freie Koordinaten. Der Algorithmus endet somit. Jeder nicht geräumte Weg besteht aus Intervallkanten und verläuft zwischen verschiedenen Ankern. Er ist ein Zickzackweg ungerader Länge $k$. Schreibe

$$
 J_k(q)=\int_{\substack{0=a_0\le a_1\ge a_2\le\cdots\le a_k=1\\0\le a_j\le1}}
             \prod_{i=1}^{k}|a_i-a_{i-1}|^q\,da_1\cdots da_{k-1},
 \qquad J_1(q)=1 .
$$

Die Anzahl der Intervallkanten ändert sich durch keinen der Schritte. Die Quelle liegt deshalb im $\mathbb Q(q)$-Spann der Produkte $J_\lambda(q)=\prod_{k\in\lambda}J_k(q)$ mit $\lambda\vdash_{\rm odd}m$. Der [Projektor](strip_source_projection.py) berechnet die rationalen Koeffizienten der tatsächlichen Quelle. Alle Divisoren $D+bq$ sind positiv für ganzzahlige $q\ge0$, da integrierte Komponenten mindestens eine freie Koordinate haben.

## 3. Verschiebung der Pfadprodukte

Für einen Weg fester Länge kann man die Exponenten der einzelnen Kanten absenken. Im Schritt $q\to q+1$ trägt zunächst jede Kante den Exponenten $q+1$. Bei ungerader Weglänge $k$ sei $j$ die Position eines noch abzusenkenden Exponenten $\alpha_j>q$, wobei die erste Position eins ist. Setze auf den freien Koordinaten $V_i=a_i-\mathbf1_{i\ge j}$. An den Enden $0,1$ ist das Feld null. Auf jeder Kante ist die Feldwirkung ihre eigene Länge, abzüglich $(-1)^{j-1}$ an der ausgezeichneten Kante. Daraus folgt nach Integration

$$
 (k-1+\textstyle\sum_i\alpha_i)I(\alpha)=
 (-1)^{j-1}\alpha_j I(\alpha-e_j)+\sum_{i\in C} I_{\rm links,i} I_{\rm rechts,i}.
$$

Dabei liegen die Schnittstellen $C$ an oberen Knoten $i<j$ und unteren Knoten $i\ge j$. An beiden ist der äußere Fluss eins. Nach Schnitt eines geraden Teilwegs können seine beiden Enden gleich sein. Durch Spiegelung liegen sie bei null, und das Eulerfeld $V_i=a_i$ reduziert das Integral auf alle Schnitte an oberen inneren Knoten mit demselben Divisor. Auf einer Intervallgleichheit ist der Normalfluss null, außer eventuell an der ausgezeichneten Kante, deren positiver Exponent dort das Gewicht verschwinden lässt. Jede Randzerlegung führt nach Abschluss der Reduktion zu mehr Teilen als der ursprüngliche Weg. Bei einem Produkt gilt dies komponentenweise. Der [Pfadprüfer](fence_stokes.py) führt diese Rechnungen mit rationalen Funktionen der Breite aus.

Die oberste Schicht eines einzelnen ungeschnittenen Weges ergibt sich aus den $k$ Absenkungen. Mit der steigenden Fakultät $(x)_k$ ist der Faktor

$$
 r_k(q)=(-1)^{(k-1)/2}\frac{(q+1)^k}{(k(q+1))_k}.
$$

Für $k=1$ gilt derselbe Ausdruck mit Wert eins. Nach wachsender Teilezahl geordnet ist das System für die $J_\lambda$ dreieckig, mit Diagonale $r_\lambda=\prod_{k\in\lambda}r_k$. Für die Funktionen $G_m(n)J_\lambda(n-2)$ kommt der Faktor $G_m(n+1)/G_m(n)=(mn+1)_m/(n-1)^m$ hinzu.

## 4. Schluss auf die minimale Rekurrenz der gezählten Folge

Betrachte Folgen modulo endlich vielen Anfangswerten als Vektorraum über $\mathbb Q(n)$. Der Shift $E$ wirkt mit $E f(n)=f(n+1)E$. Das dreieckige System gibt eine verschiebungsstabile Filtration der tatsächlichen Basisprodukte. Jede Schicht ist entweder null oder eindimensional. In der zweiten Alternative ist ihr Shift-Multiplikator der oben angegebene rationale Diagonalfaktor $t(n)$. Dies verwendet keine Unabhängigkeitsannahme über verschiedene $J_\lambda$.

Hat ein von der Quelle generierter Vektor in seiner letzten nichtverschwindenden Schicht den Koeffizienten $h(n)\ne0$, so bringt ihn $E-t(n)h(n+1)/h(n)$ in eine tiefere Schicht. Jeder Shiftoperator, der den Vektor vernichtet, hat beim Rechtsdividieren durch diesen Faktor Rest null, denn ein Rest aus $\mathbb Q(n)$ würde die nichtverschwindende Projektion in der obersten Schicht erhalten. Für den minimalen Operator ist der Quotient folglich der minimale Operator des reduzierten Vektors. Jedes Fortsetzen verbraucht eine andere Schicht. Das beweist die Ordnungsgrenze und die vollständige Faktorisierung.

Es gilt $h(n+1)/h(n)\to1$. Jeder Faktor besitzt deshalb einen endlichen von null verschiedenen Grenzwert aus der angegebenen Liste. Im monischen Produkt ändern ganzzahlige Verschiebungen diese Grenzwerte nicht. Seine charakteristische Gleichung am Unendlichen ist das Produkt der entsprechenden linearen Grenzfaktoren. Bei Höhe acht sind die erlaubten Faktoren einfach und die möglichen Werte

$$
 8^8\left\{1,-\frac1{27},\frac1{729},\frac1{3125},-\frac1{84375},-\frac1{823543}\right\}.
$$

Die [untere Schranke für alle Höhen](exact-height-order.md) beweist zusätzlich, dass in der ursprünglichen Quelle alle erlaubten Schichten auftreten. Bei Höhe 18 liefern die verschiedenen Partitionen $(9,1^9)$ und $(3^6)$ denselben Grenzwert $18^{18}/3^{18}$. Die Produktform des Satzes berücksichtigt solche Kollisionen.

## Reproduktion der Quelle

Der [zweite Prüfer](verify_strip_projection.py) vergleicht die geschlossene Multiplikitätsformel bei den Höhen eins bis acht mit einer vollständigen Enumeration beider beschrifteter Pfaffian-Matchings. Für alle 70 Kombinationen von Höhe eins bis zehn und Breite zwei bis acht prüft er das Gesamtergebnis mit einer direkten dynamischen Zählung der Ordnungsideale des Tableaus. Dazu berechnet er die Basisintegrale über die gewöhnliche exakte Polynomintegration, ohne deren Breitenrekurrenz zu verwenden.

~~~sh
python3 -I verify_strip_projection.py
python3 -I fence_stokes.py
~~~
