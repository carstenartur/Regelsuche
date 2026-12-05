# Messversuche mit Audio Analyzer, Fiji, Photographer und Fresnel

Regelsuche prüft endliche Messkataloge, optimiert eine gemeinsame Audio-/Lichtkennung und rekonstruiert einen photometrischen Parametervektor aus sechs Intensitäten. Audio Analyzer und das ImageJ-Plugin von Photographer liefern die Eingangsdaten. Fresnel erzeugt Bildschirmmuster für die manuelle Aufnahme. Die räumliche Fokusabdeckung und die Astro-Ditheranalyse laufen direkt in Photographer.

## Gemeinsame Java-25-Bibliothek

`io.github.carstenartur:regelsuche-measurement-core` ist ein eigenständig konsumierbares JAR ohne Laufzeitabhängigkeiten. Das Modul gehört zum regulären Regelsuche-Build und zur SDK-Distribution. Die Anwendungen pinnen die Vorabversion `0.5.5-preview.1` und den Git-Commit ihres öffentlichen Maven-Repositorys. Sie laden das JAR beim Build. Der installierte Benutzer benötigt für die Berechnung keine laufende Regelsuche-Instanz.

| Verbraucher | Aufruf im Produkt | Verantwortung des Verbrauchers |
|---|---|---|
| Photographer | `MinimumCover.solve` und `EffectiveResistance.maximum` | Bildregistrierung, Auswahl informativer Kacheln, Aufbau des Kalibriergraphen |
| Audio Analyzer | `IntegerMeasurementDesign.search` und `score` | Schalllaufzeiten quantisieren, physische Anordnungen vergleichen, zurückgehaltene Positionen prüfen |
| Fresnel | `CalibratedLightPlans.search` | Beleuchtungsmuster und kalibrierte Koeffizienten erzeugen, den Sechserplan im ZIP ausgeben |
| Regelsuche-SDK und CLI | Lichtplanung und Rekonstruktion über `CalibratedLightPlans`; robuste Tabellenplanung bei gleichen Einzelkosten über `MinimumCover` | Ressourcenlimits, exakte Trennabstände und unabhängiges Nachrechnen aus den Originaldaten |

Die Aufnahmeabdeckung in Photographer kann bei ausgeschöpftem Budget eine gültige Auswahl liefern. Der Tabellensolver in Regelsuche verwendet die minimale Anzahl nur bei nachgewiesener Optimalität und bewertet bei gleicher Anzahl weiterhin den tatsächlichen Trennabstand. Unterschiedlich teure Messungen und das separate Optimierungsziel größter Abstand behalten ihre allgemeine Suche. Die optischen Berechnungen benutzen auch im CLI dieselben exakten Matrixoperationen wie die Bibliothek. Der unabhängige Tabellenprüfer bleibt eine zweite Implementierung für die Verifikation.

Das Fiji-Modul von Photographer behält seinen Java-21-Vertrag und seinen Tabellenexport. Java-25-Migrationen betreffen die eigenständigen Anwendungen Audio Analyzer und Fresnel. Zum lokalen Nachbau des Preview-Repositorys aus dem zugehörigen Quellcheckout:

```sh
python3 scripts/stage-measurement-preview.py /tmp/measurement-maven 0.5.5-preview.1 --javac "$JAVA_HOME/bin/javac"
```

Die Maven-Repositorystruktur enthält das Binär-JAR, Quell-JAR, die eigenständige POM und die Prüfsummen. Gleiche Quellen mit derselben JDK-Version ergeben byteidentische Dateien. Der reguläre Produktbuild richtet die Module über die Regelsuche-BOM auf die Produktversion aus.

## Regelsuche starten

Aus dem Regelsuche-Quellverzeichnis unter Linux/macOS mit Java 25 und Maven:

```sh
mvn -pl regelsuche-optimization-sdk -am compile
cp_measure='regelsuche-measurement-core/target/classes:regelsuche-core/target/classes:regelsuche-math-algorithms/target/classes:regelsuche-optimization-sdk/target/classes'
measure() { java -cp "$cp_measure" de.regelsuche.sdk.optimization.design.MeasurementTools "$@"; }
measure --help
```

Unter Windows trennt das Semikolon die Klassenpfade. Java-Anwendungen können die Methoden von `ExactDesignSdk` mit eigenem `OptimizationBudget` aufrufen. Die CLI erlaubt pro Suche 200.000 Kandidaten, eine Million Speicherzellen, drei Milliarden Arbeitseinheiten und 120 Sekunden. Die unabhängige Tabellenprüfung erhält dasselbe Budget. Ungültige Eingaben liefern Exitcode 2, ein Ressourcenstopp Exitcode 3. Ein vollständig berechnetes negatives Ergebnis wie `NO_ROBUST_PLAN` hat Exitcode 0.

