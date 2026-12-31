# Nach einem erfolglosen Suchlauf eine Spalte auslassen

Wenn die Daten eine zusätzliche Messgröße enthalten, erzeugt die Suche auch viele Teilausdrücke mit dieser Größe. Das Verfahren prüft eine einzelne Hypothese. Lässt sich die Zielgröße ohne die Spalte mit dem schwächsten einzelnen Zusammenhang erklären?

## Einsatz im Java-Kern

`ProjectedGraphSearch.propose` übernimmt den Suchplan, die Sprache und das Restbudget. Die Methode gibt höchstens einen Vorschlag zurück. Das bisherige Modell bleibt beim Aufrufer. Alle Eingaben und Ziele für den Aufruf sind Trainingsdaten. Für die spätere Bewertung bleiben unabhängige Daten reserviert.

```java
var plan = new GraphPlan(4096, 24, GraphPrior.empty()).withNeutralStart()
        .withStructure(new StructurePlan(subtermPrior, 100).withScalarIndex(pairPrior));
var search = ScientificSearch.builder()
        .graph(plan)
        .workBudget(new EquationCandidateWorkBudget(
                EquationCandidateBudget.standard(), 1_000_000L))
        .cpuBudget(Duration.ofNanos(remainingNanos / 4))
        .build();
var proposal = ProjectedGraphSearch.propose(search, inputs, targets);
```

Der Aufrufer prüft vorab, ob noch ausreichend CPU-Zeit und Arbeit verfügbar sind. Der Beispielwert für die Arbeit setzt voraus, dass mindestens eine Million Einheiten übrig sind. Bei einem leeren oder verspäteten Ergebnis behält er seinen bisherigen Vorschlag. Die Zeit für Konfiguration, Ausgabe und eine zusätzliche Übernahmeprüfung gehört zum Gesamtbudget. Die Standardstrategie und der gewöhnliche Graphaufruf bleiben unverändert.

## Was wird geprüft?

1. Die ursprüngliche Matrix legt die Aufteilung in Anpassungs- und Bestätigungszeilen genau einmal fest.
2. Für jede Spalte und die Zielgröße berechnet Java auf höchstens den ersten 40 Anpassungszeilen die Ränge mit gemittelten Bindungen. Als Abstandsmaß dient die absolute Rangdifferenz. Die doppelt zentrierten Abstandsmatrizen werden nach ihrer normierten Übereinstimmung verglichen. Der für alle Spalten gleiche Nenner der Zielgröße kann entfallen. Die kleinste Übereinstimmung entscheidet, bei Gleichstand die erste Spalte.
3. Der Graph erhält ausschließlich die reduzierten Anpassungszeilen. Die Arbeit für die Projektion wird zuerst abgezogen. Die Suche läuft unter derselben Frist.
4. Der ausgewählte Ausdruck erhält seine ursprünglichen Eingabeindizes im Syntaxbaum zurück. Die Bestätigung auf der ursprünglichen Matrix darf den Vorschlag ablehnen. Sie löst keine weitere Spaltenwahl aus.

Ein erster Prototyp teilte die Zeilen nach der Projektion erneut auf. Dadurch konnte sich die Zuordnung der Bestätigungszeilen verschieben. Die folgende Messung verwendet die korrigierte Fassung mit einer einzigen Aufteilung. Ein Regressionstest verändert gezielt die zurückgehaltenen Zielwerte und prüft, dass die Auswahl gleich bleibt.

## Paarweiser Vergleich

Die folgenden Werte stammen aus dem früheren Versuch. Der [Vergleich vom 31. Dezember 2026](chain-20261231.md) zeigt die Messung der vier aufeinanderfolgenden Suchstufen nach der Aufteilung der Suchphasen.

Die [Messwerte](projection.csv) zeigen drei Wiederholungen A, B und C mit je drei gespeicherten Reihen aus jeweils 10.000 öffentlichen und 1.152 internen Aufgaben. Jede Wiederholung baut auf ihrer zugehörigen begrenzten Präzisionssuche auf. Der identische bisherige Verlauf und seine CPU-Kosten werden übernommen. Pro Aufgabe gilt dasselbe Zeitlimit. Frühere Stufen wurden nicht vollständig neu ausgeführt.

Die Projektion bekommt nur nach einem erfolglosen, rechtzeitigen oder intern abgebrochenen Präzisionsversuch mit unverändertem Modell und mindestens 10 ms Restzeit eine Chance. Sie erhält höchstens ein Viertel der verbleibenden CPU-Zeit für die innere Suche. Der äußere Aufrufer prüft die vollständige Vorhersage auf den Trainingsdaten und akzeptiert keine verspätete Antwort. Der unveränderte Originalauswerter bewertet geänderte Formeln. PAIRED zählt die letzte rechtzeitige Antwort. STRICT verwirft bei einer Überschreitung die gesamte Aufgabe.

- Bei 1.057, 1.053 und 1.055 Aufrufen stieg die öffentliche Trefferzahl um 12, 12 und 14 von jeweils 30.000 Wertungen. Die zusätzlichen Gewinne über alle drei Wiederholungen enthalten neun gemeinsame Paare aus Aufgabe und Messreihe. Sie betreffen vier verschiedene Aufgaben. Zwei davon gelangen in allen neun Vergleichen.
- Es gab in beiden Wertungen keine verlorenen symbolischen oder numerischen Treffer. Die internen Aufgaben blieben unverändert. Sie wurden mehrfach geprüft und dienen als Regressionstest.
- Die drei Versuche verbrauchten jeweils rund vier zusätzliche CPU-Sekunden aus den verfügbaren Restzeiten der 33.456 Einzelbudgets. Keine neue Gesamtfrist wurde überschritten.

Die Spaltenwahl kann eine wichtige Variable auslassen. Bei 400 konstruierten Formeln mit drei notwendigen und einer zusätzlichen Spalte löste ein direkter Ersatz 149 statt 138 Aufgaben auf unabhängigen Punkten. Dabei kamen 47 hinzu und 36 gingen verloren. Bei allen vier notwendigen Variablen blieb die Projektion erwartungsgemäß erfolglos. Diese Gegenprobe misst numerische Übereinstimmung. Sie begründet den Einsatz als separate Ergänzung nach einem Fehlschlag.
