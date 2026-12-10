# Gepaarte Allokationsauswahl für bereits geprüfte Programme

`PairedAllocationSelection` verallgemeinert die vorhandene bilineare
Backendauswahl auf beliebige bereits geprüfte Kandidatentypen. Der
Auswahlalgorithmus bleibt derselbe: fünf Paare mit wechselnder
Ausführungsreihenfolge; mindestens vier strikt kleinere Bytezahlen wählen
den Vorschlag, sonst bleibt die Referenz. Identische Programme benötigen
keine Proben. Der bisherige Einstieg
`BilinearProgramSdk.chooseByMeasuredAllocation` delegiert an diesen einen
gemeinsamen Algorithmus, sobald ein Messvergleich verschiedener Schedules
nötig ist.

Die gemeinsame Implementierung liegt in `math.algorithms.planning` neben
`BoundedPlanSelection`. Sie verwendet dessen vorhandene Budgetinfrastruktur
`CertificateWork`. Das Modul `measurement-core` enthält photometrische
Planung, aber keinen entsprechenden Vergleichsalgorithmus; eine zusätzliche
Ledgerimplementierung oder eine Rückabhängigkeit dieses Moduls ist nicht
erforderlich.

## Voraussetzungen und Entscheidungsregel

Der Aufrufer liefert eine Referenz und einen Vorschlag, deren fachliche
Gleichwertigkeit bereits geprüft wurde. Die Messauswahl beweist diese
Gleichwertigkeit nicht. Der generische Typ kann etwa einen kompilierten
Potenzplan, ein bilineares Programm oder einen geprüften Tabellenplan
enthalten. Der Aufrufer bindet die Messungen an dieselbe Backendkonfiguration,
gleich große äquivalente Eingabestapel und dieselbe Aufwärmregel.

Die zehn Aufrufe erfolgen in dieser Reihenfolge:

```text
Referenz, Vorschlag; Vorschlag, Referenz; Referenz, Vorschlag;
Vorschlag, Referenz; Referenz, Vorschlag
```

Ein Gleichstand ist kein Sieg des Vorschlags. Die Regel benutzt die Zahl
strikter Siege und keine ungesicherte Mittelwertannahme. Sie ist eine
endliche empirische Auswahlregel, kein Signifikanztest und kein Beweis
eines Vorteils auf anderen Eingaben oder Backends. Mit `identicalPlans=true`
bestätigt der Aufrufer, dass beide Angebote dasselbe Programm ausführen;
nach erfolgreicher Budget- und Abbruchprüfung gibt der generische Einstieg
die Referenz ohne Callback zurück.

## Kern und SDK

Der Kern stellt bereit:

```java
PairedAllocationSelection.choose(
        baseline, proposed, identicalPlans, probe, limits, cancellation);
```

Ein zusätzlicher Overload nimmt vor `limits` einen expliziten
`maximumCandidates`-Wert an. Das SDK reicht
`OptimizationBudget.maximumCandidates()` über diesen Overload weiter:

```java
PairedAllocationSdk.choose(
        baseline, proposed, identicalPlans, probe, budget, cancellationToken);
```

`PairedAllocationSdk` liegt in `de.regelsuche.sdk.optimization`. Es enthält
keine eigene Mess- oder Auswahlentscheidung. Der Callback hat die Form:

```java
PairedAllocationSelection.Measurement measure(
        T candidate, IterationLimits remaining, BooleanSupplier cancellation);
```

`Measurement(allocatedBytes, work)` enthält die beobachteten Bytes und die
vollständige verbrauchte modellierte Arbeit der Probe. Eine negative Bytezahl
bedeutet, dass die Messung nicht verfügbar ist. Negative Arbeit oder ein
Bericht oberhalb des gelieferten Restlimits wird abgewiesen. Der Callback
muss die Frist, den Abbruch und seine Arbeits- und Speichergrenzen kooperativ
einhalten. Die API kann beliebigen externen Code nicht gewaltsam unterbrechen.

