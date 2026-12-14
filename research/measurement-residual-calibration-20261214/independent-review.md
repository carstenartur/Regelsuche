# Unabhängige Prüfung der optionalen Residualkalibrierung

**Ergebnis:** Im geprüften Kern und Integrationspfad wurde kein konkreter
Korrektheits- oder Datenleck-Blocker gefunden. Es wird keine
Implementierungsänderung angefordert. Der kleine Pilot belegt
konservativere Kompatibilitätsentscheidungen in einem konstruierten Fall,
keinen Genauigkeitsgewinn und keine bestätigte Überdeckung.

Basis ist Regelsuche `924a8606b65a1853857c520dbd538f75c3ca338d`.
Geprüft wurden der aktuelle Quellstand in
`/workspace/scratch/5cececafe7de/Regelsuche-followup`, das vorab gespeicherte
Design und Protokoll, die Kern-/SDK-Tests sowie deren vorhandene Logs und
die vollständigen Pilot-TSVs. Der Reviewer hat keinen Produkt- oder
Testcode verändert und keine zusätzlichen Buildprozesse gestartet.
Die Prüfung erfolgte unabhängig vom implementierenden Agenten.

## 1. Geprüfte Implementierung

Die Kern-Dateien sind `ResidualCalibration.java`,
`CalibratedMeasurementDesign.java`, `DiscriminatingMeasurement.java` und
der neue Zugriff in `EquationSearchResult.java`, jeweils im Paket
`de.regelsuche.math.algorithms.scientific`. Der Integrationspfad ist
`ActiveEquationExperiments.java` im Discovery-Modul. Dazu wurden
`CoefficientMeasurement`, `OfferSelection`, die gepoolte
Wiederholungsstreuung und die vorhandene Prädiktoridentität nachvollzogen.

### Kalibrierung, Eigentum und Prädiktoridentität

`ResidualCalibration`, Zeilen 13–36, verlangt nichtleere, endliche,
rechteckige Eingaben und eine passende endliche Zielwertliste. Es kopiert
alle Zeilen sowie die Ziele; beide Arrayzugriffe liefern wiederum Kopien.
Die Vorbereitung klont zusätzlich jede Zeile vor dem Aufruf eines
Caller-Auswerters. Ein Auswerter kann damit nicht durch Mutation seiner
Eingabe die Kalibrierung eines späteren Rivalen verändern.

Die Menge der berücksichtigten Modelle wird durch dieselbe Methode
`eligiblePredictors` wie im bisherigen Messdesign gewählt. Beide
Validierungsschranken, Rangreihenfolge und Kandidatenlimit bleiben erhalten.
Native Modelle werden über ihren tatsächlichen Baum einschließlich seiner
Literalbits und Guards identifiziert; opaque Modelle über die Identität
ihres Auswerterobjekts. Gleiche Anzeigetexte führen weiterhin nicht zur
Zusammenlegung verschiedener ausgeführter Prädiktoren.

### Exakte Residuen und Überlauf

`CalibratedMeasurementDesign.residual`, Zeilen 62–78, bildet die exakte
Differenz der tatsächlich gelieferten Binary64-Vorhersage und des
Binary64-Zielwerts mittels `new BigDecimal(double)`. Der größte Betrag
wird anschließend nach oben auf einen darstellbaren Double gerundet.
Der Code verwendet keine verkürzte Dezimaldarstellung der Eingabewerte.

`roundUp` erkennt, wenn die nächste Double-Darstellung kleiner als der
exakte Wert wäre, und nimmt `Math.nextUp`. Dies deckt auch den Fall ab,
dass ein exakter Wert knapp über `Double.MAX_VALUE` zunächst auf diesen
Wert gerundet wird: `nextUp` ergibt dann positive Unendlichkeit und der
Status wird `RESIDUAL_OVERFLOW`. Dasselbe Verfahren wird für die Addition
von Residuum und zukünftiger Messunsicherheit verwendet.

