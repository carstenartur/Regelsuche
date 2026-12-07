# Lineare Folgengesetze nach einem endlichen Vorspann

Für einen Eingabepräfix mit beliebigem ganzzahligem Startindex sucht das Java-25-Portfolio eine Rekurrenz mit festen ganzzahligen Gewichten. Die folgenden Informationen sind über den vorhandenen SDK-Einstieg verfügbar.

```java
var options = new SequenceGenerators.Limits(2_000_000, 4096, 5);
var fit = RegelsucheDiscovery.discoverSequenceLaws(firstIndex, prefix, polynomialLimits, options);
var law = fit.delayedLinearRecurrence();
var forecast = fit.forecast(10);
```

Für zurückgegebene Gewichte `c[0], …, c[r-1]` gilt die Hypothese
`a[n] = c[0] a[n-1] + … + c[r-1] a[n-r]` ab dem **absoluten** Index
`firstPredictedIndex()`. Eine leere Gewichtsliste bezeichnet die Nullfolge ab diesem Index.
Die Werte vor dem Beginn sind beobachtete Anfangsbedingungen. Eine mehrdeutige Prognose
der bisherigen Generatoren bleibt als Konflikt sichtbar. Die neue Hypothese liefert nur
dann die ausgewählte Prognose, wenn keines der bisherigen Verfahren eine vollständige
Fortsetzung liefert. Das Ergebnis kennzeichnet dies mit `DELAYED_LINEAR_RECURRENCE`.

## Suche und Grenzen

Berlekamp–Massey liefert über dem Primkörper mit 1.000.000.007 Elementen eine
Verbindungsgleichung. Die Suche begrenzt deren lineare Komplexität, einschließlich des
Vorspanns, standardmäßig auf acht. Die zentrierten ganzzahligen Gewichte dürfen
standardmäßig höchstens 256 im Betrag haben. Beide Grenzen sind konfigurierbar.
Die Suche entfernt Nullgewichte am ältesten Ende und spielt alle Anpassungsfenster in
exakter Ganzzahlarithmetik nach. Ein Fehler ab dem vorgeschlagenen Beginn verwirft das
Modell. Frühere Fehler bestimmen den ersten Index, an dem es durchgehend mit den Daten
übereinstimmt. Eine Kollision im Primkörper kann einen Kandidaten verdecken. Falsche
ganzzahlige Anpassungen scheitern an der exakten Nachprüfung.

Das Standardprofil benötigt mindestens **20 Anpassungswerte plus fünf getrennte
Bestätigungswerte**. Eine höhere konfigurierte Zahl von Bestätigungswerten wird respektiert.
Unabhängig vom Profil sind mindestens zwei Anpassungswerte je vorgeschlagener linearer
Komplexität erforderlich. Nur die Anpassungsdaten gehen in die Koeffizientensuche ein.
Der einmal festgelegte Kandidat muss den vollständigen zurückgehaltenen Block vorhersagen.
Neue Vorhersagen verwenden die gleichen Koeffizienten und dieselbe Indexgrenze.
Arbeits-, Bit- und Puffergrenzen gelten auch für die Ausführung. Erschöpfung führt zur
Enthaltung ohne unvollständigen Ergebnisvektor.

## Öffentlicher TM-OEIS-Vergleich

Der unveränderte Datensatz, die drei bisherigen Solverarme und die getrennte Auswertung
sind im [vorherigen Versuchsbericht](README.md) beschrieben. Für jede Einstellung
gibt es 10.000 echte Folgen und separat 10.000 unabhängig gezogene Bitfolgen. Ein Treffer
erfordert alle geforderten Werte in der richtigen Reihenfolge. Angegeben sind
**exakt / falsch / Enthaltung**. Die Zeilen eines Präfixes überlappen und sind keine
voneinander unabhängigen Stichproben.

