# Symbolischer Vergleich von Regelsuche und PySR auf LSR-Transform

Der [Nachlauf auf denselben 111 Aufgaben](source-qualified-comparison/README.md) verwendet für beide Systeme dieselbe Auswahlregel, berichtet die Rechenzeit und prüft die beiden SDK-Hypothesen getrennt. Die Zahlen unten beziehen sich auf den früheren Suchstand.

Zwei Verfahren erhalten dieselben anonymisierten numerischen Eingangsspalten, Trainingsziele und Validierungszeilen. Für jede der 111 umgestellten Physikgleichungen bestimmt jedes Verfahren genau eine Formel. Danach wird geprüft, wie gut die Formel neue Messwerte vorhersagt und ob sich ihre Beziehung zur veröffentlichten Referenz algebraisch nachweisen lässt.

| Auswahl auf 111 Transform-Aufgaben | Extern numerisch bestanden | Exakte Identität | Zusätzlich proportional | Algebraisch widerlegte Proportionalität | Numerisches Gegenbeispiel | Ungeklärt |
|---|---:|---:|---:|---:|---:|---:|
| Regelsuche, relative Auswahl | **74** | **5** | **15** | 26 | 65 | 0 |
| PySR, 12.000 Fitnessauswertungen als Suchbudget | **1** | **0** | **1** | 11 | 99 | 0 |

Die fünf algebraischen Spalten jeder Zeile summieren sich auf 111. Für alle 111 ausgewählten PySR-Ausdrücke reproduzierte eine unabhängige Auswertung über die native PySR-Schnittstelle die bei der Auswahl gespeicherte Validierungsmetrik bitgenau. Die numerisch erfolgreichen Fälle überlappen mit den algebraischen Gruppen. Alle 20 bis auf einen globalen Faktor bestätigten Java-Formeln bestehen auch die externe Prüfung. PySR besteht bei einer anderen Aufgabe, als derjenigen, bei der sein Ausdruck proportional zur Referenz ist. Auf `ii.34.2_1_0` liefert Java eine Identität. PySR erreicht die strenge numerische Schwelle mit einem additiven Offset von rund `2,4e−9` im Nenner. Bei `iii.15.14_1_0` trifft PySR die variable Abhängigkeit bis auf einen konstanten Faktor. Dieser Faktor reicht für einen externen Fehler über der Schwelle aus. [Alle Java-Ausdrücke, Zertifikate und Laufzeiten](scientific-equation-discovery/joint/transform-java.tsv) · [Alle PySR-Ausdrücke, Zertifikate und Laufzeiten](scientific-equation-discovery/joint/transform-pysr.tsv)

Die mediane Wandzeit je Anpassung und Modellauswahl betrug **0,403 s** bei Java und **1,504 s** bei PySR. Die Summen der 111 Einzelzeiten betragen 82,10 s und 235,19 s. Die erste PySR-Anpassung benötigte einschließlich der Julia-Suchkompilierung 18,48 s. Der Java-Prozess hatte zuvor auch synthetische Aufgaben bearbeitet. Verglichen wird der veröffentlichte breite Java-Suchstand aus dem Umfeld von PR #1489 mit der neuen Mehrfrequenzsuche. Die frühere, separat gemessene Erweiterung `afcc23f` gehörte nicht zu diesem Checkout. Der frühere numerische Wert von 111/111 auf Transform besitzt damit weiterhin keine entsprechende symbolische Auswertung. Die Entwicklung am bekannten Benchmark hat die Wahl der Java-Modellfamilien beeinflusst und schränkt Rückschlüsse auf unbekannte Aufgaben ein.

### Budgetempfindlichkeit auf zwölf festgelegten Aufgaben

Mit 12.000 Fitnessauswertungen als Suchbudget besteht PySR auf diesen zwölf Aufgaben keine externe Prüfung. Nach Erhöhung auf 120.000 besteht eine von zwölf, bei `iii.15.27_1_0`; deren Kandidat ist auch algebraisch proportional. Die mediane Suchzeit auf diesen zwölf Aufgaben steigt von 2,155 s auf 8,761 s. Java besteht mit gleicher Datenauswahl sechs von zwölf; zwei seiner Formeln sind proportional. Exakte Identitäten gab es auf dieser Teilmenge bei keinem Verfahren. Es handelt sich um einen vorab bestimmten kleinen Ausschnitt. Weder die auf 111 Aufgaben gemessenen 1/111 noch dieser Budgetvergleich geben eine PySR-Leistung bei einem ausgedehnten Optimierungslauf an. [Die zwölf zusätzlichen PySR-Ausdrücke und Einzelergebnisse](scientific-equation-discovery/joint/transform-pysr-sensitivity.tsv)

