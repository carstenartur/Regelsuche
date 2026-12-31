# Teilformeln unter einem gemeinsamen CPU-Limit kombinieren

## Ergebnis vom 30. Dezember 2026

Die gestufte allgemeine Suche gewann gegenüber dem unveränderten Profil `SYMBOLIC_REGRESSION` in drei Durchgängen dieselben 93 von 10.000 ERBench-Aufgaben und verlor keinen symbolischen Treffer. Der Unterschied beträgt 0,93 Prozentpunkte. Auf den wiederverwendeten 1.152 internen Blindaufgaben änderte sich keine Antwort. Die Wirkung hängt von der Vergleichssuche ab. Im stärkeren gespeicherten Portfolio waren 86 dieser 93 Aufgaben bereits symbolisch gelöst und fünf weitere numerisch korrekt. Beim Nachbearbeiten dieses Portfolios mit einer einheitlichen CPU-Sekunde als Obergrenze blieb ein zusätzlicher Treffer je Durchgang. Diese Struktur war aus der Entwicklung bekannt.

## Aufruf aus Java

```java
var prior = CompositionPrior.learn(verifiedTrainingFormulas);
var plan = CompositionPlan.standard(prior).withSimpleStart();
var engine = ScientificSearch.builder()
        .profile(SearchProfile.SYMBOLIC_REGRESSION)
        .cpuBudget(java.time.Duration.ofMillis(150))
        .composition(plan)
        .build();
var discovery = engine.discover(x, y);
var replay = engine.recover(existingFormula, x, y);
```

Beide Aufrufe sind Alternativen, jeder mit eigener Frist. `discover` sucht von den Messwerten aus. `recover` verfeinert eine vorhandene Formel und prüft bei Bedarf einen neuen Vorschlag innerhalb derselben Frist. `refine` und die Standardkonfiguration bleiben unverändert. Ohne Trainingsbestand eignet sich `CompositionPrior.empty()`. Für eine Vergleichsvariante entfernt beispielsweise `plan.without(CompositionPlan.Strategy.RECURSIVE_SPLIT)` die inverse Zerlegung.

- Die Suche legt bis zu 512 Teilausdrücke mit ihren Werten auf bis zu 48 Zeilen ab. Derselbe Unterbaum darf mehrfach vorkommen.
- Bei der Vorauswahl erhält jede Struktur zuerst einen Platz, bis die Breite von 24 erreicht ist. Verbleibende Plätze werden nach Fehler vergeben.
- Die inverse Suche löst nach einem Restterm auf. Ein numerischer Index schlägt einen passenden Unterbaum vor. Die Suche prüft die rekonstruierte Formel am ursprünglichen Ziel. Die Rekursionstiefe ist begrenzt.
- Die gelernte Reihenfolge beruht auf Operatorhäufigkeiten und gerichteten Paaren von Eltern- und Kindoperatoren. Sie beeinflusst die Vorschläge. Eine erfolgreiche Vorhersage muss die übliche Prüfung bestehen.
- Die Suche verteilt Blöcke von 48 Versuchen auf Vorwärtssuche, Wiederverwendung und Zerlegung. Die adaptive Verteilung bezieht die bisherigen Fehler und die Anzahl schon vergebener Blöcke ein.

In der Kompositionsstufe teilen sich alle Zweige höchstens 12.288 Versuche. Eine Vektorprüfung, inverse Anfrage oder Prüfung eines rekonstruierten Ausdrucks zählt als Versuch. Die Obergrenzen der allgemeinen Kandidatensuche können den Wert weiter senken. Ein Versuch hat je nach Ausdruck unterschiedliche CPU-Kosten. Die CPU-Frist gilt gemeinsam für alle Suchstufen eines Aufrufs.

## Reihenfolge und Weglassversuche

`CompositionPlan.standard(prior)` gibt den fünf Verfahren das gesamte gemeinsame Kontingent. `withSimpleStart()` reserviert das erste Drittel für die einfache Vorwärtssuche und das zweite für Komposition mit fester Verteilung ohne gelernte Reihenfolge. Die volle Strategie erhält alle verbleibenden Versuche. Eine hinreichend genaue Lösung auf den Anpassungsdaten beendet die Suche vorzeitig. Jedes Drittel verwendet dieselbe CPU-Frist.