Undefinierte oder nichtendliche Kalibriervorhersagen behalten ihren
Kandidaten mit einem ausdrücklich nicht verfügbaren Status und Radius
positive Unendlichkeit. Der Planer fordert die Verfügbarkeit **aller**
berücksichtigten Rivalen. Ein solcher Rivale wird weder durch einen
Nullradius ersetzt noch aus dem Vergleich entfernt. Ein Überlauf der
Radiensumme oder eine undefinierte Vorhersage an einem angebotenen Punkt
verhindert ebenfalls den Plan für diesen Punkt.

## 2. Heterogene geschlossene Intervalle

Der neue `IntervalScore` in `DiscriminatingMeasurement.java`,
Zeilen 164–195, bildet beide Endpunkte exakt in `BigDecimal`. Somit
funktionieren Vergleiche auch bei endlichen Zentren und Radien, deren
mathematische Endpunkte außerhalb des endlichen Double-Bereichs liegen.

Die Sweep-Berechnung ist für unterschiedlich breite, verschachtelte und
berührende Intervalle korrekt. Beim i-ten sortierten unteren Endpunkt
werden ausschließlich obere Endpunkte entfernt, die **strikt kleiner** sind.
Endpunkte mit Gleichheit bleiben aktiv, wie es geschlossene
Intervalle verlangen. Die Zahl `i + 1 - ended` ist damit die Zahl der
dort gleichzeitig aktiven Intervalle. Ihr Maximum ist die größte mit
einem Messwert vereinbare Kandidatenmenge. `pairs += ended` zählt jedes
disjunkte Paar einmal beim Beginn des rechten Intervalls.

Die Schleife kann `upper[ended]` nicht jenseits des Arrays lesen: Bei
nichtnegativen Radien liegt jeder untere Endpunkt höchstens beim oberen
Endpunkt seines eigenen Intervalls. Deshalb bleibt vor jedem betrachteten
unteren Endpunkt mindestens ein oberer Endpunkt übrig. Alle dafür nötigen
Endlichkeits- und Radiusvoraussetzungen werden vor dem Score geprüft.

Der maximale Abstand ist `max(lower) - min(upper)`. Ein positiver Wert
gehört zu zwei verschiedenen disjunkten Intervallen; ein nichtpositiver
Wert bedeutet eine gemeinsame Schnittmenge aller Intervalle und keinen
garantierten Ausschluss. Die lexikographische Wahl entspricht dem Design:
kleinste maximale Überlappung, mehr getrennte Paare, größerer Abstand,
schließlich unveränderte Angebotsreihenfolge.

Die Einzelprognosen behalten ihre eigenen numerischen Radien.
`compatibleWith(observed)` verwendet diese Werte und bewertet kein Modell
erneut. Die verwendete bestehende Kompatibilitätsfunktion klärt gerundete
Gleichheiten an der Grenze durch eine exakte Differenz. Der explizite
uniforme Override ersetzt dagegen sämtliche gespeicherten Gesamtradien;
diese auch für Kalibrierresiduen geltende Bedeutung steht im Javadoc.
`absoluteError()` ist nachvollziehbar als größter gespeicherter Radius
dokumentiert.

Der unkalibrierte Pfad behält seine bisherige Auswahlrechnung einschließlich
des vorhandenen numerischen Mindestabstands. Der ausdrücklich gewählte
kalibrierte Pfad verwendet die neue exakte Intervallordnung; bei Radius
null kann er deshalb auch einen Ein-ULP-Abstand als getrennt behandeln.
Der entsprechende Kern-Test macht diese absichtliche Grenze sichtbar.

## 3. Fitting, Budget, Zufallsweg und eingefrorene Bewertung

