# Messgesetze in einem anderen Java-Prozess weiterverwenden

Ein strukturiertes, skalares Modell lässt sich samt Quellkennung, Koordinatenreihenfolge,
Einheiten, Komplexität und Parameterzahl als Modellwissen speichern. Die Nutzdaten
enthalten weder die ursprünglichen Messzeilen noch ausführbaren Java-Code.

```java
byte[] saved = RegelsucheDiscovery.encodeLawArchive(archive);
Files.write(path, saved);
// Im nächsten Prozess verwenden:
var loaded = RegelsucheDiscovery.decodeLawArchive(Files.readAllBytes(path));
var query = new ScientificLawArchive.Query(loaded, newUnits, 64, 4);
var prediction = RegelsucheDiscovery.discoverEquationsWithOptions(newX, newY,
        EquationSearchOptions.standard().withTransferArchive(query));
```

Der Container RSL1 hält bis zu 64 Einträge in bis zu einem MiB. Jeder Ausdruck
verwendet das vorhandene kanonische AST-Austauschformat. Die Formelsprache
rekonstruiert ausschließlich die bekannten numerischen Operationen, die
deklarierten Messspalten und binären 64-Bit-Konstanten. Der importierte
Anzeigetext ergibt sich aus dem ausführbaren Baum. Quelldaten, Beweise und
Validierungsfehler werden beim Import nicht rekonstruiert. Die neue Messung
hat ihre eigene Modellwahl und Validierung.

Der Export bricht für das gesamte Archiv mit der betroffenen Quellkennung ab,
wenn der Gewinner nur als Java-Funktion, mit alternativem handgeschriebenen
Auswerter oder mit zusätzlichen Signalfrequenzdaten vorliegt. Diese Familien
können im selben Prozess übertragen werden. Entsprechend werden nur Einträge
mit einer verlustfrei wiederherstellbaren skalaren Vorhersage gespeichert.

Separable Summen und Produkte bekommen eine transportfähige Struktur, wenn ihre
beiden Faktoren über unterstützte strukturierte Rechenoperationen berechnet
werden. Achsen, Produkte, Quadrate, Sinus und Kosinus decken beispielsweise
die drei Quellgewinner des gemischten Archivversuchs ab. Das SDK übernimmt
die ursprüngliche Reihenfolge von Skalierung, Verknüpfung und Offset.

Der Maven-Test erwirbt aus Messwerten eine quadratische Funktion. Ein neuer
JVM-Prozess liest nur die Datei, prüft externe Vorhersagen und das Vorzeichen
von negativem Null und erzeugt dieselben Archivbytes. Derselbe Prozess lädt außerdem die drei separat erworbenen Quellen einer gemischten Studie. Auf einem neuen Ziel mit anderer Spaltenreihenfolge und anderen Einheiten findet er die richtige Quelle und trifft alle 256 neuen Werte innerhalb von 10⁻⁹. Negative Kontrollen prüfen
Ausdruckssprache, Spaltenzugriff, unvollständige Daten, Version und opake Funktionen.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am test -Dtest=ScientificArchivePersistenceTest,ScientificLawArchiveTest -Dsurefire.failIfNoSpecifiedTests=false
python3 docs/research/measurement-law-archive/run.py --replicate --persisted target/archive-restored.tsv
```
