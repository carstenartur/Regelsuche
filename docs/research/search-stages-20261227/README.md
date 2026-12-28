# Symbolische Rekonstruktion unter CPU-Grenzen

Lokale Messung vom 27. Dezember 2026 mit JDK 25. Die Versuche bauen auf dem Mathematikmodul aus `98e9647e79019532073290a47e04a91c96c6c86a` und den Änderungen dieses Entwurfs auf. Der Code stellt optionale Suchverfahren bereit. Die komplette experimentelle Reihenfolge wird durch einen separaten Versuchstreiber aufgerufen. Die Ergebnisse sind keine offizielle Wettbewerbseinreichung.

## Vergleich

Beide Varianten verwenden je Aufgabe und Durchgang dieselbe neu berechnete Vorarbeit. Die Kontrolle verwendet die frühere Validierung mit bis zu 64 Vorschlägen in der verbleibenden Zeit. Der neue Arm setzt die gelernte Reihenfolge ein. Beide übernehmen bei verspäteter Rückgabe den gemeinsamen vorherigen Kandidaten. Der letzte Abschnitt hat einschließlich gemeinsamer Verfeinerungen 2 ms Thread-CPU als Grenze für die Annahme eines Vorschlags. Überschreitungen zählen zum Verbrauch. Der abgerechnete Suchaufwand bleibt unter 10 s je Aufgabe und Arm. Initialisierung, Einlesen, Export, JVM-Hintergrundarbeit und externe Prüfung sind ausgenommen.

| Panel | Durchgang | Kontrolle | Neue Suche | Gewinn | Verlust | Gewinn bei gleicher Gesamtzeit¹ | Gewinn bei gleicher Einzelzeit¹ |
|---|---:|---:|---:|---:|---:|---:|---:|
| ERBench | 1 | 3446 | 3451 | 5 | 0 | 5 | 0 |
| ERBench | 2 | 3446 | 3451 | 5 | 0 | 5 | 0 |
| ERBench | 3 | 3446 | 3452 | 6 | 0 | 6 | 1 |
| Blind | 1 | 249 | 285 | 36 | 0 | 27 | 9 |
| Blind | 2 | 245 | 275 | 30 | 0 | 20 | 6 |
| Blind | 3 | 249 | 284 | 35 | 0 | 26 | 7 |

¹ Nachträgliche Simulation. Die Mehrarbeit gegenüber dem gemeinsamen Vorgänger wird auf den kleineren Verbrauch gekürzt, entweder über das Panel in aufsteigender ID-Reihenfolge oder einzeln pro Aufgabe. Die gemessene Mehrzeit im Hauptvergleich beträgt auf ERBench 1,03 bis 1,37 CPU-Sekunden je Durchgang. [Zeiten](budgets.csv) und [ERBench](er-summary.csv) sowie [Blindpanel](blind-summary.csv) enthalten die aggregierten Messungen. Die Spalten previous, control und candidate bezeichnen Vorgänger, aktive Kontrolle und neue Suche. historical vergleicht mit dem archivierten vorherigen Versuch. short bezeichnet die Einzelzeit-Simulation. hit zählt symbolische und num numerische Erfolge.

Die lokale Recovery-Prüfung akzeptiert konstante Differenzen oder konstante Faktoren ungleich null. Nach Vorfilterung wurden geänderte Exporte und gegenüber dem Archiv abweichende Wertungen zweimal mit der ERBench-Funktion gegengeprüft. Alle Neutreffer im paarweisen Vergleich ließen sich zusätzlich als gleiche Funktionen bestätigen. Gegenüber dem Archiv ging im dritten Lauf ein numerischer Treffer verloren, den auch die aktuelle Kontrolle verfehlte.

Der interne Blindtest umfasst 32 Schablonen mit je zwölf Grundformeln bei drei Rauschstufen, jeweils 60 Trainings- und 160 Prüfpunkte. Die Suchstrategie wurde vor der Ziehung fixiert. Der Generator war bekannt. Alle drei Vorhersagelisten wurden vor der Auswertung der Referenzen festgeschrieben. Es gab 26 stabile neue Treffer. Sämtliche Gewinne betreffen rauschfreie Daten. Bei 0,001 % und 1 % Rauschen blieben 55 bzw. 54 Treffer je 384 Aufgaben. Die drei Durchgänge messen Stabilität am selben Panel.

