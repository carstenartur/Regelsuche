# Algebraische Struktur des Sieben-Zeilen-Kandidaten

Sei \(u\) die eindeutig durch [den gefundenen Operator](seven-operator.tsv) und die fünf Startwerte \(1,1,64,33461,69705920\) definierte Folge, beginnend bei \(n=1\). Sei \(a\) die [bewiesene Sechs-Zeilen-Zählfolge](proof.md). Dann gelten zwei Aussagen.

1. Jede homogene lineare Rekurrenz von \(u\) über \(\mathbb Q(n)\) hat mindestens Ordnung fünf, auch falls sie erst ab einer beliebig späten Breite gilt. Unter den polynomialen Rekurrenzen der Ordnung fünf ist 94 der kleinste mögliche Maximalgrad.
2. Für jede positive Breite gilt die **Verbindung mit der sechsten Zeile**

   $$
   D(n)\,[u_{n+1}+u_n]=\binom{7n}{n}\sum_{j=0}^3 P_j(n)\,a_{n+j}.
   $$

   Die [fünf ganzzahligen Polynome](seven-from-six.tsv) haben Grad 43. Es gilt \(D(n)>0\) für \(n\ge1\).

Für die tatsächlich gezählten Sieben-Zeilen-Werte \(A_7(n)\) folgt daraus eine äquivalente Beweisaufgabe. Es genügt, die zweite Identität direkt aus der Zählformel für \(A_7\) zu beweisen. Dann lässt \(A_7(1)=u_1\) per Induktion auf \(A_7(n)=u_n\) für jede Breite schließen. Der folgende Beweis verwendet bei sieben Zeilen ausschließlich die Kandidatenrekurrenz und ihre Startwerte.

## Fünf rationale Faktoren

Mit \((Ey)_n=y_{n+1}\), dem Operator \(L=\sum_{j=0}^5p_j(n)E^j\) und \(q_i\in\mathbb Q(n)\) gilt

$$
L/p_5=(E-q_5)(E-q_4)(E-q_3)(E-q_2)(E-q_1),\qquad q_1=-1.
$$

Der [Prüfer](verify_seven_structure.py) multipliziert die [Zähler und Nenner](seven-factors.tsv) mit \(Ef(n)=f(n+1)E\) exakt aus und vergleicht jeden Koeffizienten mit \(p_j/p_5\). Die Faktorgrade sind 0, 19, 53, 93 und 127. Ihre Grenzwerte für \(n\to\infty\) sind \(-1,7^7/5^5,7^7/3^6,-7^7/3^3,7^7\). Nach Verschiebung \(n=1+t\) besitzen alle Koeffizienten jedes Faktorpolynoms dasselbe strikte Vorzeichen. Dies gilt auch für den Führungskoeffizienten \(p_5\). Alle benutzten Faktoren sind somit an jedem positiven ganzzahligen Index endlich und von null verschieden.

Die Faktorsuche wurde von den fünf charakteristischen Wurzeln geleitet. Für die passenden ungeraden Partitionen \(\lambda\) von 7 wurden Produkte aus einem rationalen Vorfaktor und \((7n)!/\prod_{k\in\lambda}(kn)!\) untersucht, für die beiden negativen Wurzeln zusätzlich mit \((-1)^n\). Nach jeder erfolgreichen Rechtsdivision wurde die Suche am Quotienten wiederholt. Der ausmultiplizierte Produktnachweis gilt unabhängig von der Wahl dieses Suchraums.

## Untergrenze ohne Beschränkung der Koeffizientengrade

Setze \(b_0=u\) und \(b_j=(E-q_j)b_{j-1}\) für \(1\le j\le4\). Dann ist \(E b_4=q_5 b_4\) und die fünf Startwerte ergeben

$$
b_4(1)=\frac{46348318629045288445}{81809712748}\ne0.
$$

Daher ist \(b_4\) auch an jeder folgenden Breite ungleich null. Wir betrachten Folgen bis auf Gleichheit ab einem beliebigen Index. Sind \(b_{i+1},\ldots,b_4\) bereits über \(\mathbb Q(n)\) unabhängig, müsste eine Darstellung \(b_i=\sum_{j>i}r_j b_j\) nach Verschieben die Gleichungen

$$
q_{i+2} E r_{i+1}-q_{i+1}r_{i+1}=1,\qquad
q_{j+1} E r_j-q_{i+1}r_j=-E r_{j-1}\quad (j>i+1)
$$

erfüllen. Die folgende Tabelle enthält die Resultate der exakten Koeffizientenelimination. Ein angegebener Restgrad bezeichnet ein von null verschiedenes Restpolynom. Die qualitativen Aussagen sind unter nichtverschwindender rationaler Skalierung invariant.

| Schicht | Erzwungene Gleichung | Grad des gemeinsamen möglichen Nenners | Ergebnis |
|---|---|---:|---|
| \(b_3\) | \(q_5 E r-q_4r=1\) | 112 | Restgrad 331 |
| \(b_2\) | \(q_4 E r-q_3r=1\) | 76 | Restgrad 221 |
| \(b_1\) | \(q_3 E s-q_2s=1\) | – | Eindeutige Lösung \(s\), gekürzte Zähler- und Nennergrade 37 |
| \(b_1\), nächste Gleichung | \(q_4 E r-q_2r=-Es\) | 67 | Restgrad 185 |
| \(b_0\) | \(q_2 E r-q_1r=1\) | 10 | Restgrad 28 |

