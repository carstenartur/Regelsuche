# Alle Aufspaltungen in drei ungerade Teile treten auf

Für ungerades $k$ sei $L_k=(-1)^{(k-1)/2}k^{-k}$ der Grenzwert des Diagonaleintrags der [Stokes-Verschiebung](fence-algebra.md). Für ungerade positive $a,b,c$ mit $a+b+c=k$ bezeichne $T_{k,(a,b,c)}(q)$ den Koeffizienten von $J_a(q)J_b(q)J_c(q)$ in $J_k(q+1)$. Dann gilt

$$
\lim_{q\to\infty}q^2 T_{k,(a,b,c)}(q)=
 (L_aL_bL_c-L_k)
 \sum_{(u,v,w)}\frac{1}{(u+v)(v+w)}.
$$

Die Summe läuft über die **verschiedenen** geordneten Permutationen von $(a,b,c)$. Alle Summanden sind positiv, und die beiden Terme der Differenz haben entgegengesetzte Vorzeichen. Jede dieser Aufspaltungen hat daher einen von null verschiedenen Koeffizienten.

## Beweis mit vorgeschriebenen Schnitten

Halte zunächst die Reihenfolge $a,b,c$ fest. Die beschriftete Kette soll genau an den Positionen $a$ und $a+b$ geschnitten werden. Für eine beliebige Teilmenge $E$ ihrer Kanten verwende die Exponenten $q+\mathbf1_{i\in E}$ in der Stokes-Rekursion. Der Diagonalbeitrag ohne Schnitt hat den Grenzwert
$D(E)=\prod_{j\in E}[(-1)^{j-1}/k]$, wobei jeder Faktor den Nenner $k$ hat. Entsprechend sei $P(E)$ das Produkt der drei lokalen Diagonalgrenzwerte. Der Nenner des Faktors zur Kante $j$ ist dabei die Länge ihres Teilstücks. Verglichen mit dem globalen Vorzeichen ist das lokale Vorzeichen im mittleren Teilstück umgedreht und in den äußeren Teilstücken gleich.

Sei $B(E)$ der mit $q^2$ skalierte Grenzwert für die zwei vorgeschriebenen Schnitte. Wegen der beiden Randfaktoren gehen alle entsprechenden Summanden mindestens wie $q^{-2}$ zurück. Für $E=\varnothing$ ist $B(E)=0$. Wähle $j\in E$ und schreibe $\varepsilon_j=(-1)^{j-1}$. Die Stokes-Rekursion ergibt

$$
B(E)=\frac{\varepsilon_j}{k}B(E\setminus\{j\})
+\frac{P(E)}{k}
\left(\frac{\mathbf1_{a<j}}{b+c}
+\frac{\mathbf1_{j\le a+b}}{a+b}\right).
$$

Beim ersten Term wird $j$ ohne Schnitt herabgesetzt. Ein erster Schnitt an der ungeraden Position $a$ ist reserviert für $j>a$. Der anschließende gerade Block hat Länge $b+c$, und sein einziger zulässiger weiterer Schnitt zur gewünschten Beschriftung liegt nach $b$ Kanten. Bei einem ersten Schnitt an der geraden Position $a+b$ ist $j\le a+b$ erforderlich und der verbleibende gerade Block hat Länge $a+b$. Die drei resultierenden ungeraden Blöcke dürfen nur noch diagonale Schritte verwenden, was $P(E)$ erklärt.

Setze $W=1/[(a+b)(b+c)]$. Induktion über die Zahl der Kanten in $E$ liefert $B(E)=W[P(E)-D(E)]$. Zur Kontrolle genügt der Vergleich der Faktoren vor $P(E)$. Für eine Kante links, in der Mitte und rechts lauten sie nach Einsetzen $W(1-a/k)$, $W(1+b/k)$ bzw. $W(1-c/k)$. Das ergibt genau die jeweilige Summe der beiden angezeigten Randgewichte, einschließlich des Faktors $1/k$. Für alle $k$ Kanten ist $D(E)=L_k$ und $P(E)=L_aL_bL_c$. Addition über die unterschiedlichen Beschriftungen ergibt die Behauptung.

