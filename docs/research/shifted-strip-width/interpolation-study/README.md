# Die Breitenrekurrenzen für acht und neun Zeilen aus Zählwerten finden

Aus den Zählwerten für acht Zeilen rekonstruiert das Regelsuche-SDK einen Operator der Ordnung sechs und vom Grad 147. Seine sieben Polynome haben 1.036 ganzzahlige Koeffizienten von höchstens 629 Bit. Für neun Zeilen liefert dasselbe Verfahren die Ordnung acht und den Grad 305 mit 2.754 Koeffizienten. Ein gesonderter Beweis leitet die beiden Operatoren für alle Breiten her. [Acht Zeilen](../eight-operator.tsv) · [Neun Zeilen](../nine-operator.tsv) · [Beweis und Mindestordnungen](../odd-width-results.md)

## Vorab festgelegte Daten

Die ersten 1.500 Breiten im Körper modulo 998244353 bildeten den Trainingssatz. Der Suchraum umfasste die Ordnungen 1 bis 12. Pro Ordnung durfte die Spaltenzahl die Zahl der Trainingsfenster nicht übersteigen. Die Breiten 1.501 bis 1.600 wurden vor der Quellrechnung zur Kontrolle reserviert. A posteriori schließt der Rangtest alle nichttrivialen Rekurrenzen über den rationalen Zahlen mit den folgenden Grenzen und Startindex eins aus. Die modulare Reduktion eines primitiven ganzzahligen Koeffizientenvektors ist von null verschieden.

| Höchste Ordnung | Ausgeschlossener Koeffizientengrad bis einschließlich |
|---:|---:|
| 1 | 748 |
| 2 | 498 |
| 3 | 373 |
| 4 | 298 |
| 5 | 248 |
| 6 | 146 |

Die eindeutige modulare Richtung bei Ordnung sechs, Grad 147 erfüllte alle 100 reservierten Fenster. Auch die Ansätze in Ordnung sieben und acht ergaben Relationen, dort ab Grad 98 beziehungsweise 81. Die bekannten Operatoren für vier, fünf, sechs und sieben Zeilen erfüllen sämtliche jeweils verfügbaren Fenster derselben Quellrechnung.

Für die Rekonstruktion des ganzzahligen Operators wurde der Grad bei 147 fixiert. Für jedes von 52 Primfeldern wurden erneut 1.100 Breiten gezählt. Auf 1.050 Trainingsbreiten folgten jeweils 50 Kontrollen. 50 Primzahlen dienten der rationalen Rekonstruktion. Die beiden letzten Primzahlen wurden dafür ausgelassen. In beiden stimmen anschließend sämtliche 1.036 Koeffizienten nach projektiver Normierung überein. Alle sechs vorhergesagten Nullstellen des Polynoms der jeweils höchsten $n$-Potenzen ergeben sich anschließend über den rationalen Zahlen. Lässt man $d$ die Werte $1,-27,729,3125,-84375,-823543$ durchlaufen, so sind die Nullstellen $8^8/d$.

Für die anschließende Kontrolle außerhalb sämtlicher Trainings- und Kontrollfenster wurde Breite 2.003 gewählt. Der Zähler und die Fortsetzung liefern dieselbe ganze Zahl mit 14.360 Dezimalstellen. Für den direkten Vergleich genügten 1.611 unabhängige Primkörperbilder. Ihr Produkt hat 48.085 Bit und liegt über der Schranke $8^{8n}=2^{48072}$ für die tatsächliche Zählzahl. Der SHA-256 der Dezimalziffern mit LF ist `0e5a7924a3992660226ca0ee8d58bad0f3a6af2e386edc795bbf15b844e6b66e`. Die sechs Anfangswerte aus ganzzahliger Zählung sind $1,1,128,195025,1546100352,40820345224064$.

## Neun Zeilen

Für die Ausweitung auf neun Zeilen wurden die ersten 2.800 Breiten modulo 998244353 als Trainingsmenge und die Breiten 2.801 bis 2.900 für den anschließenden Test festgelegt. Gesucht wurde bei den Ordnungen sechs bis zehn. In Ordnung acht blieb genau eine Richtung bei Grad 305. Sie erfüllte alle 100 nachfolgenden Fenster. In Ordnung sieben schließt die Interpolationsbasis jeden Grad bis 348 aus. In Ordnung neun sank der kleinste Grad auf 188.

Die [neun Koeffizientenpolynome](../nine-operator.tsv) haben jeweils Grad 305, somit 2.754 von null verschiedene ganzzahlige Koeffizienten. Ihr größter Betrag hat 1.445 Bit. Die symmetrische rationale Rekonstruktion aus 102 Primfeldern und die vollständig ausgesparten Prüffelder 991567873 und 991363073 reproduzieren alle 2.754 Koeffizienten. Je Feld wurden 2.770 Trainingsbreiten und 50 Kontrollbreiten verwendet. Die acht rationalen Nullstellen des charakteristischen Polynoms sind $9^9/d$ für $d$ aus der Acht-Zeilen-Liste, ergänzt um $-19683$ und $9^9$. Dies stimmt mit den acht Zerlegungen von neun in ungerade Teile überein.

Die vor dem ganzzahligen Lift zur unabhängigen Kontrolle festgelegte Breite 3.001 ergibt 25.626 Dezimalstellen. Sämtliche 2.883 direkten Feldbilder stimmen mit der Fortsetzung überein. Das Produkt der Moduli hat 85.638 Bit, während die Schranke $9^{9n}$ für die Zahl aller Zeilenwörter 85.617 Bit aufweist. Der SHA-256 der Dezimalziffern mit LF ist `30bc63c4cd81b1a7570b1679785ab8ae2b81375c9b336afb65e096226d443218`.