| Verfahren | Symbolisch neu / verloren gegenüber dem bisherigen Profil je Reihe |
| --- | ---: |
| Einfache Vorwärtssuche mit ausgeschalteten fünf Verfahren | 55 / 0 |
| Alle fünf gleichzeitig | 48 / 0 |
| Ohne gemeinsame Teilterme | 43 / 0 |
| Ohne strukturelle Vielfalt | 48 / 0 |
| Ohne inverse Zerlegung | 24 / 0 |
| Ohne gelernte Reihenfolge | 78 / 0 |
| Ohne adaptive Verteilung | 70 / 0 |
| Gestufter Start einschließlich aller fünf Verfahren | 93 / 0 |

Die Wirkungen sind voneinander abhängig. Die gestufte Reihenfolge entstand nach den Weglassversuchen. Gegenüber der einfachen Vorwärtssuche gewinnt sie 56 Aufgaben und verliert 18. Gegenüber allen fünf gleichzeitig gewinnt sie 47 und verliert zwei. Die Aussage über null Verluste gilt gegenüber dem bisherigen Profil.

## Warum der bisherige Kandidat Schutz braucht

Die frühe Aufnahme zusätzlicher Kandidaten gewann 66 und verlor 19 symbolische Treffer je Reihe. Beispielsweise sind bei positiven Messwerten `x` und `sqrt(x*x)` numerisch ununterscheidbar. Für negative Werte liefern sie unterschiedliche Ergebnisse. Die spätere Variante lässt die vorhandenen Generatoren zuerst arbeiten. Wenn bereits ein Kandidat aus dem Anpassungsbestand auf allen Anpassungspunkten bis auf einen relativen Fehler von `1e-7` zuzüglich 32 ULP passt, entfällt die neue Suche. Andernfalls bekommt nur ein anhand der Anpassungsdaten festgelegter Vorschlag mit einer Abweichung von höchstens `1e-11` zuzüglich 32 ULP Zugang zur regulären Validierung. Die Strategie ist für genaue Daten ausgelegt.

Bei der Nachsuche auf gespeicherten Modellen bleibt jede fünfte Zeile aus der Erzeugung der neuen Teilformeln heraus. Die bisherige Formel und ihre Verfeinerung können diese Zeilen bereits kennen. Diese Prüfung ist kein unabhängiger Test der gesamten Pipeline.

## Messung und Grenzen

Pro Aufruf der allgemeinen Suche galten 150 ms kooperative CPU-Zeit des aufrufenden Threads und eine äußere Grenze von 200 ms einschließlich Auswahl. Verspätete Ergebnisse zählten als Fehlschläge. Die Reihenfolge wechselte je Aufgabe und Durchgang. Über alle 33.456 Aufrufe je Variante verbrauchte die Kontrolle 175,00 CPU-Sekunden und die gestufte Erweiterung 255,23. Die CPU-Obergrenze war gleich. Vortraining, JVM-Aufwärmung, Dateioperationen und externe Wertung sind separat.

| Reihe | Symbolisch gewonnen / verloren | Numerisch gewonnen / verloren | Blind symbolisch gewonnen / verloren |
| --- | ---: | ---: | ---: |
| 1 | 93 / 0 | 121 / 0 | 0 / 0 |
| 2 | 93 / 0 | 121 / 0 | 0 / 0 |
| 3 | 93 / 0 | 121 / 0 | 0 / 0 |

Die Aufteilung in Vortraining und Testkorpus wurde beibehalten. Aus 96 synthetischen Trainingsaufgaben bestanden 68 Lösungen die Prüfung auf neuen Punkten. Nur deren Operatorstatistik beeinflusste die Reihenfolge. Die Schutzregel entstand nach Sichtung der ersten Vergleichsfehler. Die Nachvergleiche sind explorativ. Alle 93 symbolischen Gewinne der gestuften Variante kamen in jedem Durchgang aus vollständig abgeschlossenen Paaren. Bei gleichzeitiger Aktivierung ohne gestuften Start entstand in der ersten Reihe ein numerischer Verlust durch eine verspätete Antwort.

Der unveränderte Originalauswerter `metrics.recovery` prüfte jede abweichende fristgerechte Antwort zweimal. Identische Antworten derselben Aufgabe wurden als Gleichstand gezählt. Die separate numerische Prüfung verlangt für alle externen Punkte reelle, endliche Vorhersagen mit `abs(prediction - target) <= 1e-8 + 1e-6 * abs(target)`. Die Differenzen erlauben keine Bestimmung eines Ranglistenplatzes. Der historische Einreichungstreiber vom 22. Dezember war ein anderer Suchpfad. Die Erweiterung bleibt optional.
