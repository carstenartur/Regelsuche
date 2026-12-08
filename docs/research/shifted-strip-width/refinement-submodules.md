# Untermoduln der Stokes-Verschiebung

Sei $K=\mathbb Q(q)$, mit der Verschiebung $\sigma f(q)=f(q+1)$. Für eine feste Höhe $m\ge1$ seien $J_\lambda$ die linear unabhängigen Produktfolgen, indiziert durch die ungeraden Partitionen $\lambda$ von $m$. Schreibe $\mu<\lambda$, wenn $\mu$ eine echte Verfeinerung von $\lambda$ ist. Eine Überdeckung $\mu\lessdot\lambda$ ersetzt einen ungeraden Teil durch drei ungerade Teile. Jede Aufspaltung in fünf oder mehr Teile besitzt eine Zwischenverfeinerung, die drei dieser Teile zusammenfasst.

Der folgende Beweis verwendet drei Eigenschaften der Stokes-Verschiebung $E$ auf $V=\bigoplus_\lambda KJ_\lambda$.

1. In $EJ_\lambda$ kommen ausschließlich $J_\lambda$ und seine Verfeinerungen vor. Der Diagonaleintrag $r_\lambda$ ist von null verschieden.
2. Die eindimensionalen Differenzmoduln mit Multiplikatoren $r_\lambda$ sind paarweise nichtisomorph. Das folgt aus dem Polorbit der größten ungeraden Teilgröße mit unterschiedlicher Multiplizität. [Beweis der rationalen Unterscheidbarkeit](odd-partition-signatures.md)
3. Für jede Überdeckung $\mu\lessdot\lambda$ hat die Gleichung $r_\mu\sigma f-r_\lambda f=A_{\lambda\mu}$ keine Lösung in $K$, wobei $A_{\lambda\mu}$ der entsprechende Eintrag von $E$ ist. Dies folgt aus dem Polband, dem nichtverschwindenden Dreifachkoeffizienten sowie den verschiedenen Beträgen der beiden Diagonalgrenzwerte.

**Satz.** Die $E$-stabilen $K$-Unterräume von $V$ sind genau die Räume $V_I=\bigoplus_{\lambda\in I}KJ_\lambda$, für die $I$ mit jeder Partition sämtliche Verfeinerungen enthält. Insbesondere erzeugt ein Vektor genau dann $V$ durch Verschiebungen, wenn seine Koordinate in jeder gröbsten Partition von null verschieden ist.

**Beweis.** Jeder Raum $V_I$ zu einer unter Verfeinerung abgeschlossenen Menge ist nach Eigenschaft 1 stabil. Eine lineare Erweiterung der Verfeinerungsordnung gibt eine Kompositionsreihe von $V$, deren Faktoren nach Eigenschaft 2 paarweise nichtisomorph sind. Für jedes Untermodul $U$ sei $s(U)$ die Menge seiner einfachen Kompositionsfaktoren, identifiziert mit deren Partitionsindizes. Insbesondere ist $s(V_I)=I$. Für Untermoduln $U,W\subset V$ gilt

$$
s(U\cap W)=s(U)\cap s(W).
$$

Denn die Multiplizitäten in $U\cap W$ und $U+W$ summieren sich für jeden einfachen Faktor zu seiner Gesamtmultiplizität aus $U$ und $W$. Ein in beiden vorhandener Faktor muss im Schnitt vorkommen, da er im Untermodul $U+W\subset V$ höchstens einmal vorkommt. Die umgekehrte Inklusion folgt aus der Einbettung des Schnitts in beide Summanden.

Sei nun $W\subset V$ stabil. Angenommen, $\lambda\in s(W)$ und $\mu\notin s(W)$ für eine Überdeckung $\mu\lessdot\lambda$. Setze $I=\{\nu:\nu\le\lambda\}$ und $D=I\setminus\{\lambda,\mu\}$. Beide Mengen sind unter Verfeinerung abgeschlossen. Eine Verfeinerung eines Elements in $D$ könnte nur dann $\mu$ sein, wenn zwischen $\mu$ und $\lambda$ noch ein Element läge. Im zweidimensionalen Modul $V_I/V_D$ hat das Bild von $W\cap V_I$ nach der Schnittformel genau den Faktor $\lambda$. Es ist deshalb eine stabile Gerade, die sich mit einem Vektor $J_\lambda+fJ_\mu$ modulo $V_D$ erzeugen lässt. Seine Stabilität impliziert

$$
r_\mu\sigma f-r_\lambda f=-A_{\lambda\mu}.
$$

Das widerspricht Eigenschaft 3, angewandt auf $-f$. Somit enthält $s(W)$ sämtliche Verfeinerungen seiner Elemente. Die Schnittformel für $W\cap V_{s(W)}$ zeigt nun, dass der Schnitt denselben Rang wie beide Räume besitzt. Es folgt $W=V_{s(W)}$.

Der von einem Vektor $v$ erzeugte Unterraum ist folglich der Raum zur kleinsten unter Verfeinerung abgeschlossenen Indexmenge, die alle nichtverschwindenden Koordinaten von $v$ enthält. Die Gesamtheit der Indizes wird genau dann erreicht, wenn alle maximalen Partitionen vorkommen. Für ungerades $m$ ist dies $ (m) $. Für gerades $m$ sind es alle Zweiteilungen von $m$ in ungerade Summanden. ∎
