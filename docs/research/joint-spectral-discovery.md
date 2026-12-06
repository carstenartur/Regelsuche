# Mehrere Frequenzen, unterscheidende Messungen und Formelvergleich mit PySR

Regelsuche kann unabhängige Schwingungen gemeinsam suchen und für jede Komponente Frequenz, Amplitude, Phase und Bezugspunkt ausgeben. Bei mehreren gut passenden Formeln kann der Anwender einen erreichbaren Messpunkt wählen lassen, an dem ein Messwert die meisten konkurrierenden Modelle voneinander trennt. [Aufrufe im Java-Discovery-SDK](../java-discovery-sdk.md#mehrere-schwingungen-gemeinsam-bestimmen)

## Gemeinsame Frequenzsuche

Auf einer erkannten Zeitachse passt der Kern zunächst einen quadratischen Hintergrund an. Die Frequenzsuche nutzt ausschließlich die Anpassungszeilen. Auf regelmäßigen Rastern bleiben die ursprünglichen Zeitabstände erhalten, auch wenn einzelne Punkte in der Validierung liegen oder fehlen. Ein Hann-Fenster und die FFT liefern Frequenzvorschläge, bei unregelmäßigen Koordinaten übernimmt eine direkte spektrale Projektion dieselbe Aufgabe. Zu den stärksten Spitzen werden mehrere Gruppengrößen geprüft. Unter einer starken einzelnen Spitze darf ein Kandidat mit zwei nahe beieinanderliegenden Frequenzen starten. Er konkurriert mit einem einzelnen Ton und mit den bisherigen dynamischen Modellen. Die Suche schätzt alle Frequenzen gemeinsam nach. Für jede Frequenzgruppe bestimmt ein linearer Fit den Hintergrund und alle Sinus- und Kosinuskoeffizienten auf den gemessenen Koordinaten.

Der veröffentlichte Ausgangsstand ist [151c123](https://github.com/carstenartur/Regelsuche/commit/151c123d6b36b9b133cb2425e8444709dfbd7c03). Der dort dokumentierte [Pendelversuch](scientific-dynamic-harmonics.md) und die Benchmarkresultate aus [PR 1489](https://github.com/carstenartur/Regelsuche/pull/1489) beziehen sich auf das frühere Profil. Die vier neuen Benchmarkziehungen verändern ausschließlich die Trainingsauswahl. Sie verwenden dieselben externen Prüfpunkte.

## Reproduktion

Es gelten Java 25 und die bereits dokumentierte [Vorbereitung der sechs Quelldateien](scientific-equation-discovery.md#reproduktion). `daten` bezeichnet das Verzeichnis mit vorbereiteten `train`-, `id`- und `ood`-Matrizen der Trainingsziehung 41871. Weitere Ziehungen verwenden die Seeds 121, 2025 und 777. `quelle` bezeichnet das Verzeichnis der ursprünglichen Parquet-Dateien.

```bash
ziel="$PWD/target/joint-comparison"
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificPairedComparisonTest,ScientificDynamicNoiseTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificPairedData="$daten" \
  -DscientificPairedOutput="$ziel" -DscientificJointNoise="$ziel/noise"
```

Die Java-Auswertung friert die Auswahl für alle 240 Aufgaben ein, bevor sie externe Zielwerte liest. Für die 111 Transform-Aufgaben schreibt sie die gewählte Formel und die genauen Fit- und Validierungsindizes. Als numerischer Treffer zählt eine Aufgabe, wenn die gewählte Formel an jedem externen Punkt innerhalb von zehn Prozent des Zielbetrags liegt. Bei Zielwert null muss die Vorhersage exakt null sein. Nichtendliche Vorhersagen lassen die Aufgabe durchfallen. Auf den synthetischen Aufgaben muss eine einzige gewählte Formel im ursprünglichen und im erweiterten Eingangsbereich bestehen.
