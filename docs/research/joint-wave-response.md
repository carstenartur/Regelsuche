# Gemeinsame Suche nach Schwingung, Amplitude und Grundverlauf

Die Zahlen unten gehören zum beschriebenen Versuch. Den Vergleich des breiten Profils vom 6. Dezember mit der anschließenden zuschaltbaren Sucherweiterung enthält der [Bericht zur Koordinatensuche](composed-coordinate-laws.md).

Bei einer Schwingung kann ein Wechsel des Vorzeichens ihrer Amplitude die sichtbare Fourierkomponente abschwächen. Ein Grundverlauf, der von einer anderen Messgröße abhängt, kann die Frequenzsuche zusätzlich erschweren. Die neue Option `withModulatedHarmonics()` schätzt den Grundverlauf und beide Quadraturen bei jedem Frequenzschritt gemeinsam aus anonymen Messspalten. Auf einem zusätzlichen vorab festgelegten Transferexperiment löst die reguläre wie die relative Auswahl damit 11 von 12 Fällen, gegenüber 2 mit dem breiten Profil von PR #1494. Auf LLM-SRBench liegt der numerische Zugewinn bei null. [SDK-Aufruf](../java-discovery-sdk.md#schwingungen-mit-veränderlicher-amplitude-und-grundverlauf)

## Welche Gesetze werden geprüft?

Der Kern sucht in der Form

$$y=B(x)+S(x)\sin(\omega u(x))+C(x)\cos(\omega u(x)).$$

$B$, $S$ und $C$ enthalten jeweils einen konstanten und gegebenenfalls lineare Anteile in den Eingangsgrößen. Dadurch können Amplitude und Phase von den gemessenen Bedingungen abhängen. Als Alternative darf eine exponentielle Hülle in einer einzelnen Messgröße eine Schwingung mit festen Quadraturen skalieren. Die Formel für die Koordinate $u$ stammt aus den Eingangsspalten und ihren arithmetischen Kombinationen. Das SDK kann die ausgewählte Formel anschließend als Rechenplan vorbereiten.

Der Sucher verwendet ein bis acht Eingangsspalten und benötigt mindestens 36 Anpassungszeilen. Bis zu 48 Zeilen dienen der Vorauswahl. Der Kern vergleicht Ordnungen der Messungen entlang möglicher Phasenkoordinaten, einmal nach Entfernen eines linearen Grundverlaufs und einmal mit einer Gewichtung für mögliche Amplitudenwechsel. Pro Sicht verfolgt er höchstens drei Koordinaten. Für jede gewählte Koordinate verfeinert er die Frequenz und gegebenenfalls die Hüllkurve. Bei jedem Schritt passt ein linearer Ausgleich die Hintergrund- und Schwingungsanteile erneut an. Der Sucher kann Frequenzen auslassen, insbesondere bei vielen eng benachbarten Komponenten oder einer stark nichtlinearen Phasenänderung. Für die Auswahl konkurrieren die vollständigen Formeln auf den üblichen zwei zurückgehaltenen Trainingsmengen.

## Vorhersagen auf unabhängigen Daten

Für jede Ziehung wurde das Modell auf den Trainingsdaten gewählt. Es besteht einen Fall, wenn es auf jedem Prüfpunkt innerhalb von 10 % relativer Abweichung liegt, einschließlich des extrapolierten Bereichs, sofern vorhanden. Die folgenden Zahlen zählen Ziehungen. Mehrere Ziehungen derselben Familie entsprechen Varianten derselben Gesetzesform.

| Datensatz | Ziehungen | Relative Auswahl #1494 | Mit gemeinsamer Anpassung |
|---|---:|---:|---:|
| Sechs bekannte zusammengesetzte Familien | 24 | 4 | 15 |
| Vier zusätzliche, vorab festgelegte Familien | 12 | 2 | 11 |
| Unveränderte Schwingung im neuen Panel | 3 | 3 | 3 |
| Unabhängiges Rauschen im neuen Panel | 3 | 0 | 0 |

Im bekannten Panel gewinnt die Suche vier von vier Fällen mit multiplikativer Amplitude, vier von vier gedämpften Schwingungen sowie drei von vier Fällen mit veränderlichem Grundverlauf hinzu. Die Schwingung auf einem Quotienten bleibt viermal gelöst. Die Glocke auf einer Differenz und die Wurzel einer Quotientensumme bleiben offen. [Einzelwerte](joint-wave-response/development-transfer.tsv)

