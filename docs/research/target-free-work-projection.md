# Arbeitsbeobachtung einer zielungebundenen Suche

`TargetFreeSearchWorkProjection` macht die vorhandenen Arbeitsbeobachtungen
einer nativen zielungebundenen Suche getrennt von fehlenden Messungen lesbar.
Sie leitet einen eigenen versionierten Beleg aus einem gültigen
`TargetFreeSearchExecution`-v1-Artefakt und seinem gebundenen Workspace ab.
Die ursprüngliche Suche wird dabei nicht ausgeführt oder verändert.

## Bedeutung der Werte

| Wert | Einheit und Geltungsbereich |
| --- | --- |
| `engineCalls` | Aufrufe des ursprünglichen Transformationsgenerators |
| `generatedTransformations` | Tatsächlich zurückgegebene Kandidaten, einmal je Generation gezählt |
| `returnedCandidateWork` | Bestehender mathematischer `ExecutionWork`-Vektor dieser Kandidaten: primitive Umschreibungen, exakte Theorieschritte und deren Arbeitseinheiten |
| `configuredCandidateLimit` | `maxVisitedExpressions * maxCandidatesPerState`, eine Obergrenze für die Anzahl zurückgegebener Kandidaten |
| `unmeasuredPhases` | Fehlende Messungen mit `NOT_MEASURED`, `units: null` und einer ausdrücklichen Begründung |
| `totalExecutionWorkUnits` | Stets `null`; aus den vorhandenen Beobachtungen lässt sich keine vollständige Ausführungsarbeit rekonstruieren |

Die Aufrufzahl und die Kandidatenzahl werden nicht zum mathematischen
Arbeitsvektor addiert. Auch gemeinsam genutzte Präfixe der gehaltenen
Zustandspfade erhöhen die einmal je Generation gezählte Kandidatenarbeit
nicht. Ein Generatoraufruf ohne Ergebnis hat null zurückgegebene Kandidaten,
aber damit noch keine gemessene gesamte Arbeit von null.

Der ursprüngliche AST-Generator erzeugt seine Rewrite-Liste vor der Prüfung
von Wachstum, Duplikaten und Kandidatengrenze. Erfolgloses Matching,
verworfenes Material, Parser- und Normalisierungsarbeit, Scoring,
Frontierverwaltung, Annahmenprüfung, Aufzeichnung und Belegbildung bleiben
ungemessen. Dasselbe gilt für Serialisierung, Persistenz und Laufzeitdaten.
Die Projektion behauptet für diese Phasen auch keine Nichtausführung.

Der allgemeine Core-Typ `DeclaredWorkBudget.Measurement` wird ausschließlich
für diese unveränderlichen fehlenden Beobachtungen verwendet. Die Projektion
erzeugt weder ein Budget noch einen Ledger oder einen Budget-Receipt und
eröffnet keinen `RetainedOperation`-Bereich. Der qualifizierte
`NativeMoveSearch`-Pfad wird nicht ersetzt oder mit seinen Zählern addiert.

## Bindung und Austausch

`fromExecution(RunResult)` projiziert das echte Ergebnis des bestehenden
Einstiegs. Für aufbewahrte v1-Belege nimmt die zweite Form den ursprünglichen
Workspace und die unveränderten Ausführungsbytes entgegen. Der bestehende
v1-Leser prüft zunächst diese Bindung.

Der neue Beleg bindet Run-ID, Ausführungs-, Eingabe- und Planhash sowie den
Hash der Heuristik. `fromCanonicalBytes` rekonstruiert sämtliche Felder aus
der gebundenen Ausführung. Ein passend neu berechneter Eigenhash allein
genügt daher nicht für veränderte Zähler, Modelle, fehlende Phasen oder eine
erfundene Gesamtsumme. Akzeptiert werden die kanonischen UTF-8-Bytes mit
höchstens einem abschließenden Zeilenumbruch und höchstens 16 KiB.

Das [Austauschschema](../schemas/regelsuche-target-free-search-work-projection-v1.schema.json)
beschreibt die Form. Die Quellenbindung benötigt zusätzlich den beschriebenen
Leser. Ein eingelesener historischer Beleg bleibt eine Beobachtung; die
Projektion verleiht ihm weder Replay- noch Beweisautorität.

Die v1-Ausführungs- und Workspace-Formate, ihre Run-IDs und ihre Persistenz
bleiben unverändert. Die neue Projektion schreibt keine zusätzlichen Dateien
in den vorhandenen Laufbestand. Insbesondere wird dessen historisches
`configuredWork`/`consumedWork` nicht in eine Gesamtarbeitsmessung umgedeutet.

## Gezielte Prüfung

Die sieben Testfälle prüfen Quellen- und Planbindung, gemessene Nullwerte
neben fehlenden Messungen, gemeinsam genutzte Pfadpräfixe, unveränderte
Ausführungs-/Workspace- und Persistenzbytes, passend neu gehashte falsche
Projektionen sowie kanonische Bytes und das Austauschschema. Die gezielte
Java-25-Ausführung besteht mit 21 von 21 Tests: sieben neue Projektionstests,
acht bestehende Workspace-Tests und sechs bestehende Persistenz-/Retentions-
Kontrollen. Fehler, Ausführungsfehler und übersprungene Tests: jeweils null.
Die tatsächliche neue Produktions- und Testquelle besteht außerdem die
beiden dauerhaften Maven-Prüfungen mit `-Xlint:all -Werror`.

Der gezielte Maven-Aufruf lautet:

```sh
./mvnw -pl regelsuche-discovery -am \
  -Dtest=TargetFreeSearchWorkProjectionTest,TargetFreeSearchWorkspaceTest,TargetFreeRetentionAtomicityReviewTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
```

Der [gebundene Prüfbeleg](target-free-work-projection/2026-12-11/focused-qualification.tar.gz)
enthält die drei unveränderten JUnit-Berichte, das Maven-Protokoll, die beiden
Compiler-Eingabelisten und die unabhängige Quellenprüfung. Der enthaltene
Receipt bindet außerdem den geprüften Baum, die Java-/POM-/Schema-Hashes und
die fünf unveränderten v1-Implementierungen. Das Archiv hat 11.037 Bytes und
SHA-256 `5bc5dc13bc0aba8d3822bf28512d59640e2ee793066889fe2a378ff7622f1a21`.
Dieser Beleg gilt für die gezielte Kohorte; er ersetzt keine vollständige
Prüfung des endgültigen Repository-Baums.

Dieser kleine Vertragsschritt zu [#750](https://github.com/carstenartur/Regelsuche/issues/750)
ändert weder Suchstrategie noch Arbeitsbudgets oder Studienergebnisse. Eine
vollständige und zwischen Verfahren vergleichbare Gesamtarbeitsmessung
benötigt weiterhin vor den Produktionsoperationen gebundene Messungen.
