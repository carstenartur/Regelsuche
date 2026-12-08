# Die exakte Breitenordnung für jede Höhe

Sei $p_{\rm odd}(m)$ die Zahl der Partitionen einer positiven ganzen Höhe $m$ in ungerade Teile. Für die Zählwerte $A_m(n)$ der verschobenen Streifen in A181196 hat die minimale homogene lineare Breitenrekurrenz über $\mathbb Q(n)$ **genau Ordnung $p_{\rm odd}(m)$**. Die Mindestordnung gilt auch für eine erst bei beliebig großen Breiten verlangte Rekurrenz.

Der minimale Operator zerfällt in rationale Faktoren erster Ordnung. Sein charakteristisches Polynom am Unendlichen ist monisch normiert genau

$$
 \prod_{\lambda\vdash_{\rm odd}m}
 \left(z-m^m\prod_{k\in\lambda}\frac{(-1)^{(k-1)/2}}{k^k}\right).
$$

Die [Quellprojektion und das dreieckige System](odd-partition-theorem.md) liefern die obere Schranke. Die [Unabhängigkeit der tatsächlichen Pfadprodukte](fence-algebra.md) stellt sicher, dass deren Filtration alle angegebenen Schichten besitzt. Für die untere Schranke bleiben zwei Punkte. Die Quelle muss die gröbsten Partitionen treffen, und ihre Verschiebungen müssen jede feinere Schicht erzeugen. Der erste Punkt folgt aus den folgenden geschlossenen Koeffizienten der unveränderten Zählquelle. Den zweiten liefert die [Nichtspaltbarkeit für jede Dreifachverfeinerung](fence-covers.md).

## Was von einem einzelnen Weg übrig bleibt

Schreibe wieder $q=n-2$, $G_m(n)=(mn)!/[m!(q!)^m]$ und $I_m=A_m/G_m$. Ein offener Weg mit $k$ ungerade vielen Intervallkanten habe zwischen aufeinanderfolgenden Intervallen jeweils einen Vergleich. Seine beiden Enden sind von verschiedenem Typ. Sei $f\in\{0,1,2\}$ die Zahl seiner freien Enden. Im Quellprojektor ist der Koeffizient des ungeteilten Integrals $J_k$ gleich

$$
 L(k,f)=\frac{2^{k-1}}{(k(q+1))_{k-1+f}},
 \qquad (t)_j=t(t+1)\cdots(t+j-1).
$$

Um dies zu sehen, dilatiere um eins auf der Intervallkomponente eines festen oberen Endes, sonst um null. Solange das obere Ende frei ist, kann nur seine Fixierung den ganzen Weg bewahren. Jeder andere zulässige Rand würde den Weg an einer inneren Koordinate in zwei Stücke mit je mindestens einer Intervallkante zerlegen. Nach Fixierung des oberen Endes liegt genau am nächsten Vergleich dessen Komponente mit Zentrum eins neben einer mit Zentrum null. Nur die Identifikation an diesem Vergleich erhält den ganzen Weg. Sie bringt den Faktor $+2$ auf dem vom unteren zum oberen Ende durchlaufenen Weg und $-2$ auf dem umgekehrt durchlaufenen Weg. Nach $k-1$ Identifikationen ist das Gesamtvorzeichen in beiden Richtungen positiv. Ein noch freies unteres Ende wird zuletzt fixiert. Der Weg verliert $k-1+f$ freie Koordinaten und endet mit Dimension $k-1$. Damit sind sämtliche Divisoren $kq+D$ die im Nenner angegebene Folge. Das Argument schließt $k=1$ ein.

Bei **ungerader Höhe** kann nur der eine offene Pfaffianweg der vollen Länge $m$ zum Koeffizienten von $J_m$ beitragen. Schon ein zusätzlicher Kreis liefert nach der Projektion weitere Teile. Das signierte Gewicht des vollen offenen Weges ist $m!$. Sein Beitrag ist

$$
 [J_m] I_m(q) = \frac{m!\,2^{m-1}}{(m(q+1))_{m+1}}.
$$

## Zwei Teile bei gerader Höhe

Für $m=a+b$ mit $a\le b$ ungerade ist der Koeffizient von $J_aJ_b$ in der Quelle

$$
 [J_aJ_b] I_m(q)=
 \frac{m!\,2^{m-2}}
 {m(q+2)[m(q+2)-1]\,(a(q+1))_a(b(q+1))_b}
 \begin{cases}
 \displaystyle\frac{m-(a-b)^2(q+2)}{ab(q+2)}, &a\ne b,\\[4pt]
 \displaystyle\frac1{a(q+2)}, &a=b.
 \end{cases}
$$

Jeder Kreis hat gerade Gesamtgröße und liefert mindestens zwei ungerade Teile. Daher stammt der gesamte Koeffizient aus dem Einzelkreis der Größe $m$. Sein Pfaffian-Gewicht beträgt $-(m-1)!$. Auf diesem Kreis dehne zunächst alle Koordinaten um null. So verschwindet jeder Normalfluss an den Vergleichen. Die $m$ oberen Koordinaten liefern bei Festsetzung auf eins identische offene Wege mit einem freien und einem festen oberen Ende. Durchlaufe jeden vom freien zum festen Ende. Erfolgt die Festsetzung unmittelbar vor einem Vergleich, so steht dort $\operatorname{sgn}(y-1)=-1$. Erfolgt sie unmittelbar danach, so steht dort $\operatorname{sgn}(1-y)=+1$, und die Umkehrung des Restweges kehrt alle $m-1$ verbleibenden Vergleiche um. Ihr gemeinsamer Faktor ist in beiden Fällen $-1$. Der erste Divisor ist $mq+2m$.

