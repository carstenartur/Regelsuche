# Gedämpfte Schwingungen und Frequenzänderungen aus Messreihen

Die neue Option `withDynamicSignalDiagnostics()` im Java-Discovery-SDK verbessert bei allen 45 untersuchten Pendelaufnahmen die reguläre Vorhersage der letzten 20 Sekunden. Sie erweitert die [frühere stationäre Frequenzsuche](scientific-signal-diagnostics.md) um eine abklingende Amplitude, eine veränderliche Frequenz und eine von den Messzeitpunkten abhängige Frequenzobergrenze. [SDK-Aufruf](../java-discovery-sdk.md#gedämpfte-schwingungen-und-veränderliche-frequenzen)

## Schwingungen schrittweise erweitern

Für eine Koordinate $t$ bezeichnet $u=t-t_m$ den Abstand von der Mitte des Anpassungsbereichs. Regelsuche prüft über einem quadratischen Hintergrund $B(u)$ die Form

$$
B(u)+e^{-ku}\big[A\sin(\omega_m u+\tfrac12\alpha u^2)+C\cos(\omega_m u+\tfrac12\alpha u^2)\big].
$$

1. Eine stationäre Schwingung hat $k=0$ und $\alpha=0$. Eine unbekannte Phase ist durch die beiden frei geschätzten Koeffizienten $A,C$ abgedeckt.
2. Der Kern prüft ein positives $k$ als Abklingrate und ein vorzeichenbehaftetes $\alpha$ als Änderung der Kreisfrequenz. Frequenzschätzungen in zwei Zeitfenstern liefern einen zusätzlichen Startwert für $\alpha$. Die Anpassung verwendet die tatsächlichen Koordinaten jedes Messwerts.
3. Verbessert mindestens eine der beiden Erweiterungen den Anpassungsfehler ausreichend, darf die Suche $k$ und $\alpha$ gemeinsam schätzen. Ihre Fehlerquadratsumme muss gegenüber der besten einfacheren Anpassung, einschließlich der stationären Zweifrequenzsuche, nochmals sinken. Der Faktor für diesen zusätzlichen Gewinn beträgt $\exp(-2\log(n)/n)$ für $n$ Anpassungspunkte.

Für jeden Versuch mit neuen nichtlinearen Parametern werden die linearen Hintergrund- und Amplitudenkoeffizienten gemeinsam neu bestimmt. Dafür verwendet der Kern die vorhandene zentrierte QR-Zerlegung. Anschließend bewerten beide SDK-Auswahlverfahren die Formeln auf internen und randnahen Validierungspunkten. Bei mehreren Eingangsgrößen arbeitet die Spektralsuche derzeit entlang einzelner Koordinaten. Die beobachtete Frequenz muss innerhalb des Anpassungsintervalls positiv bleiben. [Suchkern](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicHarmonicSearch.java) · [Variable Projection bei separierbaren Ausgleichsproblemen](https://doi.org/10.1088/0266-5611/19/2/201)

## Ein Torsionspendel zeigt die Auswirkung der Abtastung

Die 300 Winkelmessungen von Amin El-Sayed stammen von einem frei ausschwingenden Pohl-Drehpendel. Je ein Drittel, die Hälfte und zwei Drittel der chronologisch geordneten Reihe dienten als Eingabe. Jede Auswahl musste den gesamten verbleibenden Verlauf vorhersagen. Der Fehler ist die Wurzel des mittleren quadratischen Winkelfehlers (RMSE) in Radiant. Die Referenz ist die vorherige Suche mit drei parallelen Termmengen, äußeren Funktionen und stationärer Signalanalyse. [Laboraufbau, Messgerät und Datenaufbereitung](https://amin-el-sayed.github.io/ScientificFitting.jl/gallery/resonance_decay.html)

| Frühere Messpunkte | Spätere Prüfpunkte | Bisheriger RMSE | Dynamik mit alter Frequenzgrenze | Dynamik mit messdichteabhängiger Grenze |
|---:|---:|---:|---:|---:|
| 100 | 200 | 0,13888 | 0,06200 | 0,06200 |
| 150 | 150 | 0,13311 | 0,01239 | 0,01239 |
| 200 | 100 | 1,05385 | 1,05385 | **0,00619** |

Die Tabelle zeigt die reguläre Auswahl. Beim längsten Präfix sank auch der größte absolute Winkelfehler von 1,5651 auf 0,01505 rad. Der schlechte erste Durchlauf auf diesem Präfix veranlasste die Erweiterung der Frequenzsuche. In den intern verwendeten 150 Anpassungspunkten liegen rund 17,95 Perioden über 34,60 Sekunden. Die frühere Obergrenze betrug 16. Die zusätzliche Suche schätzte die Trägerfrequenz hier aus den Anpassungswerten auf 3,2593 rad/s. Die kürzeren Präfixe enthalten 9,02 und 13,48 Perioden in ihren Anpassungsfenstern. [Erster Versuch](scientific-equation-discovery/dynamics/pohl-first-pass.tsv) · [Endergebnisse beider Auswahlverfahren](scientific-equation-discovery/dynamics/pohl.tsv)

Der zusätzliche Frequenzbereich wird nur geprüft, wenn mindestens 65 verschiedene Zeitpunkte vorliegen und die um den geschätzten Trend bereinigten Werte mindestens 16 Vorzeichenwechsel aufweisen. Eine Lücke von mehr als einem Achtel der Spanne schließt ihn aus. Die obere Zyklenzahl hängt von der Anzahl verschiedener Zeiten und vom oberen Quartil der Zeitabstände ab. Sie liegt bei höchstens 64. Dies ist eine rechnerisch begrenzte Abschätzung der Auflösung. Bei regelmäßiger Abtastung bleiben Frequenzen, deren Unterschied ein Vielfaches der Abtastfrequenz ist, anhand dieser Punkte ununterscheidbar. Unabhängige Kontrollen mit 18, 25 und 32 Perioden sowie Gegenproben mit Rauschen, Lücken und wiederholten Zeitstempeln prüfen das Verhalten. [Frequenzsuche](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/HighFrequencySearch.java) · [Kontrollfälle](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/HighFrequencySearchTest.java)

## Unabhängiger Vergleich auf 45 gemessenen Pendelverläufen

Xu, Tran, Zhao, Wang, Huai und Shao veröffentlichten Messungen mit fünf Pendellängen, drei Dämpfungsbedingungen und drei Wiederholungen je Kombination. Nach Festlegung der Frequenzregel wurden alle 45 bereitgestellten bereinigten Aufnahmen verwendet. Pro Aufnahme erhielt das SDK ausschließlich Zeit und Winkel der ersten 4.000 Punkte. Es hat das gewöhnliche interne Stichprobenlimit von 1.024 Beobachtungen und erzeugt und validiert seine Modelle innerhalb dieses Präfixes. Die Auswertung umfasst **alle 2.000 folgenden Winkel je Aufnahme**, insgesamt 90.000 Messwerte. Länge, Widerstandsbedingung, Winkelgeschwindigkeit und mitgelieferte Markierungen von Extrema standen der Suche nicht als Eingangsmerkmale zur Verfügung. [Datensatz und Versuchsaufbau](https://github.com/EnzeXu/Damped_Pendulum_Dataset/tree/cbf82673641ecd65e902ad5c38a048387649a2a0) · [Xu et al., TMLR 2026](https://openreview.net/forum?id=xvQYvYEGhj)

| Modellauswahl | Median RMSE bisher | Median RMSE mit Dynamik | Besser / gleich / schlechter |
|---|---:|---:|---:|
| Regulär | 0,15761 rad | **0,03566 rad** | **45 / 0 / 0** |
| Nach relativem Fehler | 0,16012 rad | **0,04864 rad** | **36 / 2 / 7** |

Mit der alten 16-Zyklen-Grenze änderte sich der Fehler auf keinem dieser 45 Läufe. In der erweiterten Suche wählte die reguläre Auswahl stets eine abklingende Schwingung mit veränderlicher Frequenz. Diese Formel kann reale Bewegungen vorhersagen. Die Versuchsanordnung klärt für sich genommen noch nicht, welcher physikalische Mechanismus die geschätzte Frequenzänderung verursacht. [Gepaarte Ergebnisse für jede Aufnahme](scientific-equation-discovery/dynamics/pendulums.tsv)

![Fehlerverhältnisse für 45 Pendelaufnahmen bei regulärer und relativer Auswahl. Oberhalb von eins ist die neue Prognose genauer.](scientific-equation-discovery/dynamics/pendulum-forecast.svg)

Für jede Pendellänge stehen neun Aufnahmen nebeneinander. Jeder Punkt zeigt den bisherigen RMSE geteilt durch den RMSE mit der neuen Suche. Die logarithmische Skala macht Verbesserungen und Rückschritte in derselben Grafik sichtbar.

## Kontrollgesetze und Gegenproben

Auf den früher festgelegten 80 Aufgaben muss der maximale Fehler in zwei unabhängigen Testbereichen jeweils unter oder gleich einem Prozent des größten Zielbetrags dieses Bereichs liegen. Mit derselben Modellauswahl steigt die Anzahl der Erfolge von 56 auf **72 von 80**. Alle acht gedämpften und alle acht frequenzveränderlichen Schwingungen kommen hinzu. Die acht verbleibenden Reihen bestehen aus unkorreliertem Rauschen. [Alle Fallgruppen](scientific-equation-discovery/dynamics/controls.tsv)

48 weitere Aufgaben aus sechs Klassen prüfen die Übertragung auf verrauschte Messungen. Jeder Versuch verwendet 176 unregelmäßige Zeitpunkte im Bereich 0 bis 14 mit gaußschem Rauschen (Standardabweichung 2 % der ursprünglichen Signalamplitude). Je 128 neue, rauschfreie Werte im bisherigen Bereich und zwischen 14 und 18 dienen als externe Referenz. Die strengere der beiden maximalen absoluten Abweichungen muss höchstens 10 % der ursprünglichen Signalamplitude betragen. Eine zweite Darstellung derselben Beobachtungen auf der Zeitachse $6000+1000t$ prüft zusätzlich den Wechsel von Einheit und Ursprung.

| Generierendes Gesetz | Bisher erfolgreich | Mit Dynamik erfolgreich |
|---|---:|---:|
| Gedämpfte Schwingung | 0/8 | 8/8 |
| Linear steigende oder fallende Frequenz | 0/8 | 8/8 |
| Dämpfung und lineare Frequenzänderung zugleich | 0/8 | 8/8 |
| Stationäre Schwingung | 8/8 | 8/8 |
| Schwebung mit eng benachbarten Frequenzen | 0/8 | 0/8 |
| Kubische Phase | 0/8 | 0/8 |

Für die neu gelösten 24 Aufgaben wählte die reguläre Auswahl jedes Mal die erzeugende Familie. Beide Selektoren erreichten insgesamt 32/48, zuvor 8/48. Die Treffermengen blieben beim Einheitenwechsel stabil. Bei den 16 Aufgaben mit Schwebung oder kubischer Phase wählte der reguläre Selektor ebenfalls ein dynamisches Modell, dessen Extrapolation die Schwelle deutlich verfehlte. Bei kubischer Phase verschlechterte sich der mediane Maximalfehler sogar von 133 auf 195 % der Ausgangsamplitude. Das SDK liefert also auch dann einen bestplatzierten Kandidaten, wenn alle geprüften Familien ungeeignet sind. [Kontrolldaten beider Einheiten](scientific-equation-discovery/dynamics/noisy.tsv)

## LLM-SRBench

Der Vergleich auf den 240 Aufgaben der fixierten öffentlichen Datenrevision verwendet unverändert höchstens 10 % relativen Fehler an jedem externen Messpunkt. Bei Synth muss dieselbe Formel die Prüfung innerhalb und außerhalb der Trainingsverteilung bestehen. Vier vorab festgelegte Ziehungen ändern die Trainingspunkte. [Quelle und Bewertungsverfahren](scientific-equation-discovery.md#daten-und-modellwahl)

| Ziehung | Regulär, beide Varianten | Relative Auswahl, beide Varianten | Mindestens eine erfolgreiche Formel, beide Varianten | Zusätzliche Kandidaten |
|---|---:|---:|---:|---:|
| 41871 | 136 | 142 | 150 | 113 |
| 121 | 126 | 136 | 146 | 119 |
| 2025 | 128 | 135 | 149 | 109 |
| 777 | 132 | 135 | 144 | 120 |

Keine einzelne Aufgabe wechselte in einer dieser drei Auswertungen ihren Trefferstatus. Die Kombination aus Dämpfung und Drift oder eine ihrer einfachen Varianten ist folglich für das hier verwendete Portfolio keine zusätzliche Lösung einer bisher offenen Benchmarkaufgabe. Im Hauptlauf fehlen weiterhin bei 90 Aufgaben Formeln im gesamten Kandidatenbestand, die die numerische Grenze bestehen. Die erste Dynamiksuche erzeugte über alle Ziehungen 387 zusätzliche Kandidaten, die endgültige Fassung 461. Die summierte Anpassungszeit der 960 Teilversuche stieg in der abschließenden Vergleichsmessung von 69,00 auf 71,69 Sekunden. [Ergebnisse nach Disziplin und Ziehung](scientific-equation-discovery/dynamics/benchmark.tsv) · [Kandidaten und Zeiten](scientific-equation-discovery/dynamics/timing.tsv) · [Erste Ausbaustufe](scientific-equation-discovery/dynamics/first-pass-timing.tsv)

## Reproduktion mit Java 25 und Maven

Die Messreihen bleiben in den beiden Quellen. Der Test prüft den SHA-256 der Pohl-Datei und den Sammelhash über Namen und unveränderte Bytes aller 45 Messdateien. Die Quellen sind auf Git-Revisionen fixiert. Der zweite Teil des Tests liest aus jeder Zeile nur Zeit und Winkel in das Regressionsproblem ein.

```bash
mkdir -p target/pendulum-sources
curl -fL 'https://raw.githubusercontent.com/Amin-El-Sayed/ScientificFitting.jl/a9ccdd52bc4019ba4ba1fa27cced0387bdf2a728/examples/data/damped_oscillator/pohl_wheel_free_decay.csv' \
  -o target/pendulum-sources/pohl.csv
git clone --filter=blob:none --no-checkout https://github.com/EnzeXu/Damped_Pendulum_Dataset.git target/pendulum-sources/xu
git -C target/pendulum-sources/xu sparse-checkout set cleaned_data
git -C target/pendulum-sources/xu checkout cbf82673641ecd65e902ad5c38a048387649a2a0
mvn -pl regelsuche-discovery-sdk -am test -Dsurefire.failIfNoSpecifiedTests=false \
  -Dtest=ScientificPendulumRecordTest,ScientificDynamicNoiseTest,ScientificSignalTransferTest \
  -DscientificPendulumRecord="$PWD/target/pendulum-sources/pohl.csv" \
  -DscientificPendulumCollection="$PWD/target/pendulum-sources/xu/cleaned_data" \
  -DscientificPendulumOutput="$PWD/target/dynamik" -DscientificDynamicNoise="$PWD/target/dynamik" \
  -DscientificDynamicTransfer="$PWD/target/dynamik"
```

Für den Vergleich auf LLM-SRBench die [vier anonymisierten Trainingsziehungen vorbereiten](separable-equation-discovery.md#reproduktion-mit-java-25). Die geordnete Kandidatenliste und die relative Auswahl werden für alle vier Ziehungen vor der externen Bewertung festgeschrieben und beim erneuten Aufbau durch Prüfsummen verifiziert.

```bash
daten="$PWD/target/srbench"
ziehungen="$daten/41871:$daten/121:$daten/2025:$daten/777"
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificBeamBenchmarkTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificDynamicData="$ziehungen" \
  -DscientificDynamicOutput="$PWD/target/dynamik"
```
