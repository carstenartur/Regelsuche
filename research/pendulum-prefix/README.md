# Winkelfortsetzung aus einem kurzen Anfangsstück

Beim primären Versuch mit 1,5 Sekunden Anfangsdaten erreicht eine Sinusanpassung an die einzelne Aufnahme **0,1304 rad** gepoolten Vorhersage-RMSE. Das vorher aus anderen Pendellängen gelernte Frequenzgesetz erreicht mit individuell geschätzter Amplitude, Phase und Nullpunkt **0,4720 rad**. Sein Frequenzfehler summiert sich bis zum Ende des längeren Vorhersageintervalls zu einer Phasenverschiebung. Der Mittelwert des Anfangsstücks erreicht 0,3924 rad. Die feste Frequenz verbessert sich gegenüber diesem Mittelwert in 24 von 45 Aufnahmen, mit größeren Fehlern in einigen der übrigen Aufnahmen.

## Vergleich auf identischen Beobachtungen

Jede der fünf Pendellängen ist einmal vollständig aus dem Training ausgelassen. Das SDK erhält Winkel, Zeit, Länge und Dämpfungseinstellung der anderen 36 Aufnahmen. Der eigentliche Winkelfit einer neuen Aufnahme sieht nur deren erste fünf, zehn oder zwanzig Beobachtungen. Die Messpunkte liegen jeweils 0,15 Sekunden auseinander. Alle Verfahren sagen anschließend exakt dieselben 60 Punkte von 3,00 bis 11,85 Sekunden voraus. Die 45 Aufnahmen stammen aus dem bereits untersuchten Bestand von Xu et al. Der Aufgabenaufbau, die Hauptauswertung und die Suchgrenzen waren vor der neuen Auswertung festgelegt. Der Ort des ersten Zeitstempels bildet den gemeinsamen Phasenbezug. [Versuchsplan](protocol.md) · [Originaldaten](https://github.com/EnzeXu/Damped_Pendulum_Dataset/tree/cbf82673641ecd65e902ad5c38a048387649a2a0)

| Verfahren | 0,75 s | 1,50 s | 3,00 s |
|---|---:|---:|---:|
| Mittelwert des Präfixes | 0,4526 | 0,3924 | 0,3895 |
| Aus anderen Längen gelerntes Frequenzgesetz | 0,4983 | 0,4720 | 0,4292 |
| Vorgegebenes Pendelgesetz mit Standardfallbeschleunigung | 0,5069 | 0,4926 | 0,4503 |
| Pendelgesetz mit einem Faktor aus den anderen Längen | 0,3313 | 0,3170 | 0,2872 |
| Kreisfrequenz aus der einzelnen Aufnahme | 0,5756 | 0,1304 | 0,0944 |

Die Tabelle enthält gepoolte Winkel-RMSE in Radiant. Alle vier Schwingungsmodelle verwenden dieselbe lineare Anpassung der beiden Quadraturen und des Nullpunkts. Für die kalibrierte klassische Formel wurde ein Multiplikator vor der inversen Quadratwurzel der Länge allein aus den Winkelreihen der anderen vier Längen geschätzt. Kein Vergleichszweig nutzt annotierte Maxima oder Winkelgeschwindigkeiten. Für keines der 540 Schwingungsmodelle war ein Rückfall auf den Präfixmittelwert nötig. [Alle 675 Vergleiche](forecasts.tsv)

Bei nur 0,75 Sekunden Anfangsdaten ist das trainierte klassische Pendelgesetz im Mittel am zuverlässigsten. Im Hauptversuch hat die einzeln angepasste Kreisfrequenz bei 42 von 45 Aufnahmen den kleineren Fehler als das frei entdeckte Längengesetz. Beide Verfahren verwenden bei dieser Anpassung zehn Winkelmessungen pro Aufnahme. Die Klassenfolge nach ausgelassener Länge verdeutlicht den Unterschied.

| Länge | Frequenzgesetz aus anderen Längen | Kalibriertes Pendelgesetz | Einzelfit |
|---|---:|---:|---:|
| 0,236 m | 0,5655 | 0,6370 | 0,1925 |
| 0,330 m | 0,1210 | 0,1255 | 0,0820 |
| 0,426 m | 0,5181 | 0,1451 | 0,1351 |
| 0,518 m | 0,2478 | 0,1329 | 0,0755 |
| 0,607 m | 0,6705 | 0,2053 | 0,1315 |

Alle Methoden setzen in diesem Versuch eine konstante Amplitude und eine stationäre Frequenz voraus. Die zugrunde liegenden Laborreihen sind gedämpft. Die Ergebnisse gelten für diesen Bestand, die untersuchten Präfixlängen und den festgelegten kurzen Vorhersagehorizont. Eine unabhängige lineare SVD-Anpassung (NumPy) aus den Originalwinkeln und den gespeicherten, gerundeten Frequenzen reproduzierte jeden der 675 RMSE mit einer maximalen absoluten Abweichung von 2,0 · 10⁻¹¹ rad.

## Reproduktion

Für Java 25 und Maven bezeichnet `daten` den Ordner `cleaned_data` der verlinkten Originalrevision. Der Test kontrolliert die 45 Dateinamen und vollständigen Quellbytes mit der bereits versionierten SHA-256-Summe.

```sh
daten=/pfad/zum/Damped_Pendulum_Dataset/cleaned_data
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ConditionedWaveformTest,ScientificPendulumPrefixTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -DconditionPendulumDirectory="$daten" -DpendulumPrefixOutput="$PWD/target/pendulum-prefix"
diff docs/research/pendulum-prefix/forecasts.tsv target/pendulum-prefix/forecasts.tsv
```