Auf dem offenen Weg dehne nun **alle** freien Koordinaten um eins. Das respektiert das feste obere Ende. Die Vergleiche tragen erneut keinen Fluss. Sämtliche unteren Koordinaten liefern den Rand bei null mit Faktor eins, und der zweite Divisor ist $mq+2m-1$. Zu jeder geordneten Zerlegung $(a,b)$ in zwei ungerade Teile gehört genau ein unteres Vergleichspaar. Bezeichne seine beiden Enden in Durchlaufrichtung mit $x_L,x_R$, mit Vergleich $\operatorname{sgn}(x_R-x_L)$.

* Bei $x_L=0$ wird der Vergleich positiv. Der linke Teilweg hat ein freies oberes und ein festes unteres Ende. Der rechte hat ein freies unteres und ein festes oberes Ende. Der Beitrag ist $+L(a,1)L(b,1)$.
* Bei $x_R=0$ wird der Vergleich negativ. Beide Enden des linken Teilwegs sind frei und beide des rechten sind fest. Der Beitrag ist $-L(a,2)L(b,0)$.

Für genau zwei endgültige Teile muss jeder dieser Teilwege ungeteilt bleiben. Die Differenz der beiden Beiträge einer geordneten Zerlegung lautet

$$
 \frac{2^{m-2}}{(a(q+1))_a(b(q+1))_b}
 \left(1-\frac{b(q+2)-1}{a(q+2)}\right).
$$

Bei $a\ne b$ addiert man die umgekehrte Reihenfolge, bei $a=b$ kommt der Term nur einmal vor. Zusammen mit den beiden Divisoren und dem Gewicht des Einzelkreises ergibt sich die Formel. Alle gröbsten Koeffizienten sind als rationale Funktionen ungleich null. Ein einzelner Zahlenwert kann durchaus null sein, etwa $[J_3J_5] I_8(0)$.

## Warum das die Minimalordnung festlegt

Die Filtration nach Teilezahl beginnt bei einer ungeraden Höhe mit einem Teil, bei einer geraden mit zwei. Jede ihrer Schichten ist direkte Summe paarweise nichtisomorpher eindimensionaler Shiftmodule. Die Nichtisomorphie folgt aus dem [Verschiebungsorbit einer Nennernullstelle](fence-algebra.md), auch wenn zwei Grenzwerte am Unendlichen zusammenfallen. In einer solchen direkten Summe ist jeder Shift-Unterraum Summe einiger Koordinatenachsen. Der von der Quelle erzeugte Unterraum surjiziert somit wegen der gerade gezeigten Nichtnullkoeffizienten auf die gesamte gröbste Schicht.

Sind alle Achsen der Schicht mit $r$ Teilen erzeugt, aber eine Partition mit $r+2$ Teilen fehlt in der nächsten Schicht, wähle drei ihrer Teile und fasse sie zu einem ungeraden Teil zusammen. In dem Zweischichtquotienten, in welchem nur der fehlende Nachfolger als untere Achse erhalten bleibt, müsste für den gewählten Vorgänger eine Shift-verträgliche rationale Hebung existieren. Die explizite [Dreifachkopplung und ihre Differenzgleichung](fence-covers.md) schließen eine solche Hebung aus. Durch Induktion enthält der von den Breitenverschiebungen der Quelle aufgespannte Raum alle $p_{\rm odd}(m)$ Dimensionen. Die Multiplikation mit $G_m(n)$ ändert seine Dimension nicht, da $G_m(n+1)/G_m(n)$ rational ist. Der eindimensionale Fall $m=1$ ist bereits durch $A_1(n)=1$ abgedeckt.

Für den charakteristischen Ausdruck treten alle zugehörigen Diagonalfaktoren je einmal auf. Das heißt einmal pro Partition. Insbesondere besitzt der Wert $18^{18}/3^{18}$ bei Höhe 18 genau die Multiplizität zwei. Für das zugehörige Produkt $\prod k^k=3^{18}$ kommen bei Gesamtgewicht 18 nur Teile 1, 3 und 9 infrage. Die Gleichung $3c_3+18c_9=18$ erlaubt genau die beiden Partitionen $(9,1^9)$ und $(3^6)$. Ihre eindimensionalen Shiftmodule sind verschieden.

Der [Formelprüfer](verify_strip_top.py) vergleicht die geschlossenen Quellkoeffizienten mit dem vollständigen Projektor. Der Beweis für alle Höhen ist die Rechnung oben. Die endlichen Vergleiche prüfen insbesondere die Randvorzeichen und die doppelte bzw. einfache Zählung der geordneten Zweierpartition.

~~~sh
python3 -I verify_strip_top.py
~~~
