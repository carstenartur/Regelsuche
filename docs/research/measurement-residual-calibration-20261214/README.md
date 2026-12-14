# Empirische Residualradien für die aktive Messplanung

Stand: 14. Dezember 2026. Die optionale Kalibrierung ist implementiert und
gezielt geprüft. Im vorab festgelegten kleinen Vergleich verändert sie die
Kompatibilitätsbewertung konservativ, verbessert aber keine der sieben
gepaarten externen Fehlerwertungen; eine davon verschlechtert sich.

## Hypothese und Informationsgrenze

Die bisherige aktive Planung verwendet das Maximum aus Instrumentauflösung
und einem Vielfachen der gepoolten Wiederholungsstreuung. Diese Zahl beschreibt
nicht automatisch die Abweichung einer angenäherten Formel. Eine zusätzliche,
vom Fit getrennte Messmenge soll diese Abweichung pro Prädiktor sichtbar machen.
Der größte dort beobachtete absolute Fehler wird zur zukünftigen
Messunsicherheit addiert.

Die Kalibrierzeilen dienen ausschließlich dieser Fehlerabschätzung. Sie werden
nicht zur ursprünglichen Anpassung oder zu einem späteren Nachfit hinzugefügt,
nicht vom Beobachtungsorakel gekauft und nicht als Wiederholungsrauschen
verbucht. Der Aufrufer muss ihre Herkunft und Trennung sicherstellen. Die API
kann eine doppelt übergebene Beobachtung nicht anhand ihrer Zahlenwerte
zuverlässig identifizieren.

Das [vor dem ersten gepaarten Lauf gespeicherte Protokoll](protocol.md) legt
Fälle, Starts, Datenrollen, Menü, Kosten, Fitter, Budget und Auswertung fest.
Sein SHA-256 ist
`97863665760550775341474dc2b18519cc9d85eadf33d032af0770f00e54d5b2`.
Es gab keine nachträgliche Auswahl günstiger Fälle oder Protokolländerung.

## Implementierter Vertrag

`ResidualCalibration` kopiert und prüft nichtleere, endliche, rechteckige
Eingaben und passende Zielwerte. `EquationSearchResult.calibrateMeasurementDesign`
bereitet für jeden zugelassenen ausführbaren Prädiktor ein maximales absolutes
Residuum vor. Identität, beide Validierungsgrenzen, Trainingsrang und
Kandidatenlimit stammen aus der bestehenden Messplanung. Die Vorbereitung
gehört genau zu diesem Fit und wird über dessen angebotene Punkte hinweg
wiederverwendet.

Die Summe aus Residuum und zukünftiger Messunsicherheit wird konservativ
nach oben gerundet. Jeder Forecast speichert den individuellen Radius neben
seinem Zahlenwert. Geschlossene Intervalle werden anhand exakter Endpunkte
der gegebenen Binary64-Werte geordnet: kleinste maximale Überlappung, mehr
getrennte Paare, größte Lücke, ursprüngliche Angebotsreihenfolge. Berührung
zählt als Überlappung. Mathematische Endpunkte außerhalb des endlichen
Double-Bereichs bleiben vergleichbar.

Ein undefiniertes oder überlaufendes Kalibrierresiduum bleibt mit seinem
Prädiktor sichtbar und verhindert einen trennenden Plan für die gesamte
Kandidatenliste. Eine undefinierte Vorhersage oder überlaufende Radiensumme
am angebotenen Punkt verhindert einen Plan an diesem Punkt. Ein problematischer
Rivale wird dadurch nicht aus der betrachteten Menge entfernt.

Der vorhandene Aufruf ohne Kalibrierung behält seine Auswahlrechnung. Die
individuellen Grenzen stehen in `Prediction.absoluteError()`;
`DiscriminatingMeasurement.absoluteError()` bezeichnet deren Maximum.
`compatibleWith(observed)` verwendet die eingefrorenen individuellen Werte.
Der ausdrücklich gesetzte uniforme Actual-Bound-Override ersetzt weiterhin
sämtliche Gesamtradien, einschließlich des Kalibrieranteils.

