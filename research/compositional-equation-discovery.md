# Welche Gesetze gewinnt die Suche über verschachtelte Messgrößen?

Die Zahlen unten gehören zum beschriebenen Versuch. Den Vergleich des breiten Profils vom 6. Dezember mit der anschließenden zuschaltbaren Sucherweiterung enthält der [Bericht zur Koordinatensuche](composed-coordinate-laws.md).

Die breite Suche des Java-SDK baut aus anonymen Messspalten neue Koordinaten. Zunächst prüft sie Funktionen einer Summe, Differenz, eines Produkts oder eines Quotienten. Eine weitere arithmetische Operation kann eine dritte Spalte einbeziehen. Die inneren Ausdrücke müssen für sich genommen die Zielgröße noch nicht vorhersagen. Der mathematische Kern testet eine additive Antwort auf die Koordinate und ein Produkt mit variablen Faktoren. Für eine kleine Zahl von Koordinaten schätzt er eine freie Kreisfrequenz samt Sinus- und Kosinuskomponenten.

Für die Strukturvorauswahl werden höchstens 48 Zeilen des Anpassungsteils verwendet. Je zwölf Vorschläge für additive und multiplikative Formen gehen in den vollständigen Fit. Bis zu drei Koordinaten mit glattem Verlauf nach Sortierung kommen zur Frequenzanpassung. Die Suche unterstützt zwei bis acht Eingänge und benötigt mindestens 20 Anpassungszeilen. Nach der Modellerzeugung entscheiden die beiden zurückgehaltenen Trainingsmengen über die vollständigen Formeln.

