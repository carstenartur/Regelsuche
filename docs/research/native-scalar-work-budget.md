# Gemeinsames Arbeitsbudget für native Skalarsättigung

## Hypothese und Umfang

Ein gemeinsamer Vorrat für deklarierte Produktionsvorgänge kann die native
Skalarsättigung auch während der Quellenprüfung, Klassenanalyse oder
Beweiserstellung anhalten. Die bestehenden Grenzen für Runden, E-Knoten und
Matching-Brennstoff bleiben daneben bestehen. Ein erschöpftes Gesamtbudget
darf keine anschließende Extraktion außerhalb dieses Vorrats auslösen.

Das Modell beginnt mit dem bereits geparsten Ausdruck und dem aufgebauten
Annahmekontext. Es erfasst logische Vorgänge, keine JVM-Instruktionen, Bitkosten,
Speicherobergrenze oder harte Zeitfrist. Ein exakter Lemmatest zählt weiterhin
als ein Prüfvorgang zuzüglich seiner strukturellen Vorprüfung. Der Umfang
entspricht damit dem benannten nativen Produzenten, nicht einer Behauptung
vollständiger Kostenparität mit BestFirst, SymPy oder einem externen Backend.

## Versionierter Vertrag

`DeclaredWorkBudget` im Core bindet Schema, Modellrevision, geordnete
Phasenliste und Höchstwert. Sein Ledger besitzt keinen zweiten, unabhängig
fortgeschriebenen Gesamtzähler: Die Phasenwerte sind die Quelle der Summe.
Alle Beteiligten erhalten denselben Ledger und buchen **vor** dem deklarierten
Vorgang. Ein verweigerter Vorgang läuft nicht; ungenutztes Restbudget bleibt
im Beleg erhalten. Auch ein Vorrat von null ist zulässig.

Die unveränderlichen Messwerte unterscheiden:

| Zustand | Zahlenwert | Bedeutung |
|---|---|---|
| `MEASURED` | nichtnegative Zahl | Erfasste Arbeit; 0 Einheiten sind ein gemessener Wert. |
| `NOT_REACHED` | fehlt | Diese Phase wurde noch nicht betreten. |
| `NOT_MEASURED` | fehlt, Grund vorhanden | Die Phase wurde nicht gemessen; eine qualifizierte Gesamtsumme ist nicht verfügbar. |

Ein Beleg mit einer Messlücke gibt nur `observedUnits` zurück.
`totalUnits` bleibt dann leer. Die Modellkennung ist Teil des Vertrags;
Zahlen verschiedener Modelle werden nicht durch einen gleichen Feldnamen
vergleichbar. Der generische Beleg ist eine Ressourcenbeobachtung und erteilt
keine mathematische Berechtigung.

## Erster Consumer

Der additive Einstieg lautet:

```java
var result = new EqualitySaturation(rules).saturateExactScalars(
    input, context, saturationBudget,
    NativeScalarSaturation.Matcher.CONTEXTUAL,
    NativeScalarSaturation.workBudget(20_000));
```

Die Zahl ist ein konfigurierter Modellvorrat, keine Zusage einer erfolgreichen
Suche. `BudgetedResult` wird ausschließlich vom Runner erzeugt und hält die
tatsächliche Eingabe, den Kontext, den Matcher und beide Budgets zusammen.
`work().status()` unterscheidet den abgeschlossenen Produzenten von einem
Budgetabbruch. Ob die Suche einen Fragmentfixpunkt erreichte oder bereits an
einer anderen Suchgrenze endete, steht weiterhin im unveränderten `Result`.

Das Modell `regelsuche.native-scalar-producer/v2-before-operation` umfasst:

| Phase | Vorab zugelassene Einheiten |
|---|---|
| `sourcePreparation` | Eine Quellenprojektion, gebundene Inventar-/Prämisseneinträge und die bestehenden strukturellen Prüfschritte. |
| `scheduler` | Runden, Regelaufrufe, ausgewählte Klassen und Produktivitätsvergleiche. |
| `matching` | Tatsächlich verbrauchter Regelbrennstoff, einschließlich der einzelnen Schritte des Kontext-AC-Matchers. |
| `analysis` | Jede Auswertung eines Klassenknotens vor der Verfeinerung seiner Fakten. |
| `graphStructure` | Die vorhandenen strukturellen Graphvorgänge einschließlich Indexpflege und Neuaufbau. |
| `representativeForest` | Die vorhandenen Anlagen, Vereinigungen und Repräsentantensuchen samt Elternverweisen. |
| `extraction` | Die vorhandenen Auswahl-/Aufbauvorgänge sowie die Knoten der beiden ausgegebenen Ausdrucksgrößen. |
| `guardChecks` | Jeder Guard-Test, auch ein abgelehnter. |
| `proofProduction` | Zeugenprüfung, syntaktische Vorprüfung, DAG-Aufbau und interne abgelöste Prüfung; jeder gemeinsame ProofSupport-Schritt wird einmal vorab belastet. |
| `resultAssembly` | Eine Regelbuchprojektion mit ihren Einträgen und eine Ergebnisprojektion mit Guards, Vereinigungsbelegen und Extraktionen. |

