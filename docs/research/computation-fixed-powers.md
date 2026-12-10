# Feste Potenzen im gewöhnlichen Computation-Einstieg

## Vertrag und Integration

`ComputationOptimizer.optimize` gewinnt feste Potenzen jetzt auch aus vorhandenen
modularen Multiplikationsketten. Der Weg ist `JavaCandidateGenerator` →
`ModularComputationDomain` → `FixedPowerOptimizer.searchBest` → `JointPlanSearch`.
Der unabhängige `SemanticChecker` rekonstruiert anschließend weiterhin die
Restklassen-/Exponenten-Normalform aus dem tatsächlichen Zielausdruck.
Ein Generatorlabel und die deklarierte Zielpotenz gelten nicht als Beweis.

Die Algebra ist hier konkret: reine ganzzahlige Restklassenmultiplikation mit
positivem Modulus bildet ein Monoid. Invertierbarkeit wird nicht vorausgesetzt;
auch Nicht-Einheiten modulo 35 sind zugelassen. Eine geordnete Aufrufspur beweist
diese Eigenschaft nicht. Der Java-Einstieg verlangt weiterhin Wertsemantik,
Größen- und Totalitätsnachweise sowie die ursprüngliche Auswertungsspur.

Die bisherige Spezialisierung literaler `modPow`-Exponenten 2 bis 16 verwendet
denselben geprüften Kern. Neue größere Ketten entstehen nur aus vorhandenen
`modmul`-Operationen mit gemeinsamer Basis und gemeinsamem Modulus; ein darin
enthaltener opaker Potenzaufruf sperrt diesen Pfad. Größere `BigInteger.modPow`
werden nicht anhand eines abstrakten Multiplikationszählers expandiert.

Das Portfolio vergleicht drei Fensterbreiten mit gleichen Kosten für tatsächlich
auszuführende modulare Produkte und Quadrate. Die gewöhnliche Plansuche bewertet
das vollständige DAG einschließlich Speicherung und Ausgaben; ein optionales
Consumer-Ranking bleibt maßgeblich. Das Original bleibt im Vergleich. Ein
verworfener Alternativschritt kann bei unverändertem Original den bestehenden
Status `INCOMPLETE_SEARCH_RELATION` ergeben. Das ist keine neue Transformation.
Ein kleinerer Modellwert ist keine Messung von Laufzeit oder Allokation.

Sammlung, Kernsynthese, unabhängiges Replay und Ausdruckstransport belasten das
gemeinsame Arbeitskonto. Verschachtelte Kernaufrufe übernehmen die verbleibende
Arbeit und prüfen dieselbe Deadline und Abbruchquelle. Die vorhandenen
AST-, Exponenten- und Kandidatengrenzen bleiben erhalten.

## Reproduktion

Die Prüfungen verwenden den normalen `optimize`, `verify`, `reverify` und
vorbereiteten Ausführer. Sie vergleichen mehrere Ausgaben, signed Basen,
Moduln 1, 7, 35 und 101, Exponenten 0 und 1, unveränderte große `modPow`, ein
Original bevorzugendes Ranking, verfälschte Ziele/Belege, Budget und Abbruch.
Die bestehenden Tests prüfen zusätzlich modulare Shifts, Reduktionskontexte,
gemischte Ausgaben und die gemeinsame Backendkosten-Semantik.

```bash
./mvnw -pl regelsuche-optimization-sdk -am \
  -Dtest=FixedPowerComputationTest,SmallModularPowerTest,ModularBackendCostTest,ModularComputationDomainTest,ModularCompositionTest,ModularAdapterReductionTest,ModularReductionOptimizationTest,ModularShiftTransportTest,FixedPowerPortfolioTest,FixedPowerCoreTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```