## Was der symbolische Befund bedeutet

Die Auswertung liest die Felder `input_vars` und `gt_expression` erst zur nachgelagerten Prüfung. Referenznamen werden positionsgetreu auf die anonymen Spalten abgebildet. Der Parser behandelt tatsächlich ausgegebene Dezimalzahlen einschließlich Exponenten exakt als rationale Zahlen. Für jeden Eingang wird geprüft, ob sämtliche veröffentlichten Eingabewerte im Training und Test positiv oder negativ sind. Andernfalls gilt lediglich die Annahme reeller Eingaben. Die Aussagen betreffen Punkte im gemeinsamen reellen Definitionsbereich beider Ausdrücke unter diesen Vorzeichenannahmen. Hebbare Definitionslücken, identische Definitionsbereiche und die physikalische Bedeutung aller Parameter erfordern gegebenenfalls eine weitergehende Prüfung.

- **Identität** setzt exakte Gleichheit voraus.
- **Proportionalität** verlangt einen symbolisch nachgewiesenen, reellen, endlichen und von null verschiedenen globalen Faktor. Das ist für einen frei kalibrierbaren Vorfaktor aussagekräftig. Wo der Faktor physikalisch vorgegeben ist, zählt nur die Identität als exakte Lösung.
- **Verschieden, algebraisch nachgewiesen** umfasst insbesondere einen nichtkonstanten gekürzten rationalen Quotienten und einen konstanten Nullprädiktor mit nachweislich von null verschiedener Referenz.
- **Numerisch unterscheidbar** bezeichnet unterschiedliche Werte des Verhältnisses von Referenz und Kandidat, ausgewertet mit 45 Dezimalstellen an gültigen Trainingseingaben. Der Bericht nennt die beiden Quotienten. Dieser Status ist numerische Evidenz.
- **Ungeklärt** bleibt ein Ausdruck, wenn die begrenzte Algebra weder den Nachweis noch ein belastbares Gegenbeispiel ergibt. Auch Syntax- und Ressourcenprobleme würden hier erscheinen.