## Interpolationsbasis

Für Ordnung $r$ dient der Einheitsbasissatz von $\mathbb F_p[x]^{r+1}$ als Start. Ein Fenster mit Start $n$ wirkt durch $\ell_n(b)=\sum_j b_j(n) A(n+j)$. Unter den Basiszeilen mit $\ell_n(b_i)\ne0$ wähle man als Pivot $v$ diejenige kleinsten Grades, bei Gleichstand die erste. Von jeder anderen Zeile $b_i$ ziehe man $\ell_n(b_i)v/\ell_n(v)$ ab. Zuletzt ersetze man $v$ durch $(x-n)v$. Wenn alle Diskrepanzen null sind, gilt das Fenster bereits für das gesamte Modul.

Die Transformation liefert eine Basis sämtlicher Relationen für die bis dahin geprüften Fenster. Nach der Elimination muss nur noch der polynomiale Multiplikator des Pivots bei $n$ verschwinden. Diese Multiplikatoren sind genau die Vielfachen von $x-n$. Die jeweils letzte Position im höchsten Grad ist am Anfang für jede Zeile verschieden. Durch die Pivotwahl behält jede Zeile ihre Position. Der Grad einer Linearkombination ist deshalb das Maximum der mit ihren Multiplikatoren addierten Zeilengrade. Insbesondere gibt der kleinste Zeilengrad die tatsächliche untere Gradgrenze an. Mit einer einzelnen Zeile dieses Grades ist die Richtung bis auf Skalierung eindeutig.

## Reproduktion über das Regelsuche-SDK

Der Einstieg `RegelsucheDiscovery.searchModularPolynomialRecurrenceByInterpolation` unterstützt bis zu 16 Vorgängerpositionen, Koeffizientengrad 511, 128 verschiedene Primfelder und 4.096 Terme je Feld. Die obere Gradgrenze einer konkreten Suche folgt zusätzlich aus der Zahl der unabhängigen Fenster. Die Implementierung der Interpolationsbasis sowie die gemeinsame rationale Rekonstruktion liegen im Mathematikkern.

Der Acht-Zeilen-Test erzeugt alle 55.000 Zählwerte für 50 Felder aus dem Java-Windungszähler. Der SDK-Aufruf erhält eine Suchgrenze von Ordnung sechs und Grad 160 und hält jeweils 50 Breiten zurück. Der Neun-Zeilen-Test verwendet analog 102 Felder mit jeweils 2.820 Beobachtungen, die maximale Ordnung acht, die Gradgrenze 320 und 50 zurückgehaltene Breiten je Feld. Bei beiden Tests wird jeder entdeckte Koeffizient mit der jeweiligen veröffentlichten Tabelle verglichen. Zwei weitere Tests prüfen den Vergleich mit der dichten Suche bei negativem Startindex, eine veränderte zurückgehaltene Beobachtung, uneindeutige Daten und unzulässige Eingaben.

Beide Studien laufen vollständig mit dem Java-25-Windungszähler, wenn man aus der Projektwurzel folgenden Befehl ausführt.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=PolynomialInterpolationDiscoveryTest -Dsurefire.failIfNoSpecifiedTests=false \
  -DeightRowInterpolationStudy=true -DnineRowInterpolationStudy=true
```

Der Neun-Zeilen-Test kann zusätzlich die unabhängigen Beobachtungen aus dem unten beschriebenen C++-Lauf verwenden. Dafür ergänzt man den Maven-Aufruf um `-DnineRowPrimeImageDirectory=/absoluter/pfad/zur/nine-image-cache`. In diesem Modus kontrolliert der Test Breite 8, die letzte Trainingsbreite 2.770 und die letzte Kontrollbreite 2.820 in jedem der 102 Felder direkt über den Java-Zähler. Anschließend rekonstruiert das Java-SDK den Operator aus den 287.640 gelieferten Werten. Im Nachlauf mit diesem Datensatz bestanden alle vier Tests. Die reine Testzeit betrug 103 Sekunden.

## Reproduktion mit einer zweiten Implementierung

Die C++-Programme liefern einen vom Java-SDK unabhängigen Nachlauf. Der Determinantenzähler verwendet den Logarithmusableitungskern und eine zyklisch eingebettete Cauchy-Faltung. Für die nicht auf dem dichten Gitter befindliche Randzeile verwendet er die Einzelgewichte direkt. Der Rangkern und die Feldarithmetik benötigen einen C++17-Compiler mit einem vorzeichenlosen 128-Bit-Ganzzahltyp. Die Python-Läufe benötigen SymPy. Die erzeugten Zwischenstände landen im aktuellen Studienordner.

```sh
cd docs/research/shifted-strip-width/interpolation-study
g++ -O3 -std=c++17 widths.cpp -o widths
g++ -O3 -std=c++17 relations.cpp -o relations
./widths 1600 8 > pilot.tsv
./relations pilot.tsv 8 1500 1 12 candidate
python3 generate_images.py 52
python3 lift.py image-cache recovered.tsv
cmp recovered.tsv ../eight-operator.tsv
python3 verify_counts.py --height 8
```

Die zusätzliche Studie für neun Zeilen verwendet dieselben Programme.

```sh
./widths 2900 9 > pilot-nine.tsv
./relations pilot-nine.tsv 9 2800 6 10 nine
python3 generate_images.py 104 9
python3 lift.py nine-image-cache recovered-nine.tsv --height 9
cmp recovered-nine.tsv ../nine-operator.tsv
python3 verify_counts.py --height 9
```
