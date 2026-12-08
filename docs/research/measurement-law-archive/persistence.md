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

## Neuer Prozess je Messkampagne

Auf allen 108 Entscheidungen der drei vorab festgelegten neuen Seeds stimmen
Seed, Versuchsarm, Einheitenmodus, Aufgabe, gewählte Modellfamilie, der Formelausdruck, der maximale
externe Fehler und die Bestehensentscheidung zwischen beiden gehosteten Läufen
überein. Im ersten Lauf blieb das Archiv im Speicher, im zweiten wurde es je
Entscheidung von einer eigenen Erwerbs-JVM auf die Festplatte geschrieben
und in einer frischen Ziel-JVM geladen. Beide Zugriffe nutzen die normalen SDK-Einstiege.

| Arm | Treffer auf den 24 Transferaufgaben | Unabhängiges Produkt | Rauschkontrolle | Maximaler Erwerb einschließlich I/O und Zielsuche |
| --- | ---: | ---: | ---: | ---: |
| Ohne Quellen | 0/24 | 3/6 | 0/6 | 0,849 s |
| Gemischtes Archiv mit brauchbarer Quelle | 18/24 | 3/6 | 0/6 | 1,524 s |
| Drei irrelevante Quellen | 0/24 | 3/6 | 0/6 | 1,541 s |

Die beiden Prozesse laufen nacheinander auf demselben CPU-Kern. Kodierung,
Dateizugriffe, Dekodierung und Modellwahl zählen zum Budget. VM-Start und
externe Bewertung sind nicht in den ausgewiesenen Zeiten enthalten. Der Test
umfasst 216 Prozesse für den Austausch und verwendet dieselben Messmatrizen
wie der [vorab festgelegte Replikationsversuch](canonical-product-protocol.md).
Es wurden 19 Tests im Java-25-Maven-Reaktor ohne Auslassungen bestanden.
[108 Entscheidungen im Speicher](typed-in-process.tsv) ·
[108 Entscheidungen nach Prozesswechsel](restored.tsv) ·
[Gehostete Maven-Ausführung und Rohdaten](https://github.com/carstenartur/Regelsuche/actions/runs/48175380054)

In einer zusätzlichen Ausführung auf einem geteilten Linux-x86-64-Rechner mit
Temurin 25.0.5 liefen dieselben 108 Fälle mit frisch kompilierten geänderten
Klassen und vorhandenen Reaktorklassen. Für alle 106 Prozesse mit Modellresultat
stimmen die gewählte Formel, die Familie und der externe Fehler mit der
gehosteten Ausführung überein. Zwei Fälle erreichten das äußere Prozesslimit
von 60 Sekunden. Ein weiterer Fall lieferte seine Formel nach 61,64 Sekunden
summierter Erwerbs- und Zielzeit und überschritt damit das 45-Sekunden-Budget.
Unter Einrechnung der Abbrüche gelangen auf diesem Rechner 17/24 im gemischten
Arm und 0/24 in beiden Vergleichsarmen. Das unabhängige Kontrollprodukt erreichte
3/6, 3/6 und 2/6 im kalten, gemischten bzw. irrelevanten Arm.
[Alle lokalen Entscheidungen mit Zeitüberschreitungen](restored-shared-host.tsv)

## Reproduktion

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am test -Dtest=ScientificArchivePersistenceTest,ScientificLawArchiveTest -Dsurefire.failIfNoSpecifiedTests=false
python3 docs/research/measurement-law-archive/run.py --replicate --persisted target/archive-restored.tsv
```
