# Gestufte Komposition im laufenden Suchportfolio

## Wann sich die frühe Suche lohnt

Eine Nachsuche kann keine weitere Struktur prüfen, wenn die vorherigen Verfahren das Budget bereits verbraucht haben. `PortfolioWindow` reserviert deshalb Zeit vor der Inselsuche oder der Rekonstruktion. Das neue Fenster ist optional. Der Aufrufer kennt den bisherigen Zwischenstand und behält die Verantwortung für das restliche Portfolio.

## Verwendung

```java
var plan = CompositionPlan.standard(prior).withSimpleStart();
var stage = new PortfolioWindow(plan);
if (PortfolioWindow.canReallocate(x, allowanceNanos)) {
    var result = stage.allocate(x, y, predictions, expression, archive, allowanceNanos, cpuClock);
    // Charge result.elapsedNanos() even when no proposal was accepted.
    // Forward result.proposal() to the usual selection and validation.
} else {
    // Execute the existing portfolio without changing its time distribution.
}
```

`cpuClock` liefert die monoton wachsende CPU-Zeit des aufrufenden Threads in Nanosekunden. `predictions` und `expression` beschreiben denselben bisherigen Kandidaten auf den Trainingsdaten. `archive` enthält die verfügbaren Formelbäume. Die [gestufte Suche](composition-search.md) kann mit einem zuvor gelernten `CompositionPrior` oder mit `CompositionPrior.empty()` beginnen. Das Training gehört außerhalb des Aufrufs. Für den Kontrollarm dient `CompositionPlan.disabled()` im selben Fenster.

- Die Entscheidung über den Austausch verwendet nur Eingabewerte und Zeitbudget. Sie benötigt mindestens zehn Zeilen und acht Millisekunden. Bei kurzen eindimensionalen Inseln müssen mindestens 16 verschiedene Eingabestellen ohne Wiederholungen und 32 Millisekunden verfügbar sein. Damit bleiben in beiden Prüfmengen mindestens zwei Messpunkte. Bei wiederholten Eingaben könnte dieselbe Stelle sonst in Anpassung und Prüfung gelangen.
- Die frühe Komposition erhält höchstens ein Viertel der Zeit und höchstens acht Millisekunden. Bei bereits passendem Modell endet sie sofort. Das Verfahren legt auf dem Anpassungsteil eine Formel fest und prüft sie auf allen Zeilen einschließlich der beiden zurückgehaltenen Mengen aus `ValidationDesign`. Nur bei einer Abweichung von höchstens `1e-11 * abs(y) + 32 * ulp(y)` an jeder Stelle darf die Formel weitergegeben werden.
- Dem bisherigen Verfahren bleibt die ungenutzte Zeit. Bei der Inselsuche bleibt ein Viertel des Fensters bis maximal 16 Millisekunden für Abschlussarbeiten und den Übergang zu weiteren Schritten reserviert. Bei der Rekonstruktion sind es maximal 0,5 Millisekunden. Die Fristen sind kooperativ. Auch verworfene Arbeit zählt beim Abzug für die nächste Stufe.
- Bei `KEEP` bleibt der vorher verfügbare Stand erhalten. Eine geänderte Kandidatenliste erfordert eine neue Ausführung abhängiger Schritte innerhalb der verbleibenden Zeit. Der Aufrufer muss eine außerhalb der Frist fertiggestellte Antwort verwerfen.

## Stand vom 30. Dezember 2026

Der lokale Paarvergleich auf Basis des [gespeicherten Portfolios](https://github.com/carstenartur/Regelsuche/pull/1811) umfasste drei Reihen mit jeweils 10.000 ERBench-Aufgaben und 1.152 internen Blindaufgaben. Von 33.456 Fällen kamen 13.211 für den Austausch infrage. Unveränderte Schritte und ihre Kosten stammen aus den früheren Protokollen. Geänderte Suchfenster wurden in beiden Armen neu ausgeführt. Die direkte Gegenprobe vertauschte die Startreihenfolge.

| Reihe | Bisherige symbolische Treffer | Mit früher Komposition | Neu / verloren | Blind vorher und nachher |
| --- | ---: | ---: | ---: | ---: |
| 1 | 3.457 | 3.459 | 2 / 0 | 529 |
| 2 | 3.456 | 3.458 | 2 / 0 | 526 |
| 3 | 3.453 | 3.455 | 2 / 0 | 526 |

Die beiden Durchläufe bestätigten dieselben zwei zusätzlichen Aufgaben mit dem unveränderten Auswerter `metrics.recovery`. Eine davon hatte bereits die Nachsuche im Restbudget gelöst. Im ersten Durchlauf betrug der gemessene CPU-Aufwand einschließlich der übernommenen Zeiten 5.612,29 und 5.664,23 Sekunden bei denselben Obergrenzen je Aufgabe. Die Summe der Obergrenzen war 6.132,19 Sekunden pro Arm. Der Mehrverbrauch lag bei rund 0,93 Prozent.

Frühere Varianten verloren bei der Inselsuche Treffer, weil für nachfolgende Verfahren zu wenig Zeit blieb. Die Einschränkung auf geeignete Messreihen entstand bei dieser Untersuchung. Die wiederverwendeten Blindaufgaben erlauben daher nur eine Regressionsprüfung. Ein unabhängiger Nachweis für neue Formelfamilien und die private Ranglistenwertung steht aus. Die Standardkonfiguration bleibt unverändert.
