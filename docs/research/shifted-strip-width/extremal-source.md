# Die gröbsten Terme der Quellenentwicklung für jede Höhe

Sei $q=n-2$. In der normalisierten Quelle trägt jede der $m$ Kanten das
Gewicht $(y_i-x_i)^q$ auf $0\le x_i\le y_i\le1$. $J_k(q)$ bezeichnet den
alternierenden Weg mit $k$ ungeraden Gewichtskanten, dessen unteres Ende
null und dessen oberes Ende eins ist. Für das steigende Produkt verwenden
wir $(s)_j=s(s+1)\cdots(s+j-1)$ und $(s)_0=1$.

Es gibt für jede Höhe eine explizite Quellenentwicklung in Produkte dieser
Wege mit folgenden Koeffizienten. Für ungerades $m$ lautet der Koeffizient
von $J_m$:

$$
c_m(q)=\frac{m!\,2^{m-1}}{(m(q+1))_{m+1}}.
$$

Für gerades $m=a+b$ mit positiven ungeraden $a\le b$ lautet der Koeffizient
von $J_aJ_b$:

$$
c_{a,b}(q)=
\frac{m!\,2^{m-2}}
{m(q+2)\bigl(m(q+2)-1\bigr)(a(q+1))_a(b(q+1))_b}
\begin{cases}
\dfrac{m-(a-b)^2(q+2)}{ab(q+2)},&a<b,\\
\dfrac{1}{a(q+2)},&a=b .
\end{cases}
$$

Jeder dieser Koeffizienten ist als rationale Funktion von $q$ ungleich null.
Für einzelne Breiten kann er verschwinden. Bei Höhe zwölf liefert das Paar
$(5,7)$ beispielsweise einen Nullkoeffizienten bei $q=1$. Für die angegebene
Entwicklung kann man die folgenden Operationen als Definition nehmen. Sie
verlangen keine allgemeine Unabhängigkeitsaussage über Pfadprodukte.

## Reduktion des ungeteilten Weges

Ein offener Vergleichsweg mit $k$ Gewichtskanten besitzt $k-1$ dazwischen
liegende gerichtete Vorzeichen. In der Laufrichtung liegen die Zeichen
$\operatorname{sgn}(z_{j+1}-z_j)$. Für ungerades $k$ sind die beiden
äußersten Koordinaten von verschiedenem Typ. Die Vertauschung der Enden
kehrt $k-1$ Vorzeichen um und hat daher Vorzeichen eins. Ist eine freie
Koordinate am Ende vom unteren Typ, kann sie bei null, eine obere bei
eins fixiert werden. Seien $j=0,1,2$ solcher Enden bereits fixiert, jedes
am entsprechenden Extremwert. Dann ist der Koeffizient des ungeteilten
Zielweges $J_k$ gleich

$$
U_j(k)=\frac{2^{k-1}}{(k(q+1))_{k+1-j}}.
$$

Dazu verwende man das in der [Halbkammerreduktion](ordinary-chambers.md)
beschriebene Feld $V_z=z-c$ mit $c=0$ für freie Komponenten und $c=0$
oder $1$ für Komponenten mit dem jeweiligen Anker. Das Fixieren eines
inneren Knotens trennt den Weg unwiderruflich in zwei Teile mit
Gewichtskanten. Ein solcher Schritt trägt zum ungeteilten Zielweg nichts
bei. Ist das obere Ende noch frei, muss es zuerst bei eins fixiert werden.
Die Summe über die beiden Halbkammern jeder durchlaufenen Vergleichskante
liefert beim Kontrahieren den Faktor zwei. Solange noch Vergleiche vorhanden
sind, hat genau die Kante zwischen der bereits am oberen Ende fixierten
Komponente und der benachbarten Komponente verschiedene Mittelpunkte.
Sie muss kontrahiert werden. Das geschieht für alle $k-1$ Kanten in
festgelegter Reihenfolge. Falls das untere Ende zu Beginn frei war,
muss es anschließend bei null fixiert werden. Bei Orientierung vom
unteren zum oberen Ende sind alle Kontraktionsvorzeichen positiv.
Die Divergenznenner $kq+D$ durchlaufen $D=2k-j,\ldots,k$.
Im Fall $k=1$ und zwei fixierten Enden ist das Produkt leer und $U_2(1)=1$.

## Welche Matchings beitragen

Gewichtskanten und Vergleiche aus dem doppelten Pfaffian bilden bei geradem
$m$ geschlossene Vergleichszyklen mit jeweils gerader Gewichtskantenzahl.
Jeder solche Zyklus muss mindestens zwei ungerade Teile liefern. Deshalb
kann ein Produkt aus nur zwei ungeraden Wegen ausschließlich aus einem
einzigen Zyklus kommen. Bei ungeradem $m$ entsteht durch den Hilfsindex
genau ein offener ungerader Weg. Jeder zusätzlich vorhandene Zyklus würde
mindestens zwei weitere Wege liefern. Daher kommt $J_m$ ausschließlich
aus einem einzigen offenen Weg.

