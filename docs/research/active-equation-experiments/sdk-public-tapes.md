# Vorhersagen des Java-SDK auf öffentlichen DiscoverPhysics-Messbändern

Auf sechs Zweiteilchenwelten hat das Regelsuche-SDK die Position des mobilen Teilchens auf neuen Anfangsbedingungen vorhergesagt. Verglichen wurden dieselben Beobachtungen mit dem Python-Kraftmodell aus der [öffentlichen Simulatorauswertung](public-suite.md) und mit geradlinig gleichförmiger Bewegung. Der Median der 24 mittleren quadratischen Positionsfehler lag bei **0,04655** für das SDK, **0,21881** für das Python-Modell und **0,09756** für die geradlinige Bewegung.

| Öffentliche Welt | SDK genauer als geradlinige Bewegung | SDK genauer als Python-Kraftmodell |
|---|---:|---:|
| gravity | 4/4 | 1/4 |
| yukawa | 3/4 | 3/4 |
| fractional | 3/4 | 3/4 |
| oscillator | 4/4 | 4/4 |
| coulomb_easy | 3/4 | 1/4 |
| extra_dimensions | 4/4 | 1/4 |
| **Gesamt** | **21/24** | **13/24** |

Die Messbänder stammen aus dem [öffentlichen Lauf](https://github.com/carstenartur/Regelsuche/actions/runs/48171628487) mit fünf Prozent signalrelativem Rauschen. Jeder Vergleich hält das Auswahlverfahren fest und tauscht die Seeds. Fünf Trajektorien von Seed 0 dienen als Training, die fünf Trajektorien von Seed 1 als Test. Die zweite Richtung vertauscht diese Rollen. Pro Trajektorie werden die neun Positionen mit positiver Messzeit verwendet. Das sind 45 Testpositionen pro Anpassung. Beide Messstrategien verwenden teilweise dieselben Einstellungen. Die 24 Ergebnisse sind daher nicht statistisch unabhängig.

Aus der Eingabe erhält das SDK sechs skalare Größen: Zeit, Anfangsabstand, radiale und tangentiale Anfangsgeschwindigkeit sowie die beiden Teilcheneigenschaften. Ein auf der Anfangsposition festgelegtes orthonormales Koordinatensystem liefert die beiden Richtungen. Die zwei skalaren Zielgrößen sind die radialen und tangentialen Abweichungen von der geradlinigen Bewegung. Der Java-Treiber ruft `RegelsucheDiscovery.discoverEquations(X, y, seriesIds)` pro Komponente einmal auf. Die internen Validierungsgruppen halten ganze Trajektorien zusammen. Das einfachere validierte Modell (`parsimonious`) erhält Vorrang, falls vorhanden. Nach der Modellwahl enthält jede Testanfrage nur die sechs Eingaben. Die gemessenen Testpositionen stehen ausschließlich dem Auswerteskript zur Verfügung.

Die Referenz mit konstanter Geschwindigkeit benötigt kein Training. Das Python-Verfahren passt die Beschleunigung aus Positionen und Geschwindigkeiten derselben fünf gekauften Trainingstrajektorien an und integriert das gefundene Gesetz. Zwei vollständige Läufe mit neu gestarteten Java-Prozessen erzeugten dieselben 24 Ergebniszeilen und Formeltexte. Alle drei Verfahren sagen die neun späteren Positionen aus den vorgegebenen Anfangsbedingungen voraus. Die MSE ist das Mittel der quadrierten euklidischen Abstände zur verrauschten Testposition. Die offizielle Trajektorienauswertung verwendet andere, rauschfreie Testfälle und eine Normierung pro Welt. Der Vergleich hier prüft direkte SDK-Prognosen auf realen Simulatorbeobachtungen. Er bewertet weder Kraftgleichungen noch Erklärungen oder die Wahl neuer Experimente durch das SDK.

[24 Einzelwerte und beide vom SDK erzeugten Formeln je Anpassung](sdk-tape-scores.tsv) · [SDK am geprüften Quellstand](https://github.com/carstenartur/Regelsuche/blob/2284bc21d6e3bc81c8e0ce8bcde01e467047eeef/regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java)

## Reproduktion mit Java 25 und Python 3.12

Die [öffentliche Vergleichsauswertung](public-suite.md#lokal-ausführen) erzeugt die benötigten JSON-Messbänder. Für diesen Vergleich genügen die sechs oben aufgeführten Welten. Alternativ lassen sich die beiden Artefakte `discoverphysics-pair-1` und `discoverphysics-pair-2` des verlinkten Laufs in zwei Verzeichnisse entpacken und beide Pfade nach `--tapes` angeben. Der Versuch wurde mit der SDK-Implementierung von Commit `2284bc21d6e3bc81c8e0ce8bcde01e467047eeef` ausgeführt.

```bash
mvn -pl regelsuche-discovery-sdk -am compile
mkdir -p target/discoverphysics-sdk
sdk_classes=$(find "$PWD" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
javac -encoding UTF-8 -cp "$sdk_classes" -d target/discoverphysics-sdk \
    scripts/discover_physics/TrajectoryFit.java
OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 target/discoverphysics-venv/bin/python \
    scripts/discover_physics/sdk_tapes.py --tapes target/discoverphysics-public \
    --classpath "$sdk_classes:$PWD/target/discoverphysics-sdk" \
    --output target/discoverphysics-sdk/scores.tsv
diff docs/research/active-equation-experiments/sdk-tape-scores.tsv target/discoverphysics-sdk/scores.tsv
```
