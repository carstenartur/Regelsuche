# Die minimale Sieben-Zeilen-Rekurrenz für A181196

Sei $A_r(n)$ die Zahl der Tableaux mit $r$ Zeilen und Breite $n$ in A181196.
Für sieben Zeilen gilt für jede positive ganze Breite

$$
\sum_{j=0}^5 p_j(n) A_7(n+j)=0,\qquad
(A_7(1),\ldots,A_7(5))=(1,1,64,33461,69705920).
$$

Die Ordnung fünf ist unter allen nichttrivialen homogenen linearen Rekurrenzen
mit Koeffizienten in $\mathbb Q(n)$ minimal. Das gilt auch für eine Rekurrenz,
die erst ab einer späteren Breite erfüllt sein soll. Bei Ordnung fünf ist 94
der kleinste mögliche Maximalgrad polynomialer Koeffizienten. Die [sechs
Polynome](seven-operator.tsv) haben jeweils Grad 94. Alle 570 ganzzahligen
Koeffizienten sind von null verschieden. Ihr gemeinsamer ganzzahliger Teiler
ist eins, der größte Betrag benötigt 381 Bits.

## Warum die Rekurrenz für die Zählwerte gilt

Regelsuche fand den Operator aus unabhängigen Zählungen. Der Beweis verbindet
zwei Folgen. Die erste ist die Folge $u$, die der Operator aus den fünf
Startwerten erzeugt. Die zweite stammt unmittelbar aus der Pfaffian-Zählformel.
Für beide gilt dieselbe Gleichung

$$
D(n)[A_7(n+1)+A_7(n)]=\binom{7n}{n}\sum_{j=0}^3 P_j(n) A_6(n+j).
$$

| Beweisschritt | Nachweis |
|---|---|
| Algebraische Struktur | Der Operator für $u$ zerfällt in fünf rationale Faktoren. Vier vollständige Unlösbarkeitsnachweise schließen jede kleinere Ordnung aus. Für $u$ gilt die Gleichung oben mit denselben fünf Polynomen vom Grad 43. [Faktoren, Polynome und Minimalitätsbeweis](seven-structure.md) |
| Unabhängige Zählquelle | 630 signierte Anordnungen im Sieben-Zeilen-Pfaffian ergeben 32 Terme einer einfachen Summe. Auch die 15 Terme bei sechs Zeilen stammen aus der jeweiligen Zählformel. [Herleitung und Java-Einstieg](seven-pfaffian-source.md) |
| Beliebige große Breiten | Diskrete partielle Summation und zwei Faltungen führen die Differenz der beiden Seiten auf feste Momente zurück. Nach Einbeziehen der acht letzten Randterme, der Faltungsbeiträge und der letzten einfachen Polsumme ist der Koeffizient jedes Monoms exakt die rationale Nullfunktion. Der Rechenweg ist für $n\ge257$ frei von Polen. [Herleitung und ausführbarer Nulltest](seven-moving-bridge.md) · [Definitionsbereiche](seven-specializations.md) |
| Anfangsbreiten | Für jeden Startindex von 1 bis 256 werden beide Seiten und die Rekurrenz aus den vollständigen Ganzzahlen beider Pfaffianquellen geprüft. Bei Breite eins gilt die Konvention $A_r(1)=1$. [Ganzzahlprüfer](seven-small-widths.md) |

Da $D(n)>0$ für $n\ge1$, erfüllt $d_n=A_7(n)-u_n$ an jeder positiven
Breite die Gleichung $d_{n+1}=-d_n$. Aus $d_1=0$ folgt $A_7(n)=u_n$
für jede Breite. Damit gelten die bewiesene Rekurrenz und ihre Minimalität
für die tatsächlich gezählten Tableaux.

