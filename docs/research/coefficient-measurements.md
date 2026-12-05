# Welche einzelne Messung unterscheidet zwei Formeln?

Die wissenschaftliche Gleichungssuche liefert zu einer vorgeschlagenen Koeffizientenbindung auch die freie Formel, aus der sie stammt. So kann beispielsweise eine Kalibrierung sowohl mit zwei unabhängigen Verstärkungen als auch mit einem festen Verhältnis 1:2 vereinbar sein. Wer beide Eingangssignale unabhängig einstellen kann, möchte wissen, bei welcher Einstellung eine einzige zusätzliche Ablesung Aufschluss gibt.

## Messpunkt auswählen und Beobachtung auswerten

Der Aufrufer übergibt genau dieses Modellpaar, eine Liste realisierbarer Einstellungen und eine absolute Fehlerschranke in Einheiten der Zielgröße. Für jeden Punkt berechnet der Kern den Betrag der Differenz zwischen den zwei eingefrorenen Vorhersagen. Nach Abzug des doppelten Messfehlers bleibt der Abstand der beiden geschlossenen Vorhersageintervalle. Der Kern wählt den Punkt mit dem größten positiven Abstand. Jeder Punkt darf eine eigene Fehlerschranke haben. Bei gleichen Abständen zählt die erste Eingabezeile. Punkte mit undefinierter Modellvorhersage entfallen. Ein zusätzlicher Mindestabstand von 32 Einheiten der letzten darstellbaren Stelle unterdrückt Unterschiede in der Größenordnung der numerischen Auflösung.