**Vollständigkeit der rationalen Lösungssuche.** Nach Nennerbeseitigung hat jede Gleichung die Form \(f E r+g r=h\) mit polynomialer rechter Seite. Für einen monischen irreduziblen Faktor \(F(n+j)\) bezeichne \(e_j\) seine Polordnung in \(r\), mit null an regulären Stellen. Die Polordnungen beider Summanden müssen bei jedem Pol übereinstimmen. Mit \(\alpha_j=v_{F(n+j)}(f)\) und \(\beta_j=v_{F(n+j)}(g)\) folgt \(e_j\le e_{j-1}+\beta_j\) und \(e_{j-1}\le e_j+\alpha_j\). Da nur endlich viele Pole auftreten, gilt

$$
e_j\le \min\left(\sum_{k\le j}\beta_k,\sum_{k>j}\alpha_k\right).
$$

Das Produkt über die Verschiebungsorbits und diese Exponenten ist ein Universalnenner \(H\). Der Prüfer gruppiert die monischen irreduziblen Faktoren über ganzzahlige Verschiebungen wie beim [Sechs-Zeilen-Beweis](minimal-order.md). Eine Lösung muss \(r=V/H\) erfüllen. Weil die beiden Faktorgrenzwerte verschieden sind, hat \(q_j E r-q_i r\) denselben Grad im Unendlichen wie ein nichtverschwindendes \(r\). Alle rechten Seiten in der Tabelle haben dort Grad null. Also gilt \(\deg V\le\deg H\).

Nach Multiplikation mit \(H(n)H(n+1)\) wird \(V=n^j\) auf \(fH(n)(n+1)^j+gH(n+1)n^j\) abgebildet. Der Prüfer kontrolliert, dass die beiden führenden Koeffizienten bei \(j=0\) nicht wegfallen. Daher haben die Bilder aufeinanderfolgender Monome strikt aufsteigende Grade. Elimination vom höchsten Grad nach unten prüft den vollständigen polynomialen Raum. Ein nichtverschwindender Rest schließt eine rationale Lösung aus. Die in der dritten Zeile berechnete Lösung wird durch Einsetzen bestätigt. Die Differenz zweier verschiedener Lösungen müsste \(E v/v=q_2/q_3\) erfüllen. Für rationales \(v\ne0\) ist der Grenzwert links eins, rechts verschieden von eins.

Damit scheitert jeder der vier Darstellungsschritte. Die fünf Schichten sind über \(\mathbb Q(n)\) unabhängig. Der Übergang von \(u,Eu,\ldots,E^4u\) zu den Schichten ist dreieckig mit Einsen auf der Diagonalen. Dies erzwingt die behauptete Mindestordnung. Der monische Operator dieser Ordnung ist eindeutig, denn die Differenz zweier verschiedener monischer Operatoren wäre ein Annullator kleinerer Ordnung. Die sechs ganzzahligen Koeffizientenpolynome des gespeicherten Operators haben in \(\mathbb Q[n]\) gemeinsamen Teiler eins und alle Grad 94. Deshalb ist jeder polynomiale Operator der minimalen Ordnung ein polynomiales Vielfaches und hat mindestens Grad 94.

## Nachweis der Verbindung für alle Breiten

Schreibe \(C_n=\binom{7n}{n}\) und \(W_n=C_n\sum_{j=0}^3 P_j(n)a_{n+j}/D(n)\). Die verschobene Sechs-Zeilen-Basis \(C_n a_n,\dots,C_n a_{n+3}\) ist unter \(E\) abgeschlossen. Bei jedem Schritt multipliziert der Prüfer die verschobenen rationalen Gewichte mit

$$
\frac{C_{n+1}}{C_n}=\frac{\prod_{j=1}^7(7n+j)}{(n+1)\prod_{j=1}^6(6n+j)}
$$

und ersetzt \(a_{n+4}\) durch die bereits bewiesene Sechs-Zeilen-Rekurrenz. Wendet er auf \(W\) in dieser Darstellung nacheinander \(E-q_2,\ E-q_3,\ E-q_4,\ E-q_5\) an, verschwinden alle vier rationalen Koeffizienten identisch. Dies ist eine Identität in \(\mathbb Q(n)\). Die ursprünglichen Nenner, der Sechs-Zeilen-Führungskoeffizient und \(D\) sind bei jeder Breite \(n\ge1\) von null verschieden. Für \(W\) und \((E+1)u\) gilt daher dieselbe monische Rekurrenz vierter Ordnung an allen positiven Breiten. Der direkte Vergleich bei \(n=1,2,3,4\) liefert in beiden Fällen \(2,65,33525,69739381\). Das beweist die Identität für alle \(n\ge1\).

Die Verbindungskoeffizienten wurden aus den beiden faktorisierten Operatoren durch einen rationalen Basiswechsel konstruiert. Die normalisierte Viererschicht der Siebenerfolge ist \(b_1,\ldots,b_4\). Für die Sechserfolge multipliziert man die Schicht \(j\) durch \(C_{n+j}\), für \(j=0,\ldots,3\). Auf diese Weise haben beide Systeme über ihrer Diagonalen Einsen. Das Gleichsetzen der verschobenen Darstellungen liefert rationale Gleichungen für eine obere Dreiecksmatrix. Ihre erste Zeile nach Auflösen der Sechserschichten ergibt die gespeicherten \(P_j/D\). Für die Kontrolle der Schlussfolgerung genügen diese fünf Polynome und die beiden Operatoren.

## Reproduktion

Der folgende Lauf benötigt Python und SymPy. Python-FLINT beschleunigt die Polynomoperationen. Zwei Negativkontrollen verändern getrennt den konstanten Term von \(p_0\) und von \(P_0\) um eins und verlangen jeweils einen nichtverschwindenden Rest.

```sh
python3 -I docs/research/shifted-strip-width/verify_seven_structure.py
```
