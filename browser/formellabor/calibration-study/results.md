# Kalibrierung von 30 Temperaturfühlern im Vergleich

**Der bisherige Schnellvergleich erzielt den kleinsten Gesamtfehler.**
Sein RMSE beträgt 0,01258 °C. Die neue automatische Kalibrierung erreicht
0,01401 °C, rund 11,4 % mehr. Im direkten Vergleich hat die Kalibrierung bei
6 von 30 Fühlern den kleineren RMSE, bei 24 den größeren. Wer für diese
Aufgabe vor allem den RMSE minimieren will, hat damit keinen Grund, vom
Schnellvergleich zur Kalibrierung zu wechseln.

Die [Messreihen von Janne Erik Torvela, University of Oulu, CC BY 4.0](data/README.md)
stammen von 30 einzelnen DS18B20 aus einem Klimakammerversuch. Je Fühler
wurden 19 innere Temperaturstufen einzeln verdeckt. Für jede Vorhersage
standen 16 Stufen für die Anpassung und vier für die Modellauswahl zur
Verfügung. Bewertet wurde die Abweichung vom gleichzeitig gemessenen
Referenzmittel. Jede Stufe umfasst 400 Messpaare. Das [Versuchsprotokoll](README.md)
beschreibt die Aufteilung und das gemeinsame Rechenbudget.

## Vorhersagefehler

Der RMSE ist die Wurzel aus dem Mittel der quadrierten Fehler, der MAE
der mittlere absolute Fehler. Die Spalte „Max.“ zeigt den größten absoluten
Fehler. Alle drei Größen sind in °C angegeben. Überschreitungen zählen ab
einem absoluten Fehler **größer** als 0,05 °C. Die Grenze wurde für den
Vergleich gewählt.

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

Für Rang 1 zählt der kleinste ungerundete RMSE über die 19 Prüfungen
eines Fühlers. Bei Gleichstand zählt jedes führende Verfahren einmal.
Daher ergeben sich 33 erste Plätze für 30 Fühler. Bei `g1.ID0` und
`g3.ID1` teilen sich lineare Tabelle und Kalibrierung den ersten Platz,
bei `g1.ID5` Parabel und Schnellvergleich. Die Kalibrierung führt allein
bei `g2.ID2`. Die lineare Tabelle gewinnt am häufigsten. Wie groß der
Abstand zum jeweils nächsten Verfahren ist, geht in diese Zählung nicht ein.

Der kleinste MAE entfällt auf die Parabel. Die freie Browser-Suche hat
den kleinsten Maximalfehler und hält wie der Schnellvergleich die gewählte
Toleranz durchgehend ein. Die logarithmische Interpolation hängt vom
Nullpunkt der Temperaturskala ab und fällt bei nichtpositiven Nachbarwerten
auf lineare Interpolation zurück. Sie eignet sich hier schlecht.

## Was die Kalibrierung ausgewählt hat

Die [Kalibrierung](../calibration.js) vergleicht die Kandidaten auf den
vier Auswahlstufen. Sie berücksichtigt zuerst die Zahl der
Toleranzüberschreitungen und danach die Größe der Fehler. Bei rein
absoluter Toleranz entfallen die zusätzlich relativ gewichteten Polynome.
Es gab keine Vorgabe zur Richtung und keine physikalischen Ausgabegrenzen.

| Gewähltes Modell in `chosen` | Anzahl | Anteil |
| --- | ---: | ---: |
| Lineare Tabelle (`linear`) | 366 | 64,2 % |
| Adaptive lineare Tabelle (`adaptive`) | 144 | 25,3 % |
| Parabel (`quadratic`) | 60 | 10,5 % |

Die drei Überschreitungen liegen bei `g2.ID0` auf der nominalen Stufe +20 °C
sowie bei `g4.ID2` und `g4.ID3` auf −30 °C. In allen drei Fällen unterschätzt die Kalibrierung die
Referenz. Die vier Auswahlstufen reichen also nicht aus, um die Einhaltung
der Toleranz an allen verborgenen Stufen sicherzustellen.

## Zwei Zahlenformate für die Firmware

Für jeden der 570 Testpunkte erhält die [Firmware-Emulation](../firmware.md)
das im selben Durchgang ausgewählte Modell ohne erneute Anpassung.
RMSE, MAE und Maximalfehler beziehen sich weiter auf die gemessene Referenz.
Die beiden rechten Spalten messen dagegen die Abweichung des emulierten
Ergebnisses von der ungerundeten Modellprognose. Ein Mikrokelvin (µK)
entspricht einer Temperaturdifferenz von 0,000001 °C.

