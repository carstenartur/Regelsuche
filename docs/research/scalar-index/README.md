# Kurze Terme an einem Messpunkt indizieren

Die Methode bildet einen Index aus den Werten vieler kurzer Ausdrücke an einem einzigen Messpunkt. Um beispielsweise eine Summe mit Zielwert y zu erhalten, sucht sie für einen ersten Ausdruck a nach einem zweiten mit Wert y − a. Sie prüft auch Produkte, Differenzen und Quotienten in den zulässigen Richtungen. Kollisionen des Indexes können Vorschläge erzeugen. Rundung, ein begrenzter Tabellenausschnitt oder ein Nullwert können passende Kandidaten verdecken.

Nur nach erfolgreicher Vorwärtsrechnung auf allen Vorprüfzeilen werden die beiden Äste in den Formelgraphen übernommen. Dort gelten weiterhin die Vorgaben für die Sprache, die Baumgröße, die Tiefe und die vollständige Bestätigung. Die Variante kann bereits auf der ersten Ebene mit der Suche beginnen. Ein gemeinsamer Vorrat hält maximal vier wiederverwendbare Indexpuffer. Parallele Aufrufe teilen keine aktiven Puffer.

## Nutzung

```java
var structure = new StructurePlan(subtermPrior, 100).withScalarIndex(pairPrior);
var plan = GraphPlan.standard(GraphPrior.empty()).withStructure(structure);
var search = ScientificSearch.builder()
        .graph(plan)
        .cpuBudget(remainingCpu)
        .workBudget(remainingWork)
        .build();
var candidate = GraphContinuation.proposeCompact(
        search, inputs, targets, Optional.of(previousPredictions), fractionalCoefficients);
```

Der Aufrufer verwendet nur Trainingsdaten und übergibt die noch verfügbaren Budgets. Er behält bei einem leeren oder verspäteten Ergebnis die bisherige Antwort und prüft die äußere Frist einschließlich Export. Er kann die Zahl nicht ganzzahliger Koeffizienten aus dem vorherigen Modell mitgeben. Ab vier solchen Koeffizienten schützt der neue Aufruf nur noch sehr genaue Näherungen mit normiertem Fehler bis 0,0001 sowie passende Verschiebungen und Skalierungen. Die bisherige Überladung schützt Näherungen bis 0,05. Diese Heuristik soll auch bei einem komplexen Ersatzmodell mit kleinem Trainingsfehler eine kürzere exakte Formel zulassen.

## Messung mit identischen Zeitfenstern

Die folgenden Werte stammen aus dem früheren Versuch. Der [Vergleich vom 31. Dezember 2026](chain-20261231.md) zeigt die Messung der vier aufeinanderfolgenden Suchstufen nach der Aufteilung der Suchphasen.

Die [paarweise Auswertung](comparison.csv) enthält drei Reihen mit jeweils 10.000 öffentlichen und 1.152 internen Aufgaben. Der letzte Stand der kurzen Tiefensuche aus dem Vorgänger dient als Ausgangspunkt. Die Vorstufen, ihre Antworten und ihr gemessener CPU-Verbrauch bleiben fest. Nach der Vorprüfung von 11.098 Restfenstern wurden für beide Alternativen dieselben 3.911 Suchaufträge mit exakt gleichen CPU-Obergrenzen verwendet. Die Vorprüfung und die Prüfung vor dem Export sind angerechnet. Vortraining, Aufwärmen, Einlesen und externe Auswertung sind separat. Der tatsächliche Verbrauch schwankt.

| Öffentliche Reihe | Vorstufen | Erneute Tiefensuche | Zusätzlicher Index | Gewinn | Verlust |
|---|---:|---:|---:|---:|---:|
| 1 | 3.556 | 3.556 | 3.563 | 7 | 0 |
| 2 | 3.547 | 3.547 | 3.554 | 7 | 0 |
| 3 | 3.559 | 3.559 | 3.564 | 5 | 0 |

