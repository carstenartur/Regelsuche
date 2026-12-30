# Suche nach längeren Teilausdrücken

Die Tiefensuche ist eine optionale Variante der [Struktursuche](structure-search.md). Die öffentliche Auswahl der Funktionen und das Arbeitsbudget gelten für beide Varianten. Ein Aufruf mit `new StructurePlan(terms, 100)` behält sein bisheriges Verhalten. Durch `withDepth` wird für diesen Anteil stattdessen der folgende Algorithmus ausgewählt.

```java
var terms = SubtermPrior.train(2_000_000, 289036L);
var pairs = PairPrior.train(2_000_000, 731907L);
var plan = GraphPlan.standard(GraphPrior.empty())
        .withStructure(new StructurePlan(terms, 100).withDepth(pairs));
var search = ScientificSearch.builder()
        .graph(plan)
        .cpuBudget(java.time.Duration.ofMillis(20))
        .build();
var result = search.graphProposal(x, y);
```

Die beiden Modelle können über viele Aufrufe geteilt werden. Für eine neutrale Reihenfolge der Partner kann man `PairPrior.empty()` einsetzen. Die Suche selbst trainiert kein Modell. Das Beispiel nimmt eine rechteckige Matrix mit einer Beobachtung pro Zeile und dem zugehörigen Zielvektor an. Der Aufrufer setzt das Zeitfenster und prüft das verbleibende Budget einschließlich der Ausgabe.

## Auswahl der Zweige

1. **Tiefe reservieren.** Die Tiefe zählt Operationen ab Blatt. Der Start erhält bis zu 16 Prozent. Für die Ebenen zwei bis fünf liegen die kumulativen Grenzen bei 34, 47, 57 und 67 Prozent. Sie beziehen sich auf die verfügbare CPU- oder Laufzeit, die Erzeugungsarbeit und die Graphgröße. Ungenutzte Anteile stehen späteren Schritten zur Verfügung. Jede Ebene wählt aus den neuen Knoten der vorigen Ebene. Eine strikte Mindesttiefe ist bei Abbruch, leeren Ebenen, engen Grammatiken und kleinen Budgets unmöglich. Die Grenzen sind kooperativ, einzelne Arbeitsschritte können darüber hinauslaufen.
2. **Operanden systematisch kombinieren.** Nach der gezielten Auswahl durchläuft die Suche flache Paare mit wachsendem Abstand ihrer Knotennummern, einschließlich Selbstpaaren. Danach trifft jeder erreichbare tiefere Knoten auf Eingänge und kurze Ausdrücke. Subtraktion und Division berücksichtigen beide Richtungen. Die gemeinsame Wertetabelle prüft während der gesamten Suche abschließende Kombinationen.
3. **Zwei Schritte rückwärts.** Bis zur Grenze von 79 Prozent invertiert die Suche zwei aufeinanderfolgende Operationen. Als bekannte Operanden dienen bis zu 20 Eingänge, Eins und ausgewählte kurze Teilformeln zusammen. Die Suche berücksichtigt mehrere, aber nicht alle periodischen Zweige. Eine beschränkte Indexsuche liefert mögliche Anschlüsse. Die Vorwärtsrechnung prüft beide Operationen und deren Definitionsbereiche.
4. **Paare lernen.** Aus synthetischen Programmen entsteht eine Tabelle für gemeinsame lineare Vorhersage, Produkt, zentriertes Produkt, umgestellte Quotientenbeziehungen und Abhängigkeit der Partner. Gegenbeispiele ersetzen einen der beiden Operanden. Bei knappen Beobachtungen stützt sich die Bewertung auf gröbere Merkmalsgruppen. Sie steuert die Wahl eines Partners aus bis zu zwölf Kandidaten.
5. **Konkurrierende Pfade.** Die Auswahl lässt neben stark bewerteten Kandidaten Platz für andere Operationsfamilien. Bei einem passenden zusammengesetzten Modell können bis zu sechs verschiedene Kandidaten konkurrieren, innerhalb von 256 weiteren Graphknoten und des verbleibenden Budgets. Unter den auf allen Anpassungszeilen passenden Formeln gewinnt zuerst die kleinere und bei gleicher Größe die flachere. Unmittelbare Lösungen beim Anlegen der Blätter beenden die Suche frühzeitig. Die Bestätigung erfolgt erst nach dieser Entscheidung und löst keine weitere Wahl aus.

Die Suche markiert optional Knoten in einer auf den Aufruf begrenzten Spur. In der Stufendiagnose bedeutet `RANKED` eine explizite erneute Einzelbewertung und `CHOSEN` die Erweiterung über die ausgewählte Liste. Die systematische Kombination kann auch andere Knoten verwenden. `FINALIST` markiert den gewählten Kandidaten samt seinen Teilbäumen. Weder die Markierung noch das Suchverfahren benötigen eine Referenzformel.

