# Mehrere Frequenzen, unterscheidende Messungen und Formelvergleich mit PySR

Die Zahlen unten gehören zum beschriebenen Versuch. Den Vergleich des breiten Profils vom 6. Dezember mit der anschließenden zuschaltbaren Sucherweiterung enthält der [Bericht zur Koordinatensuche](composed-coordinate-laws.md).

Regelsuche kann unabhängige Schwingungen gemeinsam suchen und für jede Komponente Frequenz, Amplitude, Phase und Bezugspunkt ausgeben. Bei mehreren gut passenden Formeln kann der Anwender eine weitere Messung planen lassen. Aus erreichbaren Einstellungen wählt der Kern diejenige, bei der im ungünstigsten Fall die wenigsten Formeln mit dem Messwert verträglich bleiben. [Aufrufe im Java-Discovery-SDK](../java-discovery-sdk.md#mehrere-schwingungen-gemeinsam-bestimmen)

## Gemeinsame Frequenzsuche

Auf einer erkannten Zeitachse passt der Kern zunächst einen quadratischen Hintergrund an. Die Frequenzsuche nutzt ausschließlich die Anpassungszeilen. Auf regelmäßigen Rastern bleiben die ursprünglichen Zeitabstände erhalten, auch wenn einzelne Punkte in der Validierung liegen oder fehlen. Ein Hann-Fenster und die FFT liefern Frequenzvorschläge, bei unregelmäßigen Koordinaten übernimmt eine direkte spektrale Projektion dieselbe Aufgabe. Zu den stärksten Spitzen werden mehrere Gruppengrößen geprüft. Unter einer starken einzelnen Spitze darf ein Kandidat mit zwei nahe beieinanderliegenden Frequenzen starten. Er konkurriert mit einem einzelnen Ton und mit den bisherigen dynamischen Modellen. Die Suche schätzt alle Frequenzen gemeinsam nach. Für jede Frequenzgruppe bestimmt ein linearer Fit den Hintergrund und alle Sinus- und Kosinuskoeffizienten auf den gemessenen Koordinaten.

Der veröffentlichte Ausgangsstand ist [151c123](https://github.com/carstenartur/Regelsuche/commit/151c123d6b36b9b133cb2425e8444709dfbd7c03). Der dort dokumentierte [Pendelversuch](scientific-dynamic-harmonics.md) und die Benchmarkresultate aus [PR 1489](https://github.com/carstenartur/Regelsuche/pull/1489) beziehen sich auf das frühere Profil. Die vier neuen Benchmarkziehungen verändern ausschließlich die Trainingsauswahl. Sie verwenden dieselben externen Prüfpunkte.

## Wo die Mehrfrequenzsuche die Vorhersage verbessert

Für eine Komponente gibt das Modell die Darstellung `A*cos(ω*(t−r)+φ)` aus. Damit hat die Phase einen ausdrücklich definierten Zeitursprung `r`. Auf einem vollständigen regelmäßigen Raster mit passenden Fourierfrequenzen steckt die Phase bereits im Argument des komplexen Fourierkoeffizienten. Zwischen den Rasterfrequenzen, bei fehlenden Beobachtungen oder eng benachbarten Tönen beeinflussen sich die Spektralspitzen. Hier dienen sie als Startwerte für die gemeinsame Anpassung.

| Versuch | Bisherige reguläre Auswahl | Reguläre Auswahl mit Mehrfrequenzsuche |
|---|---:|---:|
| Drei reine Töne auf dem Frequenzraster, Vorhersage-RMSE | 0,302 | 6,77 × 10⁻¹⁵ |
| Drei reine Töne zwischen Rasterfrequenzen, Vorhersage-RMSE | 0,301 | 2,34 × 10⁻¹⁴ |
| Drei reine Töne mit einem engen Frequenzpaar, Vorhersage-RMSE | 1,063 | 7,64 × 10⁻¹⁵ |
| Verrauschte Schwebungen, Treffer in beiden Prüfbereichen | 0/8 | 8/8 |
| Alle sechs verrauschten Signalklassen, Treffer in beiden Prüfbereichen | 32/48 | 40/48 |
| 45 echte Pendelaufnahmen, medianer Vorhersage-RMSE in Radiant | 0,03566 | 0,03566 |

Die automatische Auswahl fand auf neun weiteren Dreitonsignalen jeweils drei Komponenten. Bei der konstanten Reihe und der reinen Rauschkontrolle wählte sie den Mittelwert. In der relativen Auswahl steigt die Zahl gelöster Rauschaufgaben von 32 auf 39. Alle acht Schwebungen kommen hinzu, eine gedämpfte Schwingung geht verloren. Die acht Fälle mit kubischer Phase bleiben bei beiden Auswahlverfahren offen. Die Wiederholung auf einer verschobenen Millisekundenachse ergab dieselben Trefferzahlen. [Dreitonsignale und Kontrollen](scientific-equation-discovery/joint/three-tones.tsv) · [Vergleich nach Signalklasse, Maßeinheit und Auswahlverfahren](scientific-equation-discovery/joint/noise-controls.tsv)

Für jede echte Pendelaufnahme wurde der spätere Verlauf über 2.000 zurückgehaltene Winkelmessungen vorhergesagt. Bei jedem der beiden Auswahlverfahren ergeben sich 43 identische Prognosefehler und zwei Verschlechterungen. Der Median der relativen Auswahl beträgt vor und nach der Erweiterung 0,04864 Radiant. [Vorhersagefehler aller 45 Aufnahmen](scientific-equation-discovery/joint/pendulum-forecasts.tsv)

## Vier Trainingsziehungen auf LLM-SRBench

| Trainingsziehung | Reguläre Auswahl, vor und nach Erweiterung | Relative Auswahl, vor und nach Erweiterung |
|---|---:|---:|
| 41871 | 180/240 | 187/240 |
| 121 | 177/240 | 184/240 |
| 2025 | 173/240 | 180/240 |
| 777 | 181/240 | 184/240 |

In jedem Teilbereich jeder Ziehung bleiben die Trefferzahlen gegenüber dem veröffentlichten Profil gleich. In der Hauptziehung löst die relative Auswahl 74/111 Transform-, 43/44 Oszillator-, 30/36 Chemie-, 22/25 Material- und 18/24 Populationsaufgaben. Die [ICML-Veröffentlichung](https://proceedings.mlr.press/v267/shojaee25a.html) zählt 239 Aufgaben. Die hier verwendete [Datenrevision](scientific-equation-discovery.md#daten-und-modellwahl) enthält 240. Die Zahlen beziehen sich auf die unten definierte numerische Prüfung. [Vorher und nachher für alle Teilbereiche](scientific-equation-discovery/joint/four-draws.tsv) · [Trefferstatus je Aufgabe und Ziehung](scientific-equation-discovery/joint/decisions.tsv)

Die 111 Transform-Aufgaben der Hauptziehung wurden zusätzlich mit PySR verglichen. Beide Verfahren erhielten dieselben Anpassungs- und Validierungszeilen. Regelsuche besteht bei 74 und PySR mit einem Suchbudget von 12.000 Fitnessauswertungen bei einer Aufgabe die externe numerische Prüfung. Regelsuche liefert fünf algebraische Identitäten und 15 weitere bis auf einen globalen Faktor bestätigte Ausdrücke. Für PySR gab es eine solche Proportionalität. Ein zehnfaches PySR-Budget auf zwölf vorab bestimmten Aufgaben erhöht die numerische Trefferzahl dieser Teilmenge von null auf eins. [Ausdrücke, symbolische Kriterien, Laufzeiten und Suchbudgets](transform-symbolic-comparison.md)

## Was zusätzliche Messungen entscheiden

Im kontrollierten Experiment mit zwei Sensoren genügt eine unabhängig einstellbare Messung, um die zutreffende Gleichung zu identifizieren. Auf 36 Chemieaufgaben mit vier Trainingsziehungen steigt die Trefferzahl unter denselben früh angepassten Formeln von 87/144 auf 97/144, wenn zwei spätere Zeitblöcke und die ursprüngliche Validierung gemeinsam die Auswahl bestimmen. Die reguläre Nutzung aller verfügbaren Trainingszeilen mit relativer Auswahl erreicht 119/144. Mit nur einer zusätzlichen Messung aus den vorhandenen Trajektorien erzielt die gezielte Wahl 81/144, eine zufällige Wahl 83/144. [Versuchsanordnung, Einzelfälle und Aufrufe](scientific-model-discrimination.md)

## Reproduktion

Es gelten Java 25 und die bereits dokumentierte [Vorbereitung der sechs Quelldateien](scientific-equation-discovery.md#reproduktion). Im folgenden Beispiel liegen die vorbereiteten `train`-, `id`- und `ood`-Matrizen je Trainingsziehung in `target/scientific-data/<seed>`.

```bash
ziel="$PWD/target/joint-comparison"
for seed in 41871 121 2025 777; do
  mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificPairedComparisonTest \
    -Dsurefire.failIfNoSpecifiedTests=false -DscientificPairedData="$PWD/target/scientific-data/$seed" \
    -DscientificPairedOutput="$ziel/$seed"
done
python scripts/summarize-joint-discovery.py target/scientific-data/41871/manifest.tsv \
  docs/research/scientific-equation-discovery/coupled/benchmark.tsv "$ziel/summary" \
  "$ziel"/{41871,121,2025,777}/java-scores.tsv
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificDynamicNoiseTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificJointNoise="$ziel/noise"
```

Die Java-Auswertung friert die Auswahl für alle 240 Aufgaben ein, bevor sie externe Zielwerte liest. Für die 111 Transform-Aufgaben schreibt sie die gewählte Formel und die genauen Fit- und Validierungsindizes. Als numerischer Treffer zählt eine Aufgabe, wenn die gewählte Formel an jedem externen Punkt innerhalb von zehn Prozent des Zielbetrags liegt. Bei Zielwert null muss die Vorhersage exakt null sein. Nichtendliche Vorhersagen lassen die Aufgabe durchfallen. Auf den synthetischen Aufgaben muss eine einzige gewählte Formel im ursprünglichen und im erweiterten Eingangsbereich bestehen.

Für den Pendelvergleich sind die 45 Quelldateien wie im [ursprünglichen Versuch](scientific-dynamic-harmonics.md#reproduktion) vorzubereiten. Der Test `ScientificPendulumRecordTest` verwendet `-DscientificPendulumCollection=/pfad/zu/cleaned_data`, `-DscientificPendulumJoint=true` und `-DscientificPendulumOutput=/pfad/zu/ergebnissen`.
