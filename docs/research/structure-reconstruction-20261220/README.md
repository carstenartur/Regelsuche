# Strukturrekonstruktion aus Messwerten

## Frage und Entscheidung

Lässt sich aus lokalen Reihen die Form einer Gleichung so weit eingrenzen, dass
die vorhandene Suche sie auch außerhalb des Trainingsbereichs trifft?
Die zusätzliche Quelle bleibt über `--provider structure-reconstruction`
[einzeln wählbar](../../discovery/equation-provider-portfolios.md).
Die Standardprofile und die Zusammenstellung von `portfolio` bleiben unverändert.

## Gepaarter Vergleich

Jeder Wert zählt Fälle, in denen das ausgewählte Modell an **jedem** externen
Punkt endlich ist und den Fehler `1e-8 + 1e-6 * abs(y)` einhält.
Die Einheit für die Übertragbarkeit ist die Familie. Ziehungen innerhalb
derselben Familie sind abhängig.

| Panel | Familien | Ohne zusätzliche Quelle | Mit Quelle | Gewonnen | Verloren |
| --- | ---: | ---: | ---: | ---: | ---: |
| Bekanntes Entwicklungspanel | 256 | 310/768 | 315/768 | 6 | 1 |
| Davon ohne früheren Ranglistentreffer | 171 | 0/444 | 5/444 | 5 | 0 |
| Weitere öffentliche ERBench-Familien | 64 | 38/128 | 38/128 | 0 | 0 |
| Synthetisch, rauschfrei | 20 | 43/60 | 48/60 | 5 | 0 |
| Synthetisch, verrauschtes Training | 20 | 0/20 | 0/20 | 0 | 0 |
| Ergänzende Strukturtests | 7 | 6/21 | 12/21 | 6 | 0 |

Die Basis reproduziert alle 768 früheren Trefferentscheidungen.
Vier Familien verbessern sich, eine verschlechtert sich (zweiseitiger
Vorzeichentest p = 0,375). Eine erweiterte Suche erreicht die Zeitgrenze.
Beide Varianten verfehlen diesen Fall. Mit den 767 vollständig abgeschlossenen
Paaren bleibt es bei 310 gegenüber 315. Auf dem zusätzlichen ERBench-Panel
ist kein Vorteil belegt. Eine neue Wettbewerbseinreichung lässt sich aus
diesem Versuch nicht ableiten.

Vier der fünf neuen Treffer im bisherigen Fehlbestand kommen aus der
Gittererkennung, einer aus einem kubischen Produkt. Der sechste Gewinn
betrifft eine früher übersehene Alternative. Alle externen Zielwerte dieses
Falls liegen betragsmäßig unter 1e-24. Auch die konstante Null besteht hier.
Lässt man alle Fälle weg, in denen Null die Toleranz erfüllt, bleiben im
Entwicklungspanel 284 gegenüber 288 von 741 und im zusätzlichen Panel
zweimal 32 von 122. Diese Sensitivitätsanalyse wurde nachträglich ergänzt.
Beim einzigen Verlust bleibt die korrekte Alternative verfügbar. Das gewählte
Polynom verletzt die Toleranz an 64 Punkten, obwohl sein relativer Gesamtfehler
nur 3,36e-10 beträgt.

Die fünf Gewinne bei rauschfreien synthetischen Daten betreffen zwei
Exponentialraten (3), eine logarithmische Steigung (1) und logarithmische
Krümmung (1). Bei Komposition, verschachteltem Logarithmus, Knick und Chirp
bleiben alle zwölf Versuche erfolglos. Im Rauschversuch lässt die Vorprüfung
mit ihrer festen Schwelle von `1e-5 * (1 + abs(y))` keinen Vorschlag durch.
Der Median des relativen Fehlers bleibt dort bei rund 0,00117.