Die [Pfaffian-Identität für ungerade Höhe](odd-height-insertion.md) liefert
einen weiteren Zugang. Durch Integration einer zusätzlichen Zeile reichen bei
Höhe sieben die 15 Paarungen des Sechs-Zeilen-Pfaffians mit einem zusätzlichen
Gewicht. Diese Reduktion gilt allgemein für jede ungerade Höhe ab drei und
Breite ab zwei.

## Suche und Gegenrechnungen

Im ersten Versuch standen 480 Breiten für die Anpassung zur Verfügung. Die Suche
in einem Primkörper untersuchte Ordnungen bis acht, Grade bis 96 und höchstens
so viele Koeffizienten wie Trainingsfenster. Sie fand bei Ordnung sechs einen
Kandidaten vom Grad 64. Seine Relation bestand auch die 32 folgenden Breiten.
Bei Ordnung fünf ließ die Zahl der Beobachtungen dort höchstens Grad 78 zu.

Deshalb wurde die Studie auf 620 Trainingsbreiten erweitert. Das SDK sucht nun
bis Ordnung fünf und Grad 96 in 32 Primkörpern. Der erste ist 1000000007, die
weiteren sind die unmittelbar kleineren Primzahlen. Im ersten Körper hat die
Matrix bei Ordnung fünf und Grad 94 Rang 569 von 570, bei Grad 93 vollen
Spaltenrang. Auch für die Ordnungen eins bis vier hat die Matrix bei Grad 96
vollen Spaltenrang. Für diese Gradgrenze schließt bereits der modulare
Rangnachweis eine rationale Rekurrenz der betreffenden Ordnung ab Startindex
eins aus. Der anschließende algebraische Minimalitätsbeweis deckt beliebige Grade und Startindizes ab.