## Bedeutung für Erzeuger

Für festes Gewicht $h$ sei $V$ der $\mathbb Q(q)$-Raum der Produktfolgen. Die Verschiebung $E$ ist auf $V$ invertierbar und schieflinear. Die Diagonalfaktoren sind paarweise nicht rational verschiebungsäquivalent. Jede einfache eindimensionale Quotientenfolge des dreieckigen Systems hat deshalb eine Diagonale $r_\mu$ aus der Matrix. Dies sieht man auch unmittelbar an der nach Teilzahl geordneten Filterung: jedes aufeinanderfolgende Teilquotient hat Dimension eins. Die möglichen einfachen Quotienten von $V$ lassen sich nun genau beschreiben.

Bei einer Abbildung $\pi:V\to \mathbb Q(q)e$ mit $Ee=r_\mu e$ gelte $\pi(J_\nu)=f_\nu e$. Beginne mit der ersten Partition in der Filtration, für die $f_\nu\ne0$. Der Orbitnachweis erzwingt $\nu=\mu$ und $f_\mu$ ist eine von null verschiedene rationale Konstante. Für alle anderen Partitionen derselben Teilzahl ist $f_\nu=0$, da jede Nebenkoordinate zu einer echt größeren Teilzahl gehört.

Besäße $\mu$ mindestens drei Teile, fasse drei ihrer Teile $a,b,c$ zu einem ungeraden Teil $k$ zusammen und nenne die so erhaltene Partition $\lambda$. Im Bild von $EJ_\lambda$ überleben unter den Nebenkoordinaten höchstens die Terme zu $\mu$: Für größere Teilzahl gilt bereits $f_\nu=0$, für dieselbe Teilzahl wie $\mu$ sind nur $f_\mu$ und für dazwischenliegende Teilzahlen gar keine Kandidaten möglich. Bei Nebenkoordinaten derselben Teilzahl wie $\lambda$ herrscht Diagonalität. Der soeben bewiesene Dreifachübergang hat den nichtverschwindenden Koeffizienten $A_{\lambda\mu}$, multipliziert mit den Diagonalbeiträgen der anderen Teile. Gleich lange $k$ in $\lambda$ erhöhen dessen Multiplizität. Es gilt folglich

$$
r_\mu(q) f_\lambda(q+1)-r_\lambda(q) f_\lambda(q)
=A_{\lambda\mu}(q) f_\mu ,
$$

was durch das Polband und den unterschiedlichen Diagonalgrenzwert ausgeschlossen ist. Eine einfache Quotientenfolge kann also nur zu einer Partition mit einem (ungerades Gewicht) oder zwei Teilen (gerades Gewicht) gehören. Umgekehrt ist für jede solche Partition die Projektion auf ihre einzelne Koordinate ein Quotient, weil aus anderen Partitionen kein Übergang zu dieser gröbsten Partition möglich ist. Jede Abbildung auf diesen Quotienten ist bis auf eine Konstante genau diese Projektion.

Damit erzeugt ein Vektor unter Verschiebungen ganz $V$, sobald seine Koeffizienten in allen gröbsten Partitionen ungleich null sind. Wäre der erzeugte Raum echt, so hätte der verbleibende endlichdimensionale Quotient wiederum einen einfachen Quotienten. Die Komposition mit der Projektion auf diesen Quotienten müsste den Vektor auf null abbilden, im Widerspruch zum ausgewiesenen Kriterium. Welchen Koeffizienten die eigentliche Zählfolge in diesen gröbsten Partitionen hat, ist eine gesonderte Frage an ihre Quelle.

Der [Prüfer für die Dreifachkoeffizienten](verify_fence_covers.py) berechnet die konkreten rationalen Stokes-Übergänge und vergleicht ihren tatsächlichen Leitkoeffizienten bei unendlichem $q$ mit der geschlossenen Formel. Für $k=3,5,7,9,11$ prüft dies alle elf verschiedenen Dreiteilungen.

~~~sh
python3 -I verify_fence_covers.py 11
~~~
