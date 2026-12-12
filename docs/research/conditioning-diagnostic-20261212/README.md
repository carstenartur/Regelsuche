# Begrenzte Diagnose der numerischen Formelkondition

Status: eigenständiges optionales Kernexperiment auf Basis von
`64850fc511e3b611bb6ffa081d3682f42d327e08`, 12. Dezember 2026.
Kein historischer ERBench-/SRBench-Fall wird neu gefittet, gewertet oder
umklassifiziert. Die neue Diagnose ist kein Bestandteil der Standardauswahl.

## Hypothese und Quellen

Algebraisch gleichwertige Formeln können sehr verschieden auf kleine lokale
Störungen ihrer Zwischenwerte reagieren. Eine begrenzte Diagnose könnte
solche Unterschiede sichtbar machen, bevor ein späterer Versuch ihren Nutzen
für die Modellwahl untersucht. Die zugrunde liegende Hypothese stammt aus
Yu et al., ICML 2026,
[Effective Information Criterion (EIC)](https://proceedings.mlr.press/v306/yu26az.html).
Die Regelsuche-Implementierung ist eigenständig geschrieben; sie übernimmt
keinen Quellcode aus der offiziellen Implementierung.

Der [Recherchebericht](../time-budget-research-20261212.md) ordnet diesen
Versuch gegenüber Profiling, begrenzter Normalisierung, Budgetvergabe und
rationaler Approximation ein. Die dort vorgeschlagenen Auswahl- und
Wettbewerbsversuche sind weiterhin offen. Die offizielle
[EIC-Dokumentation](https://github.com/tsinghua-fib-lab/EIC/blob/main/README.md)
nennt korrigierte frühe PySR-Vergleiche einschließlich unterschiedlicher
CPU-Kernzahlen; Literaturgewinne sind keine Regelsuche-Ergebnisse.

## Ausführbarer Vertrag

`ScientificFormulaConditioning.analyze(program, inputRows, limits)` bzw.
`analyze(model, inputRows, limits)` arbeitet ausschließlich mit Eingaben.
Zielwerte, Anpassung, Kandidatenerzeugung und Rangfolge gehören nicht zu
diesem API. `EquationModel` muss seinen tatsächlich ausgeführten nativen
Prädiktor offenlegen; ein Ausdruckstext oder opaque Callback reicht nicht.

```java
var diagnostic = ScientificFormulaConditioning.analyze(
        fittedModel,
        selectedTrainingInputs,
        ScientificFormulaConditioning.Limits.defaults());
// Score nur bei diagnostic.status() == Status.ESTIMATED verwenden.
```

Die Grenzen gelten für die gesamte Anfrage. Der Standard erlaubt höchstens
256 Baumknoten und 128 bereits vom Aufrufer gewählte Zeilen. Einstellbar sind
1–8.192 Knoten und 1–1.024 Zeilen. Eine zu große Anfrage liefert `UNKNOWN`,
ohne stillschweigend Stichproben zu kürzen oder auszuwählen. Dies begrenzt
Arbeitsmenge und Speicher, garantiert aber keine konkrete Wandzeit.

Vor der ersten Vorhersage prüft die Diagnose den typisierten nativen Baum.
Unterstützte gewöhnliche Bäume erzeugen genau ein Traceereignis pro Knoten
und Zeile. Die Diagnose verwendet die tatsächlichen Binär64-Zwischenwerte
aus `ScientificNativeProgram.trace`; die native Vorhersage behält ihre
Operationsreihenfolge. Sie wird weder vereinfacht noch neu geklammert.
Der Postorderplan enthält Kinderindizes; pro Zeile genügen zwei begrenzte
Varianzarrays und eine begrenzte native Trace. Nicht unterstützte Spezialbäume
werden vor einer Auswertung abgewiesen, auch wenn ihre Trace mehr Ereignisse
als gewöhnliche Bäume liefern könnte.

Das Ergebnis nennt Status, Grund, optionalen Score, Knotenpfad, vollständig
ausgewertete Stichproben und tatsächlich ausgeführte Knotenereignisse.
Ein unvollständiger Lauf erhält keinen partiellen Score. Die Arbeitszählung
enthält die vollständige Trace einer Zeile, auch wenn ein Zwischenwert
erst bei der anschließenden Diagnose als ungeeignet erkannt wird.

### Modell und Score

Jedes Blatt und jede Operationsvorkommnis erhält unabhängige lokale relative
Störung mit Einheitsvarianz. Für einen nichtsingulären Knoten gilt im
linearen Störungsmodell

\[
s_k^2(x)=1+\sum_{i\in\mathrm{children}(k)}
\left|\frac{y_i(x)}{y_k(x)}
\frac{\partial f_k}{\partial y_i}\right|^2s_i^2(x),
\qquad s^2_{\mathrm{leaf}}=1.
\]

Der ausgegebene Schätzwert ist

\[
\max_k\log_{10}\sqrt{\frac1n\sum_{j=1}^n s_k^2(x_j)}.
\]

Damit bleibt eine empfindliche innere Operation sichtbar, auch wenn die
äußere Operation ihre Störung abschwächt. Die Berechnung verwendet
Log-Sum-Exp für Varianzen und Stichprobenmittel. Relative Ableitungen
werden ebenfalls als Logarithmen gebildet; große Produkte und Quadrate
müssen nicht darstellbar sein. Beispielsweise bleibt die Diagnose von
`sin(1e308)` endlich, obwohl das quadrierte relative Ableitungsmaß die
Binär64-Darstellung übersteigt.

Dies ist eine **Baumdiagnose mit unabhängigen Vorkommnissen**. Wiederholt
verwendete Eingaben oder identische Teilbäume werden nicht als korrelierte
Fehlerquellen eines gemeinsam ausgewerteten DAG behandelt. Die analytischen
lokalen Ableitungen werden an nativen Binär64-Zwischenwerten ausgewertet;
das tatsächliche Rundungsfehlerverhalten jeder Maschinenoperation wird
nicht statistisch kalibriert. Der Score ist weder eine garantierte Anzahl
verlorener Ziffern noch eine Fehlergrenze oder ein physikalisches Plausibilitätsurteil.

### Unterstützte Operationen und ausdrückliche Grenzen

| Bereich | Verhalten |
| --- | --- |
| Eingaben, Literale, `add`, `subtract`, `multiply`, `divide` | Schätzwert bei endlichen, von null verschiedenen Zwischenwerten |
| `negate`, `abs`, `sqrt`, `cbrt`, `exp`, `log`, `log1p`, `sin`, `cos`, `tanh`, `atan` | Glattes lokales relatives Störungsmodell auf dem jeweiligen gültigen Bereich |
| `power`, `sign`, spezialisierte Logprodukte, weitere Primitive | `UNKNOWN / UNSUPPORTED_OPERATION` vor Auswertung |
| Native Endlichkeits- und Nennerguards | `UNKNOWN / GUARDED_PROGRAM` vor Auswertung, auch wenn die konkrete Zeile den Guard passieren würde |
| Opaque Prädiktoren | `UNKNOWN / OPAQUE_MODEL`, kein Callbackaufruf und keine Interpretation des Ausdruckstextes |
| Null irgendeines benutzten Blatts oder Zwischenwerts | `UNKNOWN / SINGULAR_VALUE`, einschließlich signierter Null und Unterlauf; keine Epsilon-Ersetzung |
| NaN oder unendlicher Zwischenwert | `UNKNOWN / NONFINITE_VALUE`, auch bei endlichem Endergebnis |
| Übergröße oder leere Stichprobe | `UNKNOWN / NODE_LIMIT`, `SAMPLE_LIMIT` oder `EMPTY_SAMPLES` |

Die Nullregel ist bewusst konservativ. Auch eine gültige Identität wie
`x + 0` kann deshalb unbekannt bleiben. Das ist keine Ablehnung dieser Formel.
Ebenso darf ein hoher Score legitime starke Schwingungen, Wachstum oder
physikalische Singularitäten nicht automatisch aus der Suche entfernen.
Unterstützung für neue native Primitive ist ausdrücklich hinzuzufügen; ein
späteres Enum-Mitglied wird nicht versehentlich als gut konditioniert bewertet.

## Unabhängige konstruierte Kontrollen

Der gezielte Test prüft zehn Fällegruppen, ohne öffentliche Benchmarkdaten:

- `x` gegenüber `(x + 1e12) - 1e12`: auf `x = 1, 2, 4, 8` gleiche
  Vorhersagebits, aber deutlich unterschiedliche Diagnose. Eine unabhängig
  ausmultiplizierte Varianzformel prüft den Score der Subtraktion.
- `log1p(x)` gegenüber `log(1 + x)` auf positiven Zweierpotenzen nahe null:
  mathematisch gleiche Funktionen und übereinstimmende Vorhersagen auf den
  gewählten Kontrollpunkten, aber stark unterschiedliche Kondition. Bei
  `x = 2^-54` wird die zu null gerundete expandierte Form ausdrücklich unbekannt.
- `log(exp(x))` gegenüber `x`: die empfindliche innere Exponentialfunktion
  bestimmt den maximalen Score, auch wenn die äußere Logarithmusoperation
  die Störung abschwächt.
- Unabhängige analytische Einoperationsvarianzen für alle unterstützten
  Operationen; `sin(1e308)` als Überlaufkontrolle für die Varianzakkumulation.
- Guard-/Spezial-/Opaque-Ablehnung vor Auswertung, Null und Nichtendlichkeit,
  Grenzen und fehlende Eingabespalten; keine partiellen Scores.
- Zwei unterschiedlich geklammerte Additionen mit unterschiedlichen
  Binär64-Ergebnissen behalten nach der Diagnose ihre ursprünglichen Bits.
  Eingaben und nativer Quellbaum bleiben unverändert.

## Reproduktion und Kostenbeobachtung

Gezielter Maven-Aufruf mit Java 25 vom Repository-Stamm:

```bash
./mvnw -B -ntp -pl regelsuche-math-algorithms -am test \
  -Dtest=ScientificFormulaConditioningTest,ScientificNativeProgramTest,ScientificExpressionExportTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

`ScientificConditioningOverheadProbe` ist eine kleine separate
Kostenbeobachtung und kein JMH-Leistungsnachweis. Sie verwendet 128 konstruierte
positive Eingaben, 64 Aufwärmrunden und den Median aus neun Messblöcken.
Die Vergleichskosten sind ein vollständiger nativer Vorhersagedurchgang
über dieselben Zeilen. Die Diagnosekosten enthalten Planaufbau, native
Trace und Varianzaggregation; die Diagnose wird dabei als zusätzlicher
Durchgang ausgeführt. Eine spätere Einbindung dürfte diese Kosten nicht
aus dem Suchbudget ausblenden.

```bash
java -cp regelsuche-math-algorithms/target/test-classes:regelsuche-math-algorithms/target/classes:regelsuche-core/target/classes:regelsuche-measurement-core/target/classes:regelsuche-validation/target/classes:regelsuche-search/target/classes \
  de.regelsuche.math.algorithms.scientific.ScientificConditioningOverheadProbe
```

Der [erste gezielte Maven-Lauf](maven-first.txt) besteht mit **22 Tests**, davon
zehn neue Diagnosekontrollen, ohne Fehler oder Auslassung. Der Lauf verwendet
Temurin 25.0.5.1+2 und den lokal vorhandenen Maven-3.10.2-Wrapper. Die strikten
Kompilierungen der wissenschaftlichen Haupt- und Testklassen sind ebenfalls
erfolgreich. Die gesamte Reaktorwandzeit beträgt 28,320 Sekunden; sie ist
keine Laufzeit der Diagnose selbst. Im Textlog sind ausschließlich
nachlaufende Leerzeichen entfernt.

Die anschließende einzelne Kostenbeobachtung lief ohne parallel angeforderten
Build. Die [unveränderten Rohdaten](overhead.csv) enthalten folgende Mediane
pro vollständigem Durchgang über 128 Zeilen:

| Konstruierte Formel | Knoten | Reine Vorhersage | Diagnose | Verhältnis | Score |
| --- | ---: | ---: | ---: | ---: | ---: |
| `log1p(x)` | 2 | 0,807 µs | 83,807 µs | 103,9× | 0,1505 |
| `log(1 + x)` | 4 | 1,844 µs | 389,272 µs | 211,1× | 11,2452 |
| `(x + 1024) - 1024` | 5 | 1,304 µs | 63,371 µs | 48,6× | 14,3435 |

Die Eingaben sind `x_i = 2^-40 * (i+1)` für `i=0..127`. Die Messung dauert
insgesamt weniger als eine Sekunde und kontrolliert weder alle JIT-/GC-Effekte
noch unterschiedliche Rechner. Aus den unterschiedlichen Medianen folgt
kein belastbarer relativer Kostensatz einzelner Operatoren. Die Beobachtung
zeigt einen kleinen absoluten, aber gegenüber reiner Vorhersage erheblichen
Zusatzaufwand. Es gibt keine zugesicherte Maximaldauer und keinen Nachweis
einer Beschleunigung. Die Diagnose deshalb auf jeden Suchkandidaten
anzuwenden, wäre durch diesen Versuch nicht begründet.

## Folgerung

Der Versuch prüft eine eng begrenzte Diagnose und deren tatsächliche Kosten.
Eine Verbesserung der Modellwahl, der Extrapolation oder des Wettbewerbsrangs
ist damit nicht bewiesen. Ein nächster Versuch müsste die Diagnosekosten in
ein gleiches Gesamtzeitbudget einrechnen, neue Familien vorab festlegen,
Formelwiederfindung und Extremfehler gemeinsam bilanzieren und unbekannte
Diagnosen sichtbar lassen. Der historische Status `NOT_QUALIFIED` bleibt
unverändert.
