# Vorab festgelegter Vergleich von Sensorkennlinien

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

[baselines.cjs](baselines.cjs) verwendet den erzeugten JavaScript-Kern des
eigenen Builds. Beim Schnellvergleich ergänzt eine mit Testmaske markierte
Zeile die Anfrage. Ihr Platzhalterwert ist null. Der wahre Zielwert wird
erst zur Auswertung verwendet. [JvmBaseline.java](JvmBaseline.java) ruft
den ausgewählten Java-Prädiktor direkt auf.

## Kontrollen lokal reproduzieren

Zuerst das [Offline-Formellabor bauen](../README.md#offline-datei-erzeugen).
Danach mit JDK 25, Node.js 24.24 und einem einzelnen verfügbaren Kern
(hier auf Linux beispielhaft CPU 3) in diesem Verzeichnis starten.

```sh
taskset -c 3 node --single-threaded baselines.cjs > ../target/baselines.csv
javac -Xlint:all -Werror -cp ../target/Regelsuche-Formellabor.jar -d ../target JvmBaseline.java
taskset -c 3 java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx220m \
  -cp ../target:../target/Regelsuche-Formellabor.jar JvmBaseline data/curves.csv > ../target/jvm.csv
```

Der [Konverter](data/prepare.py) ist nur nötig, um die mitgelieferten
Mittelwerte anhand der Originalmessungen erneut zu erzeugen.
