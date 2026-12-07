# Schwingungsprognosen mit Frequenzvorwissen

Mit fünf Winkelmessungen ist die Frequenz einer einzelnen Aufnahme oft schwer zu bestimmen. Das SDK kann nun eine aus anderen Versuchen geschätzte Kreisfrequenz samt Unsicherheit übernehmen und sie anhand des Anfangsstücks der neuen Aufnahme anpassen. Im Xu-Datensatz liefert das unverändert angewandte Pendelgesetz bei fünf Beobachtungen den kleinsten gepoolten Prognosefehler. Bei zehn und zwanzig Beobachtungen erreichen freie und kombinierte Anpassung nahezu gleiche Werte. Bei den Encoderaufnahmen kann die kombinierte Anpassung einzelne große Fehler des freien Fits verkleinern. Die Wirkung unterscheidet sich zwischen Aufnahmen.

## Versuchsaufbau

Alle drei Verfahren erhalten dieselben Anfangswinkel, schätzen Phase, Amplitude und Nullpunkt und sagen die unmittelbar nächsten fünf oder zwanzig Winkel voraus. Während der Anpassung sind diese Zielwinkel verborgen. Das Modell hat eine konstante Amplitude und eine stationäre Kreisfrequenz. Gedämpfte Bewegungen lassen sich so für begrenzte Zeit annähern.

* **Fest.** Die Frequenz bleibt bei der Schätzung aus anderen Versuchen.
* **Frei.** Die Frequenz minimiert den quadratischen Fehler der sichtbaren Werte im Bereich 0,5 bis 20 rad/s, mit 195 Gitterintervallen und lokaler Verfeinerung.
* **Kombiniert.** Zur gewichteten Fehlerquadratsumme kommt das Quadrat des Abstands zur übernommenen Frequenz in Einheiten ihrer Standardabweichung. Diese Studie verwendet eine Standardabweichung von 20 % der übernommenen Frequenz. Die Winkelskala ist das Maximum aus 0,01 rad und dem auf dem sichtbaren Anfangsstück geschätzten Restfehler des freien Fits. Die beiden Zahlen sind Verfahrenseinstellungen. Bei unzureichenden Freiheitsgraden verwendet das SDK die übernommene Frequenz, sofern sich Phase und Amplitude bestimmen lassen.

Bei Xu et al. bleibt jede der fünf Pendellängen einmal vollständig aus dem Training. Aus allen 36 Aufnahmen der vier anderen Längen werden die einzelnen Kreisfrequenzen mit je 80 Messpunkten geschätzt. Eine Ausgleichsrechnung bestimmt den Faktor vor der inversen Quadratwurzel der Länge. Jede der neun Aufnahmen der ausgelassenen Länge liefert genau einen Testbeginn. Der gemeinsame Loader prüft die Quellbytes aller 45 Dateien. Die Messungen liegen 0,15 Sekunden auseinander.

