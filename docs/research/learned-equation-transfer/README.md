# Welchen Zusatznutzen hat eine zuvor entdeckte Gleichung?

Ein früheres Experiment liefert dem Discovery-SDK 240 anonyme Messzeilen. Die
Suche findet bei allen drei zufälligen Koeffizienten eine Form aus Sinus einer
Summe und einem quadratischen Term. Für jedes neue Gesetz erhält sie anschließend
36 unabhängige Beobachtungen. Die beiden festen Vergleichsarme sehen die
gleichen Zielmessungen. Nur der dritte Arm darf seinen aus Messungen erworbenen
Gewinner übertragen. Die allgemeinen Verfahren und ihre Implementierung stammen
aus dem [untersuchten Quellstand](https://github.com/carstenartur/Regelsuche/tree/2d05c3144626765734687440f4ec2dc96627635c).
Das [vorab festgeschriebene Protokoll](protocol.md) hat Commit
`8bf0198e7412ae65c7f43c73b7cb64d1fdb8661c`.

| Neue Antwort, je drei Trainingsziehungen | SDK-Standard | Mit Residualsuche | Mit Residualsuche und erworbener Formel |
|---|---:|---:|---:|
| Zusätzlicher Produktterm | 0 | 0 | 1 |
| Zusätzlicher Kosinusterm | 0 | 0 | 0 |
| Multiplikative Hülle | 0 | 0 | 0 |
| Kehrwert der verschobenen Quelle | 3 | 3 | 3 |
| **Vier vorab bestimmte neue Familien** | **3/12** | **3/12** | **4/12** |
| Kalibrierung derselben Quelle | 3 | 3 | 3 |
| Unabhängiges neues Gesetz | 3 | 3 | 3 |
| Unabhängiges Rauschen | 0 | 0 | 0 |

Die Tabelle verwendet den schlimmsten skalierten absoluten Fehler auf 256
inneren und 256 äußeren Prüfpunkten. Eine Aufgabe besteht, wenn der Wert an
jedem Punkt höchstens 0,1 beträgt. Bei der strengeren Schwelle von einem
Millionstel sind alle Bestehensentscheidungen identisch. Erwerb und Bewertung
haben getrennte Daten. Die externe Bewertung lädt die Zielwerte erst, nachdem
alle drei Arme ihre Modelle und Vorhersagen festgeschrieben haben. Die
[66 Suchergebnisse](results.tsv) enthalten die drei separat bezahlten
Erwerbsläufe und alle 63 Zielentscheidungen mitsamt ausgewählten Ausdrücken.
Die [10.752 Prüfpunkte](observations.tsv.gz) enthalten Koordinaten,
Referenzwert und alle drei Vorhersagen. Ein zweiter Maven-Lauf reproduzierte
alle Modellentscheidungen und Vorhersage-Hashes. Die aus diesen Punktdaten
separat nachgerechneten Maximalfehler stimmen für alle 63 Entscheidungen mit
dem Bericht überein.

Die gemeinsame Grenze betrug 45 Sekunden CPU-Zeit je Arm und Ziehung.
Alle Ergebnisse blieben innerhalb der Grenze. Aufsummiert über die drei
frischen JVMs je Arm waren bis zur letzten Entscheidung 3,37 s Prozess-CPU
für den Standard, 3,44 s mit Residualsuche und 4,51 s mit erworbener Formel
angefallen. Allein die drei Erwerbssuchen beanspruchten zusammen 1,25 s
CPU-Zeit ihres Suchthreads. Diese kleine Messung zeigt eine zusätzliche
Vorhersagelösung zum Preis zusätzlicher Arbeit. Die vier Zielgesetze prüfen
unterschiedliche Beziehungen zu einer bekannten Quellfamilie. Die drei Seeds
sind keine weiteren unabhängigen Familien. Eine Überlegenheit auf fremden
physikalischen Daten oder ein Gewinn bei den Laufzeiten lässt sich daraus
nicht ableiten.

## Nachrechnung

Java 25 und Maven genügen. Vom Wurzelverzeichnis des Studienstands [`2812dd815e829fc5335f18d47d9e4f725b2ac8d6`](https://github.com/carstenartur/Regelsuche/tree/2812dd815e829fc5335f18d47d9e4f725b2ac8d6)
aus schreibt der folgende Befehl die Einzelwerte und daneben die komprimierten
Prüfpunkte. Die Tabelle aus einer neuen Ausführung enthält eigene Laufzeiten.

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificLearnedTransferTest,ScientificPriorTransferTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -DlearnedTransferOutput="$PWD/target/learned-transfer.tsv"
```

Ohne Ausgabeeigenschaft laufen die gewöhnlichen Regressionstests zu
Datenaufteilung und Übertragungsvertrag. Der längere Vergleich startet per
Ausgabeeigenschaft für jeden Arm und jede Ziehung eine separate JVM.

Der [vorab festgelegte Folgeversuch](../learned-residual-transfer/README.md) bewertet einen veränderten Anschluss des erworbenen Ausdrucks auf neuen Quell- und Zielfamilien.