Die Budgetversion ergänzt die historische Diagnose um die explizite Zählung
der Ausdrucksgrößen und Ergebnisprojektionen. Die früheren Diagnosefelder
und ihre Formel werden nicht rückwirkend geändert. Insbesondere wird der
Beweisaufbau im neuen Pfad nicht nochmals nach seiner Rückkehr belastet.

`stopPoint()` benennt zusätzlich den Ausführungspunkt, beispielsweise
`SOURCE_PREPARATION`, `RULE_ast_double_term/GRAPH_REBUILD` oder
`EXTRACTION_DIVISION_PENALTY/PROOF`. Der Beleg nennt Phase, verweigerte
Belastung und verbleibende Einheiten. Bei einem Gesamtbudgetabbruch ist
`result()` leer. Ein möglicherweise nur teilweise umgebauter, ausschließlich
vom Lauf gehaltener E-Graph wird verworfen; es folgen weder Reparatur noch
Extraktion oder kostenlose Beweisprüfung. Auch ein bereits erstellter erster
Kandidat wird in diesem anfänglichen Abbruchvertrag nicht veröffentlicht.

Die festen Belegdaten werden nach dem Abbruch eingefroren. Die Verwaltung
der Messwerte im Ledger, das Einfrieren des Ressourcenbelegs selbst,
seine spätere Kodierung/Persistenz, externe
Empfängerwiederholung, Laufzeit und Allokation gehören nicht zu diesem
Produktionsmodell. Für sie wird kein Messwert oder Gesamtkostennachweis
behauptet. Der Vertrag öffnet keinen zusätzlichen `RetainedOperation`-Scope
und addiert die nativen Modellwerte nicht zu einem bestehenden
`NativeMoveSearch`-Gesamtzähler.

## Kontrollen und Qualifikation

Die gezielten Kontrollen prüfen das unabhängige Beispiel 3+4 Einheiten bei
Vorräten 7 und 6, einen Nullvorrat, Überlaufgrenzen, unbekannte Modellrevisionen
und den Unterschied zwischen fehlenden Messungen und gemessener Null.
Native Kontrollen vergleichen beide Zeitpläne, Guard-Ablehnungen,
Kontext-AC-Matching und die unveränderten Zertifikatsbytes. Ein Lauf mit dem
exakt benötigten Vorrat und dessen Gegenprobe mit einer Einheit weniger
sowie ein Abbruch im zweiten Extraktionsbeweis prüfen das Ende der Ausführung.
Die Beweisprüfer werden zusätzlich direkt auf Vorabbuchung und einmalige
gemeinsame Belastung kontrolliert.

Ein kleines Fixture hält außerdem beim ersten verweigerten Matching-,
Analyse-, Struktur- oder Guard-Vorgang an. Eine weitere Grenze liegt nach
einem geprüften Vereinigungszeugen vor dem Graphneuaufbau. In allen Fällen
bleiben Ergebnisprojektion und spätere kostenlose Extraktion aus.

Die Maven-Kohorte auf Java 25 hat **200 von 200 Fällen in 20 Klassen** ohne
Fehler oder Skips bestanden, darunter die **19 neuen Kontrollen**. Alle
zwölf betroffenen Main- und vier Testquellen wurden zusätzlich mit
`-Xlint:all -Werror` kompiliert. Der strikte Main-Schritt verwendet das
vorhandene `testCompile`-Verfahren mit Main-Quellroot, damit das vollständige
Reaktorartefakt erhalten bleibt. Der zunächst beobachtete Konfigurationsfehler
und sein vollständiges Fehllog sind im Belegarchiv erhalten.

Für den historischen Vergleich wurden die elf betroffenen E-Graph-Quellen
aus `da6ffdde95070b08bf1ada01702783372e0c19ec` über ihre ursprünglichen
Git-Blobs separat kompiliert. Dieselbe einmal kompilierte Beobachtungsprobe
lief mit den Originalklassen **vor** dem aktuellen Klassenpfad und danach
mit den neuen Klassen. Die tatsächlichen geladenen Klassenorte, Quell- und
Klassenhashes sowie Compileraufrufe sind protokolliert. Zwei Eingaben unter
beiden Zeitplänen liefern bytegleiche historische Zähler, Guard-Befunde,
Extraktionen und vollständige Zertifikate: **73.291 Bytes**, SHA-256
`abbb6c0a37f50fb9278d6ee7ef81ec4d9c8199327ebe9680301e8417cbaeb9f9`.
Die verlustfrei komprimierte Originaldatei bleibt eine feste JUnit-Gegenprobe.

Das [Qualifikationsarchiv](native-scalar-work-budget/2026-12-11/qualification-evidence.tar.gz)
enthält 102 Einträge einschließlich der Originalklassen, Herkunftsprotokolle,
JUnit-Berichte und des Manifests. Sein SHA-256 ist
`8d9eb432a7bc9f320267dab0c94c61b6f25b4b2769e4e889d17306ae6e54ec96`.
Diese Abnahme belegt den beschriebenen Vertrag und die ausgewählten
historischen Gegenproben. Ein Effizienzgewinn, ein vollständiger Abschluss
von #662 oder ein Arbeitsparitätsbefund für #750 folgt daraus nicht.
