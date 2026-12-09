# Wie viele Breitenverschiebungen braucht ein verschobener Streifen?

Die kleinste Ordnung einer homogenen linearen Rekurrenz der Tableauzahlen $A_m(n)$ mit rationalen Funktionen der Breite $n$ als Koeffizienten ist für jede feste positive Zeilenzahl $m$ genau die Anzahl ihrer Partitionen in ungerade Teile. Die Ordnung zählt den Abstand zwischen dem ersten und dem letzten benötigten Breitenindex. Beispielsweise hat 8 die sechs Zerlegungen $7+1$, $5+3$, $5+1+1+1$, $3+3+1+1$, $3+1+1+1+1+1$ und $1+1+1+1+1+1+1+1$. Rekurrenzen der Ordnung fünf scheiden damit bei acht Zeilen auch dann aus, wenn beliebig hohe Polynomgrade zugelassen werden.

Die Zählaufgabe ist als A181196 in der OEIS verzeichnet. Der anonym erschienene Vorabdruck *Rank concordance of order statistics and the enumeration of shifted strips* beweist bereits, dass bei fester Höhe eine polynomiale Breitenrekurrenz existiert. Seine Integraldarstellung ist unsere Ausgangsquelle. Hier bestimmen wir die genaue Mindestordnung und konstruieren die Operatoren aus dieser Darstellung. [OEIS](https://oeis.org/A181196) · [Vorabdruck, Theorem B](https://www.evidencepress.org/releases/order-statistic-rank-concordance-shifted-strips/) · [Allgemeiner Beweis](exact-height-order.md)

Das englische Manuskript enthält die Herleitung, einen Zeitvergleich für vollständige ganze Zahlen und Anwendungen auf Rangvergleiche und Teilchentransport. [Review-Entwurf als PDF](../../forschungsnotizen/verschobene-streifen/shifted-strips-v1.pdf) · [Deutsche Lesefassung](../../forschungsnotizen/verschobene-streifen/index.html)

## Konkrete Operatoren

| Zeilen | Kleinste Ordnung | Kleinster Maximalgrad bei dieser Ordnung | Ganze Koeffizienten | Unabhängig kontrollierte Breite | Stellen im vollständigen Zählwert |
|---:|---:|---:|---:|---:|---:|
| 8 | 6 | 147 | 1.036 | 2.003 | 14.360 |
| 9 | 8 | 305 | 2.754 | 3.001 | 25.626 |

Die Tabellen enthalten die Koeffizienten von $\sum_{j=0}^r p_j(n) A_m(n+j)=0$ in aufsteigender Potenzordnung. Für beide Höhen gilt die Identität an jeder positiven Breite. Die Quelle gilt ab $n=2$. Das einzelne Fenster bei $n=1$ wird aus der OEIS-Konvention und direkt integrierten Anfangswerten geprüft. Das führende Polynom ist bei jedem positiven ganzzahligen Startindex ungleich null. Jeder Zählwert folgt deshalb eindeutig aus den Anfangswerten. [Acht Zeilen](eight-operator.tsv) · [Neun Zeilen](nine-operator.tsv) · [Prüfung der Operatoren samt Anfangswerten](verify_path_operator.py)

Zwei unabhängige Rechenwege liefern dieselben Koeffiziententabellen. Die erste Suche bekommt ausschließlich modulare Zähldaten. Bei beiden Höhen reserviert sie 100 zusätzliche Breiten. Für die weit entfernte Kontrollbreite übersteigt das Produkt der jeweils verwendeten Prüfprimzahlen eine obere Schranke für den ganzen Zählwert. Die zweite Rechnung eliminiert über $\mathbb Q(n)$ die Komponenten der Quellformel. Sie benötigt keine Beobachtungen. Die primitiven Operatoren aus beiden Verfahren stimmen in jedem Koeffizienten überein. Jeder weitere Operator derselben Ordnung ist ein rationales Vielfaches des minimalen Operators. Der gemeinsame Polynomteiler der veröffentlichten Koeffizienten ist eins. Daraus folgen bei minimaler Ordnung auch die angegebenen minimalen Maximalgrade. [Modulare Suche, Nachlauf und Reproduktion](interpolation-study/README.md) · [Unabhängige Kammerrechnung](ordinary-chambers.md)

Dasselbe Verfahren bestätigt für vier und fünf Zeilen die von Kauers und Koutschan angegebenen Operatoren der Ordnungen 2 und 3 bei den Graden 9 und 24. Für beide Höhen gibt es bereits gesonderte Beweisunterlagen von Tomás Correia. Hier folgen die Identitäten und ihre Minimalordnung aus demselben allgemeinen Satz. [Bisherige Belege und Koeffizientenabgleich](README.md)

Für zehn Zeilen hat der primitive Operator Ordnung 10. Seine elf Koeffizientenpolynome haben jeweils Grad 504 und zusammen den größten gemeinsamen Teiler eins. Der kleinste mögliche Maximalgrad bei dieser Ordnung ist daher 504. Alle 505 Koeffizienten von $p_{10}(1+t)$ sind strikt positiv, sodass die Rekurrenz bei jeder positiven ganzzahligen Breite eindeutig vorwärts rechnet. Der Prüfer erzeugt die vollständige Tabelle, kontrolliert ihren SHA-256-Wert und prüft die sieben Startfenster $n=1,\ldots,7$ mit dem Konventionswert $A_{10}(1)=1$ und den direkt am Tableauposet gezählten Werten bis Breite 17. [Reproduktion mit Python-FLINT](verify_ten_structure.py)

## Warum die Formel für alle Höhen gilt

1. Zwei Vorzeichenfunktionen im Zählintegral lassen sich als Pfaffiane entwickeln. Jede entstehende Komponente ist ein Kreis oder ein offener Weg. Nach Randintegration bleiben Produkte von Momenten ungerader Wege. Deren Kantenlängen summieren sich zur Höhe. So erhält jede ungerade Partition genau eine Koordinate. [Quellprojektion](odd-partition-theorem.md)
2. Das Erhöhen der Breite kann einen Weg in kleinere ungerade Wege zerlegen. Die so entstehende dreieckige Verschiebungsmatrix hat eine Zeile pro Partition. Die tatsächlichen Momentprodukte sind über den rationalen Funktionen der Breite linear unabhängig. [Verschiebung und Unabhängigkeitsbeweis](fence-algebra.md)
3. Jede Aufspaltung eines Teils in drei ungerade Teile koppelt die beiden Koordinaten. Diese Kopplung kann durch rationale Koeffizienten nicht entfernt werden. Die Zählquelle hat in jeder gröbsten Partition einen von null verschiedenen rationalen Koeffizienten. Ihre Verschiebungen erzeugen deshalb alle Koordinaten. Das liefert die untere Schranke. [Dreifachaufspaltungen](fence-covers.md) · [Quellkoeffizienten und Minimalordnung](exact-height-order.md) · [Unabhängiges Argument zu den Unterräumen](refinement-submodules.md)

Eine zweite Rechnung bestimmt dieselben gröbsten Quellkoeffizienten, indem sie die kleinste und größte Koordinate gleichzeitig fixiert. [Unabhängige Herleitung](extremal-source.md)

Ein endlicher Gegencheck prüft die Ränge für alle Höhen von 1 bis 24 an regulären Stellen in Primkörpern. Bei Höhe 18 haben zwei verschiedene Partitionen denselben charakteristischen Wachstumsfaktor, und dennoch bleibt die Ordnung 46. Bei Höhe 24 gibt es 117 verschiedene Faktoren und die Ordnung ist 122. Der Beweis über rationale Funktionen unterscheidet diese Fälle auch bei übereinstimmenden Grenzwerten. [Rangzertifikate](cyclic-width-witnesses.md)

## Nachrechnen

Die SDK-Methode `RegelsucheDiscovery.minimumShiftedStripWidthRecurrenceOrder(int)` liefert die bewiesene Ordnung als `BigInteger`. Die Bestimmung der Ordnung benötigt keine Tableauzählung. Der symbolische Operatoraufbau für eine gewählte Höhe benötigt zusätzliche Zeit und Speicher. Für die folgenden Prüfungen in diesem Verzeichnis werden Python 3, python-flint und für die gesonderte Prüfung der Momentunabhängigkeit SymPy verwendet.

~~~sh
python3 -I verify_strip_projection.py
python3 -I verify_strip_top.py
python3 -I verify_fence_covers.py 11
python3 -I verify_path_operator.py 4 operators.tsv
python3 -I verify_path_operator.py 5 operators.tsv
python3 -I verify_path_operator.py 8 eight-operator.tsv
python3 -I verify_path_operator.py 9 nine-operator.tsv
python3 -I chamber_ore_operator.py 8 --chambers --check eight-operator.tsv
python3 -I chamber_ore_operator.py 9 --projected --check nine-operator.tsv
python3 -I cyclic_width_witness.py 8 9 18 24
~~~

Mit `python3 -I chamber_ore_operator.py 9 --emit > derived.tsv` lässt sich der primitive Operator für neun Zeilen direkt aus der Quelle erzeugen. Das Höhenargument ist frei wählbar.

Auch Paare von Ordnungsstatistiken mit festen Randabständen lassen sich in demselben Raum ausdrücken. Für sie liefert die Methode eine obere Grenze für die Rekurrenzordnung. [Herleitung und Beispiel für Kendalls Rangkorrelation](rank-statistics.md)

Für acht Zeilen gibt es außerdem eine direkte Identität zwischen der Acht- und der Sieben-Zeilen-Folge. Ein unabhängiger Prüfer behandelt auch die Stelle, an der die rationale Darstellung einen Nenner null hat. Für beide Höhen existiert ein zusätzlicher Minimalitätsnachweis anhand der konkreten rationalen Faktoren. [Identität zwischen acht und sieben Zeilen](eight-structure.md) · [Prüfer für acht Zeilen](verify_eight_from_seven.py) · [Faktorprüfung für neun Zeilen](verify_nine_structure.py)
