# Gemessener Matching-Engpass im bestehenden Suchbenchmark

## Ergebnis und Umfang

Der unveränderte native BestFirst-Arm des vorhandenen Dashboard-Benchmarks
`search-explosion` benötigt nach einer kleinen Matcher-Vorprüfung rund **9,2 %
weniger allokierte Bytes** pro vollständigem Suchlauf. Auf der bestehenden
Polynomkontrolle sind es **13,7 %**. Reihenfolge und Inhalt sämtlicher ausgegebener
Suchzustände, primitive Pfade und Suchdiagnosen bleiben gleich. Die Laufzeitdaten
zeigen kleinere, schwankende Verbesserungen und einzelne langsamere Messpaare.

Dies ist der begrenzte produktbezogene Befund zu #696. Er begründet weder eine
1000-fache Beschleunigung noch eine allgemeine Quotientenmigration, weniger
Suchzustände, zusätzliche mathematische Treffer oder vollständige mechanische
Arbeitsrechnung. Die konkret gemessene unnötige Matcher-Allokation ist reduziert.

## Ausgangsstand und öffentliche Fälle

Baseline ist
[`b4c62b3afd2d33065eb0b549ec2577b7725b4fc7`](https://github.com/carstenartur/Regelsuche/commit/b4c62b3afd2d33065eb0b549ec2577b7725b4fc7).
Eingaben, Budgets, Standardregeln und BestFirst-Auswahl stammen aus
[`BenchmarkSuite`](https://github.com/carstenartur/Regelsuche/blob/b4c62b3afd2d33065eb0b549ec2577b7725b4fc7/app/src/main/java/de/regelsuche/benchmark/BenchmarkSuite.java)
und dem dort aufgerufenen
[`SearchBenchmark`](https://github.com/carstenartur/Regelsuche/blob/b4c62b3afd2d33065eb0b549ec2577b7725b4fc7/regelsuche-experiments/src/main/java/de/regelsuche/benchmark/SearchBenchmark.java).
Es werden keine Regeln entfernt und keine Budgets für einen günstigen Ausgang
verkleinert. Die drei Fälle wurden vor den Vergleichsmessungen festgelegt.

| Fall | Eingabe | Original-Heuristik | Zustände | Expansionen | Vorschläge | Replay-Schritte |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| `search-explosion` | `(x + a)*(x + b)*(x + c)` | `EXHAUSTIVE_SMALL` | 3.000 | 1.286 | 8.391 | 13.222 |
| `polynomial-product` | `(x + 2)*(x + 3)` | `DISCOVERY` | 1.500 | 596 | 2.210 | 8.136 |
| `rational-product` | `(a/b)*(c/d)` | `TEACHING` | 1 | 1 | 0 | 0 |

Wie im Benchmark wird jeweils dessen **BestFirst-Arm** mit
`EXACT_STATE_V1` / `HISTORICAL_HASH_V1`, dem unveränderten
`AstRewriteTransformationEngine` mit 27 Standardregeln und einem frischen
`SearchMemory` verwendet. Die Heuristik-Namen wählen hier nur die schon im
Benchmark verwendeten Budgets, nicht `SearchProfile.newStrategy()`.
Der rationalen Kontrolle fehlt im gegebenen Standardinventar ein Vorschlag;
sie bleibt als negative Kontrolle erhalten und trägt keinen Erfolgsnachweis.
HTTP, UI, Persistenz und der getrennte SymPy-Prozess sind nicht Bestandteil
dieser Messung des nativen Suchkerns.

## Profiling vor der Änderung

Ein separater JDK-Flight-Recorder-Lauf nach fünf Warmups erfasst fünf vollständige
Hauptfall-Suchen. Ausgewertet werden 1.553 CPU-Samples und 2.437 gewichtete
Allokationssamples, deren Stack `BestFirstSearchStrategy` enthält. JSON-Digest,
Replay und Initialisierung außerhalb der Suche werden dadurch ausgeschlossen.
Sampling liefert Näherungen; insbesondere sind die gewichteten Byteanteile keine
exakten Schichtzähler. Tiefe abgeschnittene Stacks können aus der Auswahl fallen.
Der [vollständige Textauszug](jfr-before-summary.txt) enthält Aufteilung,
aufrufende Subsysteme und häufigste konkrete Methoden.

| Ausgeführte Arbeit, disjunkte Zuordnung | CPU-Samples | Gewichtete Allokationssamples |
| --- | ---: | ---: |
| Parse/Format | 23,50 % | 31,22 % |
| Matching/Guards | 7,98 % | 33,79 % |
| Identität/Kanonisierung | 19,25 % | 17,45 % |
| Hash-/Hexdarstellung | 6,31 % | 6,14 % |
| Scoring | 20,80 % | 6,49 % |
| Frontier | 4,19 % | 0,75 % |
| Zustands-/Pfadhistorie | 6,83 % | 2,08 % |
| Rewrite-Konstruktion und übrige Arbeit | 11,14 % | 2,06 % |

Nach aufrufendem Subsystem gehören 56,28 % der CPU- und 86,65 % der
Allokationssamples dem Regel-Enumerator. Der Matcher legt für zahlreiche
Regel-/Teilbaum-Paare einen veränderlichen Bindungsspeicher, Budgetzustand,
Fortsetzung und Alternativen-Deque an, bevor er eine unvereinbare Wurzel ablehnt.
Die Untersuchung wählt deshalb diese vermeidbare Arbeit im Allokationsengpass.
Frontier-, Identitäts- und Quotientenverträge werden nicht verändert.

## Kleine Änderung und Semantikgrenze

`EquivalenceAwarePatternMatcher` prüft nach derselben Eingabevalidierung die
Wurzelform, bevor er den Backtracking-Zustand anlegt. Platzhalter werden nicht
vorab verworfen. Zahlen- und Variablenliterale, Funktionsname/-arität und
binärer Operator verwenden dieselben notwendigen Bedingungen wie die vorhandene
Fortsetzung. Ein bestimmter Fehlschlag liefert unveränderte ursprüngliche
Bindungen, `NOT_MATCHED`, null besuchte Zweige und keinen Limitcode.

Die Vorprüfung ist bei algebraischer Bindungsinferenz vollständig deaktiviert,
weil diese Wurzelformen überbrücken kann. Unter `RetainedOperation` bleibt der
bisherige beobachtete Pfad einschließlich Arbeitsdebits, Besitzbeobachtung und
Abbruchverhalten erhalten. Guards, Reihenfolge, Budgets, Kandidatenmenge und
Suchzustandsidentität bleiben unverändert.

## Vergleich ohne Profiler

Umgebung: Temurin **25.0.5+8-LTS**, `-Xms128m -Xmx512m
-XX:ActiveProcessorCount=4`. Je Fall drei separate JVM-Paare in der Reihenfolge
Vorher/Nachher, Nachher/Vorher, Vorher/Nachher; jede JVM erhält zehn Warmups und
neun Messläufe. Build und Messungen überlappen nicht. Die Baseline benutzt die
zehn unveränderten Matcher-Klassendateien aus dem ursprünglichen Maven-Build vor
denselben übrigen Anwendungsklassen. Es ist genau eine Produktionsdatei geändert.
Quellhashes, JVM-Flags, alle 162 Einzelmessungen und Suchdiagnosen stehen in
[`measurements.json`](measurements.json).

Gemessen werden Wallclock, CPU-Zeit des Suchthreads und dessen allokierte Bytes.
Allokation ist nicht mit maximalem Heap oder dauerhaft gehaltenem Speicher
gleichzusetzen. Die Tabelle zeigt den Median der drei JVM-Mediane, MB dezimal.

| Fall | Allokation vorher → nachher | Änderung | CPU vorher → nachher | Wallclock vorher → nachher |
| --- | ---: | ---: | ---: | ---: |
| `search-explosion` | 653,63 → 593,78 MB | −9,16 % | 333,93 → 317,50 ms | 353,64 → 337,24 ms |
| `polynomial-product` | 195,95 → 169,20 MB | −13,65 % | 89,78 → 81,24 ms | 94,39 → 88,83 ms |
| `rational-product` | 82,39 → 50,06 kB | −39,25 % | 0,960 → 0,883 ms | 0,975 → 0,912 ms |

Die Allokation sinkt in jedem JVM-Paar. Die Laufzeit ist weniger stabil: beim
Hauptfall steigt die Wallclock im ersten Paar von 335,13 auf 337,24 ms; die
Polynomkontrolle steigt im dritten Paar von 90,25 auf 90,84 ms und von 80,71 auf
86,17 ms CPU. Daraus folgt kein allgemeiner oder für jeden Lauf garantierter
Geschwindigkeitsgewinn. Die kurze rationale Kontrolle ist kein belastbarer
Latenzbenchmark. Der Nutzen der Änderung ist vor allem weniger temporäre
Allokation bei den beiden nichttrivialen Suchen.

## Pfadreplay und Regressionen

Jeder der 162 Messläufe erhält den gleichen fallbezogenen SHA-256-Digest über die
vollständigen geordneten JSON-Suchzustände. Nur die deklarierte Anwendungsmenge
wird für die Serialisierung sortiert. Scores, Ausdruck, Vorgänger, primitive
Transformationen, Metadaten und Pfad bleiben in der Kontrolle enthalten.
Ein frisch konstruierter Referenz-Enumerator prüft außerhalb des Zeitfensters
jeden behaltenen primitiven Schritt anhand seines tatsächlichen Quellausdrucks
und vollständigen `Transformation`-Werts. Beide Arme prüfen damit 21.358
Pfadschritte pro Paneldurchgang; der unveränderte Baseline-Enumerator ist ebenfalls
enthalten. Zielerreichung und Suchqualität werden nicht durch Laufzeit ersetzt.

Die neuen vier Tests vergleichen unter anderem **1.408** komplette
`MatchAttempt`-Ergebnisse mit dem unveränderten beobachteten Fortsetzungspfad:
Roottypen, genaue und AC-Erkennung, vorhandene Bindungen und Zweigbudgets 1/10.000.
Matcher-Arbeit und Checkpoints werden innerhalb des offenen Beobachtungsscope
gemessen; ein gezielt abbrechender Sink muss auch bei inkompatiblen Wurzeln den
Matcher-Aufruf abbrechen. Algebraische Wurzelwechsel und bisherige
Validierungsfehler bleiben geschützt.

**139 gezielte Tests in zwölf Klassen bestehen ohne Fehler oder Auslassung**:
107 Core-Tests einschließlich vorhandener Ownership-/Abbruchkontrollen und
32 BestFirst-Tests zu Syntaxfortsetzungen, Suchgedächtnis, optionalem Quotienten
und Telemetrie. Die [Testliste und der konkrete Aufruf](validation.json) sind
gespeichert. Wegen lokalem Speicherdruck lief der abschließende Testaufruf mit
256 MB im Maven-Prozess ohne Coverage-Instrumentierung; vollständige Hosted-CI
ist davon getrennt. Abgebrochene lokale Build-/Profilingversuche liefern keine
Messwerte und sind nicht als erfolgreiche Tests gezählt.

## Reproduktion

Für Baseline und Änderung zwei Checkouts mit dem oben genannten Commit bzw.
diesem PR verwenden. Ein sparsamer Baseline-Checkout benötigt nur die Root-POM,
alle Modul-POMs, `.mvn`, `config`, `maven-build-contract`, `regelsuche-core`,
`regelsuche-egraph` und `regelsuche-search`. Ein vollständiger Daten-/Dokumenten-
Checkout ist nicht erforderlich.

Mit JDK 25 und Maven führt der kleine Runner zunächst beide Builds und danach
die gleichen getrennten Messreihen aus. Er verwirft den Lauf, sobald
Zustandsdigest, Diagnose oder Replayzahl zwischen den Armen abweichen:

```bash
python3 docs/research/search-hotspot-20261215/run-comparison.py \
  --before /tmp/regelsuche-before --after "$PWD" \
  --java-home /path/to/jdk25 --maven /path/to/mvn \
  --output /tmp/regelsuche-696-comparison
```

`--skip-build` verwendet bereits erfolgreich kompilierte Checkouts. Der
Classpath enthält deren drei Modul-Ausgaben und die in ihrer POM deklarierten
Jackson-Abhängigkeiten aus dem lokalen Maven-Repository. Für ein zusätzliches
JFR-Profil akzeptiert `SearchHotspotProfile` nach Fall, Warmup- und Messzahl einen
Dateipfad; `SearchJfrSummary` erzeugt daraus die Textaufteilung. Der erhaltene
Probe-Code unterstützt zusätzlich genaue Suchintervall-Ereignisse; die hier
archivierte ursprüngliche Aufnahme verwendet den oben offengelegten Stackfilter.
Rohe JFR-Dateien werden nicht in das Repository aufgenommen.
