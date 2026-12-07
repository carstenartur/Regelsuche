# Die siebte Zeile aus einer einzigen endlichen Summe

Für jede ganze Breite \(n\ge2\) lässt sich die Zählung \(a_{7,n}\) auf einen freien ganzzahligen Index reduzieren. Ausgangspunkt ist die Matching-Formel in Proposition 6.4 des [Pfaffian-Manuskripts](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/manuscript.tex). Bei sieben Zeilen umfasst sie die 105 perfekten Matchings von acht Eckpunkten, mit Punkt acht als Dummy. Jedes Matching besitzt drei echte Kanten. Die ursprüngliche Auswertung summiert drei voneinander unabhängige Potenzen von 0 bis \(n-1\).

Setze \(m=n-1\) und

\[
 c_0=1,\qquad c_r=2(-1)^r\binom{2m}{m-r}/\binom{2m}{m}\quad(r>0),
 \qquad H(t)=\sum_{r=0}^{m}\frac{c_r}{t+r}.
\]

Für \(I=\{-4,-3,-2,-1,1,2,3,4,5,6\}\) setze \(D(y)=\prod_{j\in I}(y+j)\).
Eine Zeile \((a,b,c,d,P)\) der [Poltabelle](seven-poles.tsv) kodiert das ganzzahlige Polynom \(P\) mit konstantem Koeffizienten zuerst. Dann gilt

\[
 a_{7,n}=\frac{(7n)!n^2}{7!(n!)^7}
  \sum_{s=0}^{n-1}\frac{c_s}{D(s/n)}
  \sum_{(a,b,c,d,P)} P(s/n) H(an+bs)H(cn+ds).
\]

Bei Breite eins gilt die gesonderte OEIS-Konvention \(a_{7,1}=1\). Die Herleitung benötigt keine vermutete Breitenrekurrenz.

## Vom Pfaffian zur Poltabelle

Beschrifte die drei echten Kanten mit 1, 2 und 3, den verbleibenden einzelnen realen Endpunkt mit 4. Der Dummy ist der letzte Endpunkt und erhält ebenfalls 4. Ein Shuffle der Multimenge \((1,1,2,2,3,3,4)\) bestimmt das beschriftete Matching. Das Vorzeichen seiner Inversionszahl ist das Crossing-Vorzeichen. Denn bei zwei Kanten zählt eine Kreuzung genau eine Inversion modulo zwei, eine Verschachtelung null oder zwei. Die Position des festen achten Punkts ändert die Inversionszahl nicht. Jeder der 105 Matchings tritt bei den 630 Shuffles in sechs Beschriftungen auf, deren Gesamtsummen identisch sind.

Schreibe \(x,y,z\) für die Potenzen der echten Kanten geteilt durch n. Nach einem Präfix zählt der Zustand \(v=(v_1,v_2,v_3,v_4)\) die erschienenen Endpunkte je Label. Setze \(X=(x,y,z)\), \(G(0)=1\) und

\[
 G(v)=\frac{\sum_{j:v_j>0}(-1)^{\sum_{i>j}v_i}G(v-e_j)}
 {|v|+\sum_{i\le3:v_i=1}X_i}.
\]

Der neue Nenner ist der Schnittnenner des Präfixes. Der Endzustand trägt den zusätzlichen konstanten Faktor \(1/7\). Nach Einsetzen aller ursprünglichen Schnittzähler und Mittelung über die sechs Beschriftungen ist daher \(K=7!G(2,2,2,1)/3!\) der symmetrische Kern. Die volle Zählnormierung außerhalb des Kerns ist \((7n)!/[7!(n!)^7]\).

Der [symbolische Prüfer](seven_linear_poles.py) baut \(G\) in \(\mathbb{Q}(x,y,z)\) auf. Der vollständig gekürzte Nenner ist

