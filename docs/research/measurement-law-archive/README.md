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

## Reproduktion des festgelegten Vergleichs

Die [Versuchsanordnung](protocol.md) legt die drei Arme, Familien, Kontrollen,
Seeds und das Zeitbudget fest. Ein unabhängiger Java-Prozess pro Entscheidung
wird unter Linux an einen zugelassenen CPU-Kern gebunden. Die Ausgabe enthält
auch fehlgeschlagene Vorhersagen. Java 25, Maven 3.9.9+ und Python 3 verwenden.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am test -Dtest=ScientificLawArchiveTest -Dsurefire.failIfNoSpecifiedTests=false
python3 docs/research/measurement-law-archive/run.py target/archive-study.tsv
```
