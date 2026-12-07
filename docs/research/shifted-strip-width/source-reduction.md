# Eine Summationsachse für alle Breiten eliminieren

Setze \(m=n-1\), \(c_{m,0}=1\) und \(c_{m,r}=2(-1)^r\binom{2m}{m-r}/\binom{2m}{m}\) für \(1\le r\le m\). Die Matching-Summe aus Proposition 6.4 enthält Produkte von drei solchen Gewichten. Für den rationalen Transformierten \(H_m(t)=\sum_{r=0}^m c_{m,r}/(t+r)\) gilt

\[
(m-t)H_m(t)+(m+t+1)H_m(t+1)=\frac{m}{t(t+1)}.
\]

Für die Herleitung setze \(b_r=(-1)^r\binom{2m}{m-r}/\binom{2m}{m}\). Dann gilt \((m+r)b_r=-(m-r+1)b_{r-1}\). Schreibe die beiden Summanden der linken Seite mit Nenner \(t+r\) und \(t+(r+1)\). Nach der Indexverschiebung heben sich die inneren Beiträge dieser Nachbargewichte auf. Die halbe Gewichtung am Nullindex liefert die rechte Seite. Bei \(t=m\) entfällt der erste Term. Damit ist \(H_m(m+1)=1/[(m+1)(2m+1)]\). Von diesem Wert aus berechnet der Kern die gesamte benötigte Liste bis \(7n\) in linear vielen Körperoperationen.

Auch die Breite besitzt einen rationalen Übergang:

\[
[t^2-(m+1)^2]H_{m+1}(t)=-(m+1)^2 H_m(t)+\frac{m+1}{2m+1}.
\]

Für alle \(0\le r\le m+1\) gilt \(((m+1)^2-r^2)c_{m+1,r}=(m+1)^2c_{m,r}\) mit Nullfortsetzung. Ferner \(\sum c_{m+1,r}=0\) und \(\sum r c_{m+1,r}=-(m+1)/(2m+1)\) durch die alternierende Binomialsummenidentität. Setze \(r^2/(t+r)=r-t+t^2/(t+r)\) ein. Für \(t=m+1\) gilt die undividierte Identität. Bei der tatsächlichen Auswertung wird jede Breite am expliziten Startwert initialisiert.

## Der zweifache endliche Ausdruck

Wähle in jedem Matching eine Kante, deren Potenzindex \(z\) eliminiert wird. Für einen Schnitt \(k\) in dieser Kante sei \(t_k=kn+\sum r_i\), wobei nur die anderen aktiven Kanten eingehen. Der zugehörige Nenner ist \(z+t_k\). Alle \(t_k\) sind positiv und streng geordnet: Zwischen benachbarten Schnitten ändert höchstens eine andere Kante ihren Status. Daher ist die Zunahme mindestens \(n-(n-1)=1\). Für die Schnitte \(J\) dieser Kante gilt also ohne Doppelpole

\[
\sum_{z=0}^{n-1}\frac{c_{m,z}}{\prod_{k\in J}(z+t_k)}
=\sum_{k\in J}H_m(t_k)\prod_{j\in J\setminus\{k\}}(t_j-t_k)^{-1}.
\]

Außerhalb von \(J\) bleiben die ursprünglichen Nenner. Die Faktoren \(kn\) sind von den Potenzindizes unabhängig. Der SDK-Aufruf `countSixRowTableauxByMoments(n)` führt diese Rechnung aus. Je Primkörper benötigt er einschließlich Vorbereitung \(O(n^2)\) Körperoperationen bei fester Höhe sechs und \(O(n)\) Arbeitsspeicher. Bei der CRT-Rekonstruktion steigt die Zahl der Felder mit der Bitlänge der Zählwertschranke. An Breite 401 ergeben 209 Primkörper auch über diese zweite Quellform denselben 1821-stelligen Integer. Die Übereinstimmung mit der rekonstruierten Breitenrekurrenz ist dort somit vollständig ganzzahlig aus zwei fachlich verschiedenen Quellen geprüft.

## Grenzen zweier weiterer Beweisansätze

Für das vorzeichenbehaftete **gesamte** Pfaffian-Summenglied \(T(n,x,y,z)\) wurde eine gemeinsame Teleskopierung gesucht. Als Fluss in Richtung \(i\) wurden \(T(n,x,y,z)U_i(x,y,z)+T(n+4,x,y,z)V_i(x,y,z)\) zugelassen. Alle sechs Polynome besitzen Gesamtgrad höchstens vier, ihre Koeffizienten dürfen je untersuchter Breite frei variieren. Die zu prüfende Innenidentität lautet \(\sum_{j=0}^4p_j(n)T(n+j,\mathbf{x})=\sum_i\Delta_i G_i(n,\mathbf{x})\). Bei \(n=17,19\) ergeben die linearen Systeme modulo 1000000007 jeweils Rang **210**, mit der rechten Seite **211**. Beide Matrizen haben vollen Spaltenrang. Dies schließt eine rationale Lösung in dieser Klasse an beiden geprüften Breiten aus, schon ohne Randbedingungen. Die Reduktion auf zwei freie Indizes liefert eine andere Klasse möglicher Flüsse.

Die rationale Diagonaldarstellung aus Abschnitt 6.2 derselben Quelle liefert eine weitere Kontrolle. Für jedes Erst-/Letztvorkommenskelett werden die Lücken nach ihrer aktiven Buchstabenmenge gewichtet. Bei sechs gleichen Variablen summiert die exakte Zustandsrechnung alle Vorzeichen zu \(R(t,\ldots,t)=t^{12}/(1-t)^6\). Auf dem vollständigen Diagonalkoeffizienten wirkt \(D=(\sum_i x_i\partial_{x_i})/6\) durch Multiplikation mit dem Index. Ein Laurent-Ausdruck für die zu prüfende Diagonale ist daher \(\sum_j p_j(D)(x_1\cdots x_6)^{-j}R\). Seine Spezialisierung auf gleiche Variablen hat für Gesamtgrad \(k\ge12\) den Koeffizienten \(\sum_j p_j(k/6)\binom{k+6j-7}{5}\). Dieses Polynom in \(k\) ist nicht null: Bei 120 ist sein Rest modulo 1000000007 gleich **688251670**. Eine Darstellung des Laurent-Ausdrucks ausschließlich durch Variablenpermutations-Differenzen und endlich viele Korrekturmonome scheidet aus. Eine Diagonalbeweismethode muss weitere Terme, etwa Differenzen von Euler-Ableitungen, berücksichtigen.

Beide Rang- und Spezialisierungsrechnungen sind mit NumPy und SymPy lokal ausführbar.

```sh
python3 -I docs/research/shifted-strip-width/source_obstructions.py
```

## Literaturabgleich am 7. Dezember 2026

Die Suche nach der Anfangsfolge 1,1,32,5741,3142704, nach der Kombination Ordnung vier / Grad 46 und nach den Faktoren \((8n-3)/(6n-1)\) sowie \(9584n^5+12658n^4+\cdots\) fand keine Publikation desselben Operators für **feste sechs Zeilen und variable Breite**. [OEIS A181196](https://oeis.org/A181196) enthält bekannte Anfangswerte. [Sun](https://arxiv.org/abs/1506.07256) behandelt auch konstante Koeffizienten für variable Höhe bei fester Breite. Die [Arbeit von Kauers und Koutschan](https://cs.uwaterloo.ca/journals/JIS/VOL26/Koutschan/kout4.html) nennt die vier- und fünfzeiligen Nachbarfälle. Diese Suche gibt keinen vollständigen Prioritätsnachweis.