\[
 \prod_{u\in\{x,y,z\}}\prod_{k=1}^6(u+k)
 \prod_{u<v}(u+v+2)(u+v+4),
\]

wobei das letzte Produkt die drei ungeordneten Variablenpaare durchläuft. Der Prüfer verifiziert diese Polynomidentität und die Symmetrie des Zählers. Insbesondere gibt es keinen Dreifachsummenpol.

Die rationale Funktion ist in x echt gebrochen. Ihre zehn einfachen Pole sind \(-1,\ldots,-6,-2-y,-4-y,-2-z,-4-z\). Die letzten beiden liefern nach Austausch der identisch gewichteten Indizes y und z dieselben Gesamtbeiträge wie die entsprechenden y-Pole. Für die verbleibenden acht Residuen bestimmt der Prüfer sämtliche z-Pole und prüft erneut Einfachheit und Echtheit. Das ergibt 32 Residuen. Für einen Pol \(-a-by\) liefert die erste Potenzsumme \(nH(an+bs)\), die zweite analog \(nH(cn+ds)\). Die verbliebenen rationalen Residuen haben den gemeinsamen Nenner \(D(y)\). Der Prüfer berechnet ihre Zähler aus den Ableitungen der jeweiligen Nenner und vergleicht jeden Koeffizienten der Tabelle.

Die Formeln bleiben auf dem **gesamten diskreten Träger** gültig. Die einzeln gekürzten Residuen nach der ersten Partialbruchzerlegung besitzen z-Pole nur bei den Konstanten \(\pm1,\ldots,\pm6\) oder an den Stellen \(-2-y,-4-y,y-2,y+2\). Alle liegen außerhalb von \(0\le z<1\) für \(0\le y<1\). Zusammenfallende formale Pole, beispielsweise bei \(y=0\) oder \(y=z\), steuern daher keine zusätzlichen Diagonalterme bei. Nach der zweiten Zerlegung liegt jeder Pol von \(P(y)/D(y)\) ebenfalls außerhalb \([0,1)\). Damit ist die Spezialisierung der rationalen Identitäten zulässig.

## Aufwand und verbleibende Summanden

