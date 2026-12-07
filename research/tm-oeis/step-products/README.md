# Produkte von Schrittdifferenzen als optionale Folgenprognose

Das Discovery-SDK kann zusätzlich nach Folgen suchen, bei denen mehrere Differenzen mit verschiedenen Schrittweiten gemeinsam verschwinden. Nach 25 Beobachtungen brachte diese Option auf TM-OEIS 203 zusätzliche vollständig richtige und 49 zusätzliche falsche Zehnerprognosen. Auf 128 vorab ausgewählten weiteren OEIS-Folgen kam ein Treffer hinzu. Die Option ist standardmäßig ausgeschaltet. Suchgrenzen und Auswertungskriterien wurden vor den Ergebnissen festgeschrieben. [Vorabprotokoll](protocol.md)

## Ergebnisse

Je Zelle stehen die Anzahlen **richtig / falsch / Enthaltung**. Für einen Treffer müssen alle zehn unbekannten Folgenglieder stimmen. Die ursprünglichen Forecasts aller 20.640 Fälle wurden mit dem separat ausgeführten, veröffentlichten SDK-Stand `60b31a107b9621781e5924a1aaa8d0f6c6f0aec6` verglichen. Sie stimmen ausnahmslos wertgenau überein.

| 25 beobachtet → 10 vorhergesagt | Standard | Mit Differenzenprodukten | Neue Treffer / neue Fehler |
| --- | ---: | ---: | ---: |
| TM-OEIS, 10.000 | 2.414 / 155 / 7.431 | 2.617 / 204 / 7.179 | +203 / +49 |
| Zufallsbits, 10.000 | 0 / 3 / 9.997 | 0 / 5 / 9.995 | 0 / +2 |
| Bekanntes unabhängiges OEIS-Panel, 512 | 23 / 2 / 487 | 28 / 4 / 480 | +5 / +2 |
| Neues OEIS-Panel, 128 | 5 / 0 / 123 | 6 / 0 / 122 | +1 / 0 |

Jede geänderte Entscheidung war bisher eine Enthaltung. Bei TM-OEIS stieg die Trefferquote von 24,14 % auf 26,17 %. Von den 252 zusätzlich abgegebenen Prognosen waren 80,56 % richtig. Auf dem bekannten OEIS-Panel waren fünf von sieben neuen Prognosen richtig. A189932 verfehlte im dritten Schritt den Wert 162 mit 160, A320385 im sechsten Schritt den Wert 8 mit 7. Zwei zufällige Bitfolgen führten zu zusätzlichen falschen Prognosen. [Alle Zähler und Prüfsummen](results.json) · [Alle Wechsel und alle 128 neuen Fälle](cases.tsv)

Das neue Panel erweitert die vorher festgelegte Hash-Reihenfolge der ersten unabhängigen Stichprobe. Für die nächsten 128 Fälle wurden 259 zusätzliche Einträge geprüft. 121 waren inaktiv oder hatten weniger als 35 gelistete Werte, zehn enthielten ein affines, indexverschobenes 21er-Fenster aus früheren Daten. Für den Vergleich mit dem bekannten 512er-Panel wurden dessen gesamte veröffentlichte Folgenabschnitte einbezogen. Der Prüfer sah die OEIS-Nummern und die zehn Referenzwerte erst außerhalb der beiden Java-Prozesse. Ein einzelner zusätzlicher Treffer belegt die Übertragung auf einen weiteren Fall. Er erlaubt keine präzise Schätzung für andere OEIS-Stichproben. Mathematisch verwandte Folgen können trotz des Präfixfilters vorkommen. [Neue Auswahl und Hashes](fresh-selection.json) · [Auswahl der vorherigen 512](../independent-panel/protocol.md)