Die eine Frist und der eine Arbeitsetat decken alle zehn Proben ab.
Nach einem normalen Callback-Rücksprung wird dessen bereits verbrauchte
Arbeit vor einer möglichen Abbruchmeldung gebucht. Stoppt ein Callback mit
`CertificateWork.Stop`, ohne einen Arbeitsbericht zurückzugeben, wird seine
gesamte angebotene Restarbeit konservativ belastet. Die Verwaltung reserviert
64 strukturelle Zellen; der Callback erhält die übrige Zustandskapazität.
Diese Zellenzahl ist kein gemessener Heapbytewert.

`Result<T>` enthält `value()`, die unveränderlichen vollständigen
`samples()`, `complete()`, `reason()` und `work()`. Nach allen fünf Paaren
lautet der Grund `MEASURED_PROPOSED` oder `MEASURED_BASELINE`; identische
Programme liefern `IDENTICAL_PLANS`. Bei fehlender Messung, Arbeits-,
Zustands- oder Zeitgrenze, Abbruch oder unzureichendem Kandidatenlimit bleibt
`value()` leer und `complete()` ist falsch. Fertige Paare bleiben für die
Auswertung erhalten. Aus einem unvollständigen Messsatz wird kein Gewinner
abgeleitet. Ein Aufrufer kann dann separat seine bereits geprüfte Referenz
ausführen.

## Bestehender bilinearer Einstieg

Die alte `ToLongFunction`-Signatur, ihr Rückgabetyp `AllocationChoice`, die
Paarreihenfolge, die Vier-Siege-Regel und das leere Ergebnis bei fehlender
Messung bleiben erhalten. Der Identitäts-Fastpath vergleicht wie bisher
die vollständigen Schritt- und Ausgabelisten. Stimmen beide überein, gibt
er die direkte Referenz ohne Messcallback zurück, auch wenn der aufrufende
Thread bereits unterbrochen ist. Das Interruptflag bleibt dabei erhalten.

Bei verschiedenen Schedules beachtet der delegierte Messvergleich
Thread-Interrupts vor und nach dem Callback und liefert bei Abbruch keinen
Gewinner. Der frühere Messpfad prüfte dieses Flag nicht; für diesen Fall
wird keine vollständige Verhaltensparität behauptet. Der Adapter zählt
einen Verwaltungsaufruf je Callback. Er kennt die innere Arbeit des alten
Callbacks nicht und führt dafür keinen neuen kooperativen Messvertrag ein.
Für einen ausdrücklich budgetierten Consumer steht der generische
SDK-Einstieg zur Verfügung.

## Prüfung und empirische Grenzen

Die Kernprüfungen kontrollieren null, drei, vier und fünf Siege, die genaue
Aufrufreihenfolge, Gleichstände, identische Pläne ohne Messungen, fehlende
Messwerte, gemeinsam verbrauchte Restbudgets, verspäteten Abbruch, ungültige
Arbeitsberichte, Zustandsgrenzen und Kandidatenlimits. Die SDK-Prüfung
vergleicht Entscheidung, Identität des gewählten Objekts, vollständige
Messspuren und Arbeit mit dem direkten Kernaufruf. Die bestehende bilineare
Regression prüft ihre bisherige öffentliche Signatur sowie den
Identitäts-Fastpath bei bereits gesetztem Interrupt: direkte Referenz,
keine Probe und erhaltenes Flag. Dieselbe Kontrolle verlangt bei
verschiedenen Schedules eine Enthaltung ohne Probe; ein `finally`-Block
bereinigt das Interruptflag des Testthreads.

Diese Tests verwenden kontrollierte Messberichte und behaupten keine neue
Laufzeit- oder Allokationsersparnis. Der frühere
[vollständige Bouncy-Castle-Vergleich](../../research/benchmarks/bilinear-integer-selection/consumer/README.md)
belegt einen konkreten Grund für die Referenzoption: Die dort geprüfte
Drei-Produkte-Formel benötigte im vollständigen Wurzelaufruf mehr Bytes und
wurde deshalb nicht gewählt. Die historischen Zahlen bleiben an diesen
Versuch gebunden.

```sh
mvn -pl regelsuche-optimization-sdk -am test \
  -Dtest=PairedAllocationSelectionTest,PairedAllocationSdkTest,BilinearProgramSdkTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```