Für eine verlässliche Messung müssen die bisherigen Antworten, ihr tatsächlicher Zeitverbrauch und die Obergrenze jeder Aufgabe erhalten bleiben. Eine neue Suche aus der Restzeit und eine Ersetzung der vorherigen Phase beantworten unterschiedliche Fragen. Wer beide Versuche auswertet, sollte Gewinne und Verluste einzeln nach Aufgabe und Messreihe vergleichen.

## Geschützte Fortsetzung

`GraphContinuation.propose` prüft die bereits vorliegenden Vorhersagen des bisherigen Modells auf den Trainingswerten. Der Aufrufer hat deren Berechnung und die vorigen Suchstufen bereits von seinem Restbudget abgezogen. Die Graphsuche kann dann bei hinreichend großem Rest den Vorschlag ergänzen. Ein leeres Ergebnis lässt die vorherige Antwort bestehen.

```java
var extra = ScientificSearch.builder().graph(plan)
        .cpuBudget(java.time.Duration.ofNanos(remainingCpuNanos))
        .workBudget(remainingWork)
        .build();
var candidate = GraphContinuation.propose(extra, x, y, java.util.Optional.of(predictions));
```

Der Schutz akzeptiert kleine Trainingsfehler, auch nach Korrektur eines globalen Offsets oder Skalenfaktors. Er überspringt außerdem sehr gute Näherungen mit einer Fehlernorm von höchstens einem Zehntausendstel der Norm der zentrierten Zielwerte. Die Prüfung beginnt ab sechs Millisekunden, die Graphsuche ab vier Millisekunden Restzeit nach der Prüfung. Für den Abschluss verbleibt ein Drittel des Rests bis höchstens fünf Millisekunden. Der Aufrufer muss eine externe Frist einschließlich Export prüfen. Ohne vorherige Antwort kann er `Optional.empty()` übergeben.

## Lokaler Vergleich

Die [aggregierten Einzelvergleiche](graph-continuation.csv) vom 30. Dezember 2026 verwenden je drei Reihen mit 10.000 öffentlichen und 1.152 internen Aufgaben. Die Obergrenze bleibt pro Aufgabe konstant. Unveränderte Vorstufen werden mit ihrer gemessenen CPU-Zeit angerechnet. PAIRED zählt die letzte rechtzeitige Antwort, STRICT jede Überschreitung der Gesamtdauer als Fehlschlag. Die symbolischen Urteile stammen aus dem Originalauswerter. Die CSV enthält ausschließlich Summen.

| Stufe | Kontrolle | Symbolische Gewinne je öffentlicher Reihe | Verluste je öffentlicher Reihe |
|---|---|---:|---:|
| protected6, zusätzliche Struktursuche | bisherige kombinierte Graphsuche | 49 / 41 / 52 | 0 / 0 / 0 |
| replace7, Austausch der Struktursuche | protected6 | 26 / 33 / 30 | 32 / 31 / 41 |
| deep, Ergänzung ab 2 ms | protected6 | 13 / 15 / 14 | 0 / 0 / 0 |
| noise7, Ergänzung ab 2 ms mit Näherungsschutz | protected6 | 8 / 8 / 10 | 0 / 0 / 0 |
| reserve7, Ergänzung ab 6 ms mit Näherungsschutz | protected6 | 3 / 4 / 5 | 0 / 0 / 0 |

Bei der strengen Zeitwertung verlieren deep und noise7 zusätzlich zwei bzw. einen symbolischen Blindtreffer. Bei reserve7 bleiben alle bisherigen symbolischen und numerischen Treffer in beiden Wertungen erhalten. Der tatsächliche Aufwand steigt von 6.000,52 auf 6.022,71 CPU-Sekunden bei einer Summe der Obergrenzen von 6.132,19 Sekunden. Die Zahl der Überschreitungen steigt von 164 auf 171. Kein verspäteter Vorschlag wurde übernommen. Vortraining, Aufwärmen, Datentransport und externe Wertung sind separat.

In der ursprünglichen Messung übernahm ein externer Treiber die Vorprüfung, die Budgetübergabe und die abschließende Exportprüfung. Der nachträgliche Java-Abgleich mit denselben Vorhersagen und Zeitkonten reproduzierte alle 5.169 Vorentscheidungen, davon 2.677 geschützt, 2.489 gestartet und drei zu kurz. Das ist ein Abgleich der Entscheidung, keine neue Zeitmessung des Java-Adapters.

In einer unabhängigen Wiederholung der Originalwertung für alle Änderungen der drei Ergänzungen stimmten 113 von 114 Einzelurteilen überein. Eine Zeitüberschreitung machte einen Gewinn von deep in zwei Reihen unsicher. Alle zwölf Gewinne von reserve7 blieben stabil, davon zehn auch unter Ausschluss aller Vergleiche mit Zeitüberschreitungen im Auswerter. Die Ergebnisse sind lokaler Natur. Die Schutzregel entstand auf der betrachteten Sammlung. Die internen Blindaufgaben wurden wiederverwendet.
