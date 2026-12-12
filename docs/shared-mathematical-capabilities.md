# Gemeinsame mathematische Fähigkeiten

Diese Entwicklerreferenz beschreibt die im Dezember 2026 aus den SDKs
verlagerten Verfahren. Interne Aufrufer verwenden dieselben fachlichen
Implementierungen ohne SDK-Abhängigkeit. Die numerische SDK-Revision 2
vereinheitlicht Konfiguration und aktive Ergebnisverträge; aktuelle Aufrufer
verwenden die [neuen Signaturen](discovery/sdk-integration-review-20261212.md).

## Zuständigkeiten und Aufrufe

| Verantwortung | Gemeinsame Implementierung | Äußerer Adapter |
| --- | --- | --- |
| Additionsketten für feste Exponenten, unabhängige Prüfung und Inversenwiederverwendung | `math.algorithms.power.FixedPowerOptimizer`, `FixedPowerVerifier`, `UnitInverseReuseOptimizer`, `UnitInverseReuseVerifier` | Gleichnamige Typen im Optimization-SDK |
| Verifizierte DAG-Kompilation mit wiederverwendeten Speicherplätzen und generische Ausführung | `math.algorithms.power.CompiledPower` | `FixedPowerVerifier.compile`; der vollständige PowerTrial-Verbraucher verwendet diesen Einstieg |
| Auswahl vollständiger Folgenprognosen und Export des tatsächlich gewählten Modells | `discovery.scientific.SequenceDiscovery` | `sdk.discovery.SequenceDiscovery` |
| Minimax-Messplanung und exakte Referenzrekurrenz | `math.algorithms.sequence.SequenceMeasurementPlanner`, `PolynomialRecurrenceReference` | `SequenceMeasurementPlanning` und DLMF-Quellenadapter |
| Budgetierte Käufe, erneute Anpassung und Bestätigungsstopp | `discovery.scientific.ActiveEquationExperiments` | `sdk.discovery.RegelsucheDiscovery.runEquationExperiment` und `runEquationExperimentUntilConfirmed` |
| Informationsgewinn pro Kosteneinheit und gepoolte Streuung wiederholter Einstellungen | `math.algorithms.scientific.OfferSelection`, `PooledRepeatNoise` | Vom Discovery-Dienst verwendet |

Alle Paketnamen in der Tabelle beginnen mit `de.regelsuche.`. Die Module
behalten ihre bisherigen Maven-Abhängigkeitsrichtungen. Insbesondere erhält
Search keine Kante zu Math Algorithms; das Mathematikmodul verwendet bereits
Search. Quellenmetadaten werden oberhalb der neutralen Mathematik adaptiert.

## Interne Verwendung

### Modulare Potenzen

`SharedPowerEvaluation.evaluateWithFixedPowers` führt die POWER-Schritte
eines bestehenden modularen Plans mit einer expliziten Fensterbreite von
eins bis sechs aus. Synthese, unabhängige Prüfung, Kompilation und Ausführung
teilen sich das äußere Arbeits- und Speicherbudget. Die modulare
Gruppenvoraussetzung wird weiterhin geprüft. Nach einer erfolgreich
berechneten Inversen von `x^k` kann ein späterer Schritt die Inverse von `x`
mit dem unabhängig geprüften Wiederverwendungssatz bestimmen.

Die generische Potenzimplementierung setzt lediglich die expliziten
Monoidgesetze voraus. Der modulare Aufrufer hat engere Bedingungen; diese
werden nicht in die allgemeine Implementierung übertragen. Der Aufrufer von
`CompiledPower.execute` liefert reine, totale Multiplikation und Quadrierung
sowie Identität und Basis. Die Quadrierung muss der Multiplikation eines
Elements mit sich selbst entsprechen. Teure Einzeloperationen bleiben
Verantwortung dieses Algebraadapters; Abbruch wird zwischen Schritten geprüft.

`SharedPowerEvaluation.evaluate` behält seinen bisherigen Standardpfad.
Die explizite Variante belegt Wiederverwendung und Budgettreue; sie ist kein
pauschaler Geschwindigkeitsgewinn. Synthese und Kompilation haben Kosten.
PowerTrial verwendet denselben Compiler mit spezialisierten Feldoperationen
und trainierten Profilen. Frühere Benchmarkzahlen bleiben an den früheren
Quellstand gebunden.

### Folgen und Zusatzmessungen

`SequenceMeasurementWorkflow.plan` passt das gemeinsame Portfolio an,
berechnet eine vollständige Prognose und bewertet angebotene Zusatzabfragen
gegen alle gelieferten Kandidaten. Das bestehende
`LinearRecurrenceSequenceDomain.planMeasurement` bietet diesen Ablauf aus
dem beobachteten Präfix an. Sein eingefrorener Prüfdatensatz wird weder an
Portfolio noch Messplanung weitergegeben.

Eine fehlende oder unaufgelöste Prognose erzeugt keine künstlich gute
Trennung. Die Auswahl minimiert zunächst die größte verbleibende
Hypothesengruppe, dann Kosten, Messstelle und Index. Der neutrale
Referenzvertrag kennt keine DLMF-Familiennamen. Prognosen und
Messempfehlungen bleiben empirisch; ein separat geprüfter Export begründet
nur die jeweils ausgewiesene mathematische Aussage.

### Aktive Versuchsreihen

Die Anwendung bietet den Befehl:

```text
domains experiment TRAIN.csv MENU.csv BUDGET SEED
```