Im zusätzlichen Panel gewinnt sie alle neun Ziehungen aus drei Familien. Dazu gehören eine lastabhängige Amplitude mit unabhängigem Grundverlauf, eine exponentiell abklingende Schwingung und eine variable Amplitude bei einer Phase auf der Differenz zweier Eingänge. Die jeweils gewählte Formel erreicht über die 512 externen Punkte je Ziehung einen maximalen relativen Fehler von höchstens $2{,}51\cdot10^{-15}$. Bei der vierten Familie, einer frequenzveränderlichen Schwingung über einem linearen Grundverlauf, bestehen beide Profile zwei von drei Ziehungen. Der Generator und die Erfolgsregeln wurden vor Sichtung der neuen Suchergebnisse festgelegt. Dieses Panel untersucht gezielt Schwingungen mit Stör- und Steuereinflüssen. [Protokoll](joint-wave-response/protocol.md) · [Alle Prüfwerte](joint-wave-response/blind-transfer.tsv)

Auf LLM-SRBench bleiben alle 2.952 numerischen Bestehensentscheidungen über die vier Trainingsziehungen, die reguläre und die relative Auswahl sowie die verfügbaren ID- und OOD-Prüfungen gleich. Die relative Auswahl löst 190, 187, 183 und 187 von jeweils 240 Aufgaben. Die Zahl algebraisch exakt bestätigter Physikumstellungen bleibt bei 22, 17, 20 und 26 von 111. Die Modellwahl friert vor Prüfung der externen Daten ein. [Alle 960 Aufgaben und Ziehungen](joint-wave-response/llm-srbench.tsv)

In der Hauptziehung wächst der gesamte Bestand von 88.571 auf 89.350 Modelle. In beiden Profilen enthält er für dieselben 198 von 240 Aufgaben mindestens eine erfolgreiche Formel. Bei acht davon wählt die relative Auswahl eine andere. Bei 42 Aufgaben fehlt weiterhin ein geeigneter Kandidat. Davon entfallen 33 auf Transform. [Vergleich des Kandidatenbestands](joint-wave-response/candidate-pool.tsv)

Nach Abschluss der Messung wurden die Referenzausdrücke dieser 33 Transform-Aufgaben auf explizite Funktionsaufrufe untersucht. 18 enthalten eine Quadratwurzel, 15 einen Sinus oder Kosinus, vier beides. Die Zuordnung verwendet die Aufgabenkennung nach der externen Bewertung. Sie zählt nur ausdrücklich geschriebene Funktionsaufrufe. Diese Häufigkeiten motivieren einen Versuch mit zusammengesetzten Wurzeln und Quotienten. Ob solche Kandidaten auf den Aufgaben oder auf neuen Daten gewinnen, benötigt eine eigene Messung. [Funktionskategorien je Referenz](joint-wave-response/unresolved-transform.tsv) · [Festgelegte Datenrevision](https://huggingface.co/datasets/pkuHaowei/llm-srbench/tree/f4101e201952bb35cab8332b6dcf337b6df02aa8/lsr_transform)

## Laufzeit und Reproduktion

Ein separater Lauf in derselben aufgewärmten Java-25-JVM kehrte die Reihenfolge beider Profile pro Fall und Wiederholung um. Bei 36 Paaren stieg die mediane CPU-Zeit des Suchthreads von 131,1 auf 142,3 ms. Der Median der paarweisen Verhältnisse war 1,063. Die mediane Wandzeit stieg von 140,9 auf 146,4 ms, mit einem paarweisen Median von 1,054. Diese Laufzeiten betreffen die 18 Trainingsmengen des zusätzlichen Panels auf dem verwendeten Rechner. [Rohmessungen](joint-wave-response/timing.tsv)

Für das zusätzliche Panel im Projektstamm mit Java 25, Maven, Python und NumPy ausführen.

```sh
daten="$PWD/target/joint-wave-transfer"
python scripts/prepare-joint-wave-transfer.py "$daten"
for profil in compositional modulated; do
  mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificWaveTransferTest \
    -Dsurefire.failIfNoSpecifiedTests=false "-DwaveTransferData=$daten" \
    "-DwaveTransferProfile=$profil" "-DwaveTransferOutput=$daten/$profil.tsv"
done
```

Für das bekannte Familienpanel verwendet [der vorhandene Maven-Aufruf](held-out-expression-discovery/results.md#lokal-mit-maven-und-java-25-ausführen) die Eigenschaft `heldOutExpressionProfile`. Für LLM-SRBench verwendet [der Vier-Ziehungen-Vergleich](compositional-equation-discovery.md#reproduktion-mit-java-25) die Eigenschaft `scientificPairedProfile`. Für beide Messungen die Werte `compositional` und `modulated` einsetzen.