Der zusätzliche Treffer A226096 besteht aus Quadratzahlen. Ist die Wurzel kongruent zu 2 modulo 4, wird ihr Quadrat zweimal aufgenommen. Fünf Positionen weiter steigt die Wurzel daher um vier. Für drei entsprechende Positionen ist die zweite Differenz der Quadrate konstant, denn `(r+8)² − 2(r+4)² + r² = 32`. Der Sucher fand unter anderem die Schrittweiten `[1, 5, 5]`. Die zusätzliche Einerschrittdifferenz beseitigt die Konstante. Die zehn vorhergesagten Werte waren 441, 484, 484, 529, 576, 625, 676, 676, 729 und 784. Diese Auslegung der Regel erfolgte nach dem anonymen Versuch. [Eingefrorener OEIS-Eintrag A226096](https://github.com/oeis/oeisdata/blob/bad7b4f6390ba97a8a74ae5622c6dd7da5606216/seq/A226/A226096.seq)

## SDK und Suchraum

```java
var generators = SequenceGenerators.Limits.standard().withStepDifferenceProducts();
var fit = RegelsucheDiscovery.discoverSequenceLaws(firstIndex, prefix, recurrenceLimits, generators);
var forecast = fit.forecast(10);
```

Für `Δ_s a(n) = a(n) − a(n−s)` sucht das SDK Faktoren `s₁,…,sₖ`, deren Produkt `Δ_s₁ … Δ_sₖ a(n)` an jeder verfügbaren Trainingsposition null ergibt. Dadurch kann das SDK beispielsweise Koeffizienten erzeugender Funktionen mit Nenner `(1−x⁵)(1−x⁷)` untersuchen, obwohl deren vollständig ausmultiplizierte Rekurrenz Ordnung zwölf hat. Die Differenzenwahl legt die ganzzahligen Rekurrenzgewichte vollständig fest. `model.stepDifferenceFactors()` liefert die Schrittweiten eines akzeptierten Generatormodells einschließlich Vielfachheiten.

Die Grenzen umfassen ein bis vier Faktoren mit Schrittweiten von 1 bis 12, einer Summe bis 16, mindestens zwei beobachteten Abschnitten der größten Schrittweite und sechs vollständig geprüften Trainingszeilen nach dem Anfangsfenster. Jede Trainingshälfte enthält mindestens zwei von null verschiedene Werte. Vom Training getrennt müssen mindestens fünf weitere Werte genau vorhergesagt werden, darunter mindestens ein Wert ungleich null. Ein vorhergesagter Wert, der die konfigurierte Bit- oder Arbeitsgrenze überschreitet, führt zur Enthaltung des betreffenden Modells.

Zuerst gelten die Entscheidungen des bisherigen Portfolios, einschließlich eines Konflikts. Nur wenn alle bisherigen Methoden keine Prognose liefern, wird die neue Familie herangezogen. Alle ausführbaren Kandidaten müssen für den angefragten Horizont wertgenau übereinstimmen. Die Tests prüfen eine primitive Zehnerperiode, zwei verschiedene Schrittweiten, einen negativen Startindex, widersprüchliche Kandidaten, beschädigte Bestätigungsdaten, spärliche Nullfolgen sowie Budgetgrenzen. Für die Zählfolge der nichtnegativen Lösungen von `5x + 7y = n` wurden auch die nächsten 95 Werte aus einer direkten Aufzählung überprüft.

## Reproduktion

Die Befehle setzen Java 25, Maven und Python ab 3.10 voraus. `SDK0` ist ein separater Checkout des genannten veröffentlichten SDK-Commits. `OEIS`, `LODA` und `TM` bezeichnen die im vorigen Versuch angegebenen gepinnten Kataloge und die originale TM-Datei. `OUT` ist ein neues Versuchsverzeichnis. [Datenquellen](../independent-panel/README.md)

```bash
runner="$PWD/docs/research/tm-oeis/step-products/run.py"
sample="$PWD/docs/research/tm-oeis/independent-panel/run.py"
(cd "$SDK0" && mvn -pl regelsuche-discovery-sdk -am test-compile)
mvn -pl regelsuche-discovery-sdk -am test -Dtest=SequenceGeneratorsTest,SequencePortfolioTest,DelayedLinearRecurrenceTest,StepDifferenceProductTest -Dsurefire.failIfNoSpecifiedTests=false
classpath() { find "$1" -type d \( -path '*/target/classes' -o -path '*/target/test-classes' \) | paste -sd: -; }
CP0=$(classpath "$SDK0")
CP=$(classpath "$PWD")
mkdir -p "$OUT"
python3 "$runner" prepare-tm "$TM" "$OUT/tm"
python3 "$sample" prepare --tm "$TM" --oeis "$OEIS" --loda "$LODA" --sdk "$SDK0" --output "$OUT/known"
python3 "$sample" prepare --tm "$TM" --oeis "$OEIS" --loda "$LODA" --sdk "$SDK0" --continue-after "$OUT/known" --output "$OUT/fresh"
for panel in tm known fresh; do
  python3 "$runner" fit --classpath "$CP" --baseline-classpath "$CP0" "$OUT/$panel"
done
python3 "$runner" score --tm "$OUT/tm" --known "$OUT/known" --fresh "$OUT/fresh" --output "$OUT/results"
cmp "$OUT/results/results.json" "$(dirname "$runner")/results.json"
cmp "$OUT/results/cases.tsv" "$(dirname "$runner")/cases.tsv"
```