Beispielsweise sind `2*x` und `2.000000001*x` proportional. Dagegen reichen schon `x+1` und `x+1.000000001` für eine algebraische Widerlegung der Proportionalität. In beiden Fällen mag der Vorhersagefehler praktisch bedeutungslos sein. Kleine geschätzte Exponenten oder additive Verschiebungen nachträglich zu runden würde eine andere Formel prüfen. Die 2025 veröffentlichte LLM-SRBench-Studie verwendet zusätzlich einen modellgestützten symbolischen Vergleich nach Abstraktion von Parametern und Konstanten. Die unten dokumentierte Prüfung liefert überprüfbare Zertifikate für engere, ausdrücklich definierte Kriterien. [Originalprotokoll](https://proceedings.mlr.press/v267/shojaee25a.html)

## Daten, Modellauswahl und Rechenaufwand

Die Parquet-Daten stammen aus Revision `f4101e201952bb35cab8332b6dcf337b6df02aa8` des öffentlichen Exports. Die Vorbereitung prüft die sechs SHA-256-Werte und die Gesamtheit der Aufgaben-IDs. Verglichen wird die Hauptziehung 41871 aller 111 Transform-Aufgaben. Jede Aufgabe liefert hier maximal 1.024 anonymisierte Trainingszeilen. Beide Systeme erhalten für die Anpassung exakt die vom Java-Kern bezeichneten Zeilen. Dieselben beiden zurückgehaltenen Teile der Trainingsdaten bestimmen jeweils die Formel. In beiden Gruppen wird der Mittelwert der größten `ceil(sqrt(n))` symmetrischen Fehler `|p-y|/max(|p|,|y|)` berechnet, mit Fehler null bei zwei Nullwerten. Die schlechtere Gruppe bestimmt den Rang. Der Java-Selektor behält bei numerischen Gleichständen die bestehende Kandidatenreihenfolge. Der Vergleichsadapter für PySR bevorzugt dann den kleineren Ausdruck und löst den letzten Gleichstand lexikografisch. Die Testziele werden für die Entscheidung nicht benutzt. [Datenrevision](https://huggingface.co/datasets/pkuHaowei/llm-srbench/tree/f4101e201952bb35cab8332b6dcf337b6df02aa8)

Regelsuche läuft mit `EquationSearchOptions.broadSearch()` und `relativeErrorSelection()`. PySR 1.5.9 verwendet Julia 1.11.9 und SymbolicRegression.jl 1.11.3. Evolution und Konstantenoptimierung minimieren während der Anpassung den quadratischen Fehler. Die Operatoren sind Addition, Subtraktion, Multiplikation, Division, Potenz mit einem einzelnen Exponentenblatt, Quadrat, Wurzel, Sinus, Kosinus, Exponentialfunktion und Logarithmus. Es gelten maximal 30 Ausdrucksknoten, vier Populationen mit je 32 Individuen, ein deterministischer serieller Lauf mit Seed 41871 und der vorab festgelegte PySR-Parameter `max_evals=12000`. Diese Obergrenze wird vom Backend an seinen internen Prüfzeitpunkten ausgewertet. Die Regeln und das allgemeine Operatorinventar sind für alle Aufgaben gleich. Die zusätzliche Budgetprüfung verwendet dieselbe Konfiguration mit `max_evals=120000` für jede zehnte Aufgabe nach lexikografischer Sortierung, beginnend bei der ersten. Das sind zwölf vorab bestimmte Fälle.

Das numerische Erfolgskriterium verlangt an jedem externen Messpunkt höchstens zehn Prozent Abweichung vom Betrag des Zielwerts. Bei null ist nur eine Nullvorhersage erfolgreich. Undefinierte Vorhersagen gelten als Fehler. Für Transform wird nur ein externer Testbereich veröffentlicht. Die feste Fitnessauswertungsgrenze von PySR und der begrenzte Kandidatenkatalog von Regelsuche sind unterschiedliche Rechenbudgets. Die pro Aufgabe gemessenen Wandzeiten schließen bei PySR den ersten Kompilierungsaufwand der Suche ein. Die einmalige Installation, Import und Paket-Vorkompilierung sind darin nicht enthalten. Zeitwerte hängen von Rechner und paralleler Last ab. Eine Aussage über PySR mit einem großen kommerziellen Rechenbudget oder über die allgemeine Rangfolge symbolischer Regressionssysteme erfordert weitere Vergleiche.

## Reproduktion

Die [Vorbereitung](scientific-equation-discovery.md#reproduktion) erzeugt aus der fixierten Datenrevision den Datensatz für Seed 41871. Der Maven-Lauf schreibt zu jedem Transform-Modell die echte Zeilenaufteilung und zu jeder Aufgabe die nach dem Festschreiben aller Modelle bewerteten numerischen Resultate. Java 25, Maven und Linux mit Python, NumPy, PyArrow, SymPy und PySR werden benötigt. PySR richtet beim ersten Import sein Julia-Backend ein. Auf dem Vergleichssystem wurden PyArrow 26.0.1 und SymPy 1.14.0 verwendet.

```bash
quelle="$PWD/target/llm-srbench-source"
daten="$PWD/target/scientific-data/41871"
ziel="$PWD/target/scientific-paired"
python -m pip install pysr==1.5.9 pyarrow==26.0.1 sympy==1.14.0
export PYTHON_JULIAPKG_EXE="$(command -v julia)"
export PYTHON_JULIACALL_THREADS=1 OPENBLAS_NUM_THREADS=1
python scripts/prepare-scientific-equation-benchmark.py --data-dir "$quelle" --out "$daten" --seed 41871
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificPairedComparisonTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificPairedData="$daten" -DscientificPairedOutput="$ziel"
python scripts/compare-scientific-pysr.py --train "$daten/train" --folds "$ziel/folds.tsv" \
  --work "$ziel/cache-pysr" --out "$ziel/pysr.tsv"
python scripts/audit-scientific-comparison.py --source "$quelle" --draw "$daten" \
  --models "$ziel/java.tsv" --native-scores "$ziel/java-scores.tsv" --out "$ziel/transform-java.tsv"
python scripts/audit-scientific-comparison.py --source "$quelle" --draw "$daten" \
  --models "$ziel/pysr.tsv" --folds "$ziel/folds.tsv" --out "$ziel/transform-pysr.tsv"
python scripts/compare-scientific-pysr.py --sensitivity --train "$daten/train" --folds "$ziel/folds.tsv" \
  --work "$ziel/cache-pysr-120k" --out "$ziel/pysr-120k.tsv"
python scripts/audit-scientific-comparison.py --sensitivity --source "$quelle" --draw "$daten" \
  --models "$ziel/pysr-120k.tsv" --folds "$ziel/folds.tsv" --out "$ziel/transform-pysr-sensitivity.tsv"
python scripts/test_scientific_symbolic_comparison.py
```

Die Cache-Einträge sind an die Konfiguration, die anonymisierte Trainingsdatei und die konkreten Indexlisten gebunden. Das Prüfprotokoll nennt den Hash der vollständig eingefrorenen jeweiligen Modelltabelle. Da diese Tabelle auch die Fit-Zeiten enthält, ändert sich ihr Dateihash bei einem unabhängigen Neulauf.