Die folgenden 30 Breiten wurden bei der Bestimmung der Koeffizienten ausgelassen.
Alle 960 Reste der exakten ganzzahligen Fortsetzung stimmten dort überein.
Für zwei zusätzliche Breiten wurden nach der Auswahl zwei andere Primkörper
verwendet. In der Spalte zur direkten Windungssumme steht die Zahl aus der
ursprünglichen dreifachen Zeilensummation. Dazu ersetzte der Nachlauf in
diesem Quellstand ausschließlich `WindingCoefficients` durch die unveränderte
[Klasse vor der Optimierung](https://github.com/carstenartur/Regelsuche/blob/7939f0a194c48311c4d5c05e730813d856f583f2/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/WindingCoefficients.java).
Der Ansatz verwendet damit für beide Summen dieselbe Zählformel sowie die in
diesem Versuch erweiterten Höhen- und Breitengrenzen.

| Breite | Primzahl | Rekurrenz | Quadratische Windungssumme | Direkte Windungssumme |
|---:|---:|---:|---:|---:|
| 701 | 998244353 | 558648145 | 558648145 | 558648145 |
| 701 | 1004535809 | 62686219 | 62686219 | 62686219 |
| 1009 | 998244353 | 195790338 | 195790338 | 195790338 |
| 1009 | 1004535809 | 57422555 | 57422555 | 57422555 |

Die vollständig rekonstruierte ganze Zahl bei Breite 401 hat 2.303 Stellen
und stimmt mit der ganzzahligen Fortsetzung überein. Der SHA-256 der
Dezimalschreibweise mit abschließendem LF ist
`742e48bb53ce300323ee52cbe9f79c28bdde1c1c8d6094749c0c778ab3376297`.
Breite 401 liegt im Anpassungsbereich. Die direkte Zählung zulässiger
Zeilenfolgen bestätigt die Werte für Breiten eins bis zehn. Der unabhängige
OEIS-Abgleich umfasste alle 24 verfügbaren Werte der siebten Zeile in der
Tabelle von Hardin und Heinz. Der Index im b-File ist
$(n+6)(n+5)/2+7$. [OEIS A181196](https://oeis.org/A181196) ·
[Tabellenwerte](https://oeis.org/A181196/b181196.txt)

Ein von der Windungsformel unabhängiger Vergleich verwendet die unveränderte
Pfaffian-Implementierung des externen Manuskripts. Die ganzen Zahlen bei
Breite 11, 17, 23 und 31 stimmen überein. Breite 31 liegt außerhalb des
OEIS-b-Files. Das Kommando `python3 -I code/strip_counts.py 7 31 | sha256sum`
ergibt für die 141-stellige Dezimalzahl mit LF
`cd1223a71531095c143c1a01174478655bbad2169904153e3af770ce6ed1e10b`.
[Externer Quellstand](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/code/strip_counts.py)

Ein weiterer Fingerabdruck ergibt sich aus den Koeffizienten der höchsten
Potenz von n. Ihr primitives charakteristisches Polynom faktorisiert als

$$
(x-823543)(x+1)(27x+823543)(729x-823543)(3125x-823543).
$$

Ein öffentliches, unbegutachtetes Manuskript gibt bereits einen allgemeinen Existenzbeweis für eine Rekurrenz bei fester Höhe.
Die hier untersuchte Frage betrifft die konkreten Koeffizienten bei sieben
festen Zeilen. [Satz 6.2 über feste Höhe im Originalmanuskript](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/manuscript.tex#L346)

## Windungskoeffizienten mit quadratischem Aufwand

Die Determinantenformel des Sechs-Zeilen-Versuchs benötigt für Höhe sieben
auch die dritte Windungsordnung der beiden Randdeterminanten. Die
Indexverschiebung ist $s=2n$. Mit $E(x)=x^2/(x^2-s^2)$ und den Gewichten
$w_k$ der einzeln verschobenen Zeilen enthält der Dreifachbeitrag das
Produkt aller drei Paarkorrekturen. Für zwei Zeilenpositionen $i<j$
lassen sich die Beiträge der dritten Position über

$$
G(t)=\sum_k\frac{w_k}{k-t}
$$

bestimmen. Alle Zeilenpositionen liegen weniger als s auseinander.
Die vier Pole von $E(x-i)E(x-j)$ sind daher verschieden. Mit
$d=j-i$ ergibt die Partialbruchzerlegung

$$
\begin{aligned}
\sum_k w_k E(k-i)E(k-j)={}&\sum_k w_k \\
&+\tfrac{s}{2}E(s-d)\,[G(i+s)-G(j-s)]\\
&+\tfrac{s}{2}E(s+d)\,[G(j+s)-G(i-s)].
\end{aligned}
$$

Koinzidente Indizes tragen wegen $E(0)=0$ null bei. Nach Multiplikation
mit $w_i w_j E(d)$ und Summation über alle Paare wird jedes ungeordnete
Tripel dreimal gezählt. Der Kern tabelliert G an zwei Stellen pro Zeile.
Vorbereitung und Paarsumme benötigen jeweils quadratisch viele
Körperoperationen und linear viel Zusatzspeicher in der Breite. Die direkte
dreifache Summe benötigte kubisch viele Operationen. Die in der Schnittstelle
geprüfte Primzahlschranke $p>8n$ hält alle nötigen Kehrwerte definiert.

## Reproduktion mit Maven und JDK 25

Der Test erzeugt alle Beobachtungen aus der Zählformel, bestimmt die Koeffizienten
über die öffentliche SDK-Schnittstelle, vergleicht sie einzeln mit der TSV-Datei
und berechnet die Fortsetzung bis Breite 1009. Die Tests erfordern keine externen
Datendownloads. Die Speicherbegrenzung hält den vollständigen Nachlauf auch bei
kleinem Arbeitsspeicher ausführbar.

```sh
JAVA_TOOL_OPTIONS="-Xmx288m -XX:ActiveProcessorCount=4" MAVEN_OPTS=-Xmx192m \
  mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=TripleWindingTest,PolynomialRecurrencesTest,ShiftedStripDiscoveryTest,SevenRowDiscoveryTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DsevenRowStudy=true -DshiftedStripStudy=true -Djacoco.skip=true
```