Auf den 64 weiteren ERBench-Familien lösen beide Varianten dieselben 38
Fälle. Auch die 41 Fälle mit einem Treffer in der Rangliste sind identisch.
Alle 16 passenden direkten Vorschläge der neuen Quelle überlappen mit diesen
41 Fällen. Bei einem ungelösten Fall steigt der relative Fehler von 0,00413
auf 0,02440. Bei allen übrigen bleibt dieser Wert gleich. Die Nachprüfung
der Referenzfunktionen ergab einen nicht endlichen externen Punkt, dessen
Zielwert der Originalgenerator durch einen endlichen Wert ersetzt hat.
Ohne den betroffenen Fall erreichen beide Varianten 38 von 127 Treffern.
Im Entwicklungspanel zeigen die regenerierten Referenzen keine solche Abweichung.

## Was bei den 444 bisherigen Fehlschlägen passiert

Das frühere Protokoll enthält 310 ausgewählte Treffer, 14 weitere Fälle mit
einem Treffer nur unter den Alternativen und 444 Fälle ohne passenden Eintrag
in der gespeicherten Rangliste. Die 444 verteilen sich auf 171 Familien.
Bei 125 fehlen alle drei Ziehungen, bei jeweils 23 fehlen zwei oder eine.
Alle 444 damaligen Suchläufe meldeten `COMPLETED`.

- 142 exportierte Ausdrücke bestehen die numerische Prüfung auf den Trainingsdaten,
  302 verfehlen sie bereits dort. Die Diagnose verwendet die Anzeigeformel.
- 131 Referenzen verwenden ein aktives Symbol, 136 zwei, 152 drei und 25 mehr.
  Nur 52 Datensätze haben eine einzige Eingabespalte. Bei 246 gibt es mehr
  Spalten als in der Referenz verwendete Variablen.
- 323 enthalten variable Nenner, 304 Wechselwirkungen zwischen Variablen,
  235 Logarithmen, 233 Wurzeln und 178 verschachtelte Funktionsaufrufe.
  Die Gruppen überlappen. Aus ihrer Häufigkeit allein folgt keine Fehlerursache.
- Ein affiner Abgleich auf Trainingsdaten bringt in 431 auswertbaren Fällen
  keinen externen Treffer. In 13 Fällen ist er konstant oder nicht endlich.
  Auch ein nachträglicher Fit von bis zu zwölf Dezimalkonstanten außerhalb
  von Exponenten mit bis zu 32 Funktionsauswertungen löst keinen der 365
  geeigneten Fälle. 22 haben keine solchen Konstanten, 57 überschreiten das Limit.

Die zusätzliche Quelle gibt bei 116 Fällen Vorschläge zurück. Bei 328 bleibt
sie leer. In 109 der 116 findet sich keine extern passende Rohformel. Sieben
enthalten eine solche Formel. Der gemeinsame Fit verliert zwei Polynome fünften
Grades. Fünf Treffer bleiben durch die Validierung erhalten. Diese Prüfung
benutzt die reguläre Trainingsaufteilung. Sie kann früh verworfene Kandidaten
der historischen Suche nicht rekonstruieren.

## Abgleich mit dem Bestand

