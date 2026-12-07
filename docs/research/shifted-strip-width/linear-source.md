# Die Sechs-Zeilen-Zahl als einfache endliche Summe

Proposition 6.4 des [Pfaffian-Manuskripts](https://doi.org/10.5281/zenodo.24724638) liefert für die Zahl der Füllungen eine Summe über drei Potenzindizes und 15 Matchings. Für die feste Höhe sechs lässt sich diese Formel auf eine einzige Summe mit genau 15 rationalen Termtypen reduzieren. Der Beweis verwendet ausschließlich die Quellform und gilt bei jeder ganzen Breite \(n\ge2\). Bei \(n=1\) gibt es genau eine Füllung.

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

Schreibe \(D(y)=(y-3)(y-1)(y+1)(y+3)(y+5)\). Jede Tabellenzeile \((a,b,c,d,P)\) kodiert ein Polynom \(P\) in aufsteigender Potenzreihenfolge. Mit den [Gewichten und Transformierten](source-reduction.md) gilt

\[
a_{6,n}=\frac{(6n)!n^2}{6!(n!)^6}
\sum_{s=0}^{n-1}\frac{c_{n-1,s}}{D(s/n)}
\sum_{(a,b,c,d,P)}
 P(s/n)H_{n-1}(an+bs)H_{n-1}(cn+ds).
\]

Jede der beiden eliminierten Potenzsummen trägt einen Faktor \(n\) zur Vorfaktorisierung bei. Bei \(0\le s<n\) bleiben die fünf Faktoren von \(D\) von null verschieden. Wenn \(s=u\), fallen vor der zweiten Eliminierung zwei formale \(x\)-Polstellen zusammen. Die einzeln gekürzten gemischten Residuen besitzen keine Pole bei \(y=z\). Ihre möglichen zusätzlichen Nenner sind \(y-z\pm2\), \(y+z+2\) und \(y+z+4\), die auf dem gesamten Träger regulär sind. Damit gilt die rationale Identität dort durch Spezialisierung einschließlich der Diagonale. Sämtliche ausgewerteten \(H\)-Argumente liegen in \([n,5n]\) oder \([-3n,-n]\), außerhalb ihrer Pole.

Auf dem positiven Intervall startet die Rekursion bei \(H_{n-1}(n)=1/[n(2n-1)]\). Auf dem negativen Intervall berechnet der Kern \(H_{n-1}(-n)\) zuerst aus der Definition und läuft dann rückwärts. Für Primzahlen \(p>8n\) sind alle verwendeten Nenner invertierbar. Faktorielle, Inversen, beide Momentenintervalle sowie die abschließende Summe benötigen zusammen \(O(n)\) Körperoperationen und \(O(n)\) Speicher. Eine einzelne Restklasse kostet damit linear in der Breite. Die exakte Zahl wird über so viele verschiedene Primkörper rekonstruiert, dass ihr Produkt \(6^{6n}\) überschreitet. Die lineare Aufwandsaussage bezieht sich auf die feste Primzahl.

Der SDK-Einstieg `sixRowTableauxSingleSumResidue(n,p)` liefert einen einzelnen Rest für \(1\le n\le65536\). `countSixRowTableauxBySingleSum(n)` liefert die ganze Zahl für \(1\le n\le8192\). Die Grenzen gehören zur Implementierung.

## Symbolischer Replay

```sh
python3 -I docs/research/shifted-strip-width/verify_linear_poles.py
```

## Vorab festgelegte Prüfstellen

Nach dem [eingefrorenen Protokoll](linear-protocol.md) wurde der Operator von den Werten 1, 1, 32 und 5741 fortgeschrieben. Im direkten Restklassenvergleich stimmen sämtliche 1024 Breiten von 1 bis 1024 für beide Primzahlen überein. Breite 10007 ergibt **363528397** modulo 998244353 und **795602911** modulo 1004535809. Die Fortsetzung war an jeder durchlaufenen Stelle in beiden Körpern eindeutig.

Für Breite 2001 rekonstruiert der neue Quellkern die ganze Zahl in **1039 verschiedenen Primkörpern**. Sämtliche **9279 Dezimalstellen** stimmen mit der ganzzahligen Fortsetzung überein. Der SHA-256-Wert der Dezimalschreibweise mit abschließendem LF beträgt `df09aa3fcb5d4b10cf81c4e334dd4b7227290150dc347e0f8fab9ae43934d875`. Die vollständige Maven-Studie im [Hauptbericht](README.md#lokale-reproduktion) prüft die Zahlen und den lückenlosen modularen Vergleich bei jedem Lauf.
