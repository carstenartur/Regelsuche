# Adaptive Verteilung des Suchbudgets und offene Formelstrukturen

Stand 21. Dezember 2026. Bezugspunkt ist die lokale Kombination aus rekursiven Zweigen und verschobenen Faktoren auf #1770. Die neue Option `adaptive-branches` ersetzt diese zwei Anbieter am Ende der experimentellen Konfiguration. Der Standard bleibt unverändert.

## Was bereits vorhanden war

| Baustein | Funktion und Grenze |
|---|---|
| EquationCandidatePipeline und FormulaSearchWork | SEQUENTIAL verbraucht das Restbudget in Reihenfolge. FAIR reserviert feste gleiche Anteile. INTERACTIVE teilt den aktuellen Rest und gibt passende Anpassungsformeln weiter. Diese Regeln entscheiden nicht anhand des Fehlers der Eltern über den Ausbau ihrer Kinder. |
| AdaptiveCoordinateSearch und AdaptiveSearchDecision | Steuern die Koordinatensuche. Die zwei zusätzlichen Zweigsuchen haben einen eigenen Generierungsbedarf. |
| SparseRationalSearch, LinkedRationalSearch und RationalCoordinateFit | Rationale Polynome, verknüpfte Koeffizienten und rationale Koordinatenmodelle. |
| DynamicSparseEquationCandidates | Wachsende Merkmalsbibliothek mit dünn besetzten Summen und Produkten im logarithmischen Raum. |
| RecursiveBranchCandidates und ShiftedFactorCandidates | Rekursion, gemeinsame Koeffizientenschätzung, verschobene Produkte und robuste Vorschläge. Bisher kann der rekursive Ausbau nahezu den gesamten Rest verbrauchen. |

## Ergänzungen

Für zwei transformierte Merkmale \(u,v\) werden zwei Modelle geprüft.

\[
  \frac{a+b u+c v}{1+d u+e v},\qquad
  a+b u+c v+d u^2+e v^2+f u v
\]

Die Merkmale umfassen einzelne Eingänge, Logarithmus, Wurzeln, Sinus, Kosinus, Exponentialfunktion, Kehrwert und einige verschachtelte Abbildungen. Pro Spalte gibt es höchstens elf Merkmale. Maximal acht Spalten werden verarbeitet. Die Bruchgleichung wird nur zur Schätzung kreuzmultipliziert. Eine pivotierte QR-Zerlegung schätzt die Parameter auf den ersten 24 internen Anpassungszeilen. Die ursprüngliche Formel muss auf sämtlichen Anpassungszeilen den Test `abs(pred-y) <= 1e-10 + 1e-8 * abs(y)` und anschließend die Bereichsprüfung bestehen. Ein Treffer beendet diese Teilprüfung. Das ist keine Garantie gegen Pole, sehr kleine Zielwerte oder Extrapolationsfehler.

Die adaptive Entscheidung fällt nach der gemeinsamen Anpassung der Eltern. Liegt der kleinste relative Fehler auf der internen Stichprobe über 10 % oder fehlen Eltern, entfällt der Ausbau der Kinder. Sonst bleibt der rekursive Pfad aktiv. Bereits gefundene Vorschläge haben Vorrang. Verschobene Faktoren erhalten nur bei leerem Ergebnis das Restbudget. Die 10 % sind eine heuristische Grenze. Dieser Versuch optimiert weder alle Anbieter noch die Laufzeit.

## Vergleich

Alle Varianten beginnen mit structure-reconstruction, recursive-structure, guarded-decomposition, nested-chains und coupled-subtrees. Die Kennungen bezeichnen die Auswahl in Compare.java.

* **Referenz** (`adaptive` aus dem vorigen Versuch) führt recursive-branches und danach shifted-factors aus. Die alte Bezeichnung bezieht sich auf die Zulassung verrauschter Vorschläge.
* **Spät** (`balance`) entscheidet anhand des Elternfehlers über den Ausbau, prüft danach die beiden neuen Modellklassen und zuletzt verschobene Faktoren.
* **Früh** (`priority`) prüft die beiden Modellklassen zuerst und verwendet denselben Fehlerentscheid für den verbleibenden Teil. Dies ist die implementierte Option. Beide Varianten geben der Paarprüfung höchstens ein Drittel des beim Aufruf verfügbaren Rests und höchstens 1,6 Millionen Einheiten. Nicht verbrauchte Anteile bleiben verfügbar.

