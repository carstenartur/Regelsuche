# Automatische Zuordnung früherer Messgesetze

Die neue Option durchsucht Gewinner früherer, unabhängiger Messkampagnen.
Die Trainingsdaten entscheiden sowohl über die passende Quelle als auch
über die Zuordnung ihrer Spalten zu denen des neuen Experiments.
Die vorhandene Modellwahl prüft die besten Zuordnungen zusammen mit
frisch entdeckten Formeln auf zwei zurückgehaltenen Datenmengen.

```java
var memory = ScientificLawArchive.Entry.from("lauf-17", sourceUnits, earlier);
var archive = new ScientificLawArchive(memory.stream().toList());
var query = new ScientificLawArchive.Query(archive, targetUnits, 64, 4);
var options = EquationSearchOptions.standard().withTransferArchive(query);
var result = RegelsucheDiscovery.discoverEquationsWithOptions(inputs, values, options);
```

Jede Achse hat eine Dimension und eine affine Umrechnung in eine gemeinsame Einheit.
Anonyme Spalten erhalten `ScientificLawArchive.Unit.ANONYMOUS` und werden ohne
Umrechnung untereinander verglichen. Bezeichner von Spalten braucht der Sucher
nicht. Das Archiv ist ein unveränderlicher Bestand ausführbarer Modelle im Speicher.
Ein Eintrag enthält die Gewinnerformel und ihre Spaltenbeschreibung. Modellfamilien
mit strukturierter Formel behalten deren Struktur bei der Umrechnung.

Die Zuordnung berücksichtigt bis zu acht Quellen- und Zielspalten einschließlich
zusätzlicher Zielspalten. Sie durchsucht je Quelle eine begrenzte Zahl injektiver
Belegungen in Spaltenreihenfolge. Die Vorauswahl vergleicht auf höchstens 32
Anpassungszeilen die vorhandenen direkten, Sinus-, Sättigungs- und Produktformen.
Die reguläre Auswahl bewertet die Finalisten. Die Kennung der Quellmessung und
die zugeordneten Spalten erscheinen in der Familie eines Archivkandidaten.
Ein Ergebnis unter einem kleinen Zuordnungsbudget hängt von der Spaltenreihenfolge ab.
Eine zusätzliche Zielkoordinate kann sowohl in ihrer gemessenen als auch in ihrer
deklarierten kanonischen Einheit als Faktor dienen.

## Ergebnisse

In der festgelegten Wiederholung mit drei neuen Seeds bestehen mit gemischtem
Archiv **18 von 24 Zielaufgaben**. Die Suche ohne Archiv und die Suche mit drei
irrelevanten Quellen bestehen jeweils **0 von 24**. Ein Erfolg verlangt dieselbe
anhand des Trainings gewählte Formel auf allen 256 neuen Eingaben.

| Zielfamilie, je drei neue Seeds | Anonym: ohne / gemischt / irrelevant | Geänderte Einheiten: ohne / gemischt / irrelevant |
| --- | --- | --- |
| Sinus einer früheren Antwort | 0 / 3 / 0 | 0 / 3 / 0 |
| Sättigung einer früheren Antwort | 0 / 3 / 0 | 0 / 3 / 0 |
| Produkt der Antwort mit einer neuen Messgröße | 0 / 3 / 0 | 0 / 3 / 0 |
| Wurzel des Betrags der Antwort | 0 / 0 / 0 | 0 / 0 / 0 |
| Kontrolle: unabhängiges Produkt | 3 / 3 / 3 | 0 / 0 / 0 |
| Kontrolle: unabhängiges Rauschen | 0 / 0 / 0 | 0 / 0 / 0 |

Jede der 108 Entscheidungen endete innerhalb von 0,955 Sekunden für Erwerb
und Zielsuche unter derselben Grenze von 45 Sekunden. Ein unabhängiger Prozess
pro Entscheidung erhält einen Kern. Die sechs externen Zielstrukturen sind
kontrollierte Konstruktionen. Die Wiederholung prüft neue Messungen,
Quellparameter und Spaltenzuordnungen innerhalb dieser Strukturen.
[Vorab festgelegte Wiederholung](canonical-product-protocol.md) ·
[108 Entscheidungen auf neuen Seeds](canonical-replication.tsv) ·
[Java-25-Maven-Prüfung mit beiden Panels](https://github.com/carstenartur/Regelsuche/actions/runs/48173024997)

Im ersten, getrennt erhaltenen Versuch bestand das gemischte Archiv 15/24.
Bei geänderten Einheiten fehlten drei Produkte, weil eine zusätzliche
Zielkoordinate in ihrer ursprünglichen Einheit eingesetzt wurde. Die
kanonische Umrechnung erreicht im Wiederholungslauf auf den ursprünglichen
Seeds 18/24. Beide Vergleichsarme bleiben auf beiden Panels bei 0/24.
Eine unabhängige lokale JVM-Ausführung bestätigte auf allen 108 Entscheidungen
des ersten Versuchs denselben Ausdruck, dieselbe Wahl und denselben externen
Fehler. [Erste 108 Entscheidungen](initial.tsv) ·
[Erneuter Lauf auf den ursprünglichen Seeds](canonical-development.tsv) ·
[Erster Java-25-Maven-Lauf](https://github.com/carstenartur/Regelsuche/actions/runs/48172030578)

## Reproduktion des festgelegten Vergleichs

Die [Versuchsanordnung](protocol.md) legt die drei Arme, Familien, Kontrollen,
Seeds und das Zeitbudget fest. Ein unabhängiger Java-Prozess pro Entscheidung
wird unter Linux an einen zugelassenen CPU-Kern gebunden. Die Ausgabe enthält
auch fehlgeschlagene Vorhersagen. Java 25, Maven 3.9.9+ und Python 3 verwenden.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am test -Dtest=ScientificLawArchiveTest -Dsurefire.failIfNoSpecifiedTests=false
python3 docs/research/measurement-law-archive/run.py target/archive-study.tsv
python3 docs/research/measurement-law-archive/run.py --replicate target/archive-fresh.tsv
```
