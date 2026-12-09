# Breitenrekurrenzen für geordnete Rechteckfüllungen

Für jede feste Höhe ist jetzt die exakte Mindestordnung bestimmt. Die vollständig hergeleiteten Operatoren für acht und neun Zeilen erreichen Ordnung 6 und 8. [Allgemeiner Beweis, konkrete Operatoren und Reproduktion](odd-width-results.md)

Für die sechste Zeile der [Tabelle A181196](https://oeis.org/A181196) findet und beweist Regelsuche eine Rekurrenz der Ordnung **4** mit Polynomkoeffizienten vom Grad **46**. Die fünf Polynome stehen vollständig in [operators.tsv](operators.tsv), je Zeile als ganze Zahlen vom konstanten bis zum höchsten Koeffizienten. Für alle drei Zeilenzahlen verwendet jeder Operator

\[
\sum_{j=0}^r p_j(n)a_{n+j}=0,\qquad n\ge1.
\]

Auch die [Untergrenze ist bewiesen](minimal-order.md). Für diese Zählfolge ist vier die kleinste Ordnung einer homogenen linearen Rekurrenz über den rationalen Funktionen der Breite. Bei Ordnung vier ist 46 der kleinste mögliche Maximalgrad polynomialer Koeffizienten.

Die Anfangswerte sind 1, 1, 32 und 5741. Bei Breite eins verwendet die Folge die OEIS-Konvention. Für alle Breiten ab zwei zählt sie die in der Quelle definierten Füllungen. Die vier Anfangswerte und die Rekurrenz bestimmen jeden weiteren Wert eindeutig. [Beweis für alle positiven Startindizes](proof.md) · [Ausführbarer Prüfer](verify_width_recurrence.py)

## Blind bestimmte Operatoren

| Zeilen | Ordnung | Grad | Koeffizienten | Vergleich |
|---:|---:|---:|---:|---|
| 4 | 2 | 9 | 30 | Alle stimmen nach primitiver Normierung mit der veröffentlichten Rekurrenz für A181198 überein. |
| 5 | 3 | 24 | 100 | Alle stimmen nach primitiver Normierung mit der veröffentlichten Rekurrenz für A181199 überein. |
| 6 | 4 | 46 | 235 | Der größte Koeffizient benötigt 165 Bits. [Ordnung vier ist minimal über den rationalen Funktionen der Breite.](minimal-order.md) |

Die Java-Suche bekommt ausschließlich Reste der Zählwerte modulo 13 verschiedenen Primzahlen, die Breiten 1 bis 250 und dieselben Suchgrenzen (Ordnung bis 6, Grad bis 60). Die Werte bis Breite 240 bestimmen das Modell. Die letzten zehn werden nur zur Bestätigung verwendet. Der erste Primkörper schlägt die Ordnung und den kleinsten unterstützten Grad vor. Die Zahl unabhängiger Trainingsfenster begrenzt die größte prüfbare Koeffizientenzahl. Nach Elimination und rationaler Rekonstruktion über mehrere Primzahlen prüft der Kern sämtliche Fenster und die Führungskoeffizienten der zurückgehaltenen Prognosen. Erst danach liest der Test die Vergleichsoperatoren.

Die Vier- und Fünfzeilenformeln stammen fachlich aus der Arbeit von [Kauers und Koutschan](https://cs.uwaterloo.ca/journals/JIS/VOL26/Koutschan/kout4.html). Die externe Kontrolle hat die beiden [OEIS-Formeln](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/tree/61279a28e2b66a204d243d390acb61b1f0e714c2/code/data) symbolisch expandiert und alle Ganzzahlkoeffizienten mit den unabhängig gefundenen Vektoren verglichen. Für [vier](https://www.tomdco.com/research/v1.72.0/a181198-order-two) und [fünf Zeilen](https://www.tomdco.com/research/v1.70.0/a181199-two-winding-reduction) gibt es außerdem Beweisunterlagen von Tomás Correia.

## Zwei Formeln und die wörtliche Definition als Gegenrechnung

1. Der Java-Kern verwendet die in Correias Fünfzeilenarbeit hergeleiteten erzeugenden Funktionen des Ausschlussprozesses. Die Koeffizienten von \(F(u)F(-u)\) ergeben die geraden Höhen, der ungerade Teil von \(F(u)^2\) die ungeraden Höhen. Für sechs Zeilen ist erstmals der dritte Windungskoeffizient des inneren Determinanten nötig. Konkret gilt für \(b_k=a_{k,n}/(kn)!\) die Beziehung \(2b_6=\mathcal D_3(R_0)+2b_1b_5-2b_2b_4+b_3^2\). Die Implementierung summiert die Partitionen 3, 2+1 und 1+1+1 der Windungszahl. Die Vandermonde-Quotienten werden einmal je verschobener Zeile und einmal je Paar berechnet. Der chinesische Restsatz liefert durch die Zeilenwortschranke \(0\le a_{k,n}\le k^{kn}\) einen eindeutig bestimmten ganzzahligen Zählwert. Der Kern zählt inzwischen die Höhen 1 bis 7 bei Breiten 1 bis 512 exakt. Einzelne Primkörperbilder sind bis Breite 1024 verfügbar.
2. Der Test zählt für jede Höhe 1 bis 7 und Breite 1 bis 10 die zulässigen topologischen Sortierungen direkt. Vor dem nächsten Eintrag in einer unteren Zeile müssen alle Vorgänger der darüberliegenden Zeile gefüllt sein. Alle 70 Ergebnisse stimmen mit der Windungsrechnung überein. Bei Breite eins wird die geordnete Rechteckfüllung nach der Folgenkonvention gezählt.
3. Ein getrennter [Python-Prüfer](pfaffian_replay.py) verwendet die Matching-Momenten-Summe aus [Proposition 6.4](https://doi.org/10.5281/zenodo.24724638) eines unbegutachteten Manuskripts. Die Berechnung umfasst bei Höhe sechs alle 15 Matchings. Sie verwendet keine Windungsdeterminanten. Bei den größeren Breiten operiert NumPy auf ganzen Resten. Zwischen zwei Multiplikationen wird modular reduziert, die Ebenensumme bleibt innerhalb der 64-Bit-Grenze.

| Breite | Exakte Windungs-/CRT-Zahl gegen fortgeschriebene Sechs-Zeilen-Rekurrenz | Pfaffian modulo 998244353 | Pfaffian modulo 1004535809 |
|---:|---|---:|---:|
| 251 | gleich | 412221926 | 898500830 |
| 340 | gleich | 495594890 | 343047698 |
| **401** | **gleich, 1821 Dezimalstellen** | **263614652** | **704649022** |

Die explorative Suche hatte Breiten bis 340 in einem Primkörper gesehen. Breite 401 wurde nach Fixierung des Operator-Hashes im [Bestätigungsprotokoll](prospective.md) gewählt. [Vollständige Ganzzahl](width401.txt), SHA-256 einschließlich abschließendem LF: `4a02fb09c60aaf584ed3f3f4db59398651b996fe6f20635abe5464474f1472d4`. Auch für Höhe vier und fünf stimmen die beiden exakten Zahlen an 251 und 340 überein.

Die [symbolische Eliminierung einer Summationsachse](linear-source.md#herleitung-der-momentenrelationen) reduziert die zweite Quellform auf einen Doppelsummenlauf. Auch die vollständige 1821-stellige Ganzzahl an Breite 401 wurde auf diesem Weg über 209 Primkörper rekonstruiert. Zwei dort dokumentierte unabhängige Beweisversuche untersuchen die kombinierte Matching-Summe und den rationalen Diagonalausdruck.

Die [zweite Eliminierung](linear-source.md) liefert eine einfache endliche Summe mit 15 Termtypen. Damit wird eine einzelne Restklasse in linearer Zeit und linearem Speicher aus der Zählformel berechnet. Alle Breiten 1 bis 1024 und die vorab festgelegte Breite 10007 stimmen modulo zwei Primzahlen mit dem Operator überein. An der ebenfalls festgelegten Breite 2001 stimmen alle 9279 Stellen der durch 1039 Primkörper rekonstruierten ganzen Zahl.

[Spiegelung und Austausch zweier Cauchy-Indizes](proof.md#innerer-summand-und-schluss-des-beweises) führen die beiden Argumente \(2n+s\) und \(2n-s\) zusammen. Für den letzten inneren Koeffizienten besitzt der rekonstruierte Operator ein exaktes Teleskopzertifikat. Zusammen mit der [äußeren Teleskopierung](proof.md#äußerer-summand) beseitigt dies im Inneren des Operatorresiduums alle mit dem Summationsindex beweglichen Transformierten. Die Endrechnung fasst die Randwerte und festen Momente in neun Koeffizienten zusammen. Alle neun verschwinden identisch im rationalen Funktionenkörper. Die Startindizes 1 bis 99 werden zusätzlich direkt aus den exakten Zählwerten geprüft.

## Faktorisierung des bewiesenen Operators

Mit dem Verschiebungsoperator \((Ey)_n=y_{n+1}\) zerfällt der normierte Operator exakt:

\[
L/p_4=(E-q_4(n))(E-q_3(n))(E-q_2(n))(E-q_1(n)).
\]

[factors.tsv](factors.tsv) enthält Zähler und Nenner aller vier rationalen Faktoren in Anwendungsreihenfolge. Die Faktorsuche benutzte die vier Nullstellen des charakteristischen Polynoms der höchsten Koeffizienten, hypergeometrische Fakultätsquotienten und die Suche nach einem rationalen Vorfaktor. Beispielsweise löst \(\binom{6n}{n}(8n-3)/(6n-1)\) den rechten Faktor. Der Java-Prüfer spielt das nichtkommutative Produkt separat nach. Für einen verschobenen Koeffizienten gilt \(E f(n)=f(n+1) E\). Die Faktorgrade sind 6, 13, 33 und 58. Nach gemeinsamem Nenner ist der Grad jeder zu prüfenden Polynomdifferenz höchstens \(46+4\cdot6+3\cdot13+2\cdot33+58=233\). Die Prüfung an 234 verschiedenen positiven ganzen Zahlen beweist deshalb sämtliche Koeffizientengleichheiten polynomial. Die Nenner und der ursprüngliche Führungskoeffizient sind für alle \(n\ge1\) strikt positiv, wie der Prüfer durch Verschiebung nach \(n=1+t\) nachweist. Vertauschte Faktoren und eine Änderung des konstanten Koeffizienten scheitern.

Die [Reduktion der beiden Produkte beweglicher Transformierter](linear-source.md#die-beiden-produkte-beweglicher-transformierter) findet den rechten Faktor auch in der Quelle. Der homogene Binomialanteil eines Terms summiert sich zu exakt \(-16[b(n)-6(-1)^n]/9\) mit \(b(n)=(8n-3)\binom{6n}{n}/(6n-1)\). Die partielle Summation der tatsächlichen Produkte lässt im Inneren der Summe höchstens einen beweglichen Transformierten zurück. Für den Koeffizienten des Transformierten am Argument \(4n+s\) ist die Wirkung des vollständigen Operators eine exakt nachgewiesene Differenz im Summationsindex. Für \(n\ge17\) lässt sich der vollständige Rest dieses äußeren Quellterms einschließlich beider Ränder durch vier feste Momente und rationale Funktionen ausdrücken. Der Gesamtbeweis verrechnet diesen Beitrag mit den inneren Summen und den festen Quelltermen. [Teleskopierzertifikat und exakter Prüfer](proof.md#äußerer-summand)

Die Faktorisierung liefert vier hintereinander ausführbare Gleichungen erster Ordnung. Eine einfachere termweise Teleskopierung mit verschwindendem Rand für jedes Matching einzeln scheitert konkret. Bei Breite 2 sind alle 15 rationalen Einzelresiduen von null verschieden, ihre Summe verschwindet exakt. Das vollständige Zertifikat enthält die Beiträge beider Ränder und die Auslöschung zwischen den Matchings.

Die dominante Nullstelle des charakteristischen Polynoms ist \(6^6\). Formales Einsetzen von \(C(6^6)^n n^\alpha(1+\beta/n)\) in den Operator ergibt \(\alpha=-35/2\) und \(\beta=1225/72\). Beide Werte stimmen mit der unabhängig angegebenen festen-Höhen-Asymptotik des Manuskripts überein. Die Übereinstimmung liefert eine zusätzliche Kontrolle der aus dem Operator abgelesenen Asymptotik.

## Lokale Reproduktion

Der symbolische Prüfer benötigt Python mit SymPy und python-flint. Er regeneriert die Quellkoeffizienten und testet jede Auslöschung exakt.

```sh
python3 -m venv /tmp/shifted-strip-proof
/tmp/shifted-strip-proof/bin/python -m pip install sympy python-flint
/tmp/shifted-strip-proof/bin/python -I docs/research/shifted-strip-width/verify_width_recurrence.py
```

JDK 25 und Maven 3.9.9+ genügen für die vollständige Java-Studie.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am -Dtest=ShiftedStripDiscoveryTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DshiftedStripStudy=true test
```

Für die zusätzliche unabhängige Matching-Rechnung wird Python mit NumPy benötigt.

```sh
python3 -I docs/research/shifted-strip-width/pfaffian_replay.py 18 251 340 401
```

Die SDK-Methoden `searchModularPolynomialRecurrence`, `discoverModularPolynomialRecurrence`, `countShiftedStripTableaux` und `verifyRecurrenceFactors` delegieren an den mathematischen Kern. Berechnung und Suche sind im Maven-Quellstand verfügbar.

Die [Studie zu sieben festen Zeilen](seven-rows.md) erweitert den Zähler um eine weitere Höhe und untersucht einen Kandidaten der Ordnung fünf.