`ActiveEquationExperiments.chooseOffer`, Zeilen 184–196, erstellt genau
eine Vorbereitung für den aktuellen Fit und reicht sie an sämtliche
Angebotsbewertungen weiter. Nach einer bezahlten Beobachtung wird wie
bisher neu angepasst; die nächste Runde bereitet die Residuen aus diesem
neuen Fit vor. Es wird nicht pro angebotenem Punkt neu kalibriert.

Die Kalibrierzeilen werden weder an `fit` noch an `observe` noch an die
gepoolte Wiederholungsstreuung angehängt. Diese drei Pfade erhalten
weiterhin nur die initialen beziehungsweise tatsächlich gekauften
Beobachtungen. Die API weist zutreffend darauf hin, dass numerische Arrays
die Herkunft der Daten nicht beweisen können: Der Aufrufer muss dieselben
Kalibrierbeobachtungen aus Training und späteren Käufen heraushalten.

Kostenfilterung, einmaliger Kauf pro Menüeintrag, Budgetaddition und
Observation-Callback bleiben unverändert. Beide Auswahlpolitiken
verbrauchen nach wie vor genau einen gesetzten Zufallszug pro Kauf,
auch wenn anschließend ein trennendes Angebot ausgewählt wird. Der
bestehende Deadlinecheck unmittelbar vor dem Callback bleibt erhalten.
Eine nicht verfügbare Kalibrierung liefert keine künstlich günstige
Kandidatenmenge, sondern fällt in denselben Explorationspfad zurück.

Jede Runde speichert den vor ihrer Beobachtung erzeugten Forecast mit
seinen Zahlenwerten. Ein späterer Refit ändert diese Kompatibilitätsbewertung
nicht. Veränderliche benutzerdefinierte Auswerter müssen während der
Planung unverändert bleiben; diese Voraussetzung ist dokumentiert.
Der getrennte Bestätigungspfad benutzt weiterhin ausschließlich die vom
Aufrufer gesetzte Bestätigungstoleranz und keinen vergrößerten
Kalibrierradius.

## 4. Vorhandene Tests und Logs

Die separaten Logs wurden gelesen:

| Lauf | Vorhandenes Ergebnis |
| --- | --- |
| `math-tests.log` | 35 Tests, keine Fehler, Fehlschläge oder Auslassungen |
| `sdk-tests.log` | Einrichtungsfehler: Failsafe 3.5.4 fehlte im Offline-Cache; keine erfolgreich ausgeführte SDK-Prüfung behauptet |
| `sdk-tests-after-cache.log` | 8 Tests, keine Fehler, Fehlschläge oder Auslassungen |
| `pilot.log` | 1 Studientest, keine Fehler, Fehlschläge oder Auslassungen |

Die sieben neuen Kern-Tests enthalten eine unabhängige exhaustive
Teilmengenreferenz für die Intervallordnung, verschachtelte und berührende
Intervalle, Überläufe, Aufwärtsrundung um kleinste Subnormalwerte,
undefinierte Rivalen, Prädiktoridentität, einmalige Vorbereitung,
Eingabemutation und die spätere Bewertung eingefrorener Prognosen.

Der neue SDK-Test verändert ausschließlich die Kalibrierziele und erhält
bei gleichem Uniform-Kaufpfad die gleichen Fits, Validierungswerte und
bitweisen Vorhersagen. Er kontrolliert die Zahl der tatsächlichen
Trainingszeilen, Callback-Aufrufe und Suchhistorieneinträge. Ein zweiter
Test trennt die Bestätigungstoleranz von großen Residualradien.
Die bisherigen aktiven SDK-Tests laufen im selben erfolgreichen
Acht-Test-Lauf. `git diff --check` gegen die Basis ist erfolgreich.

## 5. Pilot: Datenfluss und beobachtete Grenzen

