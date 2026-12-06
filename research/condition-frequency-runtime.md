# Frequenzgesetze aus mehreren Versuchen und Auswertung im Datenstrom

Regelsuche kann eine Schwingung für neue Versuchsbedingungen vorhersagen, wenn sich aus den einzelnen Messreihen eine gemeinsame Abhängigkeit ableiten lässt. Für Versuche mit unterschiedlicher Startphase oder Amplitude lässt sich auch allein die Kreisfrequenz schätzen. Der [SDK-Aufruf](../java-discovery-sdk.md#ein-frequenzgesetz-über-mehrere-versuchsbedingungen-suchen) liefert ein ausführbares Modell. Die [Desktopansicht](../getting-started.md#messdatenmonitor) vergleicht dessen Vorhersagen mit neu eintreffenden Messwerten.

## Vorhersage bei unbekannten Einstellungen

In jeder simulierten Versuchsserie sind zwei Stellgrößen konstant. Der Sucher erhält Messzeilen mit den Spalten `[a, t, b]`, dem Signal und einer Serien-ID. Formelnamen oder Frequenzwerte gehören nicht zur Eingabe. Pro Trainingsziehung gibt es 14 Einstellungen mit je 72 leicht unregelmäßig verteilten Zeitpunkten zwischen 0 und 12. Das additive gaußsche Rauschen hat Standardabweichung 0,01 bei einer Signalamplitude von 0,91.

Nach der regulären automatischen Auswahl werden auf sechs weiteren, vollständig ausgelassenen Einstellungen rauschfreie Referenzwerte geprüft. Von den 160 neuen Zeitpunkten je Einstellung liegen 40 nach dem Trainingsintervall. Die Tabelle zeigt den Median des Vorhersage-RMSE für diese späteren Zeitpunkte über die Seeds 281, 971 und 1237. Die Auswahl erfolgte in allen Läufen vor der Auswertung der externen Vorhersagen.

| Erzeugende Frequenzabhängigkeit | Bisheriges Standardprofil | Mit Bedingungsfrequenzen |
|---|---:|---:|
| Differenz zweier Stellgrößen | 0,64619 | 0,00364 |
| Differenz mit wechselndem Vorzeichen | 0,63778 | 0,00174 |
| Gewichtete Summe mit unbekanntem Grundwert | 0,63725 | 0,00159 |
| Skaliertes Produkt | 0,64890 | 0,00271 |

Der Vergleich schaltet nur die Option `withConditionFrequencyLaws()` zu. Die synthetischen Gesetze prüfen gezielt Modellfamilien aus dem Suchraum. Das Produkt und die gewichtete Summe verwenden dieselbe Implementierung wie die Differenz. Eine eigene Regression vertauscht die Reihenfolge der Stellgrößen relativ zueinander und testet eine bisher unbekannte Einstellung mit Frequenz null. [Alle Einzelergebnisse einschließlich Maximalfehler und Rechenplan](condition-frequency-runtime/synthetic.tsv)

Die gruppierte Suche setzt eine Zeitkoordinate und ein bis drei während desselben Versuchs konstante Stellgrößen voraus. Sie sucht einen dominanten stationären Ton pro Lauf und schätzt seine Frequenz auf der Zeitachse in Originaleinheiten. Wiederholungen derselben Einstellung gehen mit ihrer medianen Frequenz ein. Mindestens sechs auflösbare Einstellungen werden für die Anpassung benötigt, für die eigenständige Validierung kommen weitere hinzu. Auf langen Einzelreihen nutzt der Frequenzaufruf bis zu 512 über die beobachtete Zeit verteilte Werte. Für jede Frequenzbasis konkurrieren Kandidaten aus den Messspalten, darunter affine Gesetze, Produkte und eine inverse Quadratwurzel bei positiven Kontrollen. Der gemeinsame Fit der Sinus- und Kosinusanteile kann eine übergreifende Wellenform liefern.

Bei den beiden Transform-Varianten der Physikaufgabe `III.9.52` enthält die fixierte Trainingsfassung je 80.000 Zeilen und ebenso viele verschiedene Paare aus den beiden Frequenzparametern. Hier fehlen Zeitverläufe bei wiederholter identischer Einstellung. Die Ergebnisse oben beziehen sich auf neue Messreihen mit kontrollierten Parametern. [Datensatz und ursprünglicher Benchmark](coupled-equation-discovery.md)

## Messungen an fünf ausgelassenen Pendellängen

Die 45 Aufnahmen von Xu et al. umfassen fünf Längen, drei Dämpfungsbedingungen und je drei Wiederholungen. Jeder der fünf Läufe lässt eine ganze Pendellänge aus, einschließlich aller neun Aufnahmen dieser Länge. Während der Anpassung stehen nur Zeit, Länge in Metern, die zwei Indikatorvariablen für die Dämpfung sowie gemessene Winkel der **anderen vier Längen** zur Verfügung. Aus jedem Lauf werden die ersten zwölf Sekunden mit 0,15 Sekunden Abstand abgetastet. Die Zielgröße der unabhängigen Frequenzprüfung ist jeweils `2π` geteilt durch die mediane volle Periodendauer zwischen den markierten positiven Maxima derselben zwölf Sekunden. Diese Markierungen dienen ausschließlich der Auswertung und den beiden Vergleichsrechnungen. Alle 45 Quelldateien werden vor dem Vergleich durch einen gemeinsamen SHA-256-Wert geprüft. [Versuchsdaten und Längenangaben](https://github.com/EnzeXu/Damped_Pendulum_Dataset/tree/cbf82673641ecd65e902ad5c38a048387649a2a0)

| Prognose für die ausgelassene Länge | RMSE über 45 Aufnahmen, rad/s |
|---|---:|
| Mittlere gemessene Frequenz der übrigen Längen | 0,985 |
| Automatisch ausgewähltes Frequenzgesetz aus den Winkelreihen | 0,228 |
| Vorgegebene Pendelform `c/√L`, ein Faktor an den Referenzfrequenzen der übrigen Längen angepasst | 0,095 |

Das automatisch gewählte Gesetz kam bei allen 45 Aufnahmen näher an die aus den Maxima geschätzte Frequenz als der konstante Mittelwert. Bei den zwei kürzeren ausgelassenen Längen wählte das SDK eine inverse Wurzel mit zusätzlichem konstantem Term, bei den anderen drei eine lineare Funktion der Länge. Das kalibrierte physikalische Modell erreichte den kleinsten Gesamtfehler. Es setzt die bekannte Abhängigkeit von der Länge voraus und verwendet die annotierten Perioden bereits für seine Kalibrierung. [Frequenzen, ausgewählte Formeln und beide Vergleiche je Aufnahme](condition-frequency-runtime/pendulum-frequency.tsv)

Für den **absoluten Winkelverlauf** an einer neuen Länge wählte die automatische Suche in allen fünf Durchgängen den Mittelwert. Die Stellgrößen geben die individuellen Anfangswinkel und Bewegungsrichtungen der Wiederholungen nicht vor. Die kleinen Unterschiede zwischen den beiden Mittelwert-Vorhersagen stammen aus der gruppierten Aufteilung bei wiederholten Einstellungen. [Alle fünf Vergleiche der Winkelprognosen](condition-frequency-runtime/pendulum-length.tsv)

## Vom gefundenen Modell zum Rechenplan

Das SDK verwendet die mit der Modellfunktion aufgebaute Ausdrucksstruktur. Die gemeinsame typisierte Plansuche vergleicht darin mehrfach auftretende Teilausdrücke, Faltung konstanter Operationen und ausgewählte Gleitkommaidentitäten. Sie hält die Operandenreihenfolge ein. Beispielsweise bleibt `0*x` erhalten, weil ein unendliches `x` dabei NaN liefern kann. Tests prüfen auch die beiden Vorzeichen der Null. Die Suche kann eine vorhandene direkte Implementierung wählen, wenn deren bekannte Operationszahl den günstigeren Kandidaten bereits erreicht. Für Modelle ohne ausführbar gebundene Struktur bleibt ihre originale Auswertungsfunktion verfügbar. Die Kosten bezeichnen skalare Operationen einschließlich mathematischer Funktionsaufrufe. Die geeignete Darstellung hängt vom Modell und vom Java-Laufzeitsystem ab.

Bei der entdeckten Form für zwei gekoppelte Frequenzparameter fällt die wiederholte Berechnung des Phasenarguments weg. Das Differenzmodell benötigt in der SDK-Regression statt 16 noch 11 Operationen pro Punkt, das Produktmodell statt 14 noch 10. Die vorbereiteten und ursprünglichen Werte stimmen in den externen Messungen nach `Double.doubleToLongBits` überein. Für drei reine Töne erreicht die vorhandene direkte Java-Schleife bereits 28 Operationen. [Regressionen der Plansuche](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/PreparedEquationTest.java)

## Die drei Kurven auf einer echten Messreihe

![Drei untereinander angeordnete Kurven einer zurückgehaltenen Pendelmessung mit Messwert, Modellvorhersage und separat skaliertem Winkelfehler](condition-frequency-runtime/pendulum-monitor.png)

Für diese Abbildung wurde ein einzelnes Pendel bei bekannter Vorgeschichte betrachtet. Der verpackte Monitor trainiert auf den ersten 4.000 Punkten von `len3_cond1_1.csv` und verarbeitet die nächsten 2.000 wie einen neuen Datenstrom. Gezeigt sind die letzten 600 Punkte. Die horizontale Achse zählt ab dem ersten Punkt **nach** der Kalibrierung. Messung und Vorhersage verwenden dieselbe Winkelskala, das vorzeichenbehaftete Residuum darunter eine eigene Skala. Eine laufende Desktopansicht bleibt bis zum Schließen des Fensters offen. Ein PNG enthält das Fenster bei Ende der Eingabe.

## Reproduktion mit Java 25

Im Repository-Stamm bezeichnet `daten` den Ordner `cleaned_data` der oben verlinkten Datenrevision. Die Maven-Ausgabe enthält die numerischen Tabellen für die Simulation und die gemessenen Reihen. Der Monitor ist Bestandteil des im selben Lauf erzeugten Distributionsarchivs.

```sh
daten=/pfad/zum/Damped_Pendulum_Dataset/cleaned_data
mvn -pl app -am package \
  '-Dtest=ConditionFrequencyDiscoveryTest,ScientificConditionTransferStudyTest,PreparedEquationTest,ScientificMonitorCommandTest' \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -DconditionTransferOutput="$PWD/target/condition-transfer" \
  -DconditionPendulumDirectory="$daten"

awk -F, 'NR>1 && NR<=4001 {print $1 "," $2}' "$daten/len3_cond1_1.csv" > target/condition-transfer/train.csv
awk -F, 'NR>4001 {print $1 "," $2}' "$daten/len3_cond1_1.csv" > target/condition-transfer/stream.csv
tar -xf app/target/regelsuche-*.tar -C target/condition-transfer
target/condition-transfer/regelsuche-*/bin/regelsuche domains monitor \
  target/condition-transfer/train.csv --window 600 --png target/condition-transfer/pendulum-monitor.png \
  < target/condition-transfer/stream.csv
```
