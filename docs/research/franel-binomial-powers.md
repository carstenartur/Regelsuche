# Von Binomialpotenzen zu beweisbaren Kettenbrüchen

Regelsuche erhält zwei ganzzahlige Polynome in aufsteigenden Potenzen. Es sucht einen Exponenten der Binomialsumme und einen Fakultätsfaktor für die Konvergenten. Ein getrennt aufrufbarer Prüfer beweist die gefundene Teleskopieridentität für sämtliche Indizes. Umgekehrt kann die Suche die Eingabepolynome allein aus dem gewünschten Exponenten der Binomialsumme erzeugen.

| Eingabe bei der Zertifikatssuche | Gefundene Summe | Faktor für den Konvergenten mit Index N−1 | Grenzwert |
| --- | --- | --- | --- |
| a(n)=7n²+7n+2, b(n)=8n⁴ | Summe der dritten Potenzen | (N!)² | 24/π² |
| a(n)=12n³+18n²+10n+2, b(n)=64n⁶−4n⁴ | Summe der vierten Potenzen | (N!)³ | 30/π² |

Joseph Tonien bewies den ersten Kettenbruch 2026. Der zweite Fall ändert den Summanden, die Ordnung des Fakultätsfaktors und die Grade beider Eingabepolynome. In einem eigenen Lauf erhält der Synthesizer ausschließlich den Exponenten 4 und die Grenzen. Der vorhandene Rekurrenzsucher liest endliche Summenwerte und liefert eine Hypothese. Der symbolische Nachweis unten schließt die Lücke zwischen diesen Werten und der unendlichen Aussage. Beide Folgenrekurrenzen und beide Apéry-Grenzwerte sind in der Literatur bekannt. Der Transfer belegt die Reichweite der Implementierung. Eine mathematische Priorität oder ein Wettbewerbsergebnis wird daraus nicht abgeleitet. [Tonien 2026](https://doi.org/10.1007/s00283-025-10497-9) · [Straub und Zudilin, Satz 1.3 und Beispiel 1.5](https://arxiv.org/abs/2112.09576)

## Reproduktion

```sh
mvn -pl regelsuche-discovery-sdk -am test -Dtest=BinomialPowerIdentityTest -Dsurefire.failIfNoSpecifiedTests=false
python3 scripts/verify-franel-apery.py --denominator 2,7,7 --numerator 0,0,0,0,8 --power 3 --gauge 2
python3 scripts/verify-franel-apery.py --denominator 2,10,18,12 --numerator 0,0,0,0,-4,0,64 --power 4 --gauge 3
```

```java
var bounds = new BinomialPowerIdentities.Bounds(6, 5);
var generated = BinomialPowerIdentities.synthesize(4, bounds).orElseThrow();
var a = generated.denominators();
var b = generated.numerators();
var proof = RegelsucheDiscovery.discoverBinomialPowerIdentity(a, b, bounds).orElseThrow();
var independent = BinomialPowerReplay.verify(a, b, proof.witness()).orElseThrow();
```

Die SDK verwendet ganzzahlige Arithmetik. Die Eingabegrenzen des bisherigen Konvergenzprüfers betragen Grad 16 und 512 Bit je Koeffizient. Das neue Suchraster lässt Exponenten 3 bis 8 und Fakultätspotenzen 0 bis 8 zu. Die Synthese sucht eine Rekurrenz zweiter Ordnung bis zum angegebenen Grad und verlangt einen monischen Fakultätsfaktor. Sie darf sich bei fehlenden Treffern oder ausgeschöpfter Rekurrenzsuche enthalten. Der fünfte Exponent mit Gradgrenze drei ist eine getestete Enthaltung. Das Teleskopierverfahren sucht einen ganzzahligen Differenzenzeugen der unten angegebenen Größe. Es deckt einen Ausschnitt der rationalen Zeugen ab.

Der Test verändert sowohl eine hohe Zeile des Zeugen als auch das Eingabepolynom. Die Polynomänderung lässt die Werte a(0) und a(1) unverändert. Beide Manipulationen werden abgelehnt. Ein separater Vergleich berechnet je 28 Stufen von unten nach oben. Der numerische Vergleich ist eine Implementierungskontrolle. Ein unabhängiges Python-Programm wertet die endlichen Summen für Zähler und Nenner direkt über rationale harmonische Zahlen aus. Bei beiden Exponenten stimmen alle 40 Paare exakt, insgesamt 160 ganze Werte. Die geänderte Eingabe a(n)=8n²+6n+2 wird beim dritten Paar erkannt.

## Aufwand der Zertifikatsprüfung

Für eine feste Gitterzeile berechnet der Replay-Prüfer die Newton-Gewichte in $N$ einmal. Die Differenzen in $k$ lassen sich von Spalte zu Spalte durch Addition fortschreiben. Bei $k=0$ verschwindet der rückwärtige Term wegen des Faktors $k^s$. Der folgende Schritt verwendet dann den tatsächlich berechneten Vorgänger. Die Gradgrenzen und die geprüften Gitterpunkte folgen derselben Identität. Der Regressionstest addiert an jeder einzelnen Position der beiden Newton-Zertifikate getrennt eins und verlangt jeweils die Ablehnung.

Auf OpenJDK 25 fiel die pro gültigem Replay gemessene Allokation bei der kubischen Identität von 550.112 auf 137.360 Byte und bei der quartischen von 1.378.952 auf 285.048 Byte. Vergleichsbasis war Commit `43df8a46566d232b962811b14461ad10dc9adc74`. Je Fassung und Identität wurden drei JVMs gestartet, jeweils zwei Stapel zu 32 Prüfungen aufgewärmt und fünf weitere gemessen. Die Angaben sind Mediane der 15 Stapelmittel. Im selben Lauf betrugen die Zeitmediane 690 gegen 342 µs und 523 gegen 195 µs je Replay. Die Zeiten hängen vom Aufwärmen und von der Maschinenauslastung ab. Die Methode misst die Zertifikatsprüfung nach abgeschlossener Suche.

Mit kompilierten Maven-Modulen kann das [Messprogramm](../../scripts/MeasureFranelReplay.java) gegen beide Fassungen ausgeführt werden. Die [Einzelmessungen](franel-replay.csv) enthalten Allokation und Zeit pro Stapel.

```sh
cp=$(find . -type d -path '*/target/classes' | paste -sd: -)
java -Xms96m -Xmx180m -XX:ActiveProcessorCount=1 -cp "$cp" scripts/MeasureFranelReplay.java
```

## Vom Kettenbruch zur Summe

Schreibe den Kettenbruch als $a(0)+b(1)/(a(1)+\cdots)$. Für Probleme mit der geeigneten Vorzeichen- und Wachstumsschranke liefert der vorhandene Prüfer die Existenz aller Konvergenten und ihren gemeinsamen Grenzwert. Ihre Zähler und Nenner folgen der Euler–Wallis-Rekurrenz. Nach Division des Konvergenten mit Index $N-1$ durch $(N!)^d$ erfüllen beide Folgen die Gleichung

$$N^d U_N-a(N-1)U_{N-1}-\beta(N-1)U_{N-2}=0,\qquad \beta(x)=b(x)/x^d.$$

Die Teilbarkeit von $b$ wird exakt geprüft. Für die vermutete Lösung $S_N=\sum_{k=0}^N\binom Nk^s$ schließt der Anfangswert $S_2=2+2^s$ unpassende Paare $(s,d)$ früh aus. Die Zuordnung zu allen folgenden Indizes braucht ein Zertifikat.

Mit $E=[N(N-1)]^s$ stellt der Sucher ein Polynom $T(N,k)$ in der Newton-Basis her. Dazu akkumuliert er auf einem endlichen Raster die gewichteten Binomialsummanden. Der Replay-Code führt die Suche nicht aus. Er berechnet aus den ursprünglichen Polynomen die linke Seite neu und prüft

$$
E N^d-a(N-1)(N-1)^s(N-k)^s-\beta(N-1)[(N-k)(N-k-1)]^s
=(N-k)^s T(N,k+1)-k^s T(N,k).
$$

Seien $u,v$ die getrennten Grade des Zeugen in $N,k$. Der Grad der Differenz beider Seiten ist höchstens $\max(s+u,2s+\max(d,\deg a,\deg\beta))$ in $N$ und $\max(2s,s+v)$ in $k$. Der Prüfer setzt in jeder Variablen einen Wert mehr als diese Gradgrenze ein und prüft das vollständige kartesische Produkt mit beliebig großen ganzen Zahlen. Ein Polynom, das dort verschwindet, ist das Nullpolynom. Das ist ein Identitätsbeweis einschließlich aller noch unbeobachteten Indizes. Multiplikation mit $\binom Nk^s/E$ und Summation über $k$ liefert die behauptete Rekurrenz. Die Teleskopränder bei $0$ und $N+1$ sind null und $E$ ist für $N\ge2$ positiv.

## Weshalb der Quotient π² enthält

Eine elementare Herleitung lässt die mathematische Grundlage des Ausgabekoeffizienten nachprüfen. In der Notation von Straub und Zudilin betrachte

$$
F(N,k,t)=\left[\frac{N!}{\prod_{i=1}^k(i-t)\prod_{i=1}^{N-k}(i+t)}\right]^s,
\qquad B_N=\frac{[t^2]\sum_{k=0}^N F(N,k,t)}{s(s+1)}.
$$

Das Polynomzertifikat gilt auch für $k-t$ an Stelle von $k$. Die Quotienten benachbarter Summanden stimmen mit den verschobenen Faktoren überein. Konkret ist $F(N,k+1,t)/F(N,k,t)=[(N-k+t)/(k+1-t)]^s$. Beim Summieren über $0\le k\le N$ bleibt am linken Rand der Faktor $(-t)^s$ und am rechten Rand der Faktor $t^s$. Die zusätzlichen Endglieder der Zeilen $N-1,N-2$ tragen im erweiterten Summationsbereich ebenfalls jeweils eine Potenz $t^s$. Alle übrigen Faktoren sind bei $t=0$ regulär. Somit erfüllen die Koeffizienten der Grade null und zwei für $s\ge3$ dieselbe Rekurrenz für **jedes** $N\ge2$. Aus den Summen bei $N=0,1$ folgen $(S_0,S_1)=(1,2)$ und $(B_0,B_1)=(0,1)$.

Schreibe $H_j=\sum_{i=1}^j i^{-1}$ und $H_j^{(2)}=\sum_{i=1}^j i^{-2}$. Zweimaliges Differenzieren des endlichen Produkts liefert

$$
\frac{[t^2]F(N,k,t)}{F(N,k,0)}
=\frac{s}{2}(H^{(2)}_k+H^{(2)}_{N-k})
 +\frac{s^2}{2}(H_k-H_{N-k})^2 .
$$

Bilde den Mittelwert mit Gewichten $\binom Nk^s/S_N$. Sie konzentrieren sich um die Mitte. Für $m=\lfloor N/2\rfloor$ liefert das Produkt der $h$ aufeinanderfolgenden Quotienten

$$
\binom N{m-h}/\binom Nm
=\prod_{j=0}^{h-1}\frac{m-j}{N-m+j+1}
\le\exp[-h^2/(N+1)] .
$$

Wegen der Symmetrie hat das Komplement der mittleren $O(N^{2/3})$ Indizes eine Gesamtmasse von höchstens $(N+1)\exp[-s(\lfloor N^{2/3}\rfloor-1)^2/(N+1)]$. Dort wächst der Ausdruck im Mittelwert höchstens wie $(1+\log N)^2$. In der Mitte geht $H_k-H_{N-k}$ gleichmäßig gegen null, denn höchstens $O(N^{2/3})$ Summanden sind dort jeweils $O(1/N)$. Beide harmonischen Summen zweiter Ordnung gehen gleichmäßig gegen die Basler Summe $\pi^2/6$. Damit gilt

$$\lim_{N\to\infty} B_N/S_N = \frac{\pi^2}{6(s+1)}.$$

Der normierte Zähler startet mit $(1,a(0))$, der normierte Nenner mit $(0,1)$. Die eindeutig bestimmten Lösungen sind deshalb $S_N+(a(0)-2)B_N$ und $B_N$. Division ergibt den gespeicherten Grenzwert $a(0)-2+6(s+1)/\pi^2$. Der Softwareprüfer kontrolliert den Polynomteil. Die Argumente über Reihen, Differentiation und Konzentration stehen hier als mathematischer Beweis. Der spezialisierte Grenzwertsatz liefert einen unabhängigen Literaturabgleich.

## Material für eine menschlich erklärte Wettbewerbsarbeit

### Kurzexposé und Drehbuch für 13 Minuten

**Arbeitstitel:** Wie erkennt man die Kreiszahl in einem Kettenbruch aus ganzen Zahlen? Ausgangspunkt ist eine veröffentlichte Identität. Der Beitrag demonstriert eine überprüfbare Methode, mit der man ihre Struktur wiedergewinnt und den Übergang von dritten zu vierten Potenzen erklärt.

| Zeit | Bild oder Live-Versuch | Menschlicher Beitrag bei der Aufnahme |
| --- | --- | --- |
| 0:00–1:30 | Zwei Polynome und die ersten drei Konvergenten zeigen | Die Fragestellung und Toniens publizierten Befund benennen. Erläutern, welche Information die Suche erhält. |
| 1:30–4:00 | Binomialdreieck, Kuben, Fakultätsnormierung | Eine Zeilensumme und den ersten Rekurrenzschritt an der Tafel selbst ausrechnen. |
| 4:00–6:30 | Teleskopierzeuge und absichtlich veränderter Koeffizient | Erklären, weshalb Gradgrenzen ein vollständiges Raster zum Beweis machen. Den beschädigten Lauf vorführen. |
| 6:30–9:30 | Gewichtete Mitte einer Pascalzeile und harmonische Summen | Das Konzentrationsargument und das Auftreten der Basler Summe in eigenen Worten begründen. |
| 9:30–12:00 | Synthese mit Exponent 4 und separater Python-Kontrolle | Vor dem Lauf festhalten, was an Eingaben bekannt ist. Neue Polynome und 40 unabhängige Kontrollpaare einordnen. |
| 12:00–13:00 | Quellen, Software, Zuständigkeiten und Grenzen | Publizierte Mathematik, ausführbare Software und den von der Person selbst nachgerechneten Anteil konkret auseinanderhalten. |

Der Text und das Drehbuch sind mit KI-Unterstützung erstellt. Die tatsächlichen menschlichen Beiträge und gegebenenfalls weitere Hilfsmittel müssen von den Beteiligten nach ihrer Arbeit eingetragen werden. Ein eigenständig eingesprochenes Video und die Zuordnung zu einem offiziell zugelassenen Problem gehören zur tatsächlichen Einreichung.

Die Frage für einen lokalen Demonstrationslauf lautet, wie man vom unbekannten Kettenbruch auf eine endliche Summe und von dieser Summe auf π² kommt. Die beiden Reproduktionen, der veränderte Exponent und der absichtlich beschädigte Zeuge eignen sich für die Demonstration. Der algebraische Schritt lässt sich am Teleskoprand zeigen, der analytische Schritt am harmonischen Mittel in der Mitte des Pascalschen Dreiecks. Ein Mensch müsste für eine tatsächliche SAIR-Einreichung ein zugelassenes Problem wählen und das vorgeschriebene Video selbst erläutern. [Regeln der Understanding Challenge](https://github.com/SAIRcompetition/understanding-challenge-season1/blob/main/rules/overview.md)
