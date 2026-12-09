# Kurze Signalereignisse beim robusten Fit erhalten

In der [vorherigen Untersuchung](../robust-spectral-fitting/README.md) hat die Huber-Anpassung auch einen echten kurzen Impuls abgeschwächt. Die neue Option [`withTransientFitting()`](../../java-discovery-sdk.md#kurze-signalereignisse-von-isolierten-messfehlern-unterscheiden) ergänzt deshalb lokal begrenzte Formelterme. Sie bleibt standardmäßig ausgeschaltet. Die Versuche messen die Vorhersage auf synthetischen Daten. Sie bestimmen weder die Häufigkeit echter Messfehler noch die Genauigkeit auf realen Instrumenten.

## Neue Testfälle

[Protokoll](independent/protocol.md) · [Versuchsprogramm](independent/EventStudy.java) · [Auswertung](independent/score.py) · [1.248 Einzelergebnisse und Prüfsummen](independent/evidence.zip)

Die Fälle und der Auswerter wurden vor dem ersten Lauf dieser Serie festgelegt. Das [Originalarchiv mit Prüfsummen](independent/original.zip) enthält den damaligen Stand. Für die Wiederholung sind Modellanpassung und Gewichtszählung im Java-Treiber in getrennte Methoden aufgeteilt. Die 1.248 Rohdatensätze und Auswertungen blieben bytegleich. Die freie Suche erhält nur die 288 verrauschten Beobachtungen je Reihe. Beide Varianten verwenden die reguläre Validierung und den ersten Rang. Angegeben ist der Median des quadratischen Mittelfehlers mit gezogener Wurzel (RMSE) auf 576 neuen rauschfreien Zeitpunkten **innerhalb** des Messintervalls. Es gibt zwölf Ziehungen je Szenario. Die Zufallsfolgen werden für gepaarte Vergleiche wiederverwendet.

| Freie Suche auf quadratischem Grundverlauf | Bisher robust | Mit Impulstermen | Besser / gleich / schlechter |
| --- | ---: | ---: | ---: |
| Gauß-Impuls | 0,21490 | 0,00358 | 12 / 0 / 0 |
| Quadrierter hyperbolischer Sekans | 0,24128 | 0,00565 | 12 / 0 / 0 |
| Asymmetrischer Impuls | 0,19810 | 0,01196 | 11 / 1 / 0 |
| Zwei Impulse mit verschiedenen Vorzeichen | 0,10069 | 0,00398 | 12 / 0 / 0 |
| Impuls und einzelne Messfehler | 0,09688 | 0,06044 | 5 / 6 / 1 |
| Asymmetrischer Impuls bei schwankenden Zeitabständen | 0,25516 | 0,01200 | 12 / 0 / 0 |
| **Alle 72 Signalreihen** | **0,14593** | **0,00609** | **64 / 7 / 1** |
| 72 Kontrollen ohne Impuls | 0,00713 | 0,00713 | 0 / 72 / 0 |

Die Kontrollen umfassen exakte Daten, weißes und korreliertes Rauschen, Einzelspitzen, einen rechteckigen Messversatz und eine Folge wechselnder Störungen. Die einzige Verschlechterung unter den Signalreihen betrifft die Kombination mit Einzelspitzen (Seed 883631, RMSE 0,08539 auf 0,08696). Auch bei besserem Gesamtfehler kann die Vorhersage außerhalb des Impulses schlechter werden.

Beim direkten Fit mit vorgegebenen Grundtermen wurden zusätzlich harmonische Verläufe untersucht. Der mediane RMSE fiel für die 144 Signalreihen von 0,09962 auf 0,00474. 142 Ergebnisse verbesserten sich, zwei blieben gleich. Außerhalb der Impulse erhöhte sich der Fehler in 49 Fällen. Von 3.016 ungestörten Messwerten im Impuls erhielten zuvor 2.454 ein Gewicht unter 0,25, danach 29. Alle 816 eingesetzten Messfehler der Kontrollgruppe blieben unter dieser Gewichtsgrenze.

**Gegenbeispiel.** Die Messwerte eines glatten Sensorfehlers entsprechen in einem getrennten Versuch genau denen des Gauß-Impulses. Nur der zu bewertende wahre Verlauf ist ein anderer. Der direkte Fit nahm in allen 24 Fällen den Fehler als Signal auf. Sein medianer RMSE stieg von 0,00464 auf 0,09643. In der freien Suche ergaben dieselben Beobachtungen wie beim echten Impuls dieselben Modellentscheidungen. Gemessen am fehlerfreien Grundverlauf waren neun Vorhersagen besser und drei schlechter als zuvor. Diese Fälle sind getrennt von den 72 Kontrollen ausgewiesen.

## Gegenprüfung mit einem zweiten Sensor

[Versuchsplan](paired/protocol.md) · [Treiber](paired/SensorStudy.java) · [Alle 64 Paare](paired/paired.tsv) · [Auswertung](paired/summary.tsv)

Der direkte Fit kann eine unabhängige Messreihe auf gleicher Zeitbasis verlangen. Die Sensoren haben hier verschiedene Abtastraten und Grundverläufe. Ihre Amplituden und Vorzeichen können abweichen. Jedes Zentrum muss im Halbwertsintervall des anderen Profils liegen. Die Halbwertsbreiten dürfen sich höchstens um den Faktor zwei unterscheiden. Nur die bestätigten Terme werden übernommen. Alle Koeffizienten stammen aus der Primärmessung.

| Acht Ziehungen je Fall | Ein Sensor | Mit Bestätigung |
| --- | ---: | ---: |
| Gemeinsames echtes Ereignis | 0,00259 | 0,00259 |
| Glatter Fehler nur im ersten Sensor | 0,10264 | 0,00444 |
| Echtes Ereignis und getrennter einseitiger Fehler | 0,08464 | 0,00414 |
| Gemeinsamer glatter Fehler | 0,10264 | 0,10264 |
| Zweiter Sensor verspätet oder ohne echtes Ereignis, je Fall | 0,00259 | 0,10028 |
| Nur einer von zwei echten Impulsen bestätigt | 0,00311 | 0,08437 |
| Ruhiger Verlauf | 0,00176 | 0,00176 |

Gegenüber dem Fit mit einem Sensor gab es 16 Verbesserungen, 24 Gleichstände und 24 Verschlechterungen. Die Bestätigung ist nur sinnvoll, wenn beide Sensoren die betreffenden Ereignisse zuverlässig gleichzeitig beobachten sollen. Gemeinsame Störungen lassen sich so nicht ausschließen.

## Verfahren und Grenzen

1. Der robuste Grundfit schätzt die Streuung aus den Restfehlern mit FFT oder mit der medianen absoluten Abweichung. Für die Suche nach Impulsen werden die Beobachtungen zeitlich geordnet. Die Originaldaten bleiben unverändert.
2. Ein gleitender Median über drei Werte macht Einzelspitzen bei der Lokalisierung weniger einflussreich. Die Suche prüft höchstens acht lokale Spitzen je Runde mit mindestens fünf geschätzten Rauschstandardabweichungen. Erforderlich sind mindestens fünf stützende Messwerte, aufgelöste Flanken auf beiden Seiten und eine Rückkehr zum Grundverlauf. Zu lange Bereiche, große Abtastlücken und abrupte Plateaus werden verworfen. Ein einseitiger Ausschlag am Rand kann dadurch übersehen werden.
3. Für Gauß- und Lorentzprofile werden Lage und Breite lokal angepasst. Die Höhe wird zunächst für jede untersuchte Geometrie geschätzt. Anschließend passt die Huber-Regression die Amplituden und den Grundverlauf an allen ursprünglichen Anpassungszeilen gemeinsam an. Die Suche nimmt höchstens zwei getrennte Impulse auf. Pro Impuls zählen Zentrum, Breite und Höhe als drei angepasste Parameter.
4. Eine neue Komponente muss den begrenzten quadratischen Fehler auf geraden und ungeraden zeitlich sortierten Zeilen im lokalen Bereich jeweils um mehr als die Hälfte senken. Dies ist eine Konsistenzprüfung auf den Anpassungsdaten. Bei der freien Suche entscheiden anschließend die beiden unberührten Validierungsgruppen über die Kandidaten. Der direkte Fit hat keine zusätzliche unabhängige Validierung.

## Wiederholung des bekannten Falls

[Protokoll](protocol.md) · [Paarvergleiche](replay-summary.tsv) · [Prüfarchiv](replay.zip)

Der frühere Test enthielt bereits einen Gauß-Impuls. Die 960 ursprünglichen Ergebnisse blieben bytegleich. Bei den 24 Impulsfällen mit vorgegebenen Grundtermen sank der mediane RMSE von 0,07278 auf 0,00318. Von 240 zentralen Impulsmessungen erhielten zuvor 200 und jetzt keine ein Gewicht unter 0,25. Alle 676 künstlichen Störspitzen der anderen Szenarien blieben stark abgeschwächt. Bei der freien Suche mit der früheren Auswahl der einfacheren Formel sank der Median in zwölf Impulsfällen von 0,07531 auf 0,00424. Der bekannte Fall dient der Regressionsprüfung.

## Reproduktion

Vom Projektverzeichnis aus mit Java 25, Maven, Bash, Python 3.10 oder neuer und den üblichen GNU-Werkzeugen starten. Die [Quellprüfsummen](solver-sources.sha256) bezeichnen den gemessenen Stand. Das variable Arbeitsverzeichnis nimmt die erzeugten Dateien auf.

```bash
set -eu
root="$PWD"
d="$root/docs/research/robust-transient-candidates"
w=$(mktemp -d)
sha256sum -c "$d/solver-sources.sha256"
mvn -B -ntp -pl regelsuche-discovery-sdk -am compile
bash "$d/independent/reproduce.sh" "$root" "$w/independent"
(cd "$d" && sha256sum -c frozen.sha256)
python3 "$d/replay_noise.py" "$root" "$w/history"
cmp "$d/replay.zip" "$w/history/replay.zip"
classes=$(find "$root" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
cd "$d/paired"
sha256sum -c frozen.sha256
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" SensorStudy.java > "$w/paired.tsv"
cmp paired.tsv "$w/paired.tsv"
python3 summary.py | cmp - summary.tsv
```
