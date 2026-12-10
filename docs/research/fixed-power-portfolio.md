# Feste Potenzen mit einem geprüften Kostenportfolio auswählen

## Vertrag und mathematische Grundlage

`FixedPowerOptimizer.searchBest` vergleicht den bestehenden Binärplan mit
Sliding-Window-Plänen der Breiten zwei bis zu einer ausdrücklich angegebenen
Grenze von höchstens sechs. Die Implementierung liegt in
`de.regelsuche.math.algorithms.power`; das Optimization-SDK delegiert an sie.
`search` und `searchWindowed` behalten ihre bisherigen Verträge.

Ein Plan enthält nur Multiplikationen von schon berechneten Potenzen derselben
Basis. Der unabhängige `FixedPowerVerifier` rekonstruiert für jeden Knoten den
Exponenten durch Addition. Jeder in die Auswahl aufgenommene Plan besteht
diese Prüfung gegen den tatsächlich angeforderten Exponenten. Die Voraussetzung
ist eine reine, totale und assoziative Multiplikation mit beidseitiger Identität
in einem vom Aufrufer festgelegten Bereich. Eine spezialisierte Quadrierung
muss dort mit der Selbstmultiplikation übereinstimmen. Ein boolesches Argument
bestätigt diese vom Aufrufer nachzuweisenden Voraussetzungen; es beweist sie
nicht selbst. Kommutativität und Invertierbarkeit sind nicht erforderlich.

Der feste Exponent bestimmt die erzeugte Ausführungsfolge. Der Aufrufer muss
prüfen, ob diese Abhängigkeit zu seinem Vertrag passt, etwa weil der Exponent
öffentlich ist. Die API enthält weder Kurvenkonstanten noch Bibliotheksnamen
oder eine Liste bevorzugter Backends.

## Kostenmodell und Ergebnis

```java
new FixedPowerCostModel(multiplication, square, step, liveSlot)
```

Alle vier Gewichte sind nichtnegative `long`-Werte. Für einen Plan mit
`M` allgemeinen Multiplikationen, `S` Quadrierungen und `L` wiederverwendbaren
Wertzellen lautet der Modellwert:

```text
multiplication * M + square * S + step * (M + S) + liveSlot * L
```

Eine Quadrierung erhält das Gewicht `square` anstelle von `multiplication`.
Der Wert wird als `BigInteger` exakt akkumuliert; auch maximale `long`-Gewichte
können die Rangfolge nicht durch Überlauf umkehren. `L` entspricht
`CompiledPower.slotCount()` und schließt die zwei reservierten Zellen für
Identität und Basis ein. Die Zählung verwendet die letzte Verwendung jedes
Knotens. Sie ist weder eine Angabe allokierter Bytes noch eine Vorhersage des
Speicherverbrauchs einer beliebigen Java-Quelltextausgabe.

Die Gewichte können vom Kostenmodell eines Aufrufers oder einer getrennten
Backendmessung stammen. Die Auswahl selbst misst keine Laufzeit und führt
keine Benutzeroperationen aus. Ein kleinerer Modellwert belegt deshalb
keine Laufzeitverbesserung. Bestehende, an Backend und Quellstand gebundene
gemessene Profile bleiben ein eigener Vertrag.

`SelectionResult` enthält:

- `plan()`: den vollständig geprüften Gewinner, sofern wenigstens ein Kandidat
  fertig geprüft und bewertet wurde;
- `selectedWidth()` und `selectedCost()`: Breite sowie genaue Operations-,
  Zell- und Modellwerte des Gewinners;
- `candidates()`: unveränderliche Modellwerte aller fertig verglichenen Breiten,
  beginnend mit der binären Referenz;
- `complete()`: ob alle angeforderten Breiten verglichen wurden;
- `reason()` und `work()`: Abschluss- oder Abbruchgrund und tatsächlich
  verbrauchte modellierte Sucharbeit.

Bei gleichem Modellwert bleibt der frühere Kandidat erhalten. Daher gewinnt
der Binärplan einen Gleichstand. Ein abgeschlossener Vergleich ist optimal
innerhalb dieses begrenzten Portfolios, nicht innerhalb aller Additionsketten.
Jeder zurückgegebene Gewinner hat einen Modellwert höchstens so groß wie die
ebenfalls geprüfte binäre Referenz.

## Ein gemeinsames Budget

Synthese, unabhängige Exponentenprüfung, Zellzählung, exakte Bewertung und
begrenzter Ergebnistransport verwenden einen gemeinsamen Arbeitsetat und
dieselbe Frist. Die Zustandsgrenze berücksichtigt konservativ den bisherigen
Gewinner, den aktuellen Kandidaten und die gleichzeitig nötigen Hilfszellen.
Verworfene Kandidaten werden nicht als vollständige Pläne im Ergebnis behalten.
Die Zustandszahl bezeichnet strukturelle Zellen, keine gemessenen Heapbytes.

