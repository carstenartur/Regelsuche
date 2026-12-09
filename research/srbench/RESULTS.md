# CAVA SRBench · Suchprofile und Modellauswahl

**Messstand 9. Dezember 2026** · Regelsuche bei `60b093012bc27fbe1589c55eb1501ed5a52a4bd1` mit dem lokalen Patch

Die [Folgestudie](CROSS_VALIDATION.md) prüft inzwischen auch die unten
vorgeschlagene wiederholte Kreuzvalidierung mit linearer Alternative.

**Empfehlung.** Den Standard `joint/parsimonious` beibehalten. Die Kombination
`robust/bounded` fängt die bekannte Polstelle ab und findet auf Shear Flow
eine algebraisch passende Formel. Auf Vineyard bleibt die lineare Regression
über weitere Aufteilungen deutlich stabiler. Auch bei den vier zusätzlichen
Datensätzen gibt es Rückschritte.

## Was bei Vineyard schiefgeht

Die 15 Trainingszeilen des ursprünglichen Splits liefern der SDK-Rangfolge
nur je eine innere und eine randnahe Validierungszeile. Das ergibt sich aus
`max(1, n / 8)` mit Ganzzahldivision in `ValidationDesign.split`.
`ModelValidation.rank` gewichtet den schlechteren der beiden normalisierten
Fehler und die Modellkomplexität. Ein großer Fehler an einer anderen
Trainingsstelle kann so unentdeckt bleiben.

Bei Seed 42 gewinnt in allen neun kumulativen Profilen mit unveränderter
Auswahl dieselbe Funktion von `lugs_1990`.

\[
  \hat y = \frac{-72{,}35294}{\text{lugs\_1990}-13{,}02941}
\]

Bei einem Eingabewert von 13 sagt sie rund 2.460 voraus. Die zwei zugehörigen
Trainingswerte sind 22 und 16. Kein Testpunkt liegt direkt auf der Polstelle.
Schon bei 11 sagt das Modell 35,65 statt 23 voraus. Drei weitere Testzeilen
haben den Wert 10 und erhalten trotz unterschiedlicher Werte für `lugs_1989`
dieselbe Vorhersage 23,88.

| Konfiguration bei Seed 42 | Rang / Kandidaten | Test-R² | MAE |
| --- | ---: | ---: | ---: |
| Bisheriger Standard | 1 / 139 | −1,7384 | 5,8020 |
| Neue Kandidaten, bisherige Auswahl | 1 / 150 | −1,7384 | 5,8020 |
| Bisherige Kandidaten, `bounded` | 2 / 139 | 0,4419 | 2,9887 |
| Neue Kandidaten und `bounded` | 2 / 150 | 0,8084 | 1,7124 |
| PySR | – | 0,7734 | 1,8797 |
| Lineare Regression | – | 0,8440 | 1,5076 |
| AdaBoost | – | 0,9056 | 0,8500 |

Die neue Auswahl prüft die Trainingsvorhersagen gegen den beobachteten
Zielbereich, erweitert um je eine Zielspannweite. Sie verwirft den extremen
Ausdruck und wählt eine robuste Wechselwirkung beider Merkmale. Die strenge
Intervallprüfung `robust/guarded` erzielt hier dasselbe Ergebnis, enthält sich
jedoch bei Shear Flow mit Seed 42. Eine nicht nachweisbare Intervallschranke
kann auch an einer fehlenden maschinenlesbaren Darstellung liegen. Die
separate Kontrolle `robust/linear_guard` fällt bei Vineyard mit Seed 42 auf OLS
zurück. Ihre 0,8440 sind daher der linearen Regression zuzurechnen.

**Zusatztest mit 20 weiteren Aufteilungen.** Bei den Seeds 0 bis 19 liefern
der Standard und `robust/bounded` in jedem Paar das gleiche R². Der Median
ist −0,3478, der mediane MAE 2,9538. Lineare Regression gewinnt 15 von 20
Paaren und erreicht Median-R² 0,5942 und medianen MAE 2,1558. Der kombinierte
Ansatz wechselt in keinem dieser 20 Fälle zu OLS. Die extreme Polstelle
erklärt den Ausgangsfehler, aber nur einen Teil des Problems bei kleinen
Stichproben. Bei Seed 137 liegen die fünf Testziele zwischen 20 und 23.
Ein MAE von 3,59 führt dort bereits zu R² −11,18.

## Shear Flow und die ursprünglichen Prüfdaten

