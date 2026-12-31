# Suche mit wiederverwendbaren Zwischenergebnissen

Die [Struktursuche](structure-search.md) ergänzt dieses Verfahren optional. Die folgenden Beispiele beschreiben die Konfiguration ohne Struktursuche.

## Aufruf aus Java

```java
// Train once and share this immutable object across calls.
var prior = GraphPrior.train(2_000_000, 0x6a09e667f3bcc909L);
var plan = GraphPlan.standard(prior).withNeutralStart();
var search = ScientificSearch.builder()
        .profile(SearchProfile.SYMBOLIC_REGRESSION)
        .graph(plan)
        .cpuBudget(java.time.Duration.ofMillis(30))
        .build();
var discovery = search.discover(x, y);
```

Die Graphsuche ist standardmäßig ausgeschaltet. Bei `discover` durchläuft ihr Kandidat dieselbe Validierung und Auswahl wie andere nachträgliche Vorschläge. Eine erfolgreich abgeschlossene Kompositionssuche hat Vorrang. Sind beide Verfahren aktiviert, berücksichtigt die Graphsuche den maximal möglichen vorherigen Verbrauch der Komposition beim Erzeugungsbudget.

Für ein bestehendes Portfolio gibt es einen separaten Einstieg. Der Aufrufer zieht sämtliche bereits angefallenen Kosten von der verbleibenden Zeit einer Aufgabe ab und gibt nur das Restbudget frei.

```java
var extra = ScientificSearch.builder()
        .graph(plan)
        .cpuBudget(java.time.Duration.ofNanos(remainingNanos))
        .build();
GraphProposal proposal = extra.graphProposal(x, y);
```

Die beiden Aufrufe sind alternative Einstiege. Jede Ausführung startet eine eigene Frist. `graphProposal` erwartet 2 bis 1.024 endliche Messzeilen mit einer bis 16 Eingabespalten. Unter zehn Zeilen entsteht kein Vorschlag. Die API teilt unabhängige Messzeilen mit `ValidationDesign` in Anpassung und zwei Prüfmengen. Bei gruppierten Daten empfiehlt sich `discover(x, y, groups)`. `proposal.formula()` enthält höchstens einen auf allen Zeilen bestätigten Ausdruck. Bei leerem Ergebnis behält der Aufrufer seine vorherige Antwort. Die CPU-Frist ist kooperativ. Auch verworfene Versuche und die anschließende Verarbeitung müssen vom Aufrufer erfasst werden.

## Wie die fünf Verfahren zusammenarbeiten

1. **Gemeinsame Berechnung.** `ExpressionGraph` legt jede Eingabe und jede neue Operation in topologischer Reihenfolge ab. Die Eltern eines Knotens dürfen auf dieselbe Zwischenrechnung zugreifen. Ein Vektor pro Knoten genügt zur Vorauswahl. Erst mögliche Lösungen werden in `ScientificFormula` überführt.
2. **Neue Eingangsvariablen.** `GraphSearch` wählt Zwischenergebnisse nach Korrelation, Größe und gelernter Präferenz aus. Bei der Auswahl bleiben unterschiedliche Wurzeloperatoren und Variablenmengen vertreten. Die neuen Koordinaten dienen als Eingänge für weitere Generationen, einschließlich Kombinationen mit eigenen Nachfolgern.
3. **Aufzählung.** Zuerst werden elementare Funktionen, geordnete Paare von Eingängen und kurze Verzweigungen aufgezählt. Tiefere Ebenen hängen von der Vorauswahl ab. `GraphJoin` sucht über eine der Zielgröße angepasste Wertetabelle den fehlenden zweiten Operanden einer Summe, Differenz, Multiplikation oder Division. Die Suche ist begrenzt und unvollständig.
4. **Identitäten.** Addition und Multiplikation erhalten eine eindeutige Operandenreihenfolge. Neutrale Elemente und doppelte Negationen können auf vorhandene Knoten verweisen. Regeln wie `x/x = 1` würden eine Polstelle löschen und werden deshalb vermieden. Gleiche Werte auf wenigen Punkten allein erlauben keine algebraische Zusammenfassung.
5. **Gelernte Reihenfolge.** `GraphPrior` erzeugt synthetische Programme, wertet sie aus und lernt Häufigkeiten für Operationen und deren unmittelbare Operanden. Bei der Anwendung bestimmen Eigenschaften der Anpassungsdaten die Rangfolge. `GraphPrior.empty()` verwendet eine feste Reihenfolge. `withNeutralStart()` probiert diese zuerst. Eine zweite, gelernte Reihenfolge darf nur noch vorhandene Rechenzeit und Arbeit verbrauchen und beginnt ausschließlich, wenn vorher kein passender Ausdruck auf den Anpassungsdaten gefunden wurde.

