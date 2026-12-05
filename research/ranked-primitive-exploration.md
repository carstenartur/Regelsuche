# Gelernte Reihenfolgen mit erhaltenen Suchalternativen

`LearnedPrimitiveOrdering.exploring()` bereitet eine optionale Suche vor, die
dieselben aus früheren Beweisen gelernten Regelreihenfolgen verwendet und dabei
alle vom jeweiligen primitiven Provider erzeugten Alternativen erhält. Sie
verwendet die vorhandene `TypedMoveSearch` und deren `StagedBatchPicker`.
Es gibt keinen zweiten Suchalgorithmus und keine zusätzlichen mathematischen
Regeln. Das bisherige `solve` bleibt die unveränderte Greedy-Kontrolle.

## Anlass und Verhalten

Die bisherige Greedy-Suche verwendet aus dem ersten nichtleeren Provider-Batch
nur die erste Fundstelle. Eine erfolgreiche Rangfolge auf früheren Beweisen
kann dadurch einen anderen benötigten Weg vollständig ausblenden. Der neue
Einstieg verwendet die Rangfolge ausschließlich als `providerScore`: später
gereihte Regeln und weitere Fundstellen bleiben in der gemeinsamen Warteschlange
zugänglich. Die vorhandenen Grenzen für Tiefe, primitive Schritte, Zustände,
Theoriearbeit und Gesamtarbeit gelten weiterhin.

Die Suche behält den konservativen `PATH_SENSITIVE`-Fortsetzungsvertrag. Eine
Rangfolge begründet weder Gleichheit noch das Zusammenlegen verschiedener
Beweishistorien. Jeder angenommene Schritt wird vom ursprünglichen primitiven
Prüfer kontrolliert; der gewählte vollständige Pfad erhält wie bisher eine
weitere unabhängige Wiederholung. Die endlichen Provider-Batches werden dadurch
nicht zu einem vollständigen mathematischen Inventar.

## Java-Aufruf und Kosten

```java
var fit = LearnedPrimitiveOrdering.fit(genome, trainingTasks);
var ordered = LearnedPrimitiveOrdering.load(genome, fit.model());
var exploring = ordered.exploring();
var evidence = exploring.solve(task);

long setupWork = Math.addExact(
    Math.addExact(fit.acquisitionWork(), fit.formationWork()),
    Math.addExact(ordered.loadWork(), exploring.preparationWork()));
long queryWork = evidence.totalWork();
boolean solved = evidence.search().outcome() == MoveSearch.Outcome.QUALITY_REACHED
    && evidence.outputScore() <= task.goal().maximumOutputScore()
    && evidence.withinBudget();
```

`preparationWork()` zählt die zusätzliche Konstruktion der unveränderlichen
Rangtabellen. Sie gehört bei einer kalten Gegenüberstellung zusätzlich zu
Erwerb, Modellbildung und Laden. Die gelernten Daten können zwischen Anfragen
geteilt werden; Rangzähler und Knotenzählung gehören jeweils zu einer Anfrage.
`LearnedPrimitiveOrdering.untrained(genome).exploring()` ist die entsprechende
Kontrolle mit unveränderter Inventarreihenfolge und ohne Training.

Die tatsächlich abgefragten Rangtabellen und Provider-IDs werden über
`contextWork` beim Aufbau jedes zustandsbezogenen Pickers bezahlt. Der Picker
zählt weiterhin Ordnung und Kandidateninspektion; Generierung, Suchsteuerung,
Zielbewertung, Verifikation und abschließendes Replay behalten ihre bestehenden
Arbeitskonten. Unterbrechungsprüfungen in Bewertung und Verifikation sind in
deren Arbeit enthalten. Diese logischen Einheiten ersetzen weder eine
Laufzeitmessung noch eine vollständige mechanische JVM-Arbeitsbilanz.

Andere Zielobjektive und eine aktive native Eigentumsbeobachtung verwenden den
bestehenden gewöhnlichen Solver. Ein unterbrochener Thread wirft
`CancellationException` und behält sein Interrupt-Flag. Prüfstellen liegen vor
und nach der Anfrage sowie im Rang-, Kandidaten-, Bewertungs- und Prüfpfad;
ein einzelner bereits laufender Provider-Batch wird dadurch nicht präemptiv.
Mehrere leere Batches können innerhalb eines Picker-Aufrufs bis zur nächsten
Prüfstelle oder bis zur Rückkehr aus der Anfrage abgearbeitet werden.
Ein Abbruch gibt kein mathematisches Ergebnis und kein angeblich vollständiges
Arbeitskonto des abgebrochenen Laufs zurück.

## Ausgeführte Regressionen und Aussagegrenze

Die Regressionen benutzen kleine explizite Algebra-Inventare und keine neuen
oder geschützten Studiendaten:

| Kontrolle bei höchstens zwei Primitivschritten | Greedy | Explorierendes Ranking |
| --- | --- | --- |
| `(x+x)-(2*x)`, zuvor gelernte Vorliebe für `u+u → u*2` | Erstes Produkt bleibt in einer Sackgasse | Alternative `u+u → 2*u`, anschließend gleiche Terme subtrahieren: `0` |
| `((a+a)+(b+b))-((a+a)+(2*b))`, nur `u+u → 2*u` und `u-u → 0` | Erste Fundstelle erreicht das Ziel nicht innerhalb der Tiefe | Spätere Fundstelle bei `b+b`, anschließend Subtraktion: `0` |

Beide erfolgreichen Pfade werden zusätzlich durch den ursprünglichen Prüfer
und eine unabhängige exakte Polynomprojektion kontrolliert. Die Tests erhalten
die bisherige Greedy-Ausgabe samt Arbeit, prüfen die genaue Budgetkante
einschließlich abschließendem Replay, zu geringe Tiefe und Budgets, einen
nicht lösbaren Kontrollausdruck, bereits erreichte Ziele, andere Zielobjektive,
deterministische Wiederholung und Unterbrechung während der Kandidatenerzeugung.
Die geänderten Produktions- und Testquellen werden über Maven zusätzlich mit
`-Xlint:all -Werror` kompiliert.

Diese Befunde belegen erhaltene zusätzliche Suchwege. Sie belegen weder eine
allgemeine Beschleunigung noch einen neuen Lerntransfer. Die bisherigen
[prospektiven Ergebnisse](prospective-method-selection/README.md) bleiben
unverändert. Ein weiterer Nutzenvergleich muss die neue trainierte Suche mit
derselben explorierenden Suche ohne Training sowie beiden bisherigen
Greedy-Varianten unter gleichen Gesamtbudgets vergleichen. Bereits untersuchte
Familien dienen dabei als öffentliche Entwicklungskontrollen.

Reproduktion mit Java 25 und Maven im Repository-Stamm:

```sh
mvn -B -ntp -pl regelsuche-learning -am \
  -Dtest=RankedPrimitiveSearchTest,LearnedPrimitiveOrderingTest,PrimitiveMethodSelectorTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```
