# Transfer aus mehreren Messreihen und rationale Formeln bei bekannter Rundung

Im Transferexperiment löst das SDK mit drei angebotenen Quellgesetzen alle sechs Zielaufgaben, in denen ein passender früherer Ausdruck als Funktionsargument oder Faktor wiederverwendbar ist. Mit drei irrelevanten Quellen und ohne Quelle löst es jeweils keine der sechs Aufgaben. Bei den 16 neuen öffentlichen ERBench-Ziehungen führte die zusätzliche Suche für gerundete Zielwerte in keinem Fall zu einer anderen ausgewählten Formel. [Vorabplan](protocol.md)

## Verwendung im Discovery-SDK

```java
var options = EquationSearchOptions.standard()
        .withTransferSources(List.of(firstExperiment, secondExperiment, thirdExperiment))
        .withRoundedRationalLaws(0.00005);
var result = RegelsucheDiscovery.discoverEquationsWithOptions(inputs, measurements, options);
var predictor = result.best();
var rounded = result.roundedRationalLaw();
```

Jede Quelle ist ein früheres Suchergebnis für dieselben Eingangsgrößen in derselben Spaltenreihenfolge und denselben Einheiten. Unter höchstens 16 Gewinnern prüft das SDK die ursprüngliche Form, ihre affine Kalibrierung, Sinus und hyperbolischen Tangens der Form sowie Produkte mit jeweils einer der ersten acht Eingangsgrößen. Die Auswahl erfolgt auf den beiden regulären, zurückgehaltenen Zielgruppen.

Für die rationale Suche gibt der Aufrufer einen absoluten Rundungsradius in Einheiten der Zielgröße an. Die Eingangskoordinaten gelten als gegeben. Das SDK prüft affine Terme, univariate Quadrate und bivariate Interaktionen auf bis zu sechs Spalten. Zwei disjunkte Teilstichproben der internen Anpassungsgruppe müssen unabhängig dieselben kleinen rationalen Koeffizienten liefern. Der abschließende Vergleich umfasst sämtliche intern verwendeten Zeilen einschließlich der beiden Validierungsgruppen. Zur Rundungsgrenze addiert die Auswertung acht ULP des jeweiligen Zielwerts für numerische Auswertung. Bei mehreren unterschiedlichen akzeptierten Ausdrücken bleibt die separate Wahl leer. Ein ausgewähltes Modell erklärt die untersuchten Zielintervalle. Das SDK führt es getrennt von den exakt in rationaler Arithmetik nachgerechneten Polynomen. Die internen Validierungsgruppen wirken an dieser Auswahl mit. Die Übertragungsprüfung verwendet eigene externe Daten.

## Übertragung

Für jeden Seed ist die relevante Quellfunktion ein aus 192 Punkten gelernter Ausdruck der Form `a*x*y+sin(z)`. Die zwei anderen Quellen beschreiben eigenständige Antworten. Die Negativkontrolle ersetzt nur die relevante Quelle durch eine dritte irrelevante Quelle. Der neue Ziel-Fit sieht 48 Punkte je Aufgabe. Die Reihenfolge der Quellen wechselt mit dem Seed. Die Tabelle zählt erfolgreiche Läufe über drei Seeds. Ein Treffer verlangt einen maximalen Fehler von 1e−6 relativ zu `max(1, |y|)` auf allen 256 neuen Punkten im erweiterten Eingangsbereich. Der 45-Sekunden-Vergleich schließt den Erwerb der angebotenen Gesetze ein.

| Neue Antwort | Ohne Quelle | Drei irrelevante Quellen | Mit relevanter Quelle unter drei |
|---|---:|---:|---:|
| Sättigung des Quellgesetzes | 0/3 | 0/3 | 3/3 |
| Produkt aus Quellgesetz und einer Messspalte | 0/3 | 0/3 | 3/3 |
| Unabhängige Funktion | 3/3 | 3/3 | 3/3 |
| Unabhängiges Rauschen | 0/3 | 0/3 | 0/3 |

Der längste Erwerb mit anschließender Zielsuche dauerte 1,47 Sekunden oder weniger. Jedes Verfahren gibt auch bei Rauschen eine empirisch angepasste Formel zurück. Die Nullen in der letzten Zeile bezeichnen gescheiterte Vorhersagen. Die Quell- und Zielgesetze sind kontrollierte Konstruktionen. [Messwerte einschließlich Erwerbszeit, Zielzeit und gewählter Formel](transfer.tsv)

## ERBench

Die beiden Profile lieferten auf acht vorab ausgewählten öffentlichen Strukturfamilien dieselben 16 Formeln. Jeder Solver erreichte zwei Treffer der Original-Recovery durch Skalierung, null bestätigte strenge Identitäten und vier strenge numerische Extrapolationen. Die separate symbolische Diagnose erreichte einmal ihr Zeitlimit und zweimal die verfügbare Speichergrenze. Die Original-Recovery wurde für alle Aufgaben ausgewertet. Ein zweiter vollständiger Durchlauf mit eigenem Auswerterprozess je Aufgabe reproduzierte sämtliche 32 Ergebniszeilen einschließlich aller Diagnosen. [Alle 32 Bewertungen mit Fits, Datenhashes und Diagnosen](erbench.tsv)

Im SDK-Regressionstest gewinnt das Verfahren aus auf vier Dezimalstellen gerundeten Messungen den Zusammenhang `2/3 + (3/7)*x0*x1`. Das Programm vergleicht seine Vorhersagen auf 100 neuen Punkten mit der unabhängigen Formel. Ein zu stark veränderter Messpunkt verwirft diesen Kandidaten. Eine zweite Regressionsprüfung behandelt nicht identifizierbare Achsen und irrationale Koeffizienten. Die externen ERBench-Aufgaben zeigen bisher keinen zusätzlichen Gewinn.

## Reproduktion

Java 25 und die in der [ERBench-Anleitung](../erbench/README.md) aufgeführten Python-Abhängigkeiten verwenden. `src` bezeichnet den dort fixierten Originalcheckout, `out` ein neues Ausgabeverzeichnis und `core` einen zugelassenen CPU-Kern.

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am test -Dtest=SourcePortfolioAndRoundingTest -Dsurefire.failIfNoSpecifiedTests=false
cp=$(python -c 'from pathlib import Path; print(":".join(str(p.resolve()) for p in [*Path(".").glob("*/target/classes"), Path("regelsuche-discovery-sdk/target/test-classes")]))')
mkdir -p "$out"
for seed in 8041 61331 13997; do
  for arm in sources unrelated none; do
    timeout 60 taskset -c "$core" java -XX:ActiveProcessorCount=1 -Xmx128m -cp "$cp" \
      de.regelsuche.sdk.discovery.SourcePortfolioAndRoundingTest "$seed" "$arm"
  done
done
python scripts/erbench/prepare.py "$src" "$out/panel" --skip-families 296 --families 8
python scripts/erbench/fit.py "$out/panel/train" "$out/observed.tsv" observed --audit "$out/ordinary.tsv" --java-classpath "$cp"
python scripts/erbench/fit.py "$out/panel/train" "$out/rounded.tsv" rounded --java-classpath "$cp"
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 MKL_NUM_THREADS=1 NUMEXPR_NUM_THREADS=1
ulimit -s 1024
for case_index in $(seq 0 15); do
  prlimit --as=528482304 python scripts/erbench/paired_score.py "$src" "$out/panel/scoring" \
    "$out/score-$case_index.tsv" "$out/observed.tsv" "$out/rounded.tsv" --case-index "$case_index"
done
```