Beide Dateien enthalten numerische CSV-Zeilen ohne Kopfzeile. Training ist
`x0,...,xN,y`; das Menü ist `x0,...,xN,cost,absoluteError,reading`.
Kosten sind positive Ganzzahlen, die absolute Fehlergrenze ist endlich und
nicht negativ. Das Menü enthält vorab bereitgestellte Beobachtungen. Eine
Beobachtung wird erst bei ihrem Kauf numerisch eingelesen und an den Fitter
weitergegeben. Der Adapter zeigt die gekauften Menüpositionen, Kosten,
beobachteten Werte und die vorher eingefrorenen Prognosen samt Formeln an.

Der Dienst ist auch direkt mit einem vom Aufrufer bereitgestellten
Beobachtungs-Callback verwendbar. Er ruft diesen genau einmal je Kauf auf.
Das SDK bewahrt dabei die Identität des ursprünglich angebotenen Objekts.
Beim bestätigenden Kauf liefert `RegelsucheDiscovery.runEquationExperimentUntilConfirmed`
das vorhergesagte Modell zurück, ohne es mit der bestätigenden Beobachtung erneut anzupassen.
Zufalls- und gezielte Auswahl behalten die bisherige Seed- und Ziehungsfolge.

## Prüfung und Reproduktion

Voraussetzung ist Java 25 und Maven ab der im Root-POM angegebenen
Mindestversion. Für native LODA-Tests zusätzlich `LODA_BIN` auf das vorhandene
ausführbare LODA setzen. Aus dem Repository-Stamm:

```bash
mvn -pl regelsuche-discovery-sdk,regelsuche-optimization-sdk -am test \
  '-Dtest=*Power*Test,*InverseReuse*Test,Sequence*Test,Radix*Test,StepDifferenceProductTest,*RecurrenceReference*Test,LinearRecurrenceSequenceDomainTest,*DelayedLinear*Test,*Interleaved*Test,*SparseImplicit*Test,ExperimentMathTest,ActiveExperimentServiceTest,ActiveExperimentParityTest,ActiveEquationExperimentsTest,ActiveExperimentCommandTest' \
  -Dsurefire.failIfNoSpecifiedTests=false

mvn -pl regelsuche-quality -am test \
  -Dtest=MathematicalCapabilitiesArchitectureTest \
  -Dsurefire.failIfNoSpecifiedTests=false

mvn -pl app -am test -Dtest=ActiveExperimentCommandTest \
  -Dsurefire.failIfNoSpecifiedTests=false

java regelsuche-core/src/test/java/de/regelsuche/docs/StrategyCodeReferences.java --check
```

Der erste Reaktor enthält keinen App-/Persistenzadapter. Die fünf
Architekturtests prüfen tatsächliche Maven-Kanten und innere Quellen. Die
direkten Tests prüfen Grenzen, Abbruch, mathematische Voraussetzungen,
unvollständige Prognosen, Auswahlreihenfolge, Beobachtungszugriff und Parität
der SDK-Fassaden. Der App-Test prüft zusätzlich die Befehlsverdrahtung.
Der vollständige Verbraucher ist mit dem vorhandenen
[PowerTrial-Reproduktionsskript](../research/benchmarks/bilinear-integer-selection/consumer/public-power/README.md)
ausführbar. Diese gezielten Prüfungen ergänzen die regulären CI-Gates.

### Geprüfter Stand vom 7. Dezember 2026

Die gemeinsame Implementierung wurde nach der unabhängigen Gesamtprüfung
und deren Korrekturen erneut mit Java 25 geprüft:

| Prüfung | Ergebnis |
| --- | --- |
| Betroffener Maven-Reaktor einschließlich App, beider SDKs und Quality | 22 Module erfolgreich; 214 ausgewählte Tests, davon 213 bestanden und ein externer Vergleichstest übersprungen; keine Fehler |
| Maven- und bestehende App-Architekturprüfungen | Alle 19 Tests bestanden |
| Direkte und SDK-Aufrufe, Modul- und CLI-Integration | In der gemeinsamen Testauswahl bestanden |
| Native LODA-Ausführung | Mit vorhandenem `LODA_BIN` ausgeführt |
| Strikte Kompilierung | Alle 47 geänderten Java-Dateien mit `-Xlint:all -Werror` geprüft; die sechs abschließend korrigierten Dateien erneut ohne Warnungen kompiliert |
| Vollständiger PowerTrial-Verbraucher am abschließenden Quellstand | Drei Trainings-/Replay-Paare erfolgreich; alle unabhängigen Wurzelprüfungen bestanden; drei Profile wählten Fensterbreite fünf |
| Strategieverweise | Aktualisiert und mit dem Repository-Prüfer bestätigt |

Der übersprungene `ScientificOutputPowerBenchmarkTest` benötigt die externe
Eingabe `scientificOutputPowerData`. Er ist kein Architektur- oder
Verlagerungstest. Die PowerTrial-Prüfung verwendete den gepinnten
Bouncy-Castle-1.85.2-Binärcode und die vorhandene Quelldatei mit dem vom
Reproduktionsskript verlangten SHA-256. Der Lauf bestätigt hier Ausführung und
Profilwiederholung; aus ihm wird kein neuer Geschwindigkeitsgewinn abgeleitet.

Die lokale Auswahl ersetzt nicht die vollständigen gehosteten Produkt-,
Docker-, Release- und Freigabeprüfungen. Deren Status gehört zum jeweiligen PR.
