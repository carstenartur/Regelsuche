# Rechenzeit und Speicher für 30 Sensorkennlinien

Welche Kosten entstehen, wenn eine schon angepasste Kennlinie einen Eingang
in einen Temperaturwert umrechnet? Die folgende Zusatzmessung betrifft nur
diese Auswertung. Der [Vorhersagevergleich](README.md) misst Anpassung,
Auswahl und Vorhersage unter seinem eigenen Rechenbudget.

## Ergebnisse auf dem Entwicklungsrechner

Pro Sensor wurde die erste der 19 Prüfaufteilungen verwendet. In dieser
Aufteilung wählte die Automatik 24-mal die lineare Tabelle, fünfmal die
Parabel und einmal die adaptive Tabelle. Die Auswertung der gewählten
Modelle benötigte im Median 4,43 ns mit Gleitkomma und 4,68 ns mit
Festkomma. Die jeweils gewählten Festkomma-Objekte belegten im Median
121 Byte weniger. Im Einzelfall kann die Richtung abweichen.

| Modell | Format | ns je Aufruf | Modellwerte in Byte | Objektanteile in Byte | Größte beobachtete Abweichung in µK |
| --- | --- | ---: | ---: | ---: | ---: |
| Gerade | Float32 | 1,36 | 24 | 178 | 9,591 |
| Gerade | Int32 | 1,32 | 24 | 168 | 0,277 |
| Parabel | Float32 | 1,73 | 28 | 214 | 9,119 |
| Parabel | Int32 | 1,60 | 28 | 219 | 0,270 |
| Lineare Tabelle | Float32 | 4,52 | 136 | 506 | 5,099 |
| Lineare Tabelle | Int32 | 4,74 | 136 | 385 | 0,200 |
| Logarithmische Tabelle | Float32 | 8,98 | 136 | 642 | 11,286 |
| Logarithmische Tabelle | Int32 | 7,12 | 2.152 | 2.417 | 1.208,092 |
| Adaptive lineare Tabelle | Float32 | 3,01 | 48 | 430 | 6,300 |
| Adaptive lineare Tabelle | Int32 | 3,41 | 48 | 309 | 0,194 |
| Automatische Auswahl | Float32 | 4,43 | 136 | 506 | 7,979 |
| Automatische Auswahl | Int32 | 4,68 | 136 | 385 | 0,270 |

Zeit und Speicher sind Mediane über die 30 Sensoren. Die letzte Spalte
zeigt das Maximum des absoluten Unterschieds zwischen emulierter
Gerätearithmetik und derselben ungerundeten Kennlinie. Ein Mikrokelvin (µK)
entspricht einer Temperaturdifferenz von 0,000001 °C. Diese Abweichung erfasst
den Einfluss der Zahlendarstellung und gegebenenfalls der Interpolation.
Die Genauigkeit der Sensoren lässt sich daraus nicht ableiten.

Der Speicherbedarf der logarithmischen Festkomma-Variante erklärt sich aus
den zusätzlichen Stützstellen. Für diese Kurven entstehen je 268 statt
16 Stützpunkte, damit die Laufzeitfunktion nur Ganzzahlen braucht. Das
logarithmische Modell geht bei nichtpositiven Nachbarwerten in lineare
Interpolation über. Seine Werte hängen vom Nullpunkt der Temperaturskala
ab. Die adaptive lineare Variante kommt hier mit drei bis fünf Stützstellen
aus.

## Methoden und Grenzen

- [30 Sensoren](data/README.md), 21 Stufen je Fühler. Die Stufe bei
  nominal −30 °C bleibt verdeckt. Das [gemeinsame Versuchsprotokoll](README.md)
  lässt 16 Stufen für die Anpassung und vier für die Auswahl. Die Zeitmessung
  erhält ausschließlich das fertig angepasste Modell. Es gab keinen Nachfit.
- Der [Messlauf](costs.cjs) vergleicht fünf Modelle in zwei Zahlenformaten.
  Das gewählte Modell ist jeweils eines dieser fünf. `chosen=1` markiert seine
  Zeilen. Die Automatik verwendet die bereits gemessenen Kosten dieses Modells.
  Die Reihenfolge der zehn Varianten rotiert pro Sensor um eine Position,
  sodass jede Variante genau dreimal an jeder Position vorkommt.
- Linux x86-64, virtueller AMD EPYC 9V45, CPU 3, Node.js 24.24.0, GCC 14.2.0
  und GNU Binutils 2.44. Der [Messcode](../firmware_test.js) übersetzt
  Rechenkern und Aufrufer separat als C11 mit `-O2 -ffp-contract=off`.
  Die Eingaben sind 257 gleichmäßig verteilte, deterministisch permutierte
  Werte über das jeweilige Intervall. Pro Variante läuft ein Aufwärmdurchgang
  vor fünf Messdurchgängen zu je 514.000 Aufrufen. `ns1` bis `ns5` enthalten
  die Prozess-CPU-Zeit pro Aufruf in Nanosekunden und `ns` deren Median.
  Die Zeit enthält Schleife, Aufruf und Statusprüfung. Vorbereiten der
  Eingaben, Übersetzung und Ausgabe liegen außerhalb der Messung.
- `modelBytes` zählt die Nutzdaten der Kennlinie einschließlich beider
  Bereichsgrenzen. `objectBytes` ist die Summe der mit `size -A kernel.o`
  bestimmten Abschnitte `.text*`, `.rodata*`, `.data*` und `.bss*`. Der
  Compiler kann Konstanten direkt in Instruktionen einbetten. Die beiden
  Größen darf man daher nicht addieren. Gelinkte Bibliotheken, Treiber,
  Stack und weitere Teile des Programms fehlen im Objektmaß.
- Für `maxDrift` vergleicht der [Emulator](../firmware.md) die Ergebnisse an
  den `probes` Prüfstellen, darunter 257 gleichmäßig verteilte Eingaben,
  Tabellenknoten und Intervallmitten. Zwischen diesen Stellen können größere
  Fehler auftreten. Diese Stichprobe ist unabhängig von der Prüfung der
  kompilierten Testvektoren mit `node firmware_test.js --study`.
- Die Messung gilt für diese Übersetzung und diese Aufrufreihenfolge.
  Systemlast, Cache und Compiler beeinflussen die Zeiten. Insbesondere kleine
  Zeitunterschiede können im Messrauschen liegen. Laufzeiten, Flashbedarf und
  RAM-Verbrauch auf Arduino, ESP32 und STM32 müssen am jeweiligen Ziel bestimmt werden.

## Reproduktion

[300 Messzeilen ansehen](results/costs.csv). Auf Linux im Verzeichnis
`browser/formellabor/calibration-study` mit einem verfügbaren CPU-Kern,
`taskset`, Node.js 24, `cc` und GNU `size` ausführen. Die Messzeilen gehen
an die Standardausgabe, die Zusammenfassung an den Fehlerkanal.

```sh
mkdir -p ../target
taskset -c 3 node --single-threaded costs.cjs > ../target/costs.csv
```