Die Obergrenzen sind 20 Millionen Generierungs- und 20 Millionen Anpassungseinheiten, 63 Knoten, zwölf Parameter, 20 Anpassungsschritte und 30 Sekunden kooperative Frist. Die lineare Algebra ist strukturell begrenzt. Gleiche Zählergrenzen bedeuten keine identische CPU-Zeit. Die externe Auswertung folgt erst nach `parsimonious().or(result::best)`. Erfolg verlangt überall endliche Vorhersagen mit `abs(pred-y) <= 1e-8 + 1e-6 * abs(y)`. Das belegt keine symbolische Gleichheit. Fehler sind relative euklidische Normen, Mediane verwenden die endlichen Werte.

### Stichproben

* 444 historische Fälle mit 171 Strukturgruppen. 438 waren bei der Referenz ungelöst. Die überlappenden Merkmale wurden nach der Auswahl durch Syntaxbaumanalyse der Referenzformeln bestimmt. Kein Suchpfad erhält Referenzformeln, Kennungen, Gruppen oder externe Werte.
* 96 frühere und 96 neue ERBench-Ziehungen aus jeweils 48 Gruppen. Die neuen Gruppen schließen alle vorher verwendeten Strukturgruppen aus. Basis ist der [öffentliche Trainingskorpus](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f). Bei allen neuen Ziehungen stimmten die nachgerechneten Zielwerte auf beiden Teilmengen. Es handelt sich um lokale Experimente.
* 172 synthetische Fälle aus dem [vorigen Versuch](../shifted-factors-20261221/README.md) und 47 gezielt ausgewählte frühere Treffer zur Verlustkontrolle. Verschiedene Störstärken derselben Formel sind abhängige Messungen.
* 32 Konstruktionen zur Entwicklung mit vier gleich großen Gruppen. Die Beobachtung, dass die späte Suche kaum Budget für Brüche erhielt, motivierte die frühe Variante. Nach Festlegung beider Reihenfolgen kamen 24 weitere Konstruktionen mit zusätzlichen Eingängen und geänderten Bereichen hinzu. Acht davon enthalten ein Produkt und eine dritte Variable im Nenner und testen eine Grenze des Ansatzes.

## Ergebnis für die Entscheidung

Die frühe Paarprüfung gewinnt gegenüber der späten Referenz des vorigen Versuchs 27 synthetische Fälle und verliert einen. Die späte Paarprüfung gewinnt 21 und verliert keinen. Die 27 Gewinne verteilen sich auf 13 frühere und 14 neue Fälle. Sie sind nicht identisch mit den 27 früheren Erfolgen bei verdoppeltem Generierungsbudget, die ausschließlich die älteren Familien betrafen. Unter den 120 gestörten Versuchen sinkt der Fehler bei beiden Varianten in 28 Fällen und steigt in keinem. Verschiedene Störungen derselben Formel zählen hier einzeln.

In allen drei ERBench-Gruppen bleiben die ausgewählten Fehler gleich. Die Ranglisten enthalten in 9 von 444, 39 von 96 und 54 von 96 Fällen passende Formeln. Jeweils 12, 5 und 3 ausgewählte Modelle haben nicht endliche Fehler. In jeder Variante erreichen drei Fälle das Anpassungslimit. Eine Zeitüberschreitung wurde für alle drei Varianten wiederholt. In die Wertung gehen nur Läufe ohne Zeitüberschreitung ein.

Die Ergebnisse sprechen für eine optionale Nutzung bei konkretem Strukturverdacht. Die kleine Bestätigungsreihe zeigt Nutzen bei transformierten Paaren, liefert aber keinen Beleg für einen allgemeinen ERBench-Fortschritt. Keine Standardaktivierung oder neue Wettbewerbseinreichung. Als nächste Untersuchung bieten sich konkurrierende Nennerstrukturen mit drei Eingängen und eine Prüfung der Extrapolationsstabilität über mehrere innerhalb der Trainingsdaten verschobene Intervalle an.

### Gegenprobe ohne Paarprüfung

Auf den 155 sauberen synthetischen Fällen ergibt sich für die Referenz 77/155. Mit der Fehlerentscheidung allein (`route`, Java-Konstruktor `new AdaptiveBranchCandidates(false)`) werden 98/155 erreicht. Alle 77 bleiben erhalten. Die späte Paarprüfung löst genau dieselben Fälle. Die frühe Paarprüfung erreicht 103/155, gewinnt gegenüber der Fehlerentscheidung sechs und verliert einen. Dies ist eine Funktionsprüfung mit 47 vorselektierten Erfolgen, keine repräsentative Erfolgsquote. Für eine konservative Nutzung ist die reine Fehlersteuerung eine Alternative. Die Gegenprobe deckt weder die Rauschfälle noch ERBench ab.
## Ausgewählte Treffer