## Laufzeitdifferenzen, Teilchenzahlen und Projektionen

`measure table DATEI MAX_KOSTEN FEHLER [margin]` liest UTF-8 mit Tabulatoren. Die ersten drei Spalten heißen `id`, `class`, `baseline`. Weitere Spalten enthalten Messwerte für jeweils eine Nachmessung mit Kosten eins. Jede Zeile ist ein möglicher physikalischer Zustand. Verschiedene Klassen mit gleichem Baselinewert müssen trennbar sein. Ein leeres Baselinefeld fasst alle entsprechenden Zeilen zusammen. Zahlen dürfen ganze Zahlen, Brüche oder endliche Dezimalzahlen sein.

```sh
measure table perimeter.tsv 2 4
measure table particles.tsv 2 0
measure table tomography.tsv 4 0
```

- Der räumliche Entwurf des Audio Analyzer verwendet quantisierte Direktweg-Laufzeitdifferenzen. Beim eingebauten Raumprofil mit acht möglichen Mikrofonpositionen erhält Regelsuche aus dem TSV der gewählten Viereranordnung für die beiden Paare `m0-m1` und `m4-m6` neun Samples Mindestabstand auf dem Trainingsraster. Bei unbekanntem Fehler von höchstens vier Samples je Differenz sind sämtliche 81 Gitterpositionen unterscheidbar. Der separate Test im Audio Analyzer verwendet 64 versetzte Rasterpunkte. Suchraum und Mikrofonpositionen stehen im JSON-Bericht des Audio Analyzer.
- Das Fiji-Kommando zur Teilchennachmessung exportiert jede zulässige Binärmaske mit ihrer Komponentenanzahl. Für das 9×6-Phantom reichen die beiden Pixel `p_7_1` und `p_3_2`. Ihr Zustandsraum umfasst 64 Masken. Das Experiment setzt die angegebene Nachbarschaft, Schwellenwerte und unabhängige Belegbarkeit der unsicheren Pixel voraus.
- Das Projektionskommando exportiert die mit den bisherigen Messungen kompatiblen Belegungen. Im 4×4-Beispiel sind es 24 Permutationsmatrizen. Bei Richtungen (1,−2), (1,−1), (1,1), (1,2) und mindestens zwei Zellen je Linie sind 22 Messungen zugelassen. Die unabhängige Prüfung betrachtet 9.109 Teilmengen mit höchstens vier Linien. Eine vollständige Diagnose benötigt vier. Wer anschließend eine Linie tatsächlich misst, kann mit dem Messwert die verbleibende Hypothesenmenge in Fiji einschränken.

Bei Fehler ε müssen sich zwei Zeilen in mindestens einer gewählten Spalte um **mehr als 2ε** unterscheiden. `margin` maximiert den garantierten Abstand unter dem Kostenlimit. Gibt es selbst mit allen Messungen ein dauerhaft untrennbares Paar, nennt `alias` zwei konkrete Zeilen. Bei `NO_ROBUST_PLAN` kennzeichnen Kosten und Abstand den besten verbleibenden Versuch. Aus dem Gitter folgt keine Garantie für kontinuierliche Quellpositionen.

## Gekoppelte Ereignismarker

```sh
measure av-balanced 6 4 1/2 1/2
measure av-decode 1/2 1/2 001 111 000111:000111 001110:111000 101001:101001 111000:001110
measure av-decode 1/2 1/2 '' '' 000111:000111 001110:111000 101001:101001 111000:001110
```

`av-design SIZE AUDIO_LOSS LIGHT_LOSS WORD...` akzeptiert einen eigenen Katalog gleich langer verschiedener Binärwörter. Beide Kanäle verwenden dieselbe Teilmenge. Für jedes Audio-Codebuch durchsucht Regelsuche alle Zuordnungen seiner Wörter zum Lichtkanal. Es gibt zwei aktive Symbole, gleich häufige Ereignisse und je Kanal unabhängige Löschungen. Die Empfänger kennen die Blockgrenzen. Der Audio Analyzer liest und schreibt PCM-WAV-Marker. Das optische Fiji-Kommando liest die mittlere Helligkeit einer festen ROI je registriertem Zeitschritt. Die Erfassungssoftware muss die beiden Spuren demselben Ereignisblock zuordnen. Eine unlesbare Aufnahme ist separat zu behandeln.