| Format | RMSE in °C | MAE in °C | Max. in °C | Über 0,05 °C | Mittlere absolute Abweichung in µK | Max. Abweichung in µK |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Float32 (`float`) | 0,014009014 | 0,010201024 | 0,053751265 | 3/570 | 0,576 | 5,317 |
| Int32-Festkomma (`fixed`) | 0,014008999 | 0,010201018 | 0,053751622 | 3/570 | 0,050 | 0,196 |

Beide Formate liefern an allen 570 Punkten einen Wert. In keinem Fall
ändert sich die Entscheidung über die Toleranz. Die vielen Nachkommastellen
machen den Einfluss der Darstellung sichtbar. Sie beschreiben keine
entsprechende Messgenauigkeit. Die [separate Kostenmessung](costs.md)
verwendet ein Raster und zusätzliche Prüfstellen an je einem Fit pro Gerät.
Dort können andere maximale Abweichungen auftreten. Für Zeit und Speicher
auf einem konkreten Mikrocontroller sind Messungen auf diesem Ziel nötig.

## Rechner und Budget

Der Lauf erfolgte unter Debian 13, Linux x86-64, auf einem virtuellen
AMD EPYC 9V45 mit einem CPU-Kern je Prozess. Verwendet wurden Node.js
24.24.0 mit `--single-threaded` und OpenJDK 25.0.5.1 (Amazon Corretto)
mit Serial GC, einem aktiven Prozessor und 220 MiB maximalem Heap.
Die direkte JVM-Suche verwendete das ursprüngliche
`Regelsuche-Formellabor.jar` mit der SHA-256-Prüfsumme
`b1b2e226e60ba43a72ef61665d7e9df921d872e9d4149fd8bff7b09e7c2fd97d`.
Der TeaVM-Kern stammt aus der zugehörigen Offline-HTML-Datei. Der
[damalige Quellstand](https://github.com/carstenartur/Regelsuche/tree/be3bf0670790a71f6ebc960421263cf7ae7f9403/browser/formellabor)
dokumentiert die Vergleichsverfahren. Ein Neubau kann schon wegen der
Zeitstempel im JAR eine andere Prüfsumme ergeben.

Pro Verfahren und Teststufe galten 1.500 ms CPU-Zeit für Anpassung, Auswahl
und Vorhersage zusammen. Alle **5.130 Prognosen** lagen innerhalb des Budgets.
Der höchste Messwert betrug 48,970 ms beim Schnellvergleich und 12,023 ms
bei der Kalibrierung. Die tatsächliche Nutzung des gemeinsamen Limits
unterschied sich also deutlich.

Node misst den ausführenden Thread mit `process.threadCpuUsage()`, die JVM
mit `ThreadMXBean.getCurrentThreadCpuTime()`. Die Spalten `medianCpuUs`
und `maxCpuUs` verwenden Mikrosekunden. In Node waren häufig Schritte
um 4 ms zu beobachten. Ein Median von 0 µs bei der Kalibrierung bedeutet,
dass die Uhr viele kurze Aufrufe nicht auflösen konnte. Aus diesen Zeiten
lässt sich kein belastbarer Beschleunigungsfaktor ableiten.

## Daten und Grenzen

- [570 Einzelprognosen](results/predictions.csv) mit Sensor, nominaler Stufe,
  Sensormittel `x`, Referenzmittel `y`, Verfahrensspalten, Wahl und Firmwarewerten.
- [Kennzahlen je Fühler und insgesamt](results/metrics.csv) mit 30 Geräten
  und der Zusammenfassung `all` für jedes der neun Verfahren.
- [JVM-Einzellauf](results/jvm.csv) mit Vorhersage, CPU-Zeit und Status.
  Die [Ausfallliste](results/failures.json) ist leer.
- [300 Kostenmessungen](results/costs.csv) und [zwei externe Beispiele](examples.md)
  ergänzen den Hauptversuch in getrennten Auswertungen.

Alle Fühler teilen sich Typ, Klimakammer und Referenz. Die Prüfungen
eines Geräts verwenden überlappende Anpassungsdaten. Die 570 Fehler
sind deshalb keine 570 unabhängigen Geräteversuche. Die Ergebnisse
gelten für die Interpolation stationärer Mittelwerte. Für einzelne
Messungen, schnelle Temperaturwechsel, Alterung oder andere Sensortypen
sind eigene Prüfungen erforderlich.