Ein leerer Vorschlag bedeutet, dass die angebotenen Einstellungen bei dieser Genauigkeit keine garantierte Trennung ergeben. Nach einer tatsächlichen Messung gibt die Auswertung an, ob der gemessene Wert mit der gebundenen Formel, der freien Formel, beiden oder keiner vereinbar ist. Für die Nachprüfung kann eine aktualisierte Fehlerschranke übergeben werden. Die Schranke beschreibt die zulässige Abweichung vom vorhergesagten Zielwert. Der Aufrufer muss beurteilen, welche Beiträge etwa aus Messgerät, Kalibrierung und Modellunsicherheit darin abzudecken sind. Die Koeffizienten bleiben für den Vergleich eingefroren. Auch ein exklusiv kompatibler Einzelwert prüft nur die beiden Vorhersagen an diesem Punkt. [Java-Aufruf](../java-discovery-sdk.md#wissenschaftliche-gleichungen-aus-messreihen-suchen)

## Kontrollversuch mit budgetierter Zusatzmessung

Je 24 simulierte Kalibrierungen verwenden eine lineare Sensorantwort oder eine quadratische Energieantwort. Im Training sind die beiden Eingänge stark korreliert. Für die Zusatzmessung stehen pro Kalibrierung 48 unabhängig einstellbare Betriebspunkte zur Wahl. Beide Verfahren erhalten dieselben 480 Trainingszeilen, dieselben fertigen Modelle, dieselben angebotenen Punkte und dieselbe Gerätegenauigkeit. Die Auswahl wird fixiert, bevor die nachfolgenden Zielwerte erzeugt werden. Der Versuch identifiziert das vorgegebene Modellpaar aus den SDK-Kandidaten anhand der bekannten Kalibrierfunktion. Er misst damit gezielt die Messplanung für diese Hypothese. Die automatische Rangfolge aller Formeln ist eine andere Fragestellung.

| Simulierte Bedingung | Gezielte Einzelmessung über 48 Kalibrierungen | Gleichverteilt gewählte Einzelmessung |
|---|---:|---:|
| Gebundene Formel trifft zu | 48 von 48 ausschließlich gebunden kompatibel | 1.322 von 2.304, also 57,4 % |
| Freie Formel trifft zu | 48 von 48 ausschließlich frei kompatibel | 1.318 von 2.304, also 57,2 % |
| Geräteauflösung zu grob | 48-mal auf die Messung verzichtet | Beide Formeln an 2.304 von 2.304 Punkten kompatibel |
| Ein zusätzlicher Term macht beide Formeln falsch | 48 von 48 mit beiden unvereinbar | 1.445 von 2.304, also 62,7 %, mit beiden unvereinbar |

Die 2.304 Fälle sind alle 48 möglichen Einzelentscheidungen je Kalibrierung. Ihre Häufigkeit ergibt den exakten Anteil für eine gleichverteilte Wahl. In den ersten beiden Bedingungen wählt keines der Verfahren exklusiv die falsche Formel. In der letzten Bedingung wirkt an 245 der 2.304 Punkte eine der beiden unzutreffenden Formeln exklusiv kompatibel. Die Aussage hängt von dieser Konstruktion, den angebotenen Einstellungen und dem begrenzten Messrauschen ab. [Vollständige Ergebnistabelle](scientific-equation-discovery/measurement-design.tsv) · [Ausführbarer Kontrollversuch](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificMeasurementDesignTest.java)

## Oszillator po3 aus LLM-SRBench

Bei dieser Aufgabe vergleicht die sparsame Auswahl eine freie Formel mit vier Parametern und eine gebundene mit zwei. Letztere koppelt den Term für die Geschwindigkeit mit dem für ihren Sinus im Verhältnis 2:1. Für den nachträglichen Versuch liegen die Koordinaten von 500 Punkten innerhalb und 500 Punkten außerhalb des Trainingsbereichs vor. Bei der Auswahl bleiben die zugehörigen Beschleunigungen verborgen. Die vier vorab festgelegten Fehlerschranken betragen das 0,000001-, 0,00001-, 0,0001- und 0,001-Fache des quadratischen Mittelwerts (RMS) der Trainingszielgröße.

Der größte Vorhersageunterschied beträgt innerhalb des Trainingsbereichs ungefähr 3,56 × 10⁻⁹ und außerhalb 3,10 × 10⁻⁹ Beschleunigungseinheiten. Schon bei der engsten Fehlerschranke von 4,19 × 10⁻⁸ überlappen beide Intervalle an allen angebotenen Punkten. Ab der zweiten Schranke sind nach Öffnen der Zielwerte an allen 1.000 Punkten beide Vorhersagen mit der jeweiligen Beobachtung vereinbar. Eine garantierte Trennung auf den vorliegenden Koordinaten würde eine begründete Fehlerschranke unter rund 1,78 × 10⁻⁹ beziehungsweise 1,55 × 10⁻⁹ erfordern. Für einen neuen physikalischen Versuch kämen Einstellungen infrage, in denen sich die Geschwindigkeit und ihr Sinus deutlicher unterscheiden. Ob solche Einstellungen realisierbar sind, muss der Versuchsaufbau beantworten.

Der Versuch verwendet vorhandene Benchmarkkoordinaten. Er liefert weder eine neue Labormessung noch einen zusätzlichen numerischen Benchmarktreffer. [Ergebnisse je Fehlerschranke und Datenbereich](scientific-equation-discovery/measurement-po3.tsv) · [Formeln und ursprüngliche Koeffizientenanalyse](coefficient-relations.md)

## Reproduktion

Der synthetische Kontrollversuch läuft mit Java 25 und Maven aus dem Projektstamm.

```bash
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificMeasurementDesignTest -Dsurefire.failIfNoSpecifiedTests=false \
  -DscientificMeasurementDesignOutput="$PWD/target/measurement-design.tsv"
```

Für den Oszillator den [Benchmarkdatenstand vorbereiten](scientific-equation-discovery.md#reproduktion). Der optionale Test liest die Koordinaten und die zugehörigen Zielwerte in getrennten Schritten.

```bash
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificMeasurementReplayTest -Dsurefire.failIfNoSpecifiedTests=false \
  -DscientificMeasurementReplayData="$PWD/target/llm-srbench-data" \
  -DscientificEquationOutput="$PWD/target/measurement-replay"
```
