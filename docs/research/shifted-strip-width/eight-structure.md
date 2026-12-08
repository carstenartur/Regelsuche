# Sechs Faktoren und Minimalität des Acht-Zeilen-Operators

Sei $E u(n)=u(n+1)$. Der [Operator](eight-operator.tsv) und die sechs Startwerte $1,1,128,195025,1546100352,40820345224064$ definieren eindeutig eine Folge $u$ ab Breite eins. Die [Quellrechnung für feste Höhen](odd-partition-theorem.md) und ihr [exakter Nachweis für acht Zeilen](odd-width-results.md) identifizieren sie mit den tatsächlichen Tableauzahlen $A_8$. Für diese Zählfolge ist die kleinste Ordnung einer homogenen linearen Rekurrenz über $\mathbb Q(n)$ **sechs**, auch bei beliebig spätem Start. Bei dieser Ordnung ist **147** der kleinste mögliche Maximalgrad polynomialer Koeffizienten.

## Exakte Zerlegung aus sechs Multinomialfolgen

Für eine Partition $\lambda$ von 8, ein Vorzeichen $\epsilon$ und eine rationale Funktion $g$ setze

$$
y(n)=\epsilon^n\frac{(8n)!}{\prod_{a\in\lambda}(an)!}\,g(n),\qquad q(n)=\frac{y(n+1)}{y(n)}.
$$

Die [Faktortabelle](eight-factors.tsv) gibt für jeden Faktor Partition, Vorzeichen und die beiden Polynome von $g$ an. Die Koeffizienten stehen in aufsteigender Potenzreihenfolge. Für die Rekonstruktion des Quotienten $q$ genügt jedes von null verschiedene konstante Vielfache von $g$.

| Faktor von rechts | Partition | Vorzeichen | Grade von Zähler und Nenner von $g$ | Grad von Zähler und Nenner von $q$ |
|---:|---|---:|---|---:|
| 1 | 7+1 | − | 1, 1 | 8 |
| 2 | 5+3 | − | 14, 14 | 22 |
| 3 | 5+1+1+1 | + | 33, 36 | 47 |
| 4 | 3+3+1+1 | + | 62, 64 | 93 |
| 5 | 3+1+1+1+1+1 | − | 92, 102 | 150 |
| 6 | 1+1+1+1+1+1+1+1 | + | 123, 151 | 201 |

Die Polynome wurden durch sukzessive rationale Lösungssuche nach Ausklammern des jeweiligen Multinomialfaktors gewonnen. Der Prüfer expandiert die nichtkommutative Faktorisierung in $\mathbb Q(n)[E]$ mit $E f(n)=f(n+1)E$ und vergleicht jeden der sieben Koeffizienten mit dem ursprünglichen Operator $L$:

$$
L/p_6=(E-q_6)(E-q_5)(E-q_4)(E-q_3)(E-q_2)(E-q_1).
$$

Zwei unabhängige elementare Lösungen des gesamten Operators sind

$$
(-1)^n\binom{8n}{n}\frac{9n-2}{8n-1},\qquad
(-1)^n\binom{8n}{3n}\frac{n-2}{8n-1}.
$$

Ihr Unterschied im exponentiellen Wachstum folgt aus den verschiedenen Quotientengrenzwerten. Die zweite Lösung hat bei Breite zwei eine Nullstelle. Ihr direkter Nachweis dividiert ausschließlich durch den von null verschiedenen Multinomialterm und gilt dadurch auch an dieser Breite. Die späteren Faktoren gehören jeweils zum Operator nach Abdivision der rechts von ihnen stehenden Faktoren. Ihre Grenzwerte sind $\epsilon\,8^8/\prod_{a\in\lambda}a^a$ und paarweise verschieden.

## Beweis der Mindestordnung

Setze $b_0=u$ und $b_i=(E-q_i)b_{i-1}$ für $1\le i\le5$. Die sechs Startwerte liefern

$$
b_5(1)=\frac{60736450288609757910156431141649956}{17495671335533426099}.
$$

Die Zähler und Nenner aller $q_i$ sowie $p_6$ haben für $n\ge1$ jeweils konstantes Vorzeichen. Dies prüft das Programm durch Translation $n=1+x$ und den gleichen strikten Koeffizientensinn innerhalb jedes Polynoms. Wegen $E b_5=q_6b_5$ bleibt die letzte Schicht für alle positiven Breiten von null verschieden.

