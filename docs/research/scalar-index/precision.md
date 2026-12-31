# Wann lohnt es sich, eine Näherung erneut zu prüfen?

Ein gutes Ersatzmodell mit vielen Koeffizienten kann die Suche vor einer einfacheren exakten Lösung beenden. Der optionale Präzisionsmodus ist für hochgenaue, nahezu rauschfreie Trainingsdaten gedacht. Bei Messrauschen kann die engere Toleranz unnötige Arbeit auslösen. Alle früheren Aufrufe behalten ihre bisherigen Schwellen.

## Aufruf

Der Aufrufer kennt die bisherige Formel und die verbleibende CPU-Zeit. Er zählt die Vorkommen nicht ganzzahliger Koeffizienten im vorhandenen Modell. Vorhersagen werden nur mit Trainingsdaten berechnet. Die Vorprüfung und der Export gehen vom selben Aufgabenbudget ab.

```java
if (GraphContinuation.warrantsPrecisionCheck(remainingCpu, fractionalCoefficients)) {
    double[] predictions = predictIncumbent(inputs);
    var search = ScientificSearch.builder()
            .graph(indexPlan)
            .cpuBudget(remainingCpuAfterPrediction())
            .workBudget(availableWork)
            .build();
    var next = GraphContinuation.proposePrecise(
            search, inputs, targets, Optional.of(predictions), fractionalCoefficients);
    // Keep the incumbent unless the proposal passes validation before the deadline.
}
```

Das Beispiel verwendet die [Indexkonfiguration](README.md) und anwendungsspezifische Funktionen für Vorhersage und Zeitmessung. Bei aufgebrauchtem Budget muss der Aufrufer vor dem Bau des neuen Suchauftrags abbrechen. Die Variante mit Zeitangabe erfordert vor der Berechnung der Vorhersagen mindestens 10 ms und mindestens vier nicht ganzzahlige Koeffizienten. Beide Schwellen wurden in dieser Untersuchung gewählt. Sie liefern keine Garantie für andere Laufzeitumgebungen.

Die engere Prüfung schützt Modelle, wenn die euklidische Fehlernorm höchstens das 1e−10-Fache der Norm des zentrierten Zielvektors beträgt. Zusätzlich schützt sie punktweise Übereinstimmung direkt, nach einer globalen Verschiebung oder nach Skalierung mit einer absoluten Toleranz von 1e−11 plus 1e−10 mal dem Betrag des Zielwerts. Bei direktem Aufruf ohne Vorfilter gilt unterhalb von vier Koeffizienten für den Normvergleich weiter die 5-Prozent-Schwelle. Keine dieser Prüfungen beweist die symbolische Gleichheit.

## Vergleich mit demselben Budget pro Aufgabe

Die folgenden Werte stammen aus dem früheren Versuch. Der [Vergleich vom 31. Dezember 2026](chain-20261231.md) zeigt die Messung der vier aufeinanderfolgenden Suchstufen nach der Aufteilung der Suchphasen.

Drei Messreihen mit jeweils 10.000 öffentlichen und 1.152 internen Aufgaben verwenden die gespeicherten Ergebnisse und CPU-Kosten der identischen Vorstufen. Von 2.413 Zeitfenstern mit mindestens 10 ms Rest erreichten 1.246 die nächste Suche. Die erneute Tiefensuche und der zusätzliche Index erhielten genau dieselben Aufträge und Zeitgrenzen. Nur eine rechtzeitige, auf sämtlichen Trainingszeilen geprüfte Formel durfte die bisherige Antwort ersetzen. Der Originalauswerter bewertete die Änderungen anschließend getrennt. Dies ist ein lokaler Vergleich auf wiederverwendeten Daten.

| Öffentliche Reihe | Bisheriger Index | Zusätzliche Tiefensuche | Zusätzlicher Index | Gewinn zum bisherigen Index | Verlust |
|---|---:|---:|---:|---:|---:|
| 1 | 3.563 | 3.575 | 3.589 | 26 | 0 |
| 2 | 3.554 | 3.565 | 3.581 | 27 | 0 |
| 3 | 3.564 | 3.574 | 3.590 | 26 | 0 |

Die 79 neuen Treffer verteilen sich auf 30 unterschiedliche Aufgaben. 22 davon gelingen in jeder Reihe. Die internen Aufgaben bleiben bei 529, 526 und 526 Treffern. Im Vergleich zum bisherigen Index gibt es weder bei der letzten rechtzeitigen Antwort noch bei strenger Fristwertung symbolische oder numerische Verluste. Die streng gewerteten öffentlichen Treffer steigen von 3.553, 3.539 und 3.549 auf 3.579, 3.566 und 3.575. Die drei Reihen bleiben deutlich unter 50 Prozent.

**Die beiden Alternativen ergänzen sich.** Im direkten Vergleich gewinnt der zusätzliche Index 17, 20 und 20 Treffer und verfehlt 3, 4 und 4 Treffer der zusätzlichen Tiefensuche. Eine nachträgliche Auswahl anhand der Referenzen wäre unzulässig. Die [paarweise Tabelle](precision.csv) enthält beide Richtungen des Trefferwechsels und die Zeitkonten. Die Kennungen index9, alt10 und safe10 bezeichnen den bisherigen Index, die zusätzliche Tiefensuche und den zusätzlichen Index.

Die tatsächlichen CPU-Zeiten betragen 6.038,12 s, 6.052,69 s und 6.052,25 s bei in Summe 6.132,19 s an Einzelgrenzen. 255, 257 und 257 Bearbeitungen überschritten ihre jeweilige Grenze. Keine verspätete Antwort wurde übernommen. Die Suche läuft in Java. Ein getrennter Aufrufer führt Vorprüfung und abschließende Kontrolle aus. Die Auswahl der Vorprüfung wurde mit identischen Eingabevektoren für alle 2.413 Fälle gegen Java geprüft. Einmaliges synthetisches Training, Aufwärmen, Einlesen und externe Auswertung werden separat behandelt.

**Grenze des Befunds.** Bei 42 der 79 neuen Treffer erreichte mindestens ein Teilprozess des Auswerters für die frühere Antwort in den ersten beiden Auswertungen seine Zeitgrenze. Bei den neuen Gewinnerformeln trat das nicht auf. Die alten Formeln sind damit nicht durchweg als mathematisch falsch ausgewiesen. Eine kürzere Vorfiltergrenze von 2 ms mit demselben Koeffizientenfilter gewann gegenüber dem bisherigen Index 37, 35 und 37 symbolische Treffer, verlor aber bei strenger Zeitwertung vier numerische Treffer, darunter einen internen.

Die unabhängige Nachprüfung mit zwei weiteren Durchgängen bestätigte alle 79 Gewinne. In insgesamt vier Durchgängen trat bei 48 früheren Antworten mindestens einmal eine Zeitüberschreitung im Auswerter auf. Ohne diese Paare bleiben 10, 11 und 10 zusätzliche Treffer. Keine neue Gewinnerformel war davon betroffen.