Die optionale `ActiveEquationExperiments.Options.withResidualCalibration(...)`
reicht die feste Kalibriermenge nach jedem Nachfit an den mathematischen Kern.
Kostenfilterung, Zufallsweg, Zahl der Käufe und die getrennte
Bestätigungstoleranz bleiben bestehen. Ohne trennenden Vorschlag nutzt der
Loop seine bestehende gleichverteilte Exploration. **Eine Enthaltung der
Planung spart daher in diesem Versuch keinen Kauf.** Der [API-Ablauf mit
Beispielen](../scientific-model-discrimination.md) beschreibt die Verwendung.

## Gezielte Prüfung

| Lauf | Tests | Fehlgeschlagen | Fehler | Ausgelassen |
| --- | ---: | ---: | ---: | ---: |
| Mathematikkern einschließlich bestehender Nachbarprüfungen | 35 | 0 | 0 | 0 |
| SDK und aktiver Loop einschließlich bisheriger Messplanung | 8 | 0 | 0 | 0 |
| Vorab festgelegter gepaarter Pilot | 1 | 0 | 0 | 0 |

Die sieben neuen Kernprüfungen enthalten 80 deterministische Vergleiche mit
einer unabhängigen exhaustiven Teilmengenreferenz. Weitere Fälle prüfen
geschachtelte und berührende Intervalle, Nullradien, Subnormalwerte, Überläufe,
Eingabekopien, einmalige Residualvorbereitung und die spätere Bewertung
eingefrorener Prognosen. Die bisherigen elf Prüfungen der Messplanung sowie
die nativen Identitäts- und Fähigkeitsprüfungen bleiben grün.

Im SDK werden ausschließlich die Kalibrierziele verändert und bei gleichem
Uniform-Kaufpfad die Fits, Validierungswerte und bitweisen Vorhersagen
verglichen. Die Kalibrieränderung beeinflusst die Forecastgrenzen, nicht die
Trainingszeilenzahl oder die Orakelaufrufe. Ein zweiter Test hält die
Bestätigungstoleranz von großen Residualradien getrennt. Die bestehenden
aktiven Sensorprüfungen reproduzieren ihre vorherigen Ergebnisse.

Der erste SDK-Start scheiterte vor der SDK-Kompilierung, weil das unverändert
gepinnt benötigte `maven-failsafe-plugin:3.5.4` im Offline-Cache fehlte.
Nach autorisiertem Nachladen liefen SDK und Pilot mit unveränderten
POM-Versionen; der Pilot wieder offline. Der Einrichtungsfehler ist kein roter
Regressionstest und bleibt im [ersten SDK-Log](sdk-tests.log.gz) erhalten.
Die grünen Nachweise stehen im [Kernlog](math-tests.log.gz),
[SDK-Log](sdk-tests-after-cache.log.gz) und [Pilotlog](pilot.log.gz).

Der Strategien-Ankergenerator wurde nach Materialisierung von acht unveränderten,
im Sparse-Checkout fehlenden Quellreferenzen mit `--write` und `--check`
ausgeführt. `git diff --check` ist ebenfalls erfolgreich. Ein
[zweiter agentgestützter Quellreview](independent-review.md) hat Datenfluss,
Intervallarithmetik und Pilotbilanz unabhängig nachvollzogen; das ist keine
externe wissenschaftliche Begutachtung.

## Vollständiger kleiner Vergleich

Es wurden alle sieben Fälle in beiden Armen ausgeführt, insgesamt 14 Läufe
mit 28 bezahlten Beobachtungen. Jeder Lauf verbraucht sein Budget von zwei.
Die drei synthetischen Bedingungen verwenden jeweils die Starts 31 und 47:
ein Sensorgesetz innerhalb der Modellklasse, eine auf den Kalibrierpunkten
sichtbare Modellabweichung sowie dieselbe Abweichung mit unzureichend
informativer Kalibrierung. Beobachtungsrauschen, Menü, Preise und Fitter sind
je Paar gleich.

