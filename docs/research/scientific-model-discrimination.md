# Ähnlich gut passende Gleichungen durch neue Beobachtungen unterscheiden

Zwei Sensoren zeigen bei der Kalibrierung immer denselben Wert. Eine Reaktionsgröße folgt einem davon. Auf diesen Daten erklären beide Sensoren die Reaktion gleich gut. Darf man in einem weiteren Versuch den ersten Sensor auf 1 und den zweiten auf 2 setzen, lassen sich die beiden Erklärungen schon mit einer einzigen Messung unterscheiden. Das setzt voraus, dass das Modell und die Messung zusammen eine begründete Fehlerschranke einhalten.

## Eine Messung unter erreichbaren Bedingungen planen

Das Ergebnis von `RegelsucheDiscovery.discoverEquationsWithOptions(...)` bietet dafür `designMeasurement`. Im folgenden Beispiel sind bis zu 16 verschiedene Prädiktoren zugelassen, die auf beiden internen Validierungsmengen jeweils höchstens 0,05 NMSE erreichen. Die Fehlerschranke beträgt 0,02 Einheiten der Zielgröße.

```java
var plan = ergebnis.designMeasurement(erreichbareEinstellungen, 0.02, 0.05, 16);
if (plan.isPresent()) {
    var messung = plan.orElseThrow();
    System.out.println(messung.inputs());
    System.out.println(messung.worstCaseRemaining());
    // Nach der tatsächlichen Messung: Alle mit dem beobachteten Wert verträglichen Formeln.
    var passendeGleichungen = messung.compatibleWith(beobachteterWert);
}
```

