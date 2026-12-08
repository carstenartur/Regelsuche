# Polfreiheit des Sieben-auf-sechs-Zertifikats

Die Quellrechnung verwendet $m=n-1$ und die Gitterpunkte $0\le s\le m$. Für jedes ganzzahlige $n\ge257$ sind die in der [Elimination der beweglichen Momente](seven-moving-bridge.md) verwendeten Auswertungen definiert. Für $1\le n\le256$ prüft eine [unabhängige Ganzzahlrechnung](seven-small-widths.md) die ursprüngliche Identität unmittelbar. Die Grenze 256 ist eine obere Schranke für mögliche Ausnahmebreiten.

## Von rationalen Funktionen zu Gitterungleichungen

Für jeden gekürzten Nenner prüft das [Spezialisierungsprogramm](verify_seven_specializations.py) die Darstellung

$$
 Q(n,s)=C(n)\prod_{k,j}(s-kn-j)^{m_{k,j}}.
$$

Zur Bestimmung der Kandidaten zerlegt es zunächst $Q(1009,s)$ über den ganzen Zahlen. Anschließend dividiert es **den ursprünglichen Nenner** in $\mathbb Z[n,s]$ durch das gesamte vorgeschlagene Produkt. Es verlangt Rest null und einen von $s$ unabhängigen Quotienten. Für jeden irreduziblen Faktor von $C(n)$ haben nach der Substitution $n=16+x$ alle von null verschiedenen Koeffizienten dasselbe Vorzeichen und der konstante Term ist von null verschieden. Diese beiden exakten Rechnungen rechtfertigen die Spezialisierung für beliebig große Breiten.

Ein Pol $s=kn+j$ liegt für jedes $n\ge16$ links vom Intervall, falls $k\le0$ und $16k+j<0$. Er liegt rechts davon, falls $k\ge1$ und $16(k-1)+j\ge0$. Bei einem Argument $an+b+\varepsilon s$ wendet der Prüfer diesen Test auf $\varepsilon [(k-a)n+j-b]$ an. Für feste Randargumente mit $\varepsilon=0$ prüft er das streng gleichbleibende Vorzeichen von $(k-a)n+j-b$. Dieselbe lineare Prüfung sichert paarweise verschiedene Pole in jeder Partialbruchzerlegung. Ein Residuum hat dann den regulären Nenner $Q'_s(n,kn+j)$.

| Teilrechnung | Eingesetzte Argumente und Randbehandlung |
| --- | --- |
| Ursprüngliche Pfaffian-Koeffizienten | Bei Breite $w=n+j$ gilt $0\le s<w$. Die in $s/w$ auftretenden Pole sind von null verschiedene ganze Zahlen. Am Ursprung sind alle Koeffizienten regulär. Die zusätzlichen oberen Summanden $s=n,\ldots,n+j-1$ liegen ebenfalls im Quellintervall. |
| Erste partielle Summation | Alle zwölf Einzelgewichte, beide verschobenen Primitiven $G_h^+$, die beiden $G_h(s)$ auf dem Gitter und zusätzlich $G_h(n)$ werden geprüft. Die unmittelbaren Momentinkremente verwenden $u=2n+s,v=4n+s,w=2n-s$, also stets $u,v,w\ge n+1$. |
| Breiten- und Argumenttransporte | Die Prüftabelle enthält Differenzen, Quotienten und inverse Quotienten in allen drei Richtungen bis zur maximalen Breitenverschiebung drei. In den einzelnen Rechenschritten wird nach $a$ Breitenverschiebungen der Argumentwert $t_0+h a$ verwendet, $h\in\{2,4\}$, $t_0\ge n+1$. Damit ist er auch nach Erhöhung der Referenzbreite strikt größer als $m+a+1$. Die Faktoren $t,t+1,t-m,t+m+1,2m+1$ und $t^2-(m+1)^2$ sind an den jeweiligen Stellen von null verschieden. |
| Koeffizienten $C_1,C_2$ | Geprüft werden beide gesammelten $C_1$-Terme, die fünf rationalen $C_2$-Funktionen $G,G^+,q_f,q_0,q_u$, der Zusatzrand von $C_2$ und seine vier Transportwerte. Der Pivot $d-4n-14$ des vorgelagerten Gosper-Schritts ist für $0\le d\le15,\ n\ge16$ streng negativ. Die $C_2$-Residuen von $q_0,q_f$ werden auf Kollisionen und auf zulässige Momentargumente geprüft. |
| Einseitige Reflexionen | Für den äußeren Rohkoeffizienten gelten $s,-4n-s$, für den inneren $s,-2n-s$. Symmetrische Summanden und ihre Primitiven werden auf $0\le s\le m$ benötigt. |
| Bilaterale Faltung | Der Koeffizient $\psi$ wird an $s,-s,-2n-s,-2n$ geprüft. Dies deckt insbesondere $\psi(-2n)$ im Randterm ab. Für jeden Pol $p$ prüft das Programm die Momente mit Argumenten $-p$ und $2n+p$. Die einseitigen Reflexionen benötigen entsprechend $-p$ und $hn+p$ mit $h=2,4$. |
| Letzte partielle Summation | Für jede Höhe $h=2,4$ wird der gekürzte Einzelterm $B_h(s)$ auf dem gesamten Gitter bis $s=m$ geprüft. In ihm hebt der Faktor $s-n+1$ den möglichen Pol von $T_h(s+1)$ am letzten Gitterpunkt auf. Die Randformel verwendet dort $T_h(m)$ und $B_h(m)$. Die verbleibende skalare Funktion wird nochmals nach der Subtraktion beider $B_h$ untersucht. |