| Fragestellung | Vorhandener Baustein | Ergänzung und Grenze |
| --- | --- | --- |
| Taylor, Chebyshev, Ableitungen | `ScientificDerivatives` differenziert bekannte Formeln. `CenteredLeastSquares` löst die linearen Probleme. | `LocalPowerSeries` passt Chebyshev-Polynome auf einer normierten Achse an und rechnet bis Grad 18 in Potenzen um. Die Koeffizienten beschreiben die Näherung. |
| Padé und Singularitäten | `RationalCoordinateFit`, `SparseRationalSearch` und die exakte Analyse in `DarbouxRationalSingularities` | Zählergrad bis 3, Nennergrad bis 2, Polprüfung im eindimensionalen Trainingsintervall, rationaler Nachfit und Schätzung von Log- und Wurzelzweigpunkten. Keine globale Polgarantie. |
| Rekursion und Differentialgleichungen | `RationalRecurrences` und `PolynomialRecurrenceSearch` behandeln Folgen. | Koeffizientenvergleich für `y''' = a y'' + b y'`, zwei reelle Raten oder gedämpfte Schwingung. Getrennte Gittermodelle für alternierende Terme und geometrische Differenzen. Negative Basen setzen ganzzahlige Eingaben voraus. |
| Fourier und Modulation | `RadixTwoFourier`, `HarmonicFrequencySearch`, `JointFrequencySearch`, `ModulatedHarmonicSearch`, `ResidualSpectrumSearch` | Bestehende Frequenzsuche weitergenutzt. Die Rekursion liefert eine zusätzliche Hypothese für gedämpfte Schwingungen. |
| Logarithmische Ableitung | `LogIntegralEquationCandidates`, `PowerProductSearch` und `TwoPowerProductSearch` | Bei festem Vorzeichen `log(abs(y))` durch lineare, logarithmische und quadratische Terme modellieren. Die Ableitung dieser Fläche approximiert die logarithmische Ableitung. Der separate Log-Integral-Anbieter bleibt optional. |
| Mehrdimensionale Taylorform, Hesse-Matrix und Regularisierung | `AdaptiveCoordinateSearch`, `NestedCoordinateSearch`, `ProjectedCoordinateSearch` und `StableFormulaCandidates` | `LocalQuadratic` schätzt Gradient und Hesse-Matrix mit Gewichten und Ridge-Term. Kleine gemischte Krümmung löst eine additive Suche aus. Weitere Kandidaten verwenden quadratische Flächen, Wurzeltransformation, gemischte Nenner und kubische Produkte. |
| Fit und Auswahl | `ScientificFormulaFit`, `EquationCandidatePipeline`, `ModelValidation` | Bis zu 16 portable Vorschläge je Aufruf. Die Quelle benutzt nur den Fit-Anteil. `Stages.java` prüft die Stufen für diese Quelle isoliert. |

## Grenzen des Vergleichs

Die breite Suche mit verschobenen Antworten und stabilen Formeln wird mit
demselben Profil plus genau einem Anbieter verglichen. `Compare.java`
fixiert alle Optionen. Auswahl über `parsimonious()`, sonst `best()`.
Die Auswertung verwendet direkt `EquationModel.predict`. Es gibt hier
keine zusätzliche Prüfung auf symbolische Identität oder auf Gleichheit
nach Serialisierung. Die externe Bewertung erfolgt nach der Modellwahl.

Jede Variante erhält eine eigene JVM mit einem aktiven Prozessor, 768 MiB
Heap, 30 Sekunden kooperativer Suchfrist und 45 Sekunden Prozessgrenze.
Eine zurückgegebene Auswahl bleibt auch bei Fristende auswertbar. Ein fehlendes
Ergebnis zählt als Fehlschlag. Die zusätzliche Quelle hat ein eigenes
Standardbudget für Erzeugung und Fit. Die gleiche Zeitgrenze garantiert
keine gleiche Zahl arithmetischer Operationen. Die Versuche liefen zum Teil
parallel. Laufzeitunterschiede eignen sich hier nicht als Geschwindigkeitsnachweis.

Das Entwicklungspanel wiederholt die [öffentliche Familienauswahl](../erbench/confirmation-20261212/completed/RESULTS.md)
mit den drei ursprünglichen Seeds. Für die zusätzliche Prüfung bleiben von
1.065 syntaktischen Familien nach Ausschluss beider früheren Panels mit je
256 Familien noch 553 übrig. Die ersten 64 nach gesalzener Hashsortierung
erhalten je zwei neue Ziehungen. Die Gruppierung ignoriert Konstanten und
Spaltennamen. Algebraisch äquivalente Ausdrücke können verschiedene Schlüssel
haben. Die Daten stammen aus dem öffentlichen Trainingskorpus. Dies ist keine
Auswertung des geheimen Wettbewerbsdatensatzes.

Das synthetische Panel hat 128 Trainingspunkte und 192 externe Punkte je Fall.
Die erste Achse liegt extern immer außerhalb des Trainingsintervalls.
Je Familie gibt es drei saubere Ziehungen und eine weitere mit additivem
Gaußrauschen der Standardabweichung 0,0001 im Training. Die ergänzenden sieben
Familien prüfen Gitter und kubische Terme erst nach der ersten Diagnose.