Die Einstellungen werden vom Anwender vorgegeben, einschließlich der erlaubten Kombinationen von Zustandsgrößen. Eine zweite Variante nimmt eine eigene absolute Schranke je Einstellung entgegen. Die ersten ausreichend validierten Kandidaten werden in der ursprünglichen Rangfolge aufgenommen. Gleiche kanonische native Prädiktorbäume zählen einmal, einschließlich ihrer Operationsreihenfolge, Guards und Literalbits. Für opake Prädiktoren erlaubt nur dasselbe Auswerterobjekt eine Zusammenfassung. Anzeigetexte bestimmen diese Identität nicht. Verschiedene ausführbare Bäume können mathematisch äquivalent sein und bleiben dann getrennte Kandidaten. Der [Vertragsvergleich vom 13. Dezember](#prädiktoridentität-am-13-dezember-2026) belegt diese Korrektur; die historischen Chemieauswertungen unten behalten ihre damalige textbasierte Kandidatenauswahl.

Für jede erreichbare Einstellung sortiert der Kern die Vorhersagen. Er minimiert die größte Zahl der Kandidaten, deren Vorhersagen mit einer einzigen Messung verträglich bleiben könnten. Die Rechnung behandelt Unterschiede nahe der Rundungsgenauigkeit konservativ. Bei Gleichstand zählen zunächst die unterscheidbaren Paare und dann der größte Abstand zwischen ihren Vorhersageintervallen. Ein Vorschlag erfordert endliche Vorhersagen aller zugelassenen Kandidaten und mindestens ein unterscheidbares Paar. Ein tatsächlich gemessener Wert kann mehrere oder keine der Formeln stützen. Die Ergebnisse sind an die angegebene Auflösung und die betrachteten Formeln gebunden.

Im SDK-Regressionstest wurden drei vollständige Kalibrierungsserien mit 120 Messungen und identischen Sensorspalten verwendet. Beide infrage kommenden Gesetze sind im Suchergebnis vorhanden. Das SDK wählt aus drei erlaubten Einstellungen einen Versuch mit verschiedenen Sensorwerten. Für jedes der beiden möglichen Erzeugergesetze bleibt genau die richtige der beiden betrachteten Formeln übrig. Sie sagt auch bei einer weiteren, unabhängigen Einstellung (4, 9) den richtigen Wert voraus. Sind nur gleiche Sensorwerte erreichbar oder beträgt die absolute Fehlerschranke zwei Einheiten, enthält sich die Planung.

## Modellabweichung auf zurückgehaltenen Messungen abschätzen

Eine kleine Instrumentunsicherheit begrenzt den Fehler einer angenäherten Formel
nicht automatisch. Optional kann der Mathematikkern für jeden zugelassenen
Prädiktor den größten absoluten Fehler auf zusätzlich bereitgestellten
Kalibrierzeilen bestimmen. Die Kalibrierung erhält dieselben Prädiktoridentitäten,
Validierungsgrenzen, Rangfolge und Kandidatengrenze wie die bisherige Planung.
Sie passt keine Koeffizienten an.

```java
var kalibrierung = new ResidualCalibration(kalibrierEingaben, kalibrierZielwerte);
var vorbereitet = ergebnis.calibrateMeasurementDesign(kalibrierung, 0.05, 16);
var plan = vorbereitet.designMeasurement(erreichbareEinstellungen, 0.02);
// Die Residuen werden einmal für diesen Fit berechnet, auch bei weiteren Menüs.
var residuen = vorbereitet.residuals();
```

`ResidualCalibration` liegt in `de.regelsuche.math.algorithms.scientific` und
kopiert sämtliche Eingabearrays. Die nichtleeren Zeilen müssen endlich sein und
dieselbe Dimension wie der Fit besitzen. Der Aufrufer hält diese Beobachtungen
aus dem ursprünglichen Training und späteren bezahlten Beobachtungen heraus.
Die API kann die Herkunft numerischer Zeilen nicht beweisen. Unterschiedliche
Aufnahmen bei denselben Eingabekoordinaten können getrennte Beobachtungen sein.

Jede Formel erhält ihren eigenen Radius: maximales beobachtetes
Kalibrierresiduum plus zukünftige Messunsicherheit. Die Addition rundet bei
Bedarf nach außen. Da das Kalibrierresiduum bereits Messrauschen enthalten
kann, ist diese Summe bewusst konservativ. Ein nichtendlicher Kalibrierwert
eines Prädiktors oder ein überlaufendes Residuum blockiert den trennenden
Vorschlag für die gesamte betrachtete Kandidatenliste. Der betreffende Rivale
bleibt in `residuals()` mit Fehlerstatus sichtbar. Eine undefinierte Vorhersage
oder eine überlaufende Radiensumme an einem angebotenen Punkt verhindert einen
Vorschlag an diesem Punkt.

Bei unterschiedlich breiten Intervallen zählt zunächst deren größte gemeinsame
Überlappung, dann die Zahl getrennter Paare und schließlich die größte Lücke.
Berührende Endpunkte überlappen. Endpunkte und Lücken werden für die gegebenen
Binary64-Werte exakt verglichen, auch wenn ein Endpunkt außerhalb des endlichen
`double`-Bereichs liegt. Der vorhandene Aufruf ohne Kalibrierung behält seine
bisherige Auswahlrechnung einschließlich seiner Behandlung numerischer Nähe.

Die fertige Messung speichert Vorhersagen und Radien gemeinsam.
`prediction.absoluteError()` liefert den jeweiligen Gesamtradius;
`measurement.absoluteError()` dessen Maximum. `compatibleWith(observed)`
verwendet die individuellen gespeicherten Grenzen, ohne einen Prädiktor erneut
auszuführen. Die Variante mit ausdrücklicher tatsächlicher Fehlerschranke
ersetzt weiterhin **alle** gespeicherten Gesamtradien durch diese gemeinsame
Schranke, also auch den Kalibrieranteil.

Im bestehenden aktiven SDK-Ablauf wird dieselbe feste Kalibriermenge nach jedem
Nachfit neu ausgewertet:

```java
var mitKalibrierung = optionen.withResidualCalibration(kalibrierung);
var verlauf = RegelsucheDiscovery.runEquationExperiment(
    trainingsEingaben, trainingsZielwerte, menue, kostenbudget,
    mitKalibrierung, beobachte);
```

Die zukünftige Messunsicherheit bleibt das Maximum aus Instrumentauflösung und
dem eingestellten Vielfachen der gepoolten bisherigen Wiederholungsstreuung.
Die Residuen werden einmal pro Fit vorbereitet und für alle Angebote dieses
Schritts verwendet. Kalibrierziele gelangen weder in den Fit noch in das
Beobachtungsorakel. Kostenbudget, Explorationskauf bei fehlender Trennung und die
separate ausdrücklich gesetzte Bestätigungstoleranz bleiben bestehen. Eine
Enthaltung der Planung bedeutet daher weiterhin, dass der aktive Loop seine
bisherige gleichverteilte Exploration verwenden kann.

Die Radien sind empirische Angaben aus der Kalibrierung. Sie garantieren keine
Fehlergrenze an ungesehenen Punkten und bei wiederholter adaptiver Nutzung auch
keine Konfidenz- oder konforme Überdeckung. Der [vorab festgelegte kleine
Vergleich](measurement-residual-calibration-20261214/protocol.md) prüft
Modellabweichung, exakte Modellkontrollen, unzureichende Kalibrierung und einen
vorhandenen kleinen Pendelfrequenzbestand. Er wertet die historischen
Chemiebeobachtungen unten nicht neu.

## Eine spätere Zeitspanne oder eine neue Versuchsbedingung auswerten

Die normale gruppierte Suche hält anhand von `seriesIds` ganze Serien für die interne Validierung zurück. Sind bereits angepasste Gleichungen und zusätzliche, bislang unbenutzte Beobachtungen verfügbar, kann man sie ohne erneute Parameterschätzung vergleichen. Eine Block-ID fasst Beobachtungen desselben Zeitintervalls oder derselben Versuchsbedingung zusammen.

```java
var bewertungen = ergebnis.validateOnBlocks(neueEingaben, neueZielwerte, blockIds);
var auswahl = BlockValidation.selectIncludingDiscovery(bewertungen);
auswahl.ifPresent(wahl -> System.out.println(wahl.equation().model().expression()));
```

`BlockValidation` liegt in `de.regelsuche.math.algorithms.scientific`. Pro Block gehen die größten `ceil(sqrt(n))` symmetrischen relativen Fehler in den Mittelwert ein. Der Nenner ist das Maximum der Beträge von Vorhersage und Messung. Stimmen beide bei null überein, ist der Fehler null. Die Rangfolge nach `validateOnBlocks` minimiert den schlechtesten Block und bewahrt bei Gleichstand die Trainingsrangfolge. `selectIncludingDiscovery` berücksichtigt zusätzlich die beiden ursprünglichen internen Validierungsfehler. Die neuen Blöcke dienen der Auswahl. Für eine unabhängige Erfolgsmessung sind weitere Testbeobachtungen nötig.

## Zeitlich zurückgehaltene Blöcke auf 36 Chemieaufgaben

Der Versuch verwendet die vier festgelegten Trainingsziehungen der [öffentlichen 240er-Datenrevision](scientific-equation-discovery.md) und das ausdrücklich fixierte Suchprofil aus PR #1489. Der Gesamtumfang beträgt jeweils höchstens 1.024 Trainingszeilen. Die Zeit ist die erste Eingangskoordinate dieser 36 Aufgaben. Alle Aufgaben verwenden dasselbe Verfahren. Die neuesten 25 % je Ziehung werden in zwei aufeinanderfolgende Validierungsblöcke geteilt. Die übrigen 75 % gehen in einen gemeinsamen Suchlauf. Ein separater Vergleichslauf erhält alle Trainingszeilen. Jede Formelwahl eines Durchlaufs steht vor der Prüfung der externen Zielwerte für alle 36 Aufgaben fest. Eine Aufgabe zählt genau dann als Treffer, wenn dieselbe Formel an jedem externen Punkt innerhalb und außerhalb des Trainingsbereichs den maximal zulässigen relativen Fehler von 10 % einhält.

| Trainingsziehung | Relative Auswahl mit allen Zeilen | Relative Auswahl aus dem früheren Abschnitt | Auswahl nur auf den beiden späteren Blöcken | Auswahl mit ursprünglicher und zusätzlicher Validierung |
|---:|---:|---:|---:|---:|
| 41871 | 30 | 22 | 19 | 24 |
| 121 | 30 | 23 | 18 | 23 |
| 2025 | 30 | 22 | 20 | 26 |
| 777 | 29 | 20 | 18 | 24 |
| Summe | 119 | 87 | 75 | 97 |

Zusätzliche Validierungsblöcke verbessern die Auswahl zwischen denselben, bereits angepassten Modellen von 87 auf 97 Treffer bei 144 Aufgaben-Ziehungs-Kombinationen, wenn die beiden bisherigen Validierungsmengen weiter berücksichtigt werden. Die vollständige Suche auf allen Messungen hat den besseren Gesamterfolg. Das gezielte Zurückhalten eines erheblichen Teils knapper Trainingsdaten ist auf diesen Aufgaben also mit einem messbaren Verlust verbunden. Die vier Ziehungen je Aufgabe verwenden dieselben externen Testdaten.

## Gezielte Einzelmessung auf denselben Chemietrajektorien

Ein zweiter Vergleich hält dieselben früher angepassten Modelle fest und erlaubt zusätzlich höchstens **einen** Zielwert aus den etwa 256 späteren Trainingszeilen. Diese bereits verfügbaren Zustands-/Zeitpaare sind die einzigen erreichbaren Einstellungen des Versuchs. Die Planung erhält nur ihre Eingangskoordinaten. Eine gleichverteilte Kontrollwahl verwendet den ersten späteren Punkt in der zuvor zufällig permutierten Zeilenfolge. Beide Verfahren vergleichen höchstens 16 ausreichend validierte Kandidaten (beide NMSE höchstens 0,05). Die für diesen Versuch angenommene absolute Toleranz ist ein Hunderttausendstel des größten Zielbetrags im früheren Abschnitt. Sie bezeichnet eine angenommene Gesamtgenauigkeit, deren Einhaltung durch die Formeln empirisch geprüft wird.

Nach einer empfohlenen Messung gewinnt der erste mit dem neuen Zielwert verträgliche Kandidat in Trainingsrangfolge. Unterbleibt eine Empfehlung oder ist keine Formel verträglich, bleibt die reguläre Wahl aus den früheren Beobachtungen bestehen.

| Trainingsziehung | Regulärer Kandidat aus dem früheren Abschnitt | Ein zufälliger späterer Messpunkt | Ein gezielt ausgewählter späterer Messpunkt |
|---:|---:|---:|---:|
| 41871 | 21 | 22 | 22 |
| 121 | 19 | 20 | 19 |
| 2025 | 21 | 21 | 21 |
| 777 | 19 | 20 | 19 |
| Summe | 80 | 83 | 81 |

Bei 77 gezielten Empfehlungen lagen die Prognosen der betrachteten Modelle weit genug auseinander. In 70 dieser Fälle war der tatsächlich gemessene Zielwert mit keiner der angebotenen Vorhersagen innerhalb der angenommenen Toleranz verträglich. Die Auswahl an physisch zugänglichen Punkten, die strenge absolute Toleranz und die Qualität der extrapolierten Modelle begrenzen hier den Erkenntnisgewinn. Die frei variierbaren Sensorbedingungen des kontrollierten Versuchs unterscheiden sich von diesen Messungen auf bereits aufgezeichneten Trajektorien. Der Modus bleibt eine explizite Messplanung. Unter den vorab gewählten Einstellungen brachte er gegenüber dem zufälligen Vergleichspunkt keinen allgemeinen Vorteil.

Bei `crk9` und `crk27` erfüllt die Auswahl mit der zusätzlichen Blockvalidierung in der Hauptziehung nur den externen Test im bisherigen Bereich. Die Extrapolationsprüfung verfehlt sie bei beiden Aufgaben. Die bisherige relative Auswahl der vollständig trainierten Vergleichsvariante trifft bei `crk27`.

[Alle 144 Aufgaben-Ziehungen](scientific-equation-discovery/discrimination/decisions.tsv) · [Alle Einzelmessungen](scientific-equation-discovery/discrimination/measurements.tsv). Die Entscheidungen enthalten je zwei Bits in der Reihenfolge ID und OOD. Die Einzelmessungen geben den Index im angebotenen Menü, die Zahl geprüfter Formeln und den verbleibenden Kandidatenbestand nach der Messung an. Ein Index von −1 steht für eine Enthaltung.

## Prädiktoridentität am 13. Dezember 2026

**Hypothese.** Die bereits vorhandene native Beschreibung kann verhindern, dass
gleiche Anzeigetexte verschiedene ausführbare Hypothesen verdecken oder bloße
Umbenennungen das Kandidatenlimit verbrauchen. Das ist eine Vertragshypothese,
keine Behauptung über einen zusätzlichen Wettbewerbserfolg.

**Umsetzung.** `DiscriminatingMeasurement` verwendet
`ScientificNativeProgram.tree()` als kanonischen Schlüssel. Die begrenzte native
Darstellung besteht bereits und erhält die ausgeführten Operationen, ihre
Reihenfolge, Guards und Binary64-Literalbits. Es gibt keine algebraische
Normalisierung und keinen neuen Messplanungseinstieg. Fehlt diese Beschreibung,
werden ausschließlich gleiche Auswerterobjekte zusammengefasst. Die erste
ausreichend validierte Hypothese jeder Gruppe behält ihre Trainingsrangfolge;
das Kandidatenlimit gilt danach. Beide Holdoutgrenzen, Messfehlerintervalle und
die Bewertung erreichbarer Einstellungen bleiben erhalten.

**Befund.** Am Produktstand `f7f57246` scheitern sechs der sieben neuen
Regressionen: Vier erwarten einen Messvorschlag, der wegen der textbasierten
Zusammenfassung fehlt, und zwei erwarten drei statt zwei erhaltene Prädiktoren.
Der unveränderte siebte neue Test prüft Validierungsfilter und Kandidatenlimit
vor der Vorhersage. Nach der Korrektur bestehen alle elf Tests dieser Klasse
sowie siebzehn bestehende Nachbarprüfungen. Der reguläre Java-25-Maven-Lauf führt
auch die vorhandene strenge Produktions- und Testkompilierung aus.

| Lauf | Prüfungen | Assertion-Fehler | Testfehler | Ausgelassen |
| --- | ---: | ---: | ---: | ---: |
| Neue Regressionen und bestehende Messplanung, Produkt vor der Korrektur | 11 | 2 | 4 fehlende Messvorschläge | 0 |
| Dieselbe Klasse nach der Korrektur | 11 | 0 | 0 | 0 |
| Zusätzlich: Wiederholungsstreuung/Kostenauswahl, native Programme und Verbraucherfähigkeiten | 17 | 0 | 0 | 0 |

Die Kontrollen unterscheiden native Prädiktoren trotz gleicher Beschriftung,
fassen gleiche native Bäume trotz verschiedener Beschriftung zusammen und
erhalten andere Operationsreihenfolgen, Guards und die beiden Nullvorzeichen.
Opake Funktionen bleiben bei gleicher Beschriftung getrennt; die gemeinsame
Auswerterinstanz wird nur einmal prognostiziert. Ein weiterer Test verlangt,
dass unzureichend validierte oder hinter dem Kandidatenlimit liegende
Prädiktoren überhaupt nicht ausgeführt werden.

Der erste Offline-Start endete bereits vor der Kompilierung, weil
`maven-enforcer-plugin:3.6.3` noch nicht im lokalen Cache lag. Er ist ein eigener
Einrichtungsfehler und kein roter Regressionstest. Der folgende reguläre Lauf
beschaffte die unveränderten Abhängigkeiten; die Prüfung nach der Korrektur lief
offline. [Einrichtungslog](measurement-predictor-identity-20261213/bootstrap-offline.log.gz),
[roter Lauf](measurement-predictor-identity-20261213/before.log.gz),
[grüner Lauf](measurement-predictor-identity-20261213/after.log.gz) und
[Quell- und Logbindung](measurement-predictor-identity-20261213/evidence.json)
halten diese Versuche getrennt fest.

**Folgerung.** Die bestehende Messplanung arbeitet nun mit den tatsächlich
beschriebenen Prädiktoren statt mit ihren Namen. Gleichheit an endlich vielen
Messstellen beweist weiterhin keine Modellgleichheit. Verschiedene opake
Auswerter können denselben mathematischen Zusammenhang darstellen; dafür gibt
es hier keinen Gleichheitsbeleg. Der Test betrifft die übergebene Rangliste,
nicht mögliche Zusammenfassungen in vorgelagerten Suchfamilien. Es wurden
weder Chemie- noch DiscoverPhysics-Daten neu gewertet, keine zusätzliche
Messkampagne ausgeführt und kein Laufzeitvorteil gemessen. Die bestehenden
empirischen Ergebnisse und ihre Einschränkungen bleiben bestehen.

## Reproduktion

### Gezielte Vertragsprüfung

Mit Java 25 und Maven 3.9.9 oder neuer aus der 3.x-Linie im vollständigen
Checkout:

```sh
mvn --batch-mode --no-transfer-progress -pl regelsuche-math-algorithms -am \
  -Dtest=DiscriminatingMeasurementTest,ExperimentMathTest,ScientificNativeProgramTest,EquationModelCapabilitiesTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Die Option für nicht vorhandene Testnamen gilt den vorgelagerten Reaktormodulen;
die vier genannten Klassen müssen im Mathematikmodul tatsächlich ausgeführt
werden. Der dokumentierte Lauf zählt dort 28 Tests ohne Auslassungen.

### Historischer Chemie-Vergleich

Die [Datenaufbereitung](scientific-equation-discovery.md#reproduktion) erzeugt je Trainingsziehung ein eigenes Verzeichnis. Der folgende Maven-Aufruf erwartet die bereits aufbereiteten Ziehungen 41871, 121, 2025 und 777. Die Dateien `models.tsv`, `measurements.tsv` und `scores.tsv` enthalten die vollständigen Entscheidungen und Einzelwerte je Lauf.

```bash
for seed in 41871 121 2025 777; do
  mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificBlockedBenchmarkTest \
      -Dsurefire.failIfNoSpecifiedTests=false \
      -DscientificBlockedData="$PWD/target/scientific-data/$seed" \
      -DscientificBlockedOutput="$PWD/target/scientific-blocks/$seed"
done
```