Gewinn und Verlust beziehen sich auf die frühe Variante gegenüber der Referenz auf denselben Fällen. Die Kontrollgruppe früherer Treffer ist positiv vorselektiert.

| Gruppe | Fälle | Referenz | Spät | Früh | Gewinn | Verlust |
|---|---:|---:|---:|---:|---:|---:|
| Historische ERBench-Fälle | 444 | 6 | 6 | 6 | 0 | 0 |
| Frühere ERBench-Prüfung | 96 | 37 | 37 | 37 | 0 | 0 |
| Neue ERBench-Prüfung | 96 | 50 | 50 | 50 | 0 | 0 |
| Frühere synthetische Treffer | 47 | 47 | 47 | 46 | 0 | 1 |
| Frühere Produkte | 8 | 0 | 2 | 2 | 2 | 0 |
| Frühere Verschiebungen | 8 | 0 | 0 | 0 | 0 | 0 |
| Frühere saubere Konstruktionen | 24 | 0 | 10 | 10 | 10 | 0 |
| Frühere separate Prüfung | 12 | 0 | 1 | 1 | 1 | 0 |
| Neue Brüche | 8 | 7 | 7 | 8 | 1 | 0 |
| Neue Mischterme | 8 | 8 | 8 | 8 | 0 | 0 |
| Neue Produkte | 8 | 0 | 8 | 8 | 8 | 0 |
| Neue Summen | 8 | 8 | 8 | 8 | 0 | 0 |
| Bestätigung Brüche | 8 | 2 | 2 | 5 | 3 | 0 |
| Bestätigung Mischterme | 8 | 5 | 5 | 7 | 2 | 0 |
| Bestätigung dritte Variable | 8 | 0 | 0 | 0 | 0 | 0 |

### Störungen

Relativer Medianfehler auf externen sauberen Prüfpunkten. Die letzte Spalte zählt die endlichen Fehlerpaare, in denen die frühe Variante besser bzw. schlechter abschneidet.

| Gruppe | Fälle | Referenz | Spät | Früh | Besser / schlechter |
|---|---:|---:|---:|---:|---:|
| Frühere Rauschfälle | 24 | 0,070926 | 0,055793 | 0,055793 | 2 / 0 |
| Gauß 0,0001 | 24 | 0,15288 | 0,040796 | 0,040796 | 10 / 0 |
| Gauß 0,01 | 24 | 0,15058 | 0,1127 | 0,1127 | 6 / 0 |
| Mit Ausreißern | 24 | 0,24648 | 0,13167 | 0,13167 | 7 / 0 |
| Separate Prüfung 0,003 | 12 | 0,14852 | 0,12663 | 0,12663 | 1 / 0 |
| Separate Prüfung mit Ausreißern | 12 | 0,18063 | 0,16176 | 0,16176 | 2 / 0 |

Kein gestörter Fall erreicht die strenge Trefferschwelle.

### Wo die 438 offenen Fälle liegen

Die folgende Zählung verwendet nur die ungelösten historischen Fälle der Referenz. Gezählt werden einzelne Ziehungen. Eine Formel kann etwa gleichzeitig ein Produkt und eine Wurzel enthalten. Die Einordnung folgt dem gegebenen Ausdruck ohne algebraische Vereinfachung.

| Struktur | Fälle | Gruppen | Frühe Paarvorschläge | Davon extern richtig vor Nachanpassung | Zusätzliche ausgewählte Treffer |
|---|---:|---:|---:|---:|---:|
| Alle ungelösten Fälle | 438 | 169 | 61 | 0 | 0 |
| Produkt zweier variablenabhängiger Terme | 345 | 130 | 36 | 0 | 0 |
| Variabler Nenner | 322 | 124 | 51 | 0 | 0 |
| Funktionsaufruf im Nenner | 198 | 74 | 30 | 0 | 0 |
| Summe oder Differenz im Nenner | 128 | 50 | 24 | 0 | 0 |
| Logarithmus | 234 | 88 | 32 | 0 | 0 |
| Quadratwurzel | 233 | 90 | 33 | 0 | 0 |
| Funktionsaufruf in einem weiteren Aufruf | 178 | 68 | 27 | 0 | 0 |
| Kosinus | 152 | 56 | 13 | 0 | 0 |
| Sinus | 151 | 56 | 9 | 0 | 0 |
| Exponentialfunktion | 98 | 42 | 21 | 0 | 0 |
| Variabler Exponent | 8 | 3 | 1 | 0 | 0 |
| Betrag | 3 | 1 | 0 | 0 | 0 |

