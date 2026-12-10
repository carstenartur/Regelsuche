# Explizite Binärkörper im gewöhnlichen Computation-Einstieg

## Vertrag und Algebra

`BinaryFieldExpressions.Field` benennt Grad, Reduktionspolynom und Darstellung.
Die unterstützte Darstellung sind die niedrigen zwei bis acht Bits eines Java
`int` in Polynombasis. Negative Eingaben und gesetzte hohe Bits werden ausdrücklich
normalisiert. Die Auswahl von `BYTE`, `INT` oder `LONG` allein deklariert keinen
Körper. Ein unabhängiger Prüfer verlangt ein irreduzibles Polynom des angegebenen
Grades. Damit ist die Multiplikation einschließlich null ein Monoid.

`power` bindet einen öffentlichen Exponenten von 0 bis 4095. Es gilt `0^0 = 1`.
`inverseOrZero` bedeutet die totale Potenz `2^degree - 2`, mit Ausgabe null für
null; eine partielle Inverse mit Fehler bei null ist damit nicht austauschbar.
Die Körperidentität ist Teil jedes tatsächlichen Ausdrucks, nicht nur eines
Planlabels. Literalmetadaten verlangen unveränderliche `BigInteger`-Werte der
exakten Standardklasse, bevor virtuelle Zahlenkonversionen stattfinden.

## Suche, Kosten und unabhängige Prüfung

Der gewöhnliche Weg ist `ComputationOptimizer` → `JavaCandidateGenerator` →
`FixedPowerOptimizer.searchBest` beziehungsweise `BinaryFieldPacking` →
`JointPlanSearch` → `SemanticChecker`. Es gibt keinen zweiten Suchoptimierer.
Die reine Feldsuche nutzt den vorhandenen Kern und dessen Monoidbeleg; eine
geordnete Java-Aufrufspur gilt nicht als Assoziativitätsbeweis.

Das Portfolio vergleicht die binäre Referenz und drei Fensterbreiten mit den
Kosten der tatsächlich verwendeten Feldoperationen. Quadrierungen können eine
feste lineare Bitabbildung verwenden. Gemeinsame Skalare in unabhängigen
Ausgaben können bis zu acht berechnete Byte-Lanes teilen; eine einzelne
Restausgabe bleibt skalar. Packung verlangt ausgewählte `INT`- und `LONG`-Arten.
Alle Laufzeitkerne verwenden feste Bitoperationen ohne geheime Tabellenadressen.
Das vollständige vorbereitete DAG bestimmt den Kostenvergleich, und das Original
bleibt Kandidat. Kleinere Modellkosten belegen keine gemessene Beschleunigung.

Der unabhängige Prüfer rekonstruiert Produkte und exakte Exponenten aus den
tatsächlichen ASTs. Er reduziert Exponenten nicht pauschal modulo `2^degree - 1`,
weil dies null falsch behandeln könnte. Eine lineare Quadratabbildung wird
vollständig gegen eine separate Polynomfaltung geprüft. Packung und Projektion
binden tatsächliche Laneanzahl, Reihenfolge und Selektionsmaske an den vorhandenen
Kernprüfer. Unverstandene `long`-Ausdrücke bleiben opak.

Sammlung, Feldprüfung, Synthese, AST-Transport, Konstantenfaltung und Replay
belasten dasselbe Arbeitskonto. Verschachtelte Aufrufe erhalten Restbudget und
dieselbe Deadline; bereits geleistete Arbeit wird vor einer Abbruchprüfung
abgebucht. Die Frontiergrenze ist von den höchstens 512 temporären Zellen der
begrenzten Potenzsuche getrennt. Das ist keine zusätzliche unbeschränkte Suche.

Auch der allgemeine Transport eines Ergebnisplans kann dasselbe Arbeitskonto
verwenden: `JointComputationPlan.searchExpression(charge)` belastet die bestehende
Resolution und vor dem Aufbau die Ausgabehülle. `SourceEvaluationTrace.fromPlan`
akzeptiert denselben Callback für Resolution und jeden Vorkommensbesuch. Ein
gehaltener DAG kann mehr ausgeführte Vorkommen als verschiedene Knoten haben;
deshalb prüft die Trace-Sammlung die Grenze auch unmittelbar vor jedem Einfügen.
Die Regression akzeptiert genau 10.000 Operationen und weist 10.080 Vorkommen
eines gemeinsam genutzten unären DAG ab. Stopps aus dem Callback bleiben sichtbar.

## Reproduktion und Grenze

Die Tests benutzen `optimize`, `verify`, `reverify` und den normalen vorbereiteten
Ausführer. Nicht-Bouncy-Castle-Fälle decken mehrere Ausgaben und die Polynome
`0x7`, `0xb`, `0x13`, `0x11b` und `0x11d` ab. Unabhängige Polynomorakel vergleichen
signed Eingaben, hohe Bits, sämtliche Byte-Skalare, Quadrate, null, Exponenten
0/1 und gepackte Ausgaben mit Rest. Veränderte Polynome, Grade, Darstellung,
Spalten, Selektoren, Lanequellen, Belege und veränderliche Literalunterklassen
werden abgewiesen. Originalwahl, Arbeitsgrenze und Abbruch bleiben wirksam.

```bash
./mvnw -pl regelsuche-optimization-sdk -am '-Dtest=BinaryField*Test' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Diese Schicht optimiert reine typisierte Werte. Sie erteilt keine Berechtigung,
Java-Arrayzugriffe, Ausnahmen oder veränderliche Felder umzuordnen. Solche
Quellbedingungen bleiben Aufgabe des Adapters. Der untypisierte Ausdrucks-
Discovery-Pfad darf daraus ebenfalls keine implizite Feldsemantik ableiten.
