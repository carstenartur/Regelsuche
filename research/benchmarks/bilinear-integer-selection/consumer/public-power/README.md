# Geprüfte Fensterpotenzen im vollständigen Bouncy-Castle-Aufrufer

Der Vergleich vom 6. Dezember 2026 verwendet `Fp2Element.sqrtOrNull()` aus `bcprov-jdk18on:1.85.2`. Ausschließlich die beiden Potenzierungen mit den öffentlichen Exponenten `(p−3)/4` und `(p−1)/2` werden in einer isolierten Vergleichskopie ersetzt. Die Feldmultiplikation, die spezialisierte Quadrierung, die Wurzelzweige und die Auswahl des Vorzeichens stammen aus dem Original. Als Referenz läuft das unveränderte veröffentlichte JAR.

`FixedPowerOptimizer.searchWindowed` schlägt eine Additionskette mit Fensterbreite 1–6 vor. Der vorhandene unabhängige Prüfer rekonstruiert den Exponenten jedes Produkts. Der Adapter verwendet den geprüften Plan für jede neue Basis und vergibt Speicherplätze nach der letzten Verwendung jedes Zwischenwerts. Breite 5 ergibt für beide Exponenten jeweils 81 allgemeine Feldmultiplikationen sowie 376 bzw. 377 Quadrierungen. Die ursprüngliche Schleife benötigt 228 bzw. 229 Multiplikationen und 379 bzw. 380 Quadrierungen. Die Untersuchung betrifft feste öffentliche Exponenten und öffentliche Benchmarkoperanden.

## Methode

Jede Trainings-JVM verglich das Original (0), die binäre SDK-Kette (1) und die Fensterbreiten 3, 4, 5 und 6 auf zwölf vollständigen Wurzelaufrufen. Sie wärmte jede Variante eine Runde auf und bestimmte den Median aus drei rotierenden Messrunden. Auswahlkriterium waren die allokierten Bytes. Alle drei JVMs wählten Breite 5. Jede speicherte ihr eigenes Profil. Drei weitere, neu gestartete JVMs lasen diese Profile und prüften den ausgewählten Plan erneut. Der Vergleich lief auf AMD EPYC 9V74 mit Zulu OpenJDK 25.0.1, zwei aktiven Prozessoren, 48 MiB Heap und seriellem Garbage Collector.

Die SHA-256-Kennung bindet Java-Laufzeit, JVM-Optionen, Prozessortyp, Bibliotheks-JAR, Auswahlmenü und relevante Programmklassen. Das SDK bindet zusätzlich Profilversion und beide Exponenten in ihrer konkreten Reihenfolge. Für ein fremdes Profil liefert es ein leeres Ergebnis. Der Nutzer kann die Messung auf diesem Backend neu ausführen.

Jedes JVM-Paar erhielt denselben zurückgehaltenen Stapel, die drei Paare je einen anderen Stapel mit 64 Elementen. Die Hälfte der zufällig erzeugten Elemente wurde vorab quadriert. Beide Rechenwege lieferten jeweils identische Komponenten oder gemeinsam `null`. Zusätzliche Kontrollen enthielten Null, Eins, minus Eins und die imaginäre Einheit. Die drei Varianten liefen in sechs rotierenden Runden. Für jede erfolgreiche Ausgabe wurde die Wurzel zusätzlich quadriert. Die Eingangsprüfungen liegen außerhalb der Zeitfenster je Wurzel.

## Ergebnis des wiederholten vollständigen Versuchs

Die Tabelle zeigt die Gruppenmediane je Wurzel aus den drei JVMs mit wiederverwendetem Profil. Die [132 einzelnen Protokollzeilen](results.tsv) enthalten auch die Kalibrier- und Einrichtungskosten.

| Stapel | Original in Byte | Binär in Byte | Fenster in Byte | Ersparnis | Original in ms | Binär in ms | Fenster in ms |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 1.864.401 | 1.860.337 | 1.368.707 | 26,59 % | 1,703 | 1,687 | 1,262 |
| 2 | 2.000.833 | 1.996.829 | 1.468.463 | 26,61 % | 1,823 | 1,883 | 1,616 |
| 3 | 1.847.088 | 1.841.414 | 1.356.224 | 26,58 % | 1,748 | 1,709 | 1,285 |

Die Wiederholung auf denselben eingefrorenen Stapeln bestätigte die zuvor lokal gemessene Allokationsersparnis von 490.864–532.370 Byte pro Wurzel. Im ersten Versuch lag das Zeitmedian jeweils um 24,63–29,86 % niedriger; die drei erneut gemessenen Zeitmediane lagen um 11,35–26,48 % niedriger. Die Messmaschine wurde geteilt.

Die vollständige Kalibrierung einschließlich Planerstellung, Prüfung und 288 Wurzelaufrufen kostete beim wiederholten Versuch 569–711 ms und 461,92 MB kumulativ allokierte Bytes. Das erneute Laden einschließlich Planaufbau und Prüfung kostete 16–22 ms und 0,83 MB. Gemessen an den gesparten Bytes deckten 868–942 Wurzeln die Kalibrierung. Beim Laden des Profils reichten jeweils zwei. Der JVM-Prozessstart liegt außerhalb der Einrichtungszeit.

## Reproduktion

```bash
mvn -pl regelsuche-optimization-sdk -am test -Dtest=WindowedPowerTest,FixedPowerPlanTest,UnitInverseReusePlanTest -Dsurefire.failIfNoSpecifiedTests=false
mvn dependency:get -Dartifact=org.bouncycastle:bcprov-jdk18on:1.85.2
mvn dependency:get -Dartifact=org.bouncycastle:bcprov-jdk18on:1.85.2:jar:sources
bash research/benchmarks/bilinear-integer-selection/consumer/public-power/run.sh /tmp/rs-public-power
```

Das Skript prüft den SHA-256 des Originalquelltexts, baut den Vergleich mit `javac -Xlint:all -Werror` und speichert die Einzelwerte aller sechs JVMs im Ausgabeverzeichnis. Außerhalb von Linux lässt sich die Prozessorbezeichnung als `POWER_BENCH_CPU_ID` setzen. Der Benchmark qualifiziert keine Bibliotheksänderung für den kryptografischen Einsatz.