### Budget und Rohvorschläge der frühen Variante

„Wechsel“ zählt den Verzicht auf den Ausbau bei schwachen oder fehlenden Eltern. Der Rest kann bereits zu klein für einen produktiven Wechsel sein. „Paar“ zählt akzeptierte Paarformeln. Die letzten Spalten prüfen diese Formeln vor gemeinsamer Nachanpassung auf allen Trainingszeilen einschließlich interner Validierung sowie auf den externen Prüfdaten.

| Gruppe | Aufrufe mit Budget | Wechsel | Fälle mit Arbeit an verschobenen Faktoren | Paar | Training richtig | Extern richtig |
|---|---:|---:|---:|---:|---:|---:|
| Historisch | 442 | 174 | 331 | 61 | 57 | 0 |
| Frühere ERBench-Prüfung | 95 | 29 | 73 | 15 | 15 | 6 |
| Neue ERBench-Prüfung | 96 | 50 | 69 | 20 | 14 | 2 |
| Verlustkontrolle | 47 | 0 | 1 | 0 | 0 | 0 |

## Auswertung und Grenzen

* Der Vergleich der beiden Reihenfolgen prüft, wann die Paarprüfung das Restbudget sinnvoll nutzt. Sie kostet auch dann Arbeit, wenn kein passender Ausdruck entsteht. Bei einem früheren Treffer mit einem abgeleiteten Kindzweig verbraucht sie 321.696 von 14.992.286 Einheiten. Die frühe Variante findet danach keine Formel mehr. Die späte Variante behält den Treffer.
* Die 61 von der frühen Variante akzeptierten Paarformeln im historischen Panel bestehen per Konstruktion auf den internen Anpassungszeilen. 57 bestehen auch auf allen Trainingszeilen, keine auf den externen Prüfpunkten. Bereits der Rohvorschlag verfehlt also die Aufgabe. Die nachgelagerte Auswahl allein kann das Problem nicht beheben.
* Bei 435 von 444 Aufgaben liegt jeder externe Prüfpunkt in mindestens einer in der Formel verwendeten Variablen außerhalb der beobachteten Trainingsspanne. Unter den 57 auf allen Trainingszeilen passenden Paarformeln betrifft dies 56. Die Zielwerte sämtlicher 444 Fälle stimmen zeilenweise mit der separat ausgewerteten Referenz überein (relative Toleranz 1e-8, absolute Toleranz 1e-10). Das Prüfdesign des Generators zieht für kontinuierliche Eingänge die Trainingswerte aus dem mittleren Bereich und die Prüfwerte aus den Randbereichen. Dieser Befund erklärt die Anforderung an Extrapolation, er beweist keinen einzelnen Fehlermechanismus.
* Die Bruchform mit zwei Merkmalen setzt einen auf eins normierbaren konstanten Nenneranteil voraus. Sie enthält weder alle variablen Nenner noch beliebige Produkte im Nenner. Die acht Bestätigungsfälle mit dritter Variable bleiben ungelöst. Nahezu perfekte Annäherungen auf einem kurzen Intervall sind als Beleg für die Struktur ungeeignet.

## Reproduktion

JDK 25, Maven, Python 3.12, NumPy und die Abhängigkeiten des verlinkten ERBench-Generators werden benötigt. Nach der Kompilierung läuft das Skript in einem neuen Arbeitsverzeichnis. ERBENCH enthält train.csv und src.

```sh
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
here="$PWD/docs/research/adaptive-20261221"
mkdir new-run && cd new-run
bash "$here/reproduce.sh" "$ERBENCH"
```

Der öffentliche Lauf erzeugt die neuen unabhängigen Ziehungen und die beiden synthetischen Reihen. Bei Vorliegen der vorbereiteten Ordner laws, independent, control, history, confirm und cases.tsv in einem neuen Arbeitsverzeichnis verwendet er diese. Die vollständige Neuberechnung führt alle Varianten aus. Für die hier berichtete Messung wurden die 712 Entscheidungen der späten Referenz aus dem vorigen Lauf mit identischen Eingaben übernommen. Die übrigen Referenzen einschließlich der 47 früheren Erfolge wurden erneut gerechnet. Die alternative Reihenfolge wird durch pilot.py in einem getrennten Klassenverzeichnis erzeugt. Die Messdaten, Identifikatoren und Formeln der Einzelaufgaben gehören nicht in den Quellbaum.