Der zusätzliche Replay verwendet die 45 bereits aus realen Aufnahmen
extrahierten Pendelfrequenzen des [vorhandenen Datensatzes am
Grundstand](https://github.com/carstenartur/Regelsuche/blob/924a8606b65a1853857c520dbd538f75c3ca338d/docs/research/condition-frequency-runtime/pendulum-frequency.tsv).
Es werden ausschließlich Länge, Aufnahme-ID und beobachtete Frequenz gelesen;
die gespeicherten alten Modellprognosen gehen nicht in die Rechnung ein.
Die Aufteilung hält Aufnahme-IDs zurück, keine zuvor unbekannten Längen:
20 Trainings-, zehn Kalibrier-, fünf Menü- und zehn Prüfbeobachtungen.
Die [verwendete Quellkopie](pendulum-source.tsv) ist byteidentisch mit dem
Grundstand. Dieser Replay ist keine neue unabhängige Messkampagne.

### Vorhersagepläne und Kompatibilität

Zähler beziehen sich auf beide Starts einer synthetischen Bedingung zusammen.
Die Einträge stehen jeweils als **bisherig / kalibriert**. Der Nenner bei
„keine kompatible Formel“ zählt ausschließlich tatsächlich vorhandene
Forecasts, nicht alle Käufe.

| Bedingung | Käufe pro Arm | Vorhandene Forecasts | Keine kompatible Formel | Enthaltungen |
| --- | ---: | ---: | --- | ---: |
| Exaktes Sensorgesetz | 4 | 2 / 2 | 0 von 2 / 0 von 2 | 2 / 2 |
| Modellabweichung, repräsentative Kalibrierung | 4 | 3 / 2 | 3 von 3 / 0 von 2 | 1 / 2 |
| Modellabweichung, unzureichende Kalibrierung | 4 | 3 / 3 | 3 von 3 / 3 von 3 | 1 / 1 |
| Vorhandene Pendelfrequenzen | 2 | 0 / 0 | keine Forecasts | 2 / 2 |

Im repräsentativ kalibrierten Abweichungsfall behalten die breiteren Intervalle
bei den beiden vorhandenen Plänen kompatible Kandidaten. Zugleich entfällt
ein weiterer trennender Plan. Die fehlenden kompatiblen Kandidaten bei
unzureichender Kalibrierung zeigen, dass der Zusatz keine allgemeine
Überdeckung an ungesehenen Punkten garantiert.

### Fehler nach beiden Käufen

Bewertet wird jeweils das regulär ausgewählte abschließende Modell auf den
festgehaltenen Prüfzeilen. Die MAE sind in der jeweiligen Zieleinheit angegeben;
Pendelwerte haben die Einheit rad/s. Die Zieleinheiten werden nicht zu einem
gemeinsamen Gesamtfehler vermischt.

| Fall | Start | MAE bisherig | MAE kalibriert |
| --- | ---: | ---: | ---: |
| Exaktes Sensorgesetz | 31 | 0,000934703 | 0,000934703 |
| Exaktes Sensorgesetz | 47 | 0,004022016 | 0,004022016 |
| Repräsentativ kalibrierte Modellabweichung | 31 | 0,400791675 | 0,400791675 |
| Repräsentativ kalibrierte Modellabweichung | 47 | 0,327802098 | **0,432905941** |
| Unzureichende Kalibrierung | 31 | 0,400791675 | 0,400791675 |
| Unzureichende Kalibrierung | 47 | 0,327802098 | 0,327802098 |
| Pendelfrequenzen | 317 | 0,075184897 | 0,075184897 |

Sechs Paare bleiben gleich, eines wird schlechter. Beim verschlechterten
Paar steigt auch der maximale absolute Prüffehler von 0,403833439 auf
0,474561343. Alle 68 ausgegebenen externen Vorhersagen sind endlich.
Der Pilot belegt **keinen Genauigkeitsgewinn**. Die Änderungen an der
Kompatibilitätsbewertung beheben den Fehler einer Modellfamilie nicht.

## Rohdaten und Quellenbindung

- [Alle 387 Eingabe- und Zielzeilen mit Datenrollen](datasets.tsv).
- [Alle 28 bezahlten Runden einschließlich Enthaltungen](rounds.tsv).
- [Alle 120 prospektiven Kandidatenprognosen mit individuellen Radien](forecasts.tsv).
- [Alle 68 unabhängigen abschließenden Prüfwerte](evaluation.tsv).
- [Alle 14 Laufzusammenfassungen](summary.tsv).
- [Quell-, Protokoll-, Daten- und Loghashes](evidence.json).

Die Produktbasis ist `924a8606b65a1853857c520dbd538f75c3ca338d`. Die geprüften
Änderungen werden über ihre Quellhashes gebunden, damit der Bericht auch vor
Zuweisung eines PR-/Merge-Commits überprüfbar bleibt. Verwendet wurden Temurin
25.0.5.1+2 und Maven 3.10.2. Teile der Build- und Vertragsprüfung liefen im
gemeinsam genutzten Arbeitsraum parallel zu anderen Projektarbeiten; eine
unbelastete Maschine wird nicht behauptet. Der Pilot vergleicht keine Laufzeit.

## Reproduktion

Mit Java 25 und dem im Projekt unterstützten Maven aus der 3.x-Linie im
Repository-Stamm:

```sh
mvn --batch-mode --no-transfer-progress -pl regelsuche-math-algorithms -am \
  -Dtest=CalibratedMeasurementDesignTest,DiscriminatingMeasurementTest,ExperimentMathTest,ScientificNativeProgramTest,EquationModelCapabilitiesTest \
  -Dsurefire.failIfNoSpecifiedTests=false test

mvn --batch-mode --no-transfer-progress -pl regelsuche-discovery-sdk -am \
  -Dtest=ResidualCalibrationExperimentTest,ActiveEquationExperimentsTest,ScientificMeasurementDesignTest \
  -Dsurefire.failIfNoSpecifiedTests=false test

mvn --batch-mode --no-transfer-progress -pl regelsuche-discovery-sdk -am \
  -Dtest=ResidualCalibrationStudyTest -Dsurefire.failIfNoSpecifiedTests=false \
  -DresidualCalibrationOutput="$PWD/target/measurement-residual-calibration" \
  -DresidualCalibrationSource="$PWD/docs/research/measurement-residual-calibration-20261214/pendulum-source.tsv" \
  test

java regelsuche-core/src/test/java/de/regelsuche/docs/StrategyCodeReferences.java --check
```

Die Option für nicht vorhandene Testnamen gilt den vorgelagerten Reaktormodulen;
die genannten Klassen müssen in ihren Zielmodulen tatsächlich ausgeführt werden.
Der Studienlauf schreibt alle fünf TSV-Dateien und prüft die Vollständigkeit
der Fälle, Käufe und Trainingszeilenzahlen. Seine Assertions verlangen keine
gewünschte Richtung des Genauigkeitsunterschieds.

## Folgerung

Die Erweiterung ist als ausdrückliche empirische Option verwendbar. Sie macht
Modellabweichungen pro Prädiktor prüfbar und kann einen zu engen gemeinsamen
Fehleransatz sichtbar korrigieren. Sie kann auch mehr Enthaltungen und andere,
schlechtere Folgefits verursachen. Die Kalibrierung kann Messrauschen bereits
enthalten; die anschließende Addition zukünftiger Unsicherheit zählt diesen
Anteil konservativ nochmals mit. Wiederholte adaptive Nutzung ist kein
konformes Verfahren mit garantierter Überdeckungswahrscheinlichkeit.

Die historischen 70 unvereinbaren Beobachtungen unter 77 Chemieempfehlungen
und die 144 damaligen Chemiefälle bleiben unverändert. Eine Verbesserung dort
müsste mit einer neuen, vorab festgelegten Auswertung dieser Daten geprüft
werden. Dieser kleine Vergleich begründet weder einen Standardwechsel noch
einen allgemeinen Erfolg der aktiven Auswahl.