Der gespeicherte Vorabhash des Protokolls ist unverändert:
`97863665760550775341474dc2b18519cc9d85eadf33d032af0770f00e54d5b2`.
Er stimmt mit beiden gelesenen Protokollkopien überein. Das Pendel-TSV
ist byteidentisch mit dem in der Basis gespeicherten Original; SHA-256:
`fe5a8df8d7a8bdaf3e68a3fdc5d2f2ac94af0cea67c32c875087f2529b24e653`.

`ResidualCalibrationStudyTest` trennt Training, Kalibrierung, Menü und
Endprüfung durch ausdrücklich gesetzte Rollen. Nur die beiden ersten
zulässigen Informationsarten erreichen den Fit beziehungsweise die
optionale Kalibrierung. Menüziele werden ausschließlich über den
bezahlten Callback freigegeben. Die abschließenden Prüfziele werden erst
nach Ende des aktiven Laufs zur Bewertung benutzt. Beim Pendel werden
nur Länge, Serien-ID und beobachtete Frequenz gelesen; frühere
Modellprognosen und gespeicherte Gesetze in den anderen Spalten werden
nicht an den neuen Fitter gegeben. Die Pendelprüfung hält Beobachtungs-IDs
zurück, nicht neue bisher unbekannte Längen.

Die sieben Fälle mit beiden Armen, zwei Käufen je Arm, identischen
Menükosten, gemeinsam festgelegtem Beobachtungsrauschen und denselben
Zufallsstarts sind vollständig in den TSVs enthalten. Die abschließende
Wertung enthält vier Prüfzeilen pro synthetischem Fall und zehn beim
bekannten Pendeldatensatz. Es wurde kein Testdatenleck in diesen Pfaden
gefunden.

Die Ausgaben ergeben folgende begrenzte Beobachtung:

- Bei vollständiger Kalibrierung der konstruierten Modellabweichung
  sinken die Forecasts ohne irgendeinen kompatiblen Kandidaten von
  **3/3 auf 0/2**. Die Zahl vorhandener Forecasts sinkt dabei um eins;
  diese zusätzliche Enthaltung darf nicht aus dem Befund verschwinden.
- Beim misspezifizierten Start 47 verschlechtert sich die externe MAE
  von **0,3278020976 auf 0,4329059411**. Die übrigen sechs gepaarten
  externen MAEs bleiben unverändert.
- Die unzureichende Kalibrierung bleibt bei **3/3** Forecasts ohne
  kompatiblen Kandidaten.
- Im Pendel-Replay gibt es in beiden Armen **keinen trennenden Forecast**;
  Auswahl und externe Fehler bleiben gleich.

Damit stützt der Pilot weder einen Genauigkeitsgewinn noch eine
statistische Überdeckungsgarantie. Er zeigt die beabsichtigte Änderung
der empirischen Kompatibilitätsbewertung und zugleich ihre Grenzen.
Die historischen 144 Chemiefälle wurden nicht erneut bewertet. Der
vorliegende agentgestützte Review ist keine externe wissenschaftliche
Begutachtung.

## Identität der geprüften Kern-Dateien

SHA-256, relativ zum geprüften Regelsuche-Arbeitsbaum:

```text
b1faedf3152f0ef08569a3620485a84044786f7c43641a2f84e3053f7ce37b3f  regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualCalibration.java
00ee67fefa43e45d6ab441730e9a602d89f5fb20475fcbe65373f6b6540187b1  regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CalibratedMeasurementDesign.java
2d52a6420098f81cb852e9d793fc4fcef0434d4dbd4a92f0dabf23c877215566  regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DiscriminatingMeasurement.java
39b16de9f41d54b515f57ff99be5ac41d36c0fb732ebf3c9486ffda05f2b156e  regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchResult.java
7b572b30ae52c7fb710e6812ec789488b70669c83ac2be3cb9aa9962b0d6e70d  regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ActiveEquationExperiments.java
6d75d4d0cc7f1b7394ab23ea5d36412eb382bb3c311d92e878acab80d8e02dec  regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ResidualCalibrationStudyTest.java
```