Beim balancierten Sechserkatalog steigt die modellierte Erfolgswahrscheinlichkeit gegenüber der stärksten identischen Zuordnung um 279/16.384. Der Decoder gibt bei Gleichstand alle Ereignis-IDs und die Wahrscheinlichkeit **je Gewinner** aus. Zwei leere Spuren ergeben im Beispiel vier Gewinner mit je 1/4. Ein unmögliches Spurpaar hat keinen Posterior. Im gerätefreien Integrationstest liefert der WAV-Adapter aus den Slots `11_000` die Tonspur `11000`. Fiji liefert aus den optischen Intensitäten 5,45,60,155,5 die Lichtspur `001`. Für das oben angegebene Codebuch ergibt die gemeinsame Decodierung Ereignis 3 mit Posterior 1.

## Robuste Beleuchtungspläne

Fresnels Download für robuste Lichtpläne enthält acht richtungsabhängige PNGs und `lights.tsv`. Dessen Spalten sind `id`, `x`, `y`, `z`. Die drei Koeffizienten sind Richtungen **einschließlich** der relativen Beleuchtungsstärke. Man kann die Tabelle durch eigene kalibrierte Koeffizienten ersetzen.

```sh
measure light-design lights.tsv
# Sechs vom Entwurf gelieferte IDs mit linear gemessenen Helligkeiten übergeben.
# Beispielsyntax für IDs a bis f in einer eigenen Kalibriertabelle:
measure light-decode lights.tsv 0.01 a=0.43 b=0.45 c=0.47 d=0.41 e=0.49 f=0.52
```

Jede Messung erfüllt das Modell yᵢ = a + ℓᵢ · g. Der unbekannte konstante Term a ist das Umgebungslicht. g enthält diffuse Albedo und Oberflächennormale. Vier unabhängige Zeilen bestimmen alle vier Unbekannten. Bei sechs Aufnahmen und einem beliebig falschen Wert teilen zwei zulässige Erklärungen mindestens vier gültige Aufnahmen. Daher verlangt der Entwurf, dass jede der 15 Viererbasen regulär ist. Unter den robusten Entwürfen gewinnt der mit der kleinsten maximalen Inversennorm. Für Daten mit einem Fehler bis ε bestimmt der Decoder die Koordinatenextrema über alle Erklärungen, die fünf von sechs Messungen erfüllen. Die Intervalle sind einzelne Projektionen der Lösungsmenge. Ihre Endpunkte lassen sich nicht beliebig zu einer gemeinsamen Lösung kombinieren.

Für die rationalen Richtungen (15,0,20), (0,15,20), (−15,0,20), (0,−15,20), (12,16,15), (−16,12,15), (−12,−16,15), (16,−12,15), jeweils durch 25 geteilt, bestehen 16 von 28 Sechserplänen. Die beste schlechteste Inversennorm beträgt 205/3. Ein reales Display besitzt andere Koeffizienten. Lineare Kameramessungen, gesperrte Belichtung, eine registrierte matte Probe und hinreichend genaue Kalibrierung sind Voraussetzungen für die physikalische Interpretation. Mehrere Schatten oder gesättigte Werte am selben Bildpunkt können das Ein-Ausreißer-Modell verletzen.

## Photographer

Im Astro-Modul verknüpft eine beobachtete Bildzelle einen Himmelswert mit einem Sensoroffset. Das Ditherwerkzeug bewertet Zusammenhang, Masken, Bildbeschnitt und den Verlust einzelner Aufnahmen. Der 4×4-Torus ist ein ausdrücklich periodisches Vergleichsmodell. Reale registrierte Bilder haben endliche Ränder. Eine Komponente behält jeweils eine additive Freiheit, innerhalb derer Kontraste unter dem Modell bestimmbar sind.

Die Fokusabdeckung vergleicht die lokale Schärfe jeder ausgewählten Kachel mit einem vorgegebenen Schwellwert. Für den gelieferten Stapel meldet Photographer das erste vollständige Präfix, einen Greedy-Teilstapel und im Suchbudget den kleinsten ausreichenden Teilstapel. So kann eine Aufnahme unverzichtbar sein, obwohl der globale Schärfewert stagniert. Ein Aufnahmeclient kann das Ergebnis als Stopphinweis nutzen, sobald alle gewählten Kacheln den kalibrierten Schwellwert erreicht haben.

## Regressionen

```sh
mvn -pl regelsuche-optimization-sdk -am -Dsurefire.failIfNoSpecifiedTests=false \
  -Dtest=CoupledMarkerDesignTest,PhotometricDesignTest,MeasurementToolsTest test
```