## Grenzen

Die Aufzählung umfasst Addition, Subtraktion, Multiplikation, Division, Sinus, Kosinus, Exponentialfunktion, Logarithmus, Quadratwurzel und Tangens. Bei Einschränkungen gilt die Schnittmenge mit den erlaubten Operatoren. Die Blätter enthalten Eingaben sowie 0, 1, −1 und 2. Kontinuierliche freie Koeffizienten werden von diesem Verfahren nicht optimiert. Die Vorprüfung betrachtet höchstens zwölf Anpassungspunkte. Die vollständige Bestätigung fordert an jeder Messstelle einen Fehler von höchstens `1e-11 * abs(y) + 32 * ulp(y)`. Das Verfahren eignet sich damit vorrangig für deterministische Daten. Es beweist weder globale algebraische Gleichheit noch Gültigkeit außerhalb der Stichprobe.

Die Kapazität begrenzt eine Knotentabelle. Die Voreinstellung erlaubt 24.576 Einträge und 24 neu gewählte Koordinaten je Runde. Bei zwei Durchläufen summieren die Diagnosezähler beide Tabellen. `generationWork` belastet Vektorerzeugung, Suchanfragen, geprüfte Treffer der Wertetabelle und das Nachrechnen einer möglichen Formel. Dies ist ein deterministisches Arbeitsmaß. Tabellenaufbau, Verwaltung und Auswahl beanspruchen zusätzlich reale CPU-Zeit.

## Lokaler Vergleich am 30. Dezember 2026

Ausgangspunkt war die [frühe Komposition](portfolio-window.md). Die neue Suche durfte nur die verbleibende CPU-Zeit jeder einzelnen Aufgabe nutzen. Ihre Vorauswahl prüfte die bisherige Antwort auf den Trainingsdaten und schützte bereits passende Lösungen einschließlich globaler Verschiebung oder Skalierung. Bei sehr kleinen Restzeiten blieb die bisherige Antwort stehen. Sowohl die Vorauswahl als auch verworfene Sucharbeit wurden angerechnet. Die Zahlen beziehen sich auf einen lokalen Replay mit gespeicherten Kosten des bisherigen Portfolios.

| Symbolische Treffer | Reihe 1 | Reihe 2 | Reihe 3 |
| --- | ---: | ---: | ---: |
| Bisheriges Portfolio | 3.459 | 3.458 | 3.455 |
| Graphsuche mit trainierter Reihenfolge | 3.497 | 3.496 | 3.494 |
| Graphsuche mit fester Reihenfolge | 3.503 | 3.502 | 3.498 |
| Feste, dann gelernte Reihenfolge bei Restzeit | 3.501 | 3.500 | 3.499 |

Bei der kombinierten Variante bestätigte der Originalauswerter in allen Reihen 40 identische neue Aufgaben und in mindestens einer Reihe insgesamt 45 verschiedene neue Aufgaben. Alle bisherigen Treffer blieben erhalten. Die internen Blindaufgaben blieben in allen drei Reihen bei 529, 526 und 526 von 1.152. Auch wenn jede Gesamtüberschreitung zum Fehlschlag führt, gab es bei der kombinierten Variante dieselben paarweisen Gewinne ohne Verluste. Frühe Entwicklungsvarianten und die Gegenprobe der rein gelernten Reihenfolge bei umgekehrter Aufgabenfolge waren unter dieser strengen Regel anfällig für Zeitüberschreitungen.

Die kombinierte Variante verbrauchte 5.921,15 CPU-Sekunden gegenüber 5.664,23 Sekunden für die bisherige Suche. Die Summe der aufgabenspezifischen Obergrenzen betrug 6.132,19 Sekunden je Arm. Einmaliges Vortraining benötigte zusätzlich rund 2,7 CPU-Sekunden. Bei fester Reihenfolge betrug der Verbrauch 5.835,85 Sekunden. Die kleine Differenz zwischen den Varianten lässt keinen allgemeinen Vorteil des Trainings erkennen. Die Standardkonfiguration bleibt unverändert. Eine Quote von 50 Prozent und ein Nachweis auf einer unabhängigen privaten Wertung stehen aus.