| Daten und Sicht → Horizont | #1510 | Standard | Exploratives Kurzprofil |
|---|---:|---:|---:|
| TM 15 → 1 | 1.510 / 84 / 8.406 | 1.510 / 84 / 8.406 | 2.219 / 94 / 7.687 |
| TM 15 → 10 | 1.223 / 366 / 8.411 | 1.223 / 366 / 8.411 | 1.889 / 421 / 7.690 |
| TM 25 → 1 | 1.862 / 15 / 8.123 | 2.537 / 33 / 7.430 | 2.537 / 33 / 7.430 |
| TM 25 → 10 | 1.764 / 112 / 8.124 | 2.414 / 155 / 7.431 | 2.414 / 155 / 7.431 |
| Bitfolge 15 → 1 | 144 / 152 / 9.704 | 144 / 152 / 9.704 | 163 / 173 / 9.664 |
| Bitfolge 15 → 10 | 0 / 294 / 9.706 | 0 / 294 / 9.706 | 1 / 333 / 9.666 |
| Bitfolge 25 → 1 | 2 / 1 / 9.997 | 2 / 1 / 9.997 | 2 / 1 / 9.997 |
| Bitfolge 25 → 10 | 0 / 3 / 9.997 | 0 / 3 / 9.997 | 0 / 3 / 9.997 |

Bei 25 beobachteten Werten und zehn Prognoseschritten kommen aus den 8.124 bisherigen
Enthaltungen 650 vollständige Treffer und 43 falsche Fortsetzungen hinzu. Der vorhandene
SDK-Sucher für polynomiale Rekurrenzen erzielte bei Ordnung bis acht, Indexgrad null,
denselben zulässigen ganzzahligen Gewichten und derselben 20/5-Aufteilung in einem
separaten Vergleich schon 435 zusätzliche Treffer bei 34 Fehlern. Seine Modelle
verlangen von Beginn an eine Rekurrenz mit einem von null verschiedenen ältesten
Koeffizienten. Bei den verbleibenden 225 exklusiven Kandidaten des modularen Prototyps
tritt unmittelbar vor der erkannten Gültigkeitsgrenze tatsächlich ein Widerspruch auf.
216 ergeben eine kürzere Rekurrenz nach dem Vorspann, neun einen verschobenen Nulltail.
Der Produktpfad bewahrt einen bisherigen Modellkonflikt und vermeidet dadurch eine
weitere falsche Zehnerprognose des Prototyps.

Die SDK-Regressionen prüfen außerdem 96 generierte Gesetze mit variabler Ordnung,
Vorzeichen, Startindex und Vorspann, jeweils 20 unbekannte Folgewerte sowie je einen
beschädigten Bestätigungsblock. Weitere Tests behandeln Modulo-Aliase, Grenzen,
die endliche Nullfolge nach einem Vorspann und einen späteren Regimewechsel, der
aus einem identischen Präfix nicht erkennbar ist. Diese Prüfungen belegen die endliche
Nachrechnung und die Prognosequalität im beschriebenen Versuch. Eine Fortsetzung kann
sich auch nach fünf richtigen Bestätigungswerten noch ändern.

Auf einem separat vorab ausgewählten OEIS-Panel mit 512 weiteren Folgen stieg die Zahl richtiger Zehnerprognosen von 13 auf 23. Die Zahl falscher Prognosen stieg von einer auf zwei. [Transferprotokoll, Auswahl und alle Einzelfälle](independent-panel/README.md)

Die zusätzliche SDK-Option für Produkte von Schrittdifferenzen erweitert diesen Stand. [Vergleich auf TM-OEIS, Zufallsbits und zwei weiteren OEIS-Panels](step-products/README.md)

## Reproduktion

Mit Java 25 die Testklassen erzeugen und die beiden Produktprofile mit demselben
Panel auswerten. Die Daten- und Klassenpfade entsprechen den Befehlen im
[TM-OEIS-Protokoll](README.md). Die kurze Einstellung kann im SDK mit
`options.withMinimumLinearTrainingTerms(3)` gewählt werden.

```bash
mvn -pl regelsuche-discovery-sdk -am test -Dtest=DelayedLinearRecurrenceTest,SequencePortfolioTest,SequenceGeneratorsTest \
  -Dsurefire.failIfNoSpecifiedTests=false
classpath=$(find "$PWD" -type d -path '*/target/classes' | paste -sd: -)
classpath="$PWD/regelsuche-discovery-sdk/target/test-classes:$classpath"
python3 docs/research/tm-oeis/evaluate.py /path/to/OEIS_easy.txt target/tm-standard \
  --classpath "$classpath" > target/tm-standard.json
python3 docs/research/tm-oeis/evaluate.py /path/to/OEIS_easy.txt target/tm-short \
  --classpath "$classpath" --explore-short-prefixes > target/tm-short.json
cmp target/tm-standard.json docs/research/tm-oeis/delayed-scores.json
cmp target/tm-short.json docs/research/tm-oeis/delayed-short-scores.json
```
