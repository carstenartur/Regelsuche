# Ein eigenständiger Zeuge mit zwölf kleinen Ganzzahlen

Auf 23 gleich breiten Zellen der Länge 2/23 seien die mit 104 multiplizierten Höhen bis einschließlich der Mitte

```
0  0  18  56  75  9  87  60  63  82  104  88
```

Rechts der Mitte folgen die elf vorherigen Werte in umgekehrter Reihenfolge. Diese Liste bestimmt die gesamte Konstruktion. Die 23 Höhenzähler summieren sich zu 1196, also ist die Masse genau eins. Für die ganzzahligen Verschiebungen 0 bis 22 lauten die unnormierten Überlappungen

```
32952 47360 47392 47418 47426 47376 47411 47404 47426 47422 46557 46194
35497 33546 28507 22996 19644 14416 15172 7696 1872 0 0
```

Wegen der Spiegelsymmetrie besitzen die negativen Verschiebungen dieselben Werte. Zwischen zwei Gitterpunkten ist die Überlappung affin. Das Maximum wird bei den vier Zellverschiebungen −8, −4, 4 und 8 erreicht. Somit gilt

$$C_{1b}\le\frac{2\cdot47426}{23\cdot104^2}=\frac{1031}{2704}=0{,}3812869822485207\ldots.$$

Dies verbessert den 15-Zellen-Vergleich von Haugland (0,38153155) und die im ersten Versuch gefundenen interpolierten Regeln. Haugland selbst publizierte mit feineren Gittern bereits stärkere Schranken. Die Verfeinerung von Pangs Großkonstruktion im selben PR ist ebenfalls stärker. [Haugland, 2016](https://arxiv.org/abs/1609.08000) · [Großkonstruktionen](README.md)

## Suche und Nachrechnung

Die explorative Anschlussstudie benutzte keine Ausgangsdichte eines anderen Autors. Sie variierte gespiegelte Stufenhöhen auf kleinen ungeraden Gittern. Für das 23er-Gitter minimierte SLSQP die maximale Überlappung bei vorgegebener Masse mit 65 Initialisierungen und Seed 73. Bei kontinuierlichen Kandidaten unter 0,3816 wurden die inneren Höhen auf beide benachbarten ganzen Werte gerundet und die mittlere Höhe aus der exakten Masse bestimmt. Es wurden alle geraden Nenner von 2 bis 128 probiert. Die Suche ist heuristisch. Die Überlappungswerte des aufgeführten Zeugen lassen sich mit ganzzahliger Schulrechnung prüfen.

```sh
OPENBLAS_NUM_THREADS=1 python docs/research/compact-minimum-overlap/quantized_search.py
mvn -pl regelsuche-math-algorithms -am -Dtest=MinimumOverlapTest -Dsurefire.failIfNoSpecifiedTests=false test
```