Für $m=2r$ gibt es $(2r-1)!!$ erste Matchings. Für ein festes erstes
Matching gibt es $2^{r-1}(r-1)!$ zweite Matchings mit nur einem
alternierenden Zyklus. Man ordnet die $r$ Kanten des ersten Matchings
zyklisch, orientiert sie und identifiziert die zwei Laufrichtungen.
Das gilt auch bei $r=1$, wenn X- und Y-Paar dieselben zwei Zeilen
verbinden. Das Produkt ergibt $(m-1)!$. In kanonischer Beschriftung
verbindet das erste Matching $(1,2),(3,4),\ldots$, das zweite die
gerichteten Paare $(2,3),(4,5),\ldots,(m,1)$. Die aufsteigend geordneten
Pairings kreuzen sich jeweils nicht. Das letzte gerichtete Paar hat
gegenüber seiner aufsteigenden Orientierung ein Minuszeichen. Bei
gleichzeitiger Umbenennung der Zeilen heben sich die Pfaffianvorzeichen
der Permutation auf. Das gesamte Gewicht des gerichteten Vergleichszyklus
ist somit $-(m-1)!$.

Für ungerades $m$ verwendet man den verbundenen Zyklus auf $m+1$ Labels
und entfernt den Hilfsindex. Das ergibt $m!$ verbundene Matchingpaare.
Beide Hilfseinträge haben in aufsteigender Ordnung Wert eins. In der
Pfadorientierung beginnt das offene Stück beim fehlenden X-Vergleich
und endet beim fehlenden Y-Vergleich. Seine reellen Y-Paare sind
$(1,2),(3,4),\ldots$, seine reellen X-Paare $(2,3),(4,5),\ldots$.
Beide Matchings sind kreuzungsfrei. Damit folgt der ungerade Koeffizient
$m!U_0(m)$.

## Minimum und Maximum auf dem geraden Zyklus

Bis auf eine Nullmenge ist das globale Minimum $l$ ein eindeutig bestimmtes
$x$, das globale Maximum $h$ ein eindeutig bestimmtes $y$. In jedem dieser
Gebiete setze für die übrigen $2m-2$ Koordinaten $z=l+(h-l)t$. Alle
Vergleichsvorzeichen bleiben erhalten. Die Gewichtskanten und der Jacobi-Faktor
ergeben zusammen $(h-l)^{mq+2m-2}$. Die Integration über $0<l<h<1$ hat
daher den Wert $1/[m(q+2)(m(q+2)-1)]$. Die frei gebliebenen Koordinaten
laufen über den ganzen Einheitsbereich, denn $l,h$ waren die globalen
Extremwerte. Nach der Normierung haben die ausgewählten Koordinaten
die festen Werte null und eins.

Fixiere eine X-Vergleichskante $A\to B$ und eine Y-Vergleichskante
$C\to D$ in zyklischer Reihenfolge. Die übrigen Teile laufen von $B$ nach
$C$ und von $D$ nach $A$. Ihre Gewichtskantenzahlen sind positive ungerade
$a,b$ mit $a+b=m$. Aus jeder gewählten Kante wird genau ein Endpunkt
am entsprechenden Extremwert fixiert. Der andere übernimmt das konstante
Vorzeichen der betreffenden Kante. Die vier Möglichkeiten tragen zum
ungeteilten Pfadprodukt bei:

| Unteres Minimum | Oberes Maximum | Gewicht |
|---|---|---|
| $A$ | $D$ | $+U_0(a)U_2(b)$ |
| $A$ | $C$ | $-U_1(a)U_1(b)$ |
| $B$ | $D$ | $-U_1(a)U_1(b)$ |
| $B$ | $C$ | $+U_2(a)U_0(b)$ |

Nach der Trennung der beiden Bögen könnte jedes weitere Aufteilen nur
Produkte mit mehr als zwei Teilen liefern. Für jede feste X-Kante
gibt es genau eine Y-Kante je ungeradem $a=1,3,\ldots,m-1$. Deshalb
gibt es für ein ungeordnetes Paar $a<b$ genau $m$ Kantenpaare, für
$a=b$ genau $m/2$. Es gilt

$$
\frac{U_0(a)}{U_1(a)}=\frac1{a(q+2)},\qquad
\frac{U_2(a)}{U_1(a)}=a(q+2)-1 .
$$

Nach Einsetzen des negativen Kreisgewichts ist der gemeinsame Faktor in
der Tabelle $U_1(a)U_1(b)$ mit dem Ausdruck

$$
2-\frac{b(q+2)-1}{a(q+2)}-\frac{a(q+2)-1}{b(q+2)}
=\frac{m-(a-b)^2(q+2)}{ab(q+2)}
$$

zu multiplizieren. Zusammen mit den Kantenmultiplizitäten und dem
Skalenintegral ergibt das die behauptete Formel. Der
[Prüfer](verify_extremal_source.py) vergleicht sie für die Höhen zwei
bis neun mit den aus gewöhnlichen Halbkammern berechneten rationalen
Koeffizienten, einschließlich der Hälfte-Multiplizität bei gleichen Teilen.