Die 19 Gewinne betreffen zehn verschiedene Aufgaben. Drei davon gelingen in jeder Reihe. Die internen Kontrollaufgaben bleiben bei 529, 526 und 526 Treffern. PAIRED zählt die letzte rechtzeitige Antwort. STRICT behandelt jede Überschreitung der Gesamtfrist als Fehlschlag. In beiden Sichtweisen gibt es gegenüber der kurzen Tiefensuche keine symbolischen oder numerischen Verluste. Die Zahl der Überschreitungen steigt trotzdem von 182 bei den Vorstufen und 195 bei der erneuten Tiefensuche auf 255. Kein verspäteter Vorschlag wurde übernommen.

Der Originalauswerter prüft geänderte Formeln. Eine unabhängige Nachwertung aller Änderungen des Vergleichs bestätigte die Urteile. Bei zehn der 19 Gewinne erreichte ein Teilprozess der Auswertung für die frühere Vergleichsformel mindestens einmal seine Zeitgrenze. Bei keiner der neuen Gewinnerformeln trat das auf. Schließt man die zehn Paare aus, bleiben 4 / 3 / 2 Gewinne. Die Zwischenergebnisse wurden vor der Auswertung versiegelt. Die Ausführung verwendet einen getrennten Aufrufer mit identischen Schutzentscheidungen wie der Java-Adapter. Die Schwellen sind explorativ gewählt, die internen Aufgaben mehrfach verwendet. Der Test ist keine offizielle Einreichung.

Ein früherer Prototyp hat versucht, die bisherige Struktur- und Tiefensuche komplett zu ersetzen. Er gewann 54, 55 und 54 öffentliche Treffer, verlor aber 19, 17 und 22. In der strengen Zeitwertung ging zusätzlich ein interner Treffer verloren. Deshalb bleibt die bisherige Reihenfolge erhalten.

## Separate numerische Kontrolle

[Generalization.java](Generalization.java) erzeugt 16 Formfamilien mit je 25 Varianten. Beide Suchwege erhalten dieselben 48 Trainingszeilen, 6.144 Graphplätze, eine Breite von 24 und höchstens zwei Millionen Erzeugungseinheiten. Erst nach Festlegung der Vorschläge werden je Formel 64 unabhängige Zeilen aus einem erweiterten Wertebereich ausgewertet. Das ist eine deterministische Prüfung unter derselben Arbeitsgrenze, keine CPU-Zeitmessung und kein symbolischer Nachweis.

Die [Ergebnisse](independent.csv) enthalten 207 numerisch bestätigte Vorschläge gegenüber 72, mit 135 neuen und null verlorenen Lösungen. Bei hundert Formeln mit fünf Ebenen lieferte keine Variante einen bestätigten Vorschlag. Die Familien wurden zur Untersuchung der hier behandelten Struktur gewählt und sind keine repräsentative Stichprobe aus ERBench.

Zum Wiederholen die Prüfklasse mit Java 25 und den kompilierten Projektklassen und Abhängigkeiten im Klassenpfad übersetzen. Aus demselben Verzeichnis mit dem ergänzten Klassenpfad starten. Das Ausgabeverzeichnis muss beschreibbar sein und die TSV-Datei darf noch nicht existieren.

```bash
javac -encoding UTF-8 -cp "$CP" -d . Generalization.java
java -cp ".:$CP" de.regelsuche.math.algorithms.scientific.Generalization cases.tsv
```

## Eine Eingabespalte probeweise auslassen

Nach einem erfolglosen Versuch kann die [optionale Projektionssuche](projection.md) im verbleibenden Budget eine Spalte auslassen. Die Bestätigung prüft die Formel mit den ursprünglichen Spaltennummern. Ein schwacher Einzelzusammenhang kann eine wichtige Wechselwirkung verdecken.