## Zwei nachträgliche Versuche

Die folgenden Änderungen wurden jeweils einzeln auf die gleiche Quelle angewandt.
Sie sind getrennt reproduzierbar und fließen in keine Zahl der Haupttabelle ein.

1. [Horner-Schema](horner.patch) schreibt das angepasste Polynom in geschachtelter
   Form. Dadurch ändert sich, welche Konstanten der gemeinsame Fitter als äußere
   lineare Faktoren und welche er als innere Parameter behandelt. Beide gezielt
   wiederholten Fälle fünften Grades bestehen jetzt auch die Endauswahl. Auch der einzige
   verlorene Treffer des Hauptvergleichs besteht im gezielten Nachlauf.
   Bei den 128 zusätzlichen ERBench-Fällen, 80 synthetischen Fällen und 21
   Ergänzungsfällen ändert sich kein Trefferstatus. Eine Hochrechnung auf
   alle 768 Fälle ist damit nicht begründet.
2. [Fenster auf Ganzzahlgittern](windows.patch) schätzt den Quotienten dritter
   Differenzen über zusammenhängende Fünfergruppen. Dadurch dürfen zwischen
   den Gruppen Werte für die Validierung fehlen. Auf dem ergänzenden Panel
   steigt die Trefferzahl von 12 auf 18 von 21. Alle sechs geometrischen
   Folgen kommen hinzu. Die drei Kontrollen mit Periode drei bleiben offen.
   Bei den 444 historischen Fehlschlägen, den 128 zusätzlichen ERBench-Fällen
   und dem synthetischen Panel verändert sich bei der isolierten Prüfung
   kein Trefferstatus nach Validierung. Die vollständige Suche der Fenstervariante
   wurde nur auf den 21 Ergänzungsfällen geprüft.

Für eine Variante in einem eigenen, sauberen Checkout vor dem Maven-Build
entweder `git apply docs/research/structure-reconstruction-20261220/horner.patch`
oder `git apply docs/research/structure-reconstruction-20261220/windows.patch`
ausführen und neue Ausgabepfade wählen.

## Reproduktion

Vom Repository-Stamm aus mit Java 25 und Python 3.12 ausführen.
Für synthetische Daten genügt NumPy (hier 2.3.5). Für ERBench werden zusätzlich
pandas, SciPy, SymPy, scikit-learn, tqdm, zss und die
[fixierte öffentliche Quelle](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f)
benötigt. `ERBENCH` zeigt auf das Verzeichnis mit `train.csv` und `src`.
Der Generator prüft die drei verwendeten Quelldateien vor dem Import.
Die Ausgabepfade müssen neu sein. Die Einzelresultate bleiben lokal.

```bash
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
D=docs/research/structure-reconstruction-20261220
python "$D/reproduce.py" /tmp/series-synthetic
python "$D/reproduce.py" /tmp/series-extra --supplement
python "$D/reproduce.py" /tmp/series-public "$ERBENCH"
python "$D/reproduce.py" /tmp/series-dev "$ERBENCH" --development
for dataset in synthetic extra public dev
do
  python "$D/decisions.py" "/tmp/series-$dataset"
done
```

`results.tsv` enthält die ausgewählte Formel, Status und Trefferzahlen.
`extraHits` umfasst direkte Modelle mit Präfix `provider_`, abgeleitete
Rundungen können unter einem anderen Namen erscheinen. `relativeRMSE` ist
die euklidische Fehlernorm geteilt durch die Zielnorm. `stages.tsv` verwendet
dieselbe Aufteilung für die isolierte Quelle ohne konkurrierende Generatoren.
`decisions.py` weist alle Paare und zusätzlich beidseitig abgeschlossene Paare aus.
Der zweiseitige Vorzeichentest zählt pro Familie den Nettoeffekt und lässt
Gleichstände aus. Die Werte sind explorativ.