Die Residualsuche nimmt die auf einer Stichprobe der Anpassungszeilen beste Ausgangsformel bei niedriger, mittlerer und unbeschränkter Komplexität. Ein vom Anwender übergebenes eingefrorenes Modell kommt ebenfalls zum Zug. Bis zu zwei in der Regression ausgewählte Terme können das vorzeichenbehaftete Residuum korrigieren. Als Alternative werden die Ausgabeskalen der Ausgangsformel und der Korrektur gemeinsam neu angepasst. Eine konstante Differenz kann als reiner Offset erhalten bleiben. Für strukturierte Modelle kann das SDK die zusammengesetzte Formel direkt als Rechenplan vorbereiten. [SDK-Aufruf](../java-discovery-sdk.md#eine-entdeckte-formel-mit-neuen-messungen-verfeinern)

## Vergleich auf LLM-SRBench

Beide Profile laufen mit denselben 240 anonymisierten Aufgaben, denselben höchstens 1.024 Trainingszeilen je Aufgabe und denselben externen Messpunkten aus Datenrevision `f4101e201952bb35cab8332b6dcf337b6df02aa8`. Jede Auswahl steht vor der externen Prüfung fest. Ein numerischer Aufgabentreffer erfordert an jedem Punkt höchstens 10 % relative Abweichung. Bei Synth muss die gewählte Formel im Trainingsbereich und außerhalb davon bestehen. Transform stellt einen Testbereich bereit. Die algebraische Prüfung vergleicht auf Transform die tatsächlichen Ausdrücke mit der nachträglich geöffneten Referenz.

| Ziehung | Reguläre Auswahl #1492 → neu | Relative Auswahl #1492 → neu | Transform relativ #1492 → neu | Exakte Identitäten #1492 → nur einfache Konstanten → neu |
|---|---:|---:|---:|---:|
| 41871 | 180 → 184 | 187 → 190 | 74 → 77 | 5 → 25 → 22 |
| 121 | 177 → 181 | 184 → 187 | 74 → 77 | 6 → 22 → 17 |
| 2025 | 173 → 177 | 180 → 183 | 68 → 71 | 5 → 21 → 20 |
| 777 | 181 → 185 | 184 → 187 | 72 → 75 | 7 → 31 → 26 |

Im Hauptlauf besteht die relative Auswahl 193 von 240 ID-Prüfungen und 120 von 129 OOD-Prüfungen. Bei 190 Aufgaben gelingen alle vorhandenen Testbereiche. Über alle vier Ziehungen sind 175 Aufgaben jedes Mal gelöst, gegenüber 172 beim Ausgangsstand. Der Nettozuwachs beträgt drei pro Ziehung. Bei Seed 121 kommen vier Aufgaben hinzu, während `II.13.34_1_0` durch die neue Auswahl die Toleranz überschreitet. Die Zahl algebraisch exakter Formeln liegt in jeder Ziehung über #1492 und unter der isolierten [Konstantenbindung](simple-constant-discovery.md). Die auf Vorhersagefehler ausgerichtete Auswahl bevorzugt mitunter eine flexiblere Formel. [Alle 960 Aufgaben und Trainingsziehungen](compositional-equation-discovery/scores.tsv)

### Der Kosinus bei variabler Frequenz

Bei `III.9.52` errechnet die ausgewählte Formel aus den anonymen Eingängen die Frequenzdifferenz und multipliziert sie mit der Zeit. Der Kosinus dieses Arguments erscheint im Nenner, während das Quadrat derselben Frequenzdifferenz den Zähler mitbestimmt. Die Messdaten enthalten pro Eingangszeile eine andere Einstellung. Der größte relative Fehler beträgt in der Hauptziehung 0,05385 % über jeweils 20.000 externe Punkte. Der algebraische Prüfer bestätigt die Referenzstruktur bis auf einen konstanten Faktor. Die zwei bestandenen Aufgabenvarianten beruhen auf derselben Ausgangsgleichung und denselben anonymisierten Daten. Der dritte zusätzliche Treffer in der Hauptziehung ist `II.24.17_2_1` mit 1,916 % maximaler relativer Abweichung.

Im vollständigen Kandidatenbestand der Hauptziehung wurden 88.571 erzeugte Modelle einzeln auf den externen Punkten geprüft. Bei 198 Aufgaben enthält der Bestand mindestens einen erfolgreichen Kandidaten gegenüber vorher 194. Es gibt 4 hinzugewonnene und 0 verlorene Aufgaben im Bestand. Die Differenz zur automatischen Auswahl bezeichnet die im Nachhinein erreichbare Obergrenze. [Bestand und erster erfolgreicher Rang für alle 240 Aufgaben](compositional-equation-discovery/candidate-pool.tsv)

## Transfer auf zusätzliche Gesetzesfamilien

Der getrennte Familienversuch enthält sechs vorab festgelegte zusammengesetzte Gesetze und drei Kontrollen mit vier Ziehungen. Auf einer bislang zurückgehaltenen Familie findet die Suche eine Schwingung mit frei gewählter Frequenz und Phase in einer Koordinate der Form $(a+b)/c$. In vier von vier Ziehungen beträgt der größte relative Fehler auf allen ID- und OOD-Punkten weniger als ein Zehnmillionstel. Für die fünf weiteren zusammengesetzten Familien bleibt auch der beste Kandidat oberhalb der 10-%-Schwelle. Die reine Wurzel sowie die gezielt davon abweichende Potenz bleiben unterscheidbar. Keine der vier Antworten aus unabhängigem Rauschen gilt als gelöst. [Vorab festgelegtes Protokoll](held-out-expression-discovery/protocol.md) · [Ergebnisse und Einzelwerte](held-out-expression-discovery/results.md)

## Reproduktion mit Java 25

Die [Datenaufbereitung](simple-constant-discovery.md#reproduktion-mit-java-25) erzeugt je Trainingsziehung die anonymen Matrizen. Für die beiden Zeilen eines numerischen Profilvergleichs denselben Maven-Aufruf mit `-DscientificPairedProfile=baseline` und `-DscientificPairedProfile=compositional` ausführen. Die vier Seed-Verzeichnisse heißen im Beispiel wie die Zahlen in der Tabelle.

```bash
quelle="$PWD/target/llm-srbench-source"
for seed in 41871 121 2025 777; do
  daten="$PWD/target/scientific-data/$seed"
  for profil in baseline compositional; do
    ziel="$PWD/target/expression-study/$seed/$profil"
    mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificPairedComparisonTest \
      -Dsurefire.failIfNoSpecifiedTests=false -DscientificPairedProfile="$profil" \
      -DscientificPairedData="$daten" -DscientificPairedOutput="$ziel"
    python scripts/audit-scientific-comparison.py --source "$quelle" --draw "$daten" \
      --models "$ziel/java.tsv" --native-scores "$ziel/java-scores.tsv" --out "$ziel/certificates.tsv"
  done
done
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificBeamBenchmarkTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificExpressionData="$PWD/target/scientific-data/41871" \
  -DscientificExpressionOutput="$PWD/target/expression-pool"
```