## Weglassproben und Grenzen

Die erste Runde untersucht 31 Schalter auf [ERBench](er-ablation.csv) und im [Blindpanel](blind-ablation.csv). Die gemeinsame Basissuche bleibt aktiv. Identische Präfixe werden wiederverwendet. Bei veränderten Vorschlägen laufen die nachfolgenden Schritte erneut. Die letzte Spalte zählt beim Weglassen verlorene abzüglich gewonnener Treffer. Die Beiträge sind zeitabhängig und nicht additiv. Leere Zeitfelder enthalten keine separate Messung.

Die Exponentialrekonstruktion trägt fünf ERBench-Treffer bei. Die Inselstrategie samt Vorauswahl kostet dort 202,43 CPU-Sekunden für zwei Nettotreffer. Das gemeinsame Nachschätzen der Baumparameter liefert in diesen Weglassproben keinen zusätzlichen symbolischen Treffer. Eine allgemein bessere Strategie bei gleicher tatsächlicher Einzelzeit ist damit offen.

## Lokale Prüfung

Vom Projektstamm mit JDK 25 und den Maven-Abhängigkeiten des Projekts lassen sich die Tests der neuen Stufen beispielsweise so starten.

```sh
mvn -pl regelsuche-math-algorithms -am test -Dtest=StageLedgerTest,AdaptiveDiscoveryTest,InvariantSearchTest,TransformSearchTest -Dsurefire.failIfNoSpecifiedTests=false
java regelsuche-core/src/test/java/de/regelsuche/docs/StrategyCodeReferences.java --check
```

Die lokale Prüfung des Entwurfs verwendete javac und den JUnit Platform Console Launcher für 205 Tests. Für eine vollständige Wiederholung der Messung werden zusätzlich die privaten Versuchstreiber, die eingefrorenen Daten und die Python-Auswertung aus Regelsuche-Suchstufen.zip sowie die ursprünglichen ERBench-Matrizen benötigt. Im Paket beschreibt stages/README.md den Ablauf ab dem Neuaufbau mit bash full/build.sh. Dieser PR enthält ausschließlich aggregierte Messdaten.

## Nachtrag zur Herkunft und Evidenzgrenze · 28. Dezember 2026

Die projektweite [KI-Offenlegung und Herkunftsrichtlinie](../../ai-use.md) gilt auch für diesen Bericht und den zugehörigen [PR #1811](https://github.com/carstenartur/Regelsuche/pull/1811). Die artefaktspezifische Aufteilung menschlicher und KI-Beiträge an Implementierung, Versuch und ursprünglichem Bericht ist in den geprüften öffentlichen Unterlagen nicht dokumentiert. Dieser Nachtrag selbst wurde mit generativer KI erstellt. Die algorithmische Suche, die automatisierten Prüfungen und die erfolgreiche CI sind keine unabhängige menschliche Begutachtung. Eine solche Begutachtung ist für diesen Bericht nicht dokumentiert. Die zugänglichen Aggregate erlauben einen Konsistenzabgleich, jedoch keine vollständige Wiederholung der Messung.

Die Spalten `control_late` und `candidate_late` der [ERBench-Rohaggregate](er-summary.csv) dokumentieren verspätete Rückgaben unter jeweils 10.000 Aufgaben:

| Durchgang | Kontrolle | Neue Suche |
|---|---:|---:|
| 1 | 1239 | 2624 |
| 2 | 916 | 2262 |
| 3 | 1088 | 2432 |

Die neue Suche hat in allen drei Durchgängen mehr verspätete Rückgaben. Die Annahmegrenze für Vorschläge und die nachträgliche Simulation gleicher Einzelzeit sind daher von einer tatsächlich durchgehend eingehaltenen CPU-Grenze zu unterscheiden. Die Zahlen sind keine zusätzlichen Messungen und keine Fehlerquote der Formelerkennung. Der ursprüngliche Bericht und sämtliche CSV-Messwerte bleiben unverändert.