Wären die bereits unabhängigen Schichten $b_i,\ldots,b_5$ um $b_{i-1}$ erweiterbar, ohne die Dimension zu vergrößern, so gäbe es $b_{i-1}=\sum_{k=i}^5 r_k b_k$ mit rationalen Funktionen $r_k$. Koeffizientenvergleich nach Anwendung von $E-q_i$ erzwingt $q_{i+1} E r_i-q_i r_i=1$ und anschließend $q_{k+1} E r_k-q_i r_k=-E r_{k-1}$. Die vollständige Nenner- und Gradschranke sowie die exakte Elimination dafür sind im [Beweis für sieben Zeilen](seven-structure.md) hergeleitet. Verschiedene Faktorgrenzwerte sichern die Eindeutigkeit einer vorhandenen rationalen Lösung. Alle in der Tabelle angegebenen Restgrade stammen von Rechnungen über $\mathbb Q$.

| $q_i$ | Faktor vor dem gesuchten verschobenen $r$ | Grad des gemeinsamen möglichen Nenners | Ergebnis |
|---:|---:|---:|---|
| 5 | 6 | 184 | Restgrad 534 |
| 4 | 5 | 128 | Restgrad 370 |
| 3 | 4 | 77 | exakte Lösung |
| 3 | 5 | 121 | Restgrad 325 |
| 2 | 3 | 35 | Restgrad 103 |
| 1 | 2 | 15 | exakte Lösung |
| 1 | 3 | 35 | Restgrad 96 |

Damit bleiben alle sechs Schichten über $\mathbb Q(n)$ unabhängig. Der Übergang von $u,Eu,\ldots,E^5u$ zu diesen Schichten ist dreieckig mit Diagonale eins. Das beweist die Mindestordnung auch für Identitäten, die erst ab einer späteren Breite gelten sollen. Zwei verschiedene monische Operatoren dieser Ordnung hätten einen nichtverschwindenden Annullator kleinerer Ordnung als Differenz. Da die sieben Koeffizientenpolynome des gespeicherten Operators über $\mathbb Q[n]$ den größten gemeinsamen Teiler eins haben, ist jeder polynomiale Annullator dieser Ordnung ein polynomiales Vielfaches. Der Maximalgrad ist daher mindestens 147.

## Identität zwischen acht und sieben Zeilen

Sei $r(n)/s(n)$ der gekürzte Quotient $y(n+1)/y(n)$ der zweiten elementaren Lösung mit der Partition $5+3$. Die beiden ganzzahligen Polynome haben zusammen Inhalt eins und $s$ hat positiven Leitkoeffizienten. Für jede positive Breite gilt

$$
D(n)\,[s(n)A_8(n+1)-r(n)A_8(n)] =
\binom{8n}{n}\sum_{j=0}^4 P_j(n)A_7(n+j).
$$

Die [sechs ganzzahligen Polynome](eight-from-seven.tsv) haben Grad 83 für $D$ und jeweils Grad 91 für $P_0,\ldots,P_4$. Ihr größter Koeffizient benötigt 327 Bit. Sie wurden durch simultane modulare Interpolation der beiden Zählquellen rekonstruiert. Dabei lieferten 50 Primkörper den ganzzahligen Vektor und zwei zurückgehaltene Primkörper identische normierte Werte.

Der [Brückenprüfer](verify_eight_from_seven.py) dividiert den Achteroperator rechts durch $E-r/s$. Der Rest ist identisch null. Folglich erfüllt $A_8(n+1)-(r/s)A_8(n)$ den Quotientenoperator fünfter Ordnung. Die rechte Seite der angezeigten Gleichung, geteilt durch $D(n)s(n)$, wird in der Basis $\binom{8n}{n}A_7(n+j)$ für $j=0,\ldots,4$ dargestellt. Bei jedem Verschieben kürzt der Prüfer den Quotienten benachbarter Binomialkoeffizienten und reduziert $A_7(n+5)$ durch den bewiesenen [Sieben-Zeilen-Operator](seven-rows.md). Nach Anwendung desselben Quotientenoperators verschwinden die fünf resultierenden rationalen Koeffizienten identisch.

Für $n\ge3$ sind die Nenner und die Führungskoeffizienten regulär. Die fünf Anfangsfenster $n=3,\ldots,7$ liefern dieselben Werte. Bei $n=2$ verschwindet $s(n)$. Für $n=1,2$ prüft das Programm daher die angezeigte Gleichung direkt in ihrer ganzzahligen Form. Als Negativkontrolle erhöht es den konstanten Term von $P_0$ um eins, wodurch die symbolische Reduktion einen nichtverschwindenden Rest liefert.

Der Strukturprüfer benötigt Python und SymPy, der Brückenprüfer zusätzlich python-flint. Eine Negativkontrolle erhöht den konstanten Term von $p_0$ um eins und verlangt ein Scheitern des Operatorvergleichs.

```sh
python3 -I docs/research/shifted-strip-width/verify_eight_structure.py
python3 -I docs/research/shifted-strip-width/verify_eight_from_seven.py
```
