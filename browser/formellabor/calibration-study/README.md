# Kalibrierung von 30 Temperaturfühlern im Vergleich

**Der bisherige Schnellvergleich erzielt den kleinsten RMSE.**
Die automatische Kalibrierung liegt insgesamt 11,4 % darüber. Im direkten
Vergleich hat sie bei 6 von 30 Fühlern den kleineren RMSE, bei 24 den größeren.

[Ergebnisse](#ergebnisse) · [Firmwarekosten](#firmwarekosten) ·
[Externe Beispiele](#externe-beispiele) · [Reproduktion](#reproduktion)

## Versuchsaufbau

[Messdaten](data/README.md) von Janne Erik Torvela, University of Oulu,
CC BY 4.0. Je sechs DS18B20 aus fünf Gruppen teilen sich Klimakammer und
Referenz. Gesucht ist die mittlere Referenztemperatur Y zu einem
Sensormittel X zwischen zwei bekannten Stufen. Die Anpassungsdaten der
Prüfungen überlappen. Aussagen zu Einzelablesungen, schnellen Wechseln,
Alterung, Extrapolation oder anderen Sensortypen erfordern eigene Versuche.

## Protokoll vor der Auswertung des neuen Verfahrens

1. Die 21 Mittelwertpaare je Gerät sind nach der nominalen Temperatur geordnet.
   Diese Stufe dient nur der Zuordnung. Der tatsächliche Zielwert ist die
   mittlere Referenzmessung. Jedes der 19 inneren Paare wird einmal verdeckt.
   Alle 400 Messungen derselben Stufe bleiben zusammen. Die beiden Enden
   verbleiben immer in der Anpassung. Das ergibt 570 Prüfungen.
2. Unter den 20 verbleibenden Paaren dienen die Positionen 4, 8, 12 und 16
   (ab eins) der Modellauswahl. Alle Verfahren erhalten dieselben 16
   Anpassungspaare. Der Modellvergleich darf die vier Auswahlpaare erst nach
   dem Fit nutzen. Einzelmodelle, einfache Interpolation und die direkte
   Java-Suche verwenden nur die 16 Paare. Ein Nachfit ist ausgeschlossen.
3. Pro Methode und Prüfung gilt dieselbe Obergrenze von 1.500 ms CPU-Zeit des
   ausführenden Threads für Anpassung, Auswahl und Vorhersage zusammen. Ein
   Kern, ein Versuch, keine Übertragung ungenutzter Zeit. Die automatische
   Methode teilt dieses Budget zwischen allen Kandidaten. Drei synthetische
   Aufwärmläufe je Verfahren. Überschreitungen und fehlende Prognosen zählen
   gesondert als Ausfall. Uhr, JIT und Auflösung können kurze Laufzeiten
   verzerren. Null Mikrosekunden bedeutet unterhalb der Auflösung.
4. Hauptmaß ist der RMSE in °C über die 570 verdeckten Werte. Ergänzend
   mittlerer und größter absoluter Fehler, Anzahl außerhalb von ±0,05 °C
   und Ergebnis je Gerät. Die Toleranz ist eine gewählte Vergleichsschwelle,
   keine Herstellerspezifikation. Wegen des frei wählbaren Nullpunkts der
   Celsius-Skala gilt hier keine relative Toleranz. Der neue Vergleich
   nutzt alle verfügbaren Familien, ohne Vorgabe einer Richtung oder
   physikalischer Grenzen. Für sekundäre Beispiele mit anderen Einheiten
   gelten eigene, getrennt ausgewiesene Einstellungen.
5. Rohwerte, Gerade, Parabel, Schnellvergleich aller neun Ein-Eingangs-Familien
   des Java/TeaVM-Kerns, bisherige freie Browser-Suche, vollständige
   JVM-Suche im Profil SYMBOLIC_REGRESSION und die beiden bisherigen
   Interpolationskontrollen. Die logarithmische Variante interpoliert nur
   zwischen positiven Zielwerten im Logarithmus und sonst linear.
   Verglichen wird mit dem [Quellstand vor der Erweiterung](https://github.com/carstenartur/Regelsuche/tree/be3bf0670790a71f6ebc960421263cf7ae7f9403/browser/formellabor).

[baselines.cjs](baselines.cjs) verwendet den mit TeaVM übersetzten
Java-Kern. Beim Schnellvergleich ergänzt eine mit Testmaske markierte
Zeile die Anfrage. Ihr Platzhalterwert ist 0. Der wahre Zielwert wird
erst zur Auswertung verwendet. [JvmBaseline.java](JvmBaseline.java) ruft
den ausgewählten Java-Prädiktor direkt auf. [evaluate.cjs](evaluate.cjs)
führt die Browser-Verfahren in wechselnder Reihenfolge aus, ergänzt die
JVM-Ergebnisse und berechnet die Kennzahlen. Für die Firmwareprüfung
reicht es das gewählte Modell nach der Zeitmessung direkt an die
[Emulation](../firmware.js) weiter.

## Ergebnisse

Alle 5.130 Prognosen lagen im Budget. Der RMSE ist die Wurzel aus dem
mittleren Fehlerquadrat. MAE und Max. bezeichnen den mittleren und den
größten absoluten Fehler. Alle drei Angaben sind in °C.

| Verfahren | RMSE | MAE | Max. | Über 0,05 °C | Abdeckung | Rang 1 je Fühler |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Schnellvergleich (`quick`) | 0,012578 | 0,009581 | 0,049875 | 0 | 570/570 | 4 |
| Parabel (`quadratic`) | 0,012651 | 0,009536 | 0,052808 | 2 | 570/570 | 7 |
| Lineare Tabelle (`linearTable`) | 0,012756 | 0,009543 | 0,054372 | 3 | 570/570 | 9 |
| Freie Browser-Suche (`discovery`) | 0,013402 | 0,010637 | 0,047240 | 0 | 570/570 | 2 |
| JVM-Suche (`jvm`) | 0,013858 | 0,010446 | 0,109145 | 1 | 570/570 | 8 |
| Automatische Kalibrierung (`calibration`) | 0,014009 | 0,010201 | 0,053752 | 3 | 570/570 | 3 |
| Gerade (`line`) | 0,058240 | 0,052769 | 0,119764 | 345 | 570/570 | 0 |
| Unkorrigierter Mittelwert (`raw`) | 0,262852 | 0,196172 | 0,890542 | 452 | 570/570 | 0 |
| Logarithmische Tabelle (`logTable`) | 0,577236 | 0,314552 | 1,832096 | 213 | 570/570 | 0 |

Rang 1 erhalten alle Verfahren mit dem kleinsten ungerundeten RMSE
über die 19 Prüfungen eines Fühlers. Für 30 Fühler ergeben sich 33 erste Plätze. Bei `g1.ID0`
und `g3.ID1` führen lineare Tabelle und Kalibrierung gemeinsam, bei
`g1.ID5` Parabel und Schnellvergleich. Die Kalibrierung führt allein bei
`g2.ID2`. Den kleinsten MAE hat die Parabel, den kleinsten Maximalfehler
die freie Browser-Suche.

### Modellauswahl

Die [Kalibrierung](../calibration.js) bewertet auf den vier Auswahlstufen
zuerst die Zahl der Toleranzüberschreitungen und danach die Fehlergröße.
Bei rein absoluter Toleranz entfallen die zusätzlich relativ gewichteten
Polynome.

| Gewähltes Modell in `chosen` | Anzahl | Anteil |
| --- | ---: | ---: |
| Lineare Tabelle (`linear`) | 366 | 64,2 % |
| Adaptive lineare Tabelle (`adaptive`) | 144 | 25,3 % |
| Parabel (`quadratic`) | 60 | 10,5 % |

Bei allen drei Überschreitungen unterschätzt die Kalibrierung die Referenz.
Betroffen sind `g2.ID0` bei nominal +20 °C sowie `g4.ID2` und `g4.ID3` bei −30 °C.

### Zahlenformate an den 570 Testpunkten

RMSE, MAE und Maximalfehler vergleichen den [emulierten Gerätewert](../firmware.md)
mit der gemessenen Referenz. Die letzten beiden Spalten vergleichen ihn mit
der ungerundeten Prognose desselben Modells. Ein Mikrokelvin (µK) entspricht
einer Temperaturdifferenz von 0,000001 °C. Die Nachkommastellen zeigen den
Einfluss der Darstellung und erlauben keine Aussage zur Messgenauigkeit.

| Format | RMSE in °C | MAE in °C | Max. in °C | Über 0,05 °C | Mittlere absolute Abweichung in µK | Max. Abweichung in µK |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Float32 (`float`) | 0,014009014 | 0,010201024 | 0,053751265 | 3/570 | 0,576 | 5,317 |
| Int32-Festkomma (`fixed`) | 0,014008999 | 0,010201018 | 0,053751622 | 3/570 | 0,050 | 0,196 |

Beide Formate liefern an allen 570 Punkten einen Wert. Keine Entscheidung
über die Toleranz ändert sich.

### Laufbedingungen

Debian 13, Linux x86-64, virtueller AMD EPYC 9V45, Node.js 24.24.0 und
OpenJDK 25.0.5.1 (Amazon Corretto). Die JVM verwendete das ursprüngliche
`Regelsuche-Formellabor.jar` mit SHA-256
`b1b2e226e60ba43a72ef61665d7e9df921d872e9d4149fd8bff7b09e7c2fd97d`.
Der TeaVM-Kern stammt aus der zugehörigen Offline-HTML-Datei. Schon
Zeitstempel im JAR können die Prüfsumme eines Neubaus ändern.

Die höchsten CPU-Zeiten betrugen 48,970 ms beim Schnellvergleich und
12,023 ms bei der Kalibrierung. Node misst mit `process.threadCpuUsage()`,
die JVM mit `ThreadMXBean.getCurrentThreadCpuTime()`. Die Spalten
`medianCpuUs` und `maxCpuUs` verwenden Mikrosekunden. In Node waren
häufig Schritte um 4 ms zu beobachten. Der Median von 0 µs bei der
Kalibrierung erlaubt daher keine belastbare Aussage zum Geschwindigkeitsvorteil.

## Firmwarekosten

Wie teuer ist die Auswertung einer bereits angepassten Kennlinie?
Der [Messlauf](costs.cjs) verwendet je Fühler die erste Prüfaufteilung
mit verdeckter Stufe −30 °C. Die Automatik wählte 24-mal die lineare
Tabelle, fünfmal die Parabel und einmal die adaptive Tabelle.
`chosen=1` markiert diese Varianten in den [300 Messzeilen](results/costs.csv).
Ihre Kosten gehen ohne zweite Messung in die automatische Auswahl ein.

Zeit und Speicher sind Mediane über die 30 Sensoren. Die letzte Spalte
zeigt die größte absolute Abweichung der emulierten Gerätearithmetik
von der ungerundeten Kennlinie. Diese Stichprobe umfasst je Modell
257 gleichmäßig verteilte Eingaben, Tabellenknoten und Intervallmitten.
Zwischen den Prüfstellen können größere Abweichungen auftreten.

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

Für die gewählten Modelle lag der Median der Objektgröße mit Festkomma
121 Byte niedriger. Bei logarithmischen Tabellen benötigt Festkomma
268 statt 16 Stützpunkte, damit die Laufzeitfunktion nur Ganzzahlen braucht.
Die adaptive lineare Tabelle kommt mit drei bis fünf Stützpunkten aus.

- CPU 3 des obigen Rechners, GCC 14.2.0 und GNU Binutils 2.44.
  Der [Messcode](../firmware_test.js) übersetzt Kern und Aufrufer separat
  als C11 mit `-O2 -ffp-contract=off`. Die zehn Varianten rotieren pro
  Sensor um eine Position. Jede steht dreimal an jeder Position.
- 257 gleichmäßig verteilte, deterministisch permutierte Eingaben.
  Nach einem Aufwärmdurchgang folgen fünf Durchgänge zu 514.000 Aufrufen.
  `ns1` bis `ns5` messen Prozess-CPU-Zeit je Aufruf inklusive Schleife
  und Statusprüfung. `ns` ist deren Median. Eingabevorbereitung,
  Übersetzung und Ausgabe liegen außerhalb der Messung.
- `modelBytes` zählt Modellwerte einschließlich der Bereichsgrenzen,
  `objectBytes` die Abschnitte `.text*`, `.rodata*`, `.data*` und `.bss*`
  aus `size -A kernel.o`. Beide Größen können sich überlappen. Gelinkte Bibliotheken,
  Treiber und Stack fehlen. Last, Cache und Compiler beeinflussen die Zeiten.
  Laufzeit, Flash und RAM auf Mikrocontrollern erfordern Messungen am Ziel.

## Externe Beispiele

Die beiden explorativen Prüfungen der Abbildung von X auf Y sind vom
Hauptvergleich getrennt. CPU-Budget und Aufwärmläufe bleiben gleich. Die
Verfahrensreihenfolge rotiert. Die Schwellen sind frei gewählt.

[check-examples.cjs](check-examples.cjs) verschiebt die verdeckte X-Stufe
ans Ende. `partition(all, test.length, false)` weist jede fünfte verbleibende
Stufe ganz der Auswahl zu. Feste Tabellen mitteln Wiederholungen im Fit je X.
Gewertet werden nur Stufen mit Prognosen aller vier Verfahren innerhalb des
Anpassungsbereichs. Dort gab es keine Ausfälle. `ok`, `timeout` und `missing`
zählen Stufen, `n` die ausgewerteten Einzelwerte, `maxCpuUs` die maximale
CPU-Zeit in Mikrosekunden. RMSE und absolute Fehler verwenden die Einheit von Y.

### NIST-Lastzelle Nr. 32066

Das [NIST/SEMATECH-Handbuch](https://itl.nist.gov/div898/handbook/mpc/section3/mpc3651.htm)
enthält elf Lasten X mit je drei Messungen Y. Jede Last wird einmal verdeckt.
24 Zeilen dienen der Anpassung und sechs der Auswahl. Die freie Suche
bewertet alle sechs. Die Kalibrierung meldet die höchste verbleibende
Last außerhalb des Bereichs und bewertet nur die drei inneren Auswahlzeilen.
Sie verlangt monoton nicht fallende Werte und verwendet ±0,0001 Toleranz.

Die erste, zehnte und elfte Testlast erfordern Extrapolation und entfallen
für alle Verfahren. Es bleiben **8 von 11 Lasten und 24 von 33 Einzelwerten**.
Eine Prognose je Last wird mit allen drei Messungen verglichen.

| Verfahren | RMSE | Größter absoluter Fehler | Fehler > 0,0001 |
| --- | ---: | ---: | ---: |
| Freie Browser-Suche | 0,00004354 | 0,00009289 | 0/24 |
| Lineare Tabelle | 0,00005594 | 0,00014000 | 3/24 |
| Logarithmische Tabelle | 0,03154958 | 0,05372645 | 24/24 |
| Automatische Kalibrierung | 0,00004383 | 0,00014000 | 1/24 |

Die freie Suche erzielt den kleinsten RMSE. Die Kalibrierung wählt
fünfmal eine Parabel und dreimal die lineare Tabelle.

### Pirani-Kennlinie

Die [Projektbeschreibung Nr. 35137647](https://www.freelancer.com/projects/engineering/calibration-curve-formula-required-35137647)
liefert 23 Paare mit unzureichend belegter Herkunft, Einheit und
Messunsicherheit. Sie illustrieren eine starke Krümmung. Die Genauigkeit
eines Geräts lässt sich daraus nicht ableiten.

Alle **21 inneren Stufen** werden einzeln geprüft. 18 Paare einschließlich
beider Enden dienen der Anpassung, vier der Auswahl. Die Kalibrierung
verlangt nichtnegative, monoton nicht fallende Werte und ±10 % Toleranz.
Prozentangaben sind absolute Abweichungen bezogen auf den positiven Zielwert.

| Verfahren | Median des relativen Fehlers | Fehler > 10 % | Fehler ≥ 100 % | RMSE |
| --- | ---: | ---: | ---: | ---: |
| Freie Browser-Suche | 7.404,86 % | 21/21 | 17/21 | 33,5981 |
| Lineare Tabelle | 14,59 % | 12/21 | 1/21 | 47,4251 |
| Logarithmische Tabelle | 13,51 % | 14/21 | 0/21 | 9,5055 |
| Automatische Kalibrierung | 13,51 % | 14/21 | 0/21 | 9,5055 |

Die Kalibrierung wählt immer die adaptive logarithmische Tabelle.
Ihr größter relativer Fehler beträgt wie bei der einfachen logarithmischen
Tabelle 40,94 %. Die lineare Tabelle hält die 10-%-Schwelle an zwei
weiteren Punkten ein. Keines der Verfahren hält sie durchgehend ein.

## Reproduktion

Unter Linux im Verzeichnis `browser/formellabor/calibration-study` mit
Node.js 24.24 und einem verfügbaren CPU-Kern arbeiten. Bei Bedarf die
Kernnummer für `taskset` ändern.

### Hauptvergleich

Mit JDK 25 zuerst das [Offline-Formellabor bauen](../README.md#offline-datei-erzeugen).
Die [Mittelwertpaare](data/curves.csv) liegen bei. Der [Konverter](data/prepare.py)
wird nur zur erneuten Aufbereitung der Originaldaten benötigt.

```sh
javac -Xlint:all -Werror -cp ../target/Regelsuche-Formellabor.jar -d ../target JvmBaseline.java
taskset -c 3 java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx220m \
  -cp ../target:../target/Regelsuche-Formellabor.jar JvmBaseline data/curves.csv > ../target/jvm.csv
taskset -c 3 node --single-threaded evaluate.cjs ../target/jvm.csv ../target/results
```

Die veröffentlichten Dateien enthalten den [JVM-Lauf](results/jvm.csv)
mit CPU-Zeit und Status, die [Prognosen](results/predictions.csv) mit
Sensormittel `x`, Referenzmittel `y` und Modellwahl `chosen`, die
[Kennzahlen je Gerät und insgesamt](results/metrics.csv) sowie die
[Ausfälle](results/failures.json). CPU-Zeiten variieren. Prognosen und
Ausfälle lassen sich direkt vergleichen.

```sh
cmp results/predictions.csv ../target/results/predictions.csv
cmp results/failures.json ../target/results/failures.json
```

Optional nur die JavaScript-Kontrollen ausführen.

```sh
taskset -c 3 node --single-threaded baselines.cjs > ../target/baselines.csv
```

### Firmware und Kosten

Der [C++-Test](../firmware_test.js) mit `g++` prüft die generierten
Selbsttests und beide Zahlenformate an allen 570 Testpunkten.

```sh
taskset -c 3 node --single-threaded ../firmware_test.js --study
```

Die separate Kostenmessung benötigt `cc` und GNU `size`. Sie schreibt die
Messzeilen in die CSV-Datei und die Zusammenfassung auf den Fehlerkanal.

```sh
mkdir -p ../target
taskset -c 3 node --single-threaded costs.cjs > ../target/costs.csv
```

### Externe Daten

Lokal unter `../target` je ein JSON-Array numerischer Paare `[x,y]` in
Quellreihenfolge ohne Überschrift anlegen. Für `nist.json` alle 33 Zeilen
einschließlich Wiederholungen übernehmen. Für `pirani.json` die X- und
Y-Listen positionsweise verbinden. Bei Y Tausenderpunkte entfernen und
Dezimalkommas durch Punkte ersetzen. Die Daten werden weder mitgeliefert
noch abgerufen. Das Skript prüft SHA-256 nach Einlesen und erneuter JSON-Ausgabe.

```sh
taskset -c 4 node --single-threaded check-examples.cjs ../target/nist.json ../target/pirani.json
```
