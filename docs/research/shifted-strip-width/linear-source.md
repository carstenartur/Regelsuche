# Die Sechs-Zeilen-Zahl als einfache endliche Summe

Proposition 6.4 des [Pfaffian-Manuskripts](https://doi.org/10.5281/zenodo.24724638) liefert für die Zahl der Füllungen eine Summe über drei Potenzindizes und 15 Matchings. Für die feste Höhe sechs lässt sich diese Formel auf eine einzige Summe mit genau 15 rationalen Termtypen reduzieren. Der Beweis verwendet ausschließlich die Quellform und gilt bei jeder ganzen Breite \(n\ge2\). Für \(n=1\) setzt die Zahlenfolge nach der OEIS-Konvention \(a_{6,1}=1\). Die Zählformel des Manuskripts gilt für \(n\ge2\).

## Die 90 signierten Anordnungen

Bezeichne die drei Kanten eines Matchings mit 1, 2 und 3. Für ihre normierten Potenzen schreibe \((x,y,z)=(r,s,u)/n\). Ein Zustand \(v\in\{0,1,2\}^3\) zählt, wie viele der beiden Endpunkte jeder Kante bereits erschienen sind. Ein Vertauschen verschiedener Endpunkte kehrt das Vorzeichen um. Beim Anhängen eines Endpunkts der Kante \(j\) ist die Zahl zusätzlicher Inversionen \(\sum_{k>j}v_k\). Für \(X=(x,y,z)\) sei daher \(G(0)=1\) und

\[
G(v)=\frac{\sum_{j:v_j>0}(-1)^{\sum_{k>j}v_k}G(v-e_j)}
{|v|+\sum_{j:v_j=1}X_j}.
\]

Der Nenner ist der ursprüngliche Schnittnenner bei diesem Präfix. Die 90 Endpunktreihenfolgen entsprechen den 15 Matchings mit jeweils sechs Kantenbeschriftungen. Die Summe über die Potenzen hat drei identische diskrete Gewichte. Beschriftungen können deshalb gemittelt werden. Einschließlich der ursprünglichen Schnittzähler \(1\cdots6\) ist der symmetrische Kern \(K=6!G(2,2,2)/3!\).

Sein vollständig gekürzter Nenner ist

\[
\prod_{i=1}^3(X_i+1)(X_i+3)(X_i+5)
\prod_{1\le i<j\le3}(X_i+X_j+2)(X_i+X_j+4).
\]

Insbesondere verschwindet der ursprünglich mögliche Dreifachterm \(3+x+y+z\) aus dem Nenner. Für allgemeine \(y,z\) sind die sieben einfachen Pole in \(x\) gleich \(-1,-3,-5,-2-y,-4-y,-2-z,-4-z\). Durch Vertauschen von \(y,z\) in der äußeren Doppelsumme lassen sich die letzten beiden Residuen mit denen an \(-2-y,-4-y\) zusammenfassen. Eine weitere Partialbruchzerlegung in \(z\) ergibt die 15 Zeilen der Tabelle im [Java-Kern](../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/LinearShiftedStripMoments.java). Der [symbolische Prüfer](verify_linear_poles.py) berechnet den Kern aus dem Zustandsübergang, prüft Einfachheit, Vollständigkeit und Echtheit beider Partialbruchzerlegungen in rationalen Funktionenkörpern und vergleicht jedes resultierende Koeffiziententupel exakt mit dieser Java-Tabelle.

## Auswertung auf dem diskreten Träger

Schreibe \(D(y)=(y-3)(y-1)(y+1)(y+3)(y+5)\). Jede Tabellenzeile \((a,b,c,d,P)\) kodiert ein Polynom \(P\) in aufsteigender Potenzreihenfolge. Mit den [Gewichten und Transformierten](#herleitung-der-momentenrelationen) gilt

\[
a_{6,n}=\frac{(6n)!n^2}{6!(n!)^6}
\sum_{s=0}^{n-1}\frac{c_{n-1,s}}{D(s/n)}
\sum_{(a,b,c,d,P)}
 P(s/n)H_{n-1}(an+bs)H_{n-1}(cn+ds).
\]

Jede der beiden eliminierten Potenzsummen trägt einen Faktor \(n\) zur Vorfaktorisierung bei. Bei \(0\le s<n\) bleiben die fünf Faktoren von \(D\) von null verschieden. Wenn \(s=u\), fallen vor der zweiten Eliminierung zwei formale \(x\)-Polstellen zusammen. Die einzeln gekürzten gemischten Residuen besitzen keine Pole bei \(y=z\). Ihre möglichen zusätzlichen Nenner sind \(y-z\pm2\), \(y+z+2\) und \(y+z+4\), die auf dem gesamten Träger regulär sind. Damit gilt die rationale Identität dort durch Spezialisierung einschließlich der Diagonale. Sämtliche ausgewerteten \(H\)-Argumente liegen in \([n,5n]\) oder \([-3n,-n]\), außerhalb ihrer Pole.

Auf dem positiven Intervall startet die Rekursion bei \(H_{n-1}(n)=1/[n(2n-1)]\). Auf dem negativen Intervall berechnet der Kern \(H_{n-1}(-n)\) zuerst aus der Definition und läuft dann rückwärts. Für Primzahlen \(p>8n\) sind alle verwendeten Nenner invertierbar. Faktorielle, Inversen, beide Momentenintervalle sowie die abschließende Summe benötigen zusammen \(O(n)\) Körperoperationen und \(O(n)\) Speicher. Eine einzelne Restklasse kostet damit linear in der Breite. Die exakte Zahl wird über so viele verschiedene Primkörper rekonstruiert, dass ihr Produkt \(6^{6n}\) überschreitet. Die lineare Aufwandsaussage bezieht sich auf die feste Primzahl.

Der SDK-Einstieg `sixRowTableauxSingleSumResidue(n,p)` liefert einen einzelnen Rest für \(1\le n\le65536\). `countSixRowTableauxBySingleSum(n)` liefert die ganze Zahl für \(1\le n\le8192\). Die Grenzen gehören zur Implementierung.

## Die beiden Produkte beweglicher Transformierter

Die bilaterale Partialbruchformel der alternierenden Binomialkoeffizienten
liefert für ganze \(t>m\)

\[
 R(t)=H(t)-H(-t)=2(-1)^m(m!)^2\frac{(t-m-1)!}{(t+m)!}.
\]

Zum Nachweis haben die beiden rationalen Funktionen
\(\sum_{r=-m}^m b_r/(t+r)\) und
\((-1)^m(m!)^2/\prod_{j=-m}^m(t+j)\) die gleichen Residuen und sind
echt gebrochen, wobei \(b_{-r}=b_r\) und \(b_0=1\). Das Zweifache
dieser Summe ist \(H(t)-H(-t)\).

Setze \(u=2n+s,\ v=4n+s,\ w=2n-s,\ y=s/n\). Wird in der letzten
Tabellenzeilengruppe \(H(-u)=H(u)-R(u)\) eingesetzt, verbleiben genau
zwei Produkte mit je zwei beweglichen \(H\)-Faktoren. Ihre Koeffizienten
ohne den gemeinsamen Vorfaktor und ohne \(c_s\) sind

\[
 A(y)=\frac{320(y+2)}{(y-1)(y+1)(y+3)(y+5)}
 \quad\text{für }H(u)H(v),\qquad
 B(y)=\frac{-320y}{(y-3)(y-1)(y+1)(y+3)}
 \quad\text{für }H(u)H(w).
\]

Definiere \(X(t)=H(t)/R(t)\). In den beiden Produkten kürzen sich die
Fakultäten aus \(R(u)R(v)\) bzw. \(R(u)R(w)\) mit denen des Vorfaktors
und der Gewichte. Für \(h=n\) bzw. \(h=3n\) ist der jeweilige Beitrag
des Index \(s\) dann
\[
 (1-\tfrac12\delta_{s0})g_h(s) X(u)X(v\text{ bzw. }w),\qquad
 g_h(s)=-\frac{32}{9n}(-1)^s(3n-h+s)\binom{6n}{h-s}.
\]

Beide Binomialkerne besitzen eine explizite diskrete Stammfunktion. Für
\(N=6n\) sei
\[
 F(k)=(-1)^k\binom Nk\frac{(N-k)(N-1-2k)}{2(N-1)},\qquad
 G_h(s)=\frac{32}{9n}(-1)^hF(h-s).
\]
Es gilt \(F(k)-F(k-1)=(-1)^k(N/2-k)\binom Nk\), durch den
Nachbarquotienten der Binomialkoeffizienten. Daher ist
\(G_h(s+1)-G_h(s)=g_h(s)\). Für die Summe mit beiden normalisierten
Faktoren auf eins gesetzt ergeben die Ränder
\[
 -\frac{16}{9}\left[\frac{8n-3}{6n-1}\binom{6n}{n}-6(-1)^n\right],
 \qquad
 \frac{32}{9}\left[\frac{3}{2(6n-1)}\binom{6n}{3n}
 +(-1)^n\frac{2(2n-1)}{6n-1}\binom{6n}{2n}\right].
\]
Der Quotient benachbarter Werte der Folge
\(b(n)=(8n-3)\binom{6n}{n}/(6n-1)\) ist genau \(q_1(n)\)
des rechten Faktors in `factors.tsv`. Auf den ersten dieser beiden
Randwerte angewandt liefert \(E-q_1(n)\) somit
\(-\tfrac{32}{3}(1+q_1(n))(-1)^n\).

Für die eigentliche Quelle lässt sich jeder der zwei Produktsummanden
durch Summation nach Teilen auf höchstens **einen** beweglichen
Transformierten pro innerem Summanden reduzieren. Schreibe \(P_s=X(u)X(v)\)
bzw. \(X(u)X(w)\). Dann gilt genau
\[
 \sum_{s=0}^{n-1}(1-\tfrac12\delta_{s0})g_h(s)P_s
 =G_h(n)P_n-G_h(0)P_0-\tfrac12g_h(0)P_0-
   \sum_{s=0}^{n-1}G_h(s+1)(P_{s+1}-P_s).
\]
Aus \(R(t+1)/R(t)=(t-m)/(t+m+1)\) folgt
\(X(t+1)-X(t)=m/[t(t+1)(t+m+1)R(t+1)]\). Somit ist die Differenz
eines Produkts \(X_sY_s\) gleich
\(X_s(Y_{s+1}-Y_s)+Y_{s+1}(X_{s+1}-X_s)\), dessen beide Summanden nur
einen beweglichen transformierten Faktor enthalten. Bei \(w\) fällt
das Argument um eins, sodass die negative Vorwärtsdifferenz an \(w-1\)
eingesetzt wird. Sämtliche benötigten Argumente liegen zwischen \(n\)
und \(5n\), auch beide Randwerte. Diese Identitäten verbinden einen
homogenen Binomialanteil der Quelle exakt mit dem rechten Faktor. Die
verbleibenden linearen Summen und Randprodukte benötigen ein eigenes
Zertifikat, bevor die vermutete Rekurrenz für die gesamte Quelle folgt.

## Symbolischer Replay

```sh
python3 -I docs/research/shifted-strip-width/verify_linear_poles.py
python3 -I docs/research/shifted-strip-width/verify_linear_sectors.py
```

## Vorab festgelegte Prüfstellen

Nach dem [eingefrorenen Protokoll](prospective.md#zusätzliche-prüfstellen-der-einfachen-summe) wurde der Operator von den Werten 1, 1, 32 und 5741 fortgeschrieben. Im direkten Restklassenvergleich stimmen sämtliche 1024 Breiten von 1 bis 1024 für beide Primzahlen überein. Breite 10007 ergibt **363528397** modulo 998244353 und **795602911** modulo 1004535809. Die Fortsetzung war an jeder durchlaufenen Stelle in beiden Körpern eindeutig.

Für Breite 2001 rekonstruiert der neue Quellkern die ganze Zahl in **1039 verschiedenen Primkörpern**. Sämtliche **9279 Dezimalstellen** stimmen mit der ganzzahligen Fortsetzung überein. Der SHA-256-Wert der Dezimalschreibweise mit abschließendem LF beträgt `df09aa3fcb5d4b10cf81c4e334dd4b7227290150dc347e0f8fab9ae43934d875`. Die vollständige Maven-Studie im [Hauptbericht](README.md#lokale-reproduktion) prüft die Zahlen und den lückenlosen modularen Vergleich bei jedem Lauf.

## Herleitung der Momentenrelationen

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