Das SDK begrenzt die tatsächlich untersuchten Breiten zusätzlich durch
`OptimizationBudget.maximumCandidates()`. Reicht es beispielsweise nur für
den Binärplan, kann dieser mit `CANDIDATE_LIMIT` und `complete() == false`
zurückgegeben werden. `WORK_LIMIT`, `STATE_LIMIT`, `TIME_LIMIT` und `CANCELLED`
bewahren ebenfalls einen früher vollständig geprüften Gewinner, sofern es
ihn gibt. Der Aufrufer entscheidet anhand des Abbruchgrunds, ob er dieses
Teilergebnis verwenden möchte. Eine nicht fertig geprüfte oder nicht fertig
bewertete Variante gelangt nie in das Ergebnis. Fehlt die algebraische
Voraussetzung, bleibt `plan()` leer.

## SDK-Aufruf

```java
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.power.FixedPowerCostModel;
import de.regelsuche.sdk.optimization.power.FixedPowerOptimizer;
import de.regelsuche.sdk.optimization.power.FixedPowerVerifier;
import java.math.BigInteger;

var budget = new OptimizationBudget(1_000_000, 20_000, 6, 10_000);
var exponent = BigInteger.ONE.shiftLeft(127).subtract(BigInteger.ONE);
var costs = new FixedPowerCostModel(10, 1, 1, 0);
var selected = new FixedPowerOptimizer().searchBest(
        exponent, 6, costs, true, budget, CancellationToken.NONE);
if (selected.complete() && selected.plan().isPresent()) {
    var compiled = new FixedPowerVerifier().compile(
            exponent, selected.plan().orElseThrow(), true,
            budget, CancellationToken.NONE).schedule().orElseThrow();
    // compiled.execute(identity, base, multiply, square, limits, cancellation)
    // verwendet die zum nachgewiesenen Bereich gehörenden Operationen.
}
```

Die erneute Kompilation ist ein eigener, ausdrücklich budgetierter Aufruf.
Das Beispiel verlangt einen vollständigen Portfoliovergleich; Anwendungen
können stattdessen den dokumentierten Vertrag für Teilergebnisse verwenden.

## Allgemeine Anwendungsbeispiele und Gegenkontrollen

Die ausführbaren Tests verwenden drei voneinander verschiedene Bereiche:

1. **Potenzen im Restklassenring modulo 35.** Auch Null und nicht invertierbare
   Basen wie 7 sind zugelassen. Der unabhängige Vergleich benutzt
   `BigInteger.modPow`; die Optimierung benötigt keinen Primkörper.
2. **Potenzen von 2×2-Matrizen modulo 101.** Das Ergebnis wird durch wiederholte
   gewöhnliche Matrixmultiplikation kontrolliert. Diese Anwendung etwa für
   endliche Zustandsrekurrenzen zeigt, dass die umgebende Algebra nicht
   kommutativ sein muss.
3. **Wiederholung einer Zeichenfolge.** Das SDK kompiliert denselben Plantyp
   für Konkatenation; `String.repeat` ist das unabhängige Ergebnisorakel.
   Dieses Beispiel belegt Übertragbarkeit und behauptet keine Beschleunigung
   gegenüber der Standardbibliothek.

Für den dichten Exponenten `2^127 - 1` wählt das Modell `(10, 1, 1, 0)` einen
Fensterplan mit strikt kleinerem Modellwert. Mit `(1, 1, 0, 10000)` bleibt der
Binärplan erhalten. Nullgewichte, Identität und dünn besetzte Exponenten
prüfen die deterministische Gleichstandsregel. Weitere Tests gleichen alle
gemeldeten Operationszahlen und Zellzahlen gegen tatsächliche Ausführungen
des separaten Compilers ab. Falsche Voraussetzungen, maximale Gewichte,
Arbeitsteilbudgets, begrenzte Zustände, Abbruch und SDK-Kandidatenlimits sind
eigene Gegenkontrollen.

## Reproduktion

Voraussetzung sind die Java- und Maven-Versionen des Repositorys. Aus dem
Repository-Stamm:

```sh
mvn -pl regelsuche-optimization-sdk -am test \
  -Dtest=FixedPowerPortfolioTest,FixedPowerPortfolioSdkTest,FixedPowerCoreTest,WindowedPowerTest,FixedPowerPlanTest,SharedPowerSdkTest,UnitInverseReusePlanTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Die Prüfungen belegen diese Auswahl- und Ausführungsverträge. Die früheren
[Bouncy-Castle-Verbrauchermessungen](../../research/benchmarks/bilinear-integer-selection/consumer/public-power/README.md)
bleiben an ihren ursprünglichen Quellstand gebunden; ihre Zeit- und Bytewerte
werden nicht als Messung dieses neuen Modellportfolios ausgegeben.
