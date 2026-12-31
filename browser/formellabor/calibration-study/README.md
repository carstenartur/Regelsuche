# Vorab festgelegter Vergleich von Sensorkennlinien

[Ergebnisbericht](results.md) · [Kennzahlen je Fühler](results/metrics.csv) ·
[Einzelprognosen](results/predictions.csv) · [Firmwarekosten](costs.md) ·
[NIST und Pirani](examples.md)

## Frage und Geltungsbereich

Wie gut lässt sich ein noch unbekannter Zustand zwischen zwei bekannten Stufen
aus einer Sensormessung rekonstruieren? Verglichen werden die Mittelwerte von
30 realen Temperaturfühlern aus [einem Klimakammerversuch](data/README.md).
Die Auswahl umfasst je sechs Geräte aus fünf Gruppen. Die Messreihen stammen
von Janne Erik Torvela, University of Oulu, CC BY 4.0. Andere Sensortypen,
Einzelablesungen und Extrapolation sind nicht Teil dieses Hauptvergleichs.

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
Zeile die Anfrage. Ihr Platzhalterwert ist null. Der wahre Zielwert wird
erst zur Auswertung verwendet. [JvmBaseline.java](JvmBaseline.java) ruft
den ausgewählten Java-Prädiktor direkt auf. [evaluate.cjs](evaluate.cjs)
führt die Browser-Verfahren in wechselnder Reihenfolge aus, ergänzt die
JVM-Ergebnisse und berechnet die Kennzahlen. Für die Firmwareprüfung
reicht es das gewählte Modell nach der Zeitmessung direkt an die
[Emulation](../firmware.js) weiter.

## Hauptvergleich lokal reproduzieren

Zuerst das [Offline-Formellabor bauen](../README.md#offline-datei-erzeugen).
Danach mit JDK 25, Node.js 24.24 und einem einzelnen verfügbaren Kern
(hier auf Linux beispielhaft CPU 3) in `browser/formellabor/calibration-study`
ausführen. Die folgenden Befehle schreiben ausschließlich unter `../target`.
Der [Konverter](data/prepare.py) ist nur nötig, um die mitgelieferten
[Mittelwertpaare](data/curves.csv) aus den Originalmessungen neu zu erzeugen.

```sh
javac -Xlint:all -Werror -cp ../target/Regelsuche-Formellabor.jar -d ../target JvmBaseline.java
taskset -c 3 java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx220m \
  -cp ../target:../target/Regelsuche-Formellabor.jar JvmBaseline data/curves.csv > ../target/jvm.csv
taskset -c 3 node --single-threaded evaluate.cjs ../target/jvm.csv ../target/results
```

Der [JVM-Lauf](results/jvm.csv) enthält für jede der 570 Prüfungen
eine Zeile. Die Hauptauswertung erzeugt die [Einzelprognosen](results/predictions.csv),
die [Kennzahlen](results/metrics.csv) sowie eine [Liste der Ausfälle](results/failures.json).
Die veröffentlichten Dateien unter `results/` dienen als Vergleich.
CPU-Zeiten variieren bei einer Wiederholung. Der [Ergebnisbericht](results.md)
nennt den verwendeten Build und erläutert die Auflösung der Uhren.

Für einen direkten Vergleich der Prognosen und Ausfälle ohne Zeitspalten
können nach dem Lauf diese Befehle verwendet werden.

```sh
cmp results/predictions.csv ../target/results/predictions.csv
cmp results/failures.json ../target/results/failures.json
```

## Optionale Prüfungen

Die JavaScript-Vergleichsverfahren lassen sich auch gemeinsam
ohne neue Kalibrierung und JVM ausführen. Für den Hauptvergleich ist
dieser zusätzliche Lauf entbehrlich.

```sh
taskset -c 3 node --single-threaded baselines.cjs > ../target/baselines.csv
```

[firmware_test.js](../firmware_test.js) übersetzt die generierten Selbsttests
und prüft beide Formate an allen 570 Testpunkten. [costs.cjs](costs.cjs)
misst separat die Auswertung bereits angepasster Kennlinien. Dafür werden
unter Linux `g++`, `cc` und GNU `size` benötigt. Die [300 Messzeilen](results/costs.csv)
und der [Bericht zu Zeit und Speicher](costs.md) gehören zu dieser Zusatzmessung.

```sh
taskset -c 3 node --single-threaded ../firmware_test.js --study
taskset -c 3 node --single-threaded costs.cjs > ../target/costs.csv
```

Für die [externen Beispiele](examples.md) müssen die dort beschriebenen
Eingabedateien lokal vorliegen. [check-examples.cjs](check-examples.cjs)
prüft ihre Inhalte vor dem Start.

```sh
taskset -c 4 node --single-threaded check-examples.cjs ../target/nist.json ../target/pirani.json
```