Bei `nested` erscheint erstmals in der kumulativen Reihe mit Seed 42 die
ausgewählte Formel `cos(x) / sin(y) * cos(y)`. Sie entspricht für
`sin(y) ≠ 0` dem Ausdruck `cot(y) * cos(x)` aus der
[CAVA-Beschreibung](https://github.com/cavalab/srbench/blob/1a15b21e78b2b2ae45e5c45679f53d00452e4b16/experiment/test/metadata.yaml).
`robust/bounded` liefert diese Formel bei allen drei Seeds. R² rundet jeweils
auf 1. Der höchste MAE beträgt 1,91 × 10⁻¹⁵. Die Aussage bezieht sich auf zufällig zurückgehaltene Zeilen derselben
Simulation. Sie prüft keine Übertragung auf neue Trajektorien.

Alle Werte in den folgenden Tabellen sind Test-R². „Standard“ steht für
`joint/parsimonious`, „Neu“ für `robust/bounded`, „OLS“ für lineare Regression.
Höhere Werte sind besser. Die Aufteilungen verwenden 15/5 bzw. 300/100 Zeilen
für Training und Test.

| Datensatz | Seed | Standard | Neu | OLS | PySR | Random Forest |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 192_vineyard_small | 42 | −1,7384 | 0,8084 | 0,8440 | 0,7734 | 0,8698 |
| 192_vineyard_small | 137 | −11,1835 | −11,1835 | −2,1772 | −4,1885 | −3,8506 |
| 192_vineyard_small | 2026 | 0,5946 | 0,5946 | 0,5381 | 0,4996 | 0,5208 |
| strogatz_shearflow1 | 42 | 0,9667 | 1,0000 | 0,1892 | 0,0703 | 0,9330 |
| strogatz_shearflow1 | 137 | 0,9570 | 1,0000 | 0,1492 | 0,2423 | 0,9509 |
| strogatz_shearflow1 | 2026 | 0,9334 | 1,0000 | 0,0149 | 0,5631 | 0,9682 |

## Unabhängige Datensätze

Im Hauptlauf erreichten mehrere PySR-Prozesse die gemeinsame Zeitgrenze.
Deshalb wurde die **gesamte** PMLB-Matrix für vier Verfahren mit jeweils
90 Sekunden pro Prozess erneut gerechnet. Alle 48 Zusatzläufe lieferten
Werte. Beide Messreihen bleiben getrennt. Das zusätzliche Limit ändert
weder die 12.000 PySR-Auswertungen noch die Suchprofile. Die Prozesse
liefen unter wechselnder Systemlast. Die Laufzeitunterschiede können daher
nicht allein den Algorithmen zugeschrieben werden.

| Datensatz | Seed | Standard | Neu | OLS | PySR |
| --- | ---: | ---: | ---: | ---: | ---: |
| 228_elusage | 42 | 0,6088 | 0,6088 | 0,4941 | 0,4511 |
| 228_elusage | 137 | 0,8950 | 0,4892 | 0,7698 | 0,7701 |
| 228_elusage | 2026 | 0,3898 | 0,3898 | 0,4377 | 0,4830 |
| 678_visualizing_environmental | 42 | −0,0385 | −0,0385 | 0,3641 | −0,0536 |
| 678_visualizing_environmental | 137 | 0,2413 | 0,2413 | 0,2555 | 0,1715 |
| 678_visualizing_environmental | 2026 | 0,1468 | 0,0115 | 0,2369 | 0,2124 |
| 210_cloud | 42 | 0,9396 | 0,9396 | 0,9364 | 0,9341 |
| 210_cloud | 137 | 0,6950 | 0,9276 | 0,9488 | 0,7297 |
| 210_cloud | 2026 | 0,7795 | 0,7795 | 0,8808 | 0,7847 |
| 687_sleuth_ex1605 | 42 | 0,7857 | 0,6522 | 0,7264 | 0,7986 |
| 687_sleuth_ex1605 | 137 | 0,6328 | 0,6328 | 0,6565 | 0,6694 |
| 687_sleuth_ex1605 | 2026 | −0,0003 | −0,0003 | 0,6043 | 0,7217 |

Bei den zwölf Paaren gewinnt `robust/bounded` fünfmal gegen PySR und
zweimal gegen OLS. Der Standard gewinnt ebenfalls fünfmal gegen PySR und
viermal gegen OLS. Gegen den Standard erzielt das neue Profil **einen Gewinn,
acht Gleichstände und drei Verluste**. Bei `210_cloud` mit Seed 137 steigt das
R² um 0,233. Die größten Verluste betreffen `228_elusage` mit Seed 137
(−0,406), `678_visualizing_environmental` mit Seed 2026 (−0,135) und
`687_sleuth_ex1605` mit Seed 42 (−0,133). Die 90-Sekunden-Reihe ergibt
mediane Prozesslaufzeiten von 4,37 s für den Standard, 6,59 s für
`robust/bounded`, 2,08 s für OLS und 21,99 s für PySR.

Die vier Datensätze enthalten 55, 111, 108 und 62 Zeilen in Tabellenreihenfolge.
Sie waren von der ursprünglichen Qualifikation getrennt. Die zufälligen
Zeilensplits teilen sich Beobachtungen über verschiedene Seeds. Bei
`228_elusage` kommen manche identischen Eingabekombinationen in Training und
Test vor. Die zwölf Werte sind keine zwölf unabhängigen Experimente. Ein
allgemeiner Rang oder eine statistisch gesicherte Überlegenheit folgt daraus
nicht.

## Vollständiger Hauptlauf mit 45 Sekunden

Von 504 gestarteten Versuchen lieferten 488 auswertbare Vorhersagen. Die
strenge Intervallprüfung enthielt sich achtmal. PySR erreichte achtmal
die Zeitgrenze, zweimal bei `228_elusage`, dreimal bei
`678_visualizing_environmental` und dreimal bei `210_cloud`. Alle 40 in beiden
PMLB-Reihen erfolgreichen Paare stimmen im R² bis auf 10⁻⁹ überein. Im
zweiten Lauf benötigte PySR jeweils 20,2 bis 25,7 Sekunden. Dass die zweite
Reihe unterhalb von 45 Sekunden blieb, spricht für den Einfluss der Last.
Der Hauptlauf nutzte fünf parallele Aufträge und der PMLB-Zusatzlauf drei.
Zeitweise liefen weitere Prüfungen und Messreihen auf demselben Rechner.

**Auswahl ohne beobachteten Rückschritt.** `joint/bounded` verbessert nur
Vineyard mit Seed 42 auf 0,4419 und lässt die anderen 17 R²-Werte unverändert.
`joint/extrapolation` verbessert zweimal `228_elusage`, lässt aber die
Vineyard-Polstelle bestehen. `robust/relative` gewinnt elfmal, verschlechtert
vier Werte und behält bei Vineyard mit Seed 42 ebenfalls die Polstelle.
Diese Befunde stammen aus demselben Vergleich. Sie sind keine unabhängige
Bestätigung für die nachträgliche Wahl eines Profils.

Die Bilanz zählt höhere, gleiche und niedrigere R²-Werte gegenüber dem
Standard. Die Toleranz beträgt 10⁻⁹. Die Zeiten sind Mediane erfolgreicher
Prozesse einschließlich Start und Vorhersage. Die letzten beiden Spalten
betreffen ausschließlich Seed 42. Ein Strich bezeichnet eine Enthaltung.

| Verfahren | Gültig | Besser / gleich / schlechter | Zeit in s | Vineyard | Shear Flow |
| --- | ---: | ---: | ---: | ---: | ---: |
| `joint/parsimonious` | 18/18 | 0 / 18 / 0 | 5,85 | −1,7384 | 0,9667 |
| `recombined/parsimonious` | 18/18 | 0 / 17 / 1 | 6,04 | −1,7384 | 0,9667 |
| `expanded/parsimonious` | 18/18 | 0 / 17 / 1 | 6,15 | −1,7384 | 0,9667 |
| `projected/parsimonious` | 18/18 | 0 / 17 / 1 | 6,53 | −1,7384 | 0,9667 |
| `decimal/parsimonious` | 18/18 | 0 / 17 / 1 | 6,77 | −1,7384 | 0,9667 |
| `nested/parsimonious` | 18/18 | 3 / 14 / 1 | 6,37 | −1,7384 | 1,0000 |
| `inner/parsimonious` | 18/18 | 3 / 14 / 1 | 6,86 | −1,7384 | 1,0000 |
| `shared/parsimonious` | 18/18 | 3 / 14 / 1 | 7,52 | −1,7384 | 1,0000 |
| `robust/parsimonious` | 18/18 | 4 / 11 / 3 | 6,78 | −1,7384 | 1,0000 |
| `joint/best` | 18/18 | 2 / 11 / 5 | 5,95 | −1,7384 | 0,9667 |
| `joint/relative` | 18/18 | 8 / 3 / 7 | 5,77 | −1,7384 | 0,8119 |
| `joint/extrapolation` | 18/18 | 2 / 16 / 0 | 5,18 | −1,7384 | 0,9667 |
| `joint/guarded` | 12/18 | 5 / 1 / 6 | 6,26 | −0,0608 | – |
| `joint/bounded` | 18/18 | 1 / 17 / 0 | 5,75 | 0,4419 | 0,9667 |
| `robust/best` | 18/18 | 5 / 9 / 4 | 7,19 | −1,7384 | 1,0000 |
| `robust/relative` | 18/18 | 11 / 3 / 4 | 7,05 | −1,7384 | 1,0000 |
| `robust/extrapolation` | 18/18 | 5 / 10 / 3 | 7,34 | −1,7384 | 1,0000 |
| `robust/guarded` | 16/18 | 7 / 1 / 8 | 7,15 | 0,8084 | – |
| `robust/bounded` | 18/18 | 5 / 10 / 3 | 6,89 | 0,8084 | 1,0000 |
| `robust/linear_guard` | 18/18 | 5 / 10 / 3 | 7,59 | 0,8440 | 1,0000 |
| `sklearn_linear` | 18/18 | 10 / 0 / 8 | 2,19 | 0,8440 | 0,1892 |
| `sklearn_ridge` | 18/18 | 7 / 0 / 11 | 3,14 | 0,7404 | 0,1062 |
| `sklearn_lasso` | 18/18 | 8 / 0 / 10 | 3,23 | 0,7740 | −0,0007 |
| `sklearn_randomforest` | 18/18 | 9 / 0 / 9 | 3,39 | 0,8698 | 0,9330 |
| `sklearn_adaboost` | 18/18 | 6 / 0 / 12 | 3,42 | 0,9056 | 0,6250 |
| `sklearn_sgd` | 18/18 | 4 / 0 / 14 | 2,85 | 0,8596 | 0,1763 |
| `sklearn_mlp` | 18/18 | 6 / 0 / 12 | 3,33 | 0,7841 | 0,6844 |
| `pysr` | 10/18 | 5 / 0 / 5 | 23,01 | 0,7734 | 0,0703 |

## Grenzen und Wiederholung

Die beiden ursprünglichen Fixtures waren vor der Entwicklung der Prüfregeln
bekannt. Der ergänzende Vineyard-Test verwendet dieselben 20 Beobachtungen.
Die 90-Sekunden-Reihe wurde nach den ersten Zeitüberschreitungen ergänzt.
Diese Ergebnisse sind explorativ. Ein zukünftiger Test sollte die
Modellauswahl für kleine Stichproben auf weiteren, bisher ungenutzten
Datensätzen untersuchen. Sinnvoll ist ein Vergleich der bisherigen
Einzelaufteilung mit wiederholter interner Kreuzvalidierung und einer
einfachen linearen Alternative innerhalb der Trainingsdaten.

**Nicht ausgeführt** wurden das vollständige offizielle CAVA-Feld, dessen
lange PySR-Konfiguration und Hyperparametersuche, alle weiteren externen
Wettbewerbsverfahren, die vollständige Kreuzung aller 54 Profil-Auswahl-Paare,
ein erneuter Docker-Build und die gesamte projektweite Testsuite. Der
Originalauswerter lief lokal für beide CAVA-Fixtures mit Seed 42 für den
Standard, das neue Profil und OLS. Andere Vergleiche verwenden den lokalen
Treiber. Das gemeinsame unskalierte Protokoll kann besonders für SGD bei
großen Eingaben numerisch ungünstig sein. Auch extreme negative R²-Werte
bleiben in den Einzelwerten erhalten.

Die [Anleitung](README.md) beschreibt den Maven-Einstieg, die feste
Julia-Umgebung, die Datenquellen und die Wiederholung der Auswertung.
Im Ergebnisarchiv enthalten die drei Messordner jeweils das Manifest,
die Vorhersagen in `runs.jsonl`, die Einzelwerte in `scores.csv` und die
Paarvergleiche in `paired.csv`. Es gelten die Zahlen der gemessenen
Umgebung mit Java 25.0.5, Maven 3.9.9, Python 3.12.16, scikit-learn 1.8.0,
PySR 1.5.9, Julia 1.10.10 und SymbolicRegression.jl 1.11.3.
