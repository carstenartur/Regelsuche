# Messversuche mit Audio Analyzer, Fiji, Photographer und Fresnel

Regelsuche prüft endliche Messkataloge, optimiert eine gemeinsame Audio-/Lichtkennung und rekonstruiert einen photometrischen Parametervektor aus sechs Intensitäten. Audio Analyzer und das ImageJ-Plugin von Photographer liefern die Eingangsdaten. Fresnel erzeugt Bildschirmmuster für die manuelle Aufnahme. Die räumliche Fokusabdeckung und die Astro-Ditheranalyse laufen direkt in Photographer.

## Messplanung über SDK und gemeinsamen Java-25-Kern

Auf den am 12. Dezember 2026 geprüften Standardbranches deklarieren Audio Analyzer
und Fresnel die Maven-Abhängigkeit
`io.github.carstenartur:regelsuche-optimization-sdk:0.5.5-preview.2`. Ihre POMs
pinnen das Maven-Repository auf den Git-Commit dieser Vorabversion.
Die Anwendungen importieren `de.regelsuche.sdk.optimization.MeasurementPlanning`.
Das SDK liefert seine Laufzeitabhängigkeiten transitiv. Die Berechnung läuft
lokal in der JVM der Anwendung.

Photographer verwendet in `app` und `astro-core` noch
`io.github.carstenartur:regelsuche-measurement-core:0.5.5-preview.1` und ruft die
Measurement-Klassen direkt auf. Sein Repository-Pin ist
`251c2aa9419902e606234f00cfe219707d7a244b`. Die entsprechenden öffentlichen
SDK-Einstiege heißen `minimumCover` und `maximumContrast`; ihre Verfügbarkeit
belegt keine bereits erfolgte Migration von Photographer.
Der [Consumer-Audit mit Commit- und Dateibelegen](three-approach-consumer-audit-20261212.md)
hält die geprüften Quellstände und Grenzen fest.

| Verbraucher | Tatsächlicher Aufruf im geprüften Consumer | Verantwortung des Verbrauchers |
|---|---|---|
| Photographer, Fokus | `MinimumCover.solve` | Bildregistrierung, informative Kacheln und Abdeckung je Aufnahme |
| Photographer, Astro | `EffectiveResistance.maximum` | Kalibriergraph aus Aufnahmen und Himmelspositionen aufbauen |
| Audio Analyzer | `MeasurementPlanning.selectColumns`, `MeasurementPlanning.scoreColumns` | Laufzeiten quantisieren, physische Mikrofonanordnungen vergleichen, zusätzliche Positionen prüfen |
| Fresnel | `MeasurementPlanning.selectLights` | Bildschirmmuster erzeugen, kalibrierte Koeffizienten exportieren und den Sechserplan ins ZIP schreiben |

Bei der Fokusabdeckung bezeichnet `MINIMUM` einen bewiesenen Minimalplan.
`SEARCH_LIMIT` liefert eine gültige Abdeckung bei ausgeschöpftem Suchbudget.
`UNCOVERED` bedeutet, dass Teile des Ziels selbst mit allen Aufnahmen fehlen.
Der Astro-Kontrast ist ein gekürzter Bruch. Bei der Lichtplanung unterscheidet
der budgetierte SDK-Aufruf eine vollständig untersuchte Menge ohne robusten Plan
von einem Abbruch. `reconstructPhotometry` berechnet aus sechs Messwerten die
Grenzen für Umgebungslicht und drei Richtungskomponenten.

Die Verfahren für Mengenüberdeckung, effektive Widerstände, Messspalten und
kalibrierte Beleuchtung liegen intern in `regelsuche-measurement-core`. Der
externe [Maven-Test](../../examples/external-consumers/checked-math-java25/src/test/java/example/MeasurementPlanningConsumerTest.java)
prüft die vier öffentlichen SDK-Verwendungen und die Typen ihrer Signaturen.
Er ist kein Nachweis des Abhängigkeitsstands eines anderen Repositorys.
Das Fiji-Modul von Photographer verwendet weiterhin Java 21 und seinen Tabellenexport.

Aus dem zugehörigen Quellcommit lässt sich das Maven-Repository mit Java 25 und Maven erzeugen:

```sh
python3 scripts/stage-optimization-preview.py /tmp/optimization-maven 0.5.5-preview.2
```

Die Tabellenplanung in Regelsuche nutzt bei gleichen Einzelkosten eine bewiesene
minimale Überdeckung und bewertet Gleichstände mit dem tatsächlichen Trennabstand.
Unterschiedliche Messkosten und das Optimierungsziel größter Abstand verwenden
die allgemeine Suche. Der unabhängige Tabellenprüfer rechnet den Plan aus den
Originaldaten nach.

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