Die benötigten positiven H-Argumente liegen zwischen \(n\) und \(6n\), die negativen zwischen \(-4n\) und \(-n\). Die in der [Sechs-Zeilen-Herleitung](linear-source.md#herleitung-der-momentenrelationen) bewiesene Identität

\[
 (m-t)H(t)+(m+t+1)H(t+1)=\frac{m}{t(t+1)}
\]

tabelliert das positive Intervall aus \(H(n)=1/[n(2n-1)]\). Für das negative Intervall kann man \(H(-n)\) direkt aus der Definition bestimmen und dann absteigend rechnen. Die 32 rationalen Koeffizienten haben feste Grade. Für einen Primkörper mit \(p>8n\) bleibt jede erforderliche Division zulässig. Zusammen benötigen Vorbereitung und Summe \(O(n)\) Körperoperationen und \(O(n)\) Speicher. Der Aufwand der Rekonstruktion einer ganzen Zahl über viele Primkörper kommt hinzu.

Bei 24 der 32 Zeilen sind \(b=d=0\). Diese Beiträge lassen sich ohne freie Summe ausdrücken. Für \(Q=P/D\) gilt

\[
 \sum_{s=0}^m c_s Q(s/n)
   =n\sum_{j\in I}\frac{P(-j)}{D'(-j)}H(jn),
\]

denn \(\deg P<\deg D\) und die zehn Pole sind einfach. Vier weitere Tabellenzeilen enthalten ein bewegliches H-Argument, die letzten vier zwei. Den äußeren Faktor \(c_s\) und die Gesamtnormierung vorübergehend weggelassen, ist ihre gemeinsame Summe bei \(u=2n+s,\ v=4n+s,\ w=2n-s\)

\[
 [C_1(y)H(n)+C_2(y)H(2n)]H(u)
  +A(y)H(v)[H(u)+R(u)]+B(y)H(u)H(w),
 \qquad R(u)=H(u)-H(-u).
\]

Dabei gilt exakt

\[
\begin{aligned}
 C_1(y)&=\frac{-420y(y+1)^2(y+2)}{(y-3)(y-2)(y-1)(y+3)(y+4)(y+5)},\\
 C_2(y)&=\frac{1680y(y+2)}{(y-4)(y-1)(y+3)(y+6)},\\
 A(y)&=\frac{2240y(y+2)(y+4)}{(y-2)(y-1)(y+1)(y+3)(y+5)(y+6)},\\
 B(y)&=\frac{-2240y(y-2)(y+2)}{(y-4)(y-3)(y-1)(y+1)(y+3)(y+4)}.
\end{aligned}
\]

Die Reduktion gilt für alle Breiten im Definitionsbereich der Pfaffianformel. Um die Ordnung-fünf-Rekurrenz zu beweisen, muss ihr Residuum auf der gesamten Quelle verschwinden.

## Reproduktion

```sh
python3 -I docs/research/shifted-strip-width/seven_linear_poles.py
```

Der Prüfer benötigt SymPy. Die optionale Bibliothek python-flint beschleunigt die Rechnung.

## Zählung über das SDK und Vergleich mit der Fortsetzung

`RegelsucheDiscovery.countShiftedStripTableauxBySingleSum(rows, width)` liefert
für sechs und sieben Zeilen die ganze Zahl bei Breiten bis 8192.
`shiftedStripTableauxSingleSumResidue(rows, width, prime)` liefert einen
einzelnen Rest bis Breite 65536. Die früheren Einstiege für sechs Zeilen
delegieren an denselben Kern. Der symbolische Prüfer vergleicht auch die in
Java verwendeten Zählerpolynome und den gemeinsamen Nenner mit der Ableitung.

Für sieben Zeilen wurden vor der Gegenrechnung Breite 4093 sowie die beiden
Modulprüfstellen 65521 und 65536 festgelegt. Die direkte Einsumme und die
Fortsetzung vom unabhängigen Rekurrenzkandidaten ergeben identische ganze
Zahlen mit **24.119 Dezimalstellen** bei 4093. Der SHA-256 der Dezimalziffern
mit LF ist `0d48e0aadebe067a507c7c081b64992b86a2313374853bc9c8792dcd3977ba01`.

| Breite | Rest modulo 998244353 | Rest modulo 1004535809 |
|---:|---:|---:|
| 701 | 558648145 | 62686219 |
| 1009 | 195790338 | 57422555 |
| 65521 | 861181315 | 290555252 |
| 65536 | 628378011 | 843250774 |

Ein lokaler Vergleich bei Primzahl 1000000007 prüfte pro Aufruf denselben
Wert gegen die in #1536 implementierte quadratische Windungssumme. Bei
drei Warmläufen und neun Messpaaren je Breite, mit wechselnder Reihenfolge,
ergaben sich folgende Mediane für eine einzelne Auswertung in Millisekunden.
Das Verhältnis gilt für diesen Java-25-Lauf und erfasst auch die für jede
Auswertung erforderliche Tabelleninitialisierung.

| Breite | Windungssumme | Neue Einsumme |
|---:|---:|---:|
| 128 | 4,343 | 0,375 |
| 256 | 13,972 | 0,508 |
| 512 | 50,100 | 1,006 |
| 1024 | 205,768 | 2,210 |

Der [Fortsetzungsprüfer](verify_seven_continuation.py) verwendet Python ohne
Zusatzpakete. Für die Zählquellenseite und die Zeitmessung regeneriert der
Maven-Test die Werte über den Java-Kern.

```sh
python3 -I docs/research/shifted-strip-width/verify_seven_continuation.py
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=ShiftedStripDiscoveryTest,SevenRowSourceTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DsevenRowSourceStudy=true
```