Bei Scharfe bleibt jede der fünf magnetischen Encoderaufnahmen mit der Dateikennung `pendulum 1_period_test_` einmal vollständig aus dem Training. Die Studie verwendet jeweils jede fünfzehnte Zeile ab der ersten, den Zeitstempel `time_ms` und den Winkel `theta_rad`. Der Median der freien Frequenzschätzungen der vier anderen Aufnahmen liefert den Prior. Jeweils bis einschließlich zwölf Sekunden ab Aufnahmestart fließen in diese Schätzungen ein. Vier der fünf Dateien enthalten vollständige, nicht überlappende Testfenster mit 40 abgetasteten Werten. Sie liefern neun, ein, zwölf und ein Fenster. Die kürzere fünfte Datei ist eine gültige Trainingsquelle für die anderen Aufnahmen. Der Loader prüft die sortierten Dateinamen und Inhalte gegen eine feste SHA-256-Summe. [Xu-Originalrevision](https://github.com/EnzeXu/Damped_Pendulum_Dataset/tree/cbf82673641ecd65e902ad5c38a048387649a2a0) · [Scharfe-Originalrevision](https://github.com/nathanscharfe/pendulum/tree/e84f91a4c7f7ee2ef28c71625a0df3add4989408/hardware/magnetic%20encoder/captures)

## Fehler auf unveränderten Messungen

Die Tabelle enthält den gepoolten Winkel-RMSE in Radiant. Innerhalb einer Zeile trägt jeder vorhergesagte Messpunkt dasselbe Gewicht. Unterschiedliche Fenster derselben Encoderaufnahme teilen Versuchsbedingungen und Trainingsquellen.

| Quelle | Sichtbare Punkte | Vorhergesagte Punkte | Fest | Frei | Kombiniert |
|---|---:|---:|---:|---:|---:|
| Xu | 5 | 5 | 0,06132 | 0,22973 | 0,12309 |
| Xu | 5 | 20 | 0,12267 | 0,36464 | 0,24812 |
| Xu | 10 | 5 | 0,06873 | 0,02453 | 0,02453 |
| Xu | 10 | 20 | 0,14321 | 0,04003 | 0,04001 |
| Xu | 20 | 5 | 0,10831 | 0,02566 | 0,02566 |
| Xu | 20 | 20 | 0,17122 | 0,03956 | 0,03956 |
| Encoder | 5 | 5 | 0,14722 | 0,18962 | 0,13583 |
| Encoder | 5 | 20 | 0,12796 | 0,97274 | 0,12270 |
| Encoder | 10 | 5 | 0,05277 | 0,07667 | 0,05602 |
| Encoder | 10 | 20 | 0,08596 | 0,42866 | 0,05131 |
| Encoder | 20 | 5 | 0,07082 | 0,03918 | 0,02973 |
| Encoder | 20 | 20 | 0,09779 | 0,12529 | 0,03148 |

Beim Encodervergleich mit zwanzig sichtbaren und zwanzig vorhergesagten Punkten erklärt eine einzelne kurze Aufnahme den größten Teil der Verbesserung. Die Datei `20260420_130906` liefert ein Fenster. Dort fällt der RMSE von 0,58556 rad beim freien Fit auf 0,06586 rad beim kombinierten Fit. In den drei übrigen Aufnahmen ist der freie Fit jeweils geringfügig genauer. Ihre Werte für frei und kombiniert sind 0,00861 und 0,00862 rad (neun Fenster), 0,00837 und 0,00862 rad (zwölf Fenster) sowie 0,12898 und 0,13000 rad (ein Fenster). Die vier Aufnahmen reichen für eine belastbare Schätzung der Häufigkeit solcher Ausreißer nicht aus.

## Empfindlichkeit gegenüber gestörten Anfangswinkeln

Der zweite Durchgang addiert unabhängige normalverteilte Störungen mit Standardabweichung 0,03 rad zu den sichtbaren Winkeln. Innerhalb jedes Fensters erhalten die drei Verfahren dieselbe Störung. Die Zielwerte und das Frequenzvorwissen bleiben wie im ersten Durchgang. Pro Fenster gibt es eine wiederholbare Zufallsziehung. Bei fünf sichtbaren Xu-Punkten und zwanzig Prognosepunkten steigt der Fehler des freien Fits auf 3,14284 rad. Vorwissen begrenzt diesen Fehler, wobei die fest übernommene Frequenz den kleinsten Wert erreicht.

| Quelle | Sichtbare Punkte | Vorhergesagte Punkte | Fest | Frei | Kombiniert |
|---|---:|---:|---:|---:|---:|
| Xu | 5 | 5 | 0,08177 | 0,69391 | 0,24693 |
| Xu | 5 | 20 | 0,13111 | 3,14284 | 0,43822 |
| Xu | 10 | 5 | 0,07312 | 0,04632 | 0,04574 |
| Xu | 10 | 20 | 0,14600 | 0,07263 | 0,07184 |
| Xu | 20 | 5 | 0,10982 | 0,03397 | 0,03396 |
| Xu | 20 | 20 | 0,17148 | 0,05109 | 0,05107 |
| Encoder | 5 | 5 | 0,15701 | 0,32020 | 0,15607 |
| Encoder | 5 | 20 | 0,13392 | 1,97005 | 0,13916 |
| Encoder | 10 | 5 | 0,05343 | 0,08498 | 0,06089 |
| Encoder | 10 | 20 | 0,08843 | 0,42499 | 0,07104 |
| Encoder | 20 | 5 | 0,07156 | 0,03766 | 0,03553 |
| Encoder | 20 | 20 | 0,09938 | 0,11079 | 0,04072 |

## Reproduktion

Die beiden Originalrevisionen auschecken. `xu` und `encoder` bezeichnen die absoluten Verzeichnisse mit den CSV-Dateien. Der folgende Aufruf aus dem Regelsuche-Repository benötigt Java 25 und Maven.

```sh
xu=/pfad/zu/Damped_Pendulum_Dataset/cleaned_data
encoder="/pfad/zu/pendulum/hardware/magnetic encoder/captures"
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ConditionedWaveformTest,ScientificFrequencyPriorStudyTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -DconditionPendulumDirectory="$xu" -DencoderPendulumDirectory="$encoder" \
  -DfrequencyPriorStudyOutput="$PWD/target/pendulum-frequency-prior"
cmp docs/research/pendulum-frequency-prior/forecasts.tsv target/pendulum-frequency-prior/forecasts.tsv
```

Der Rohbericht enthält 2.448 Zeilen für 68 Fenster, drei Präfixlängen, zwei Horizonte, zwei Störstärken und drei Verfahren. Der gepoolte RMSE je Tabellenzelle ist die Wurzel des Mittelwerts der quadrierten Fenster-RMSE, da innerhalb jeder Zelle alle Horizonte gleich lang sind. Eine unabhängige lineare Anpassung über NumPy-SVD reproduzierte mit den Originalwinkeln und den veröffentlichten Frequenzen alle 2.448 Einzelwerte bis auf 5,31 · 10⁻¹¹ rad. Die Studie vergleicht Frequenzübernahme und -anpassung bei vorgegebener Schwingungsfamilie. [Rohbericht](forecasts.tsv)