Die Normierung benutzt $n^4$, Fakultäten positiver Argumente und positive Binomialkoeffizienten. Für den festen Momenttransport wird bei einem negativen Argument zunächst $H(t)=H(-t)+R(t)$ verwendet. Auf der positiven Seite liegen sämtliche Endargumente $kn+j$ und alle Zwischenschritte ab $kn$ mindestens bei $n$, mit $1\le k\le6$. Der Vorwärtsschritt hat Nenner $t(t+1)(t+n)$, der Rückwärtsschritt $(t-1)t(t-n)$. Ein Rückwärtsschritt wird nur mit $t\ge n+1$ ausgeführt. Der Sonderwert $H(n)=1/[n(2n-1)]$ ist für alle positiven Breiten definiert. Dieselbe Abschätzung gilt bei einem festen Quellrand der Breite $n+j$ mit den dortigen Einheitsverschiebungen. Der Transport zwischen zwei benachbarten Referenzbreiten verwendet für $k=1$ die geschlossene Randformel. Für $k\ge2$ ist $t\ge2(n+j)>n+j$ am jeweiligen Breitenwechsel.

## Vollständiges Polinventar

Das [Inventar](seven-specializations.tsv) erfasst **77 benannte Funktionen, 121 verschiedene affine Polgeraden und 14 verschiedene irreduzible reine Breitenfaktoren**. Alle affinen Faktoren kommen in jedem einzelnen Nenner höchstens einmal vor. Ihre Steigungen liegen zwischen $-6$ und $4$, ihre Verschiebungen zwischen $-15$ und $15$. In den beiden Rohkoeffizienten liegen 40 bzw. 74 Pole, im bilateralen Koeffizienten 41 und im neutralen Rest 112. Vor der Addition besitzen die beiden letzten Randkorrekturen $B_2$ und $B_4$ 93 bzw. 63 Pole.

Für diese 77 Funktionen gilt bereits die stärkere einheitliche Schranke **$n\ge16$**. Bei $n=15$ fallen im neutralen Rest die verschiedenen Pole $s=n+14$ und $s=2n-1$ zusammen. Dies begründet die Grenze für das symbolische Inventar mit getrennten Residuen. Die direkte Quellprüfung bis 256 umfasst auch diese Breite.

## Reproduktion

Der Prüfer benötigt Python, SymPy und python-flint. Ohne Zwischendatei rekonstruiert er die beweglichen Zertifikate aus der Brückentabelle. Ein zuvor symbolisch erzeugter Export kann mit `--components DATEI` wiederverwendet werden. Die Option `--inventory DATEI` gibt zu jeder benannten Funktion ihre Argumentabbildungen, alle affinen Polgeraden mit Vielfachheiten sowie alle reinen Breitenfaktoren aus. Bei den Argumenten bedeutet ein Tripel `a,b,e` den Ausdruck $an+b+es$, bei den Polen bedeutet `k,j,m` den Faktor $(s-kn-j)^m$. Die Koeffizienten der reinen Breitenfaktoren stehen in aufsteigender Potenzreihenfolge. Ein Bindestrich kennzeichnet eine leere Faktorliste. Der skalare Inhalt eines Nenners hat keinen Einfluss auf seine Nullstellen.

```sh
python3 -I docs/research/shifted-strip-width/verify_seven_specializations.py --inventory seven-domain.tsv
```

Vier Kontrollen setzen gezielt einen reinen Breitenpol bei 258, einen Pol ausschließlich auf dem reflektierten Gitter, zwei bei Breite 258 zusammenfallende Partialbruchpole und ein singuläres Cauchy-Argument ein. In jedem Fall muss der entsprechende Test abbrechen.
