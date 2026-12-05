# Rationale LP-Zeugen suchen und affine Folgerungen verwenden

`LinearProgramSearch` erzeugt für das rationale Maximierungsproblem

\[
\max c^T x\quad\text{unter}\quad Ax\leq b
\]

einen Unzulässigkeitsbeleg, ein primal-duales Optimum oder einen zulässigen
Strahl mit Einheitsgewinn. Die Suche verwendet einen klassischen exakten
Zweiphasen-Simplex. Jede erfolgreiche Ausgabe wird anschließend durch
`LinearProgramVerifier` auf dem ursprünglichen Tripel `(A,b,c)` geprüft.
`AffineImplication` verwendet diese Suche tatsächlich, um aus den Zeilen
`Ax <= b` eine weitere Ungleichung `c^T x <= d` abzuleiten oder eine konkrete
Gegenbelegung zu erzeugen.

## Vertrag und mathematische Aussagen

Die unveränderliche Quelle ist `LinearProgramCertificates.Problem` mit
`ExactRational`-Koeffizienten, mindestens einer Zeile und einer Spalte.
Variablen sind vorzeichenfrei. Eine Gleichung lässt sich als zwei
Ungleichungen eingeben; eine vollständig freie zulässige Menge lässt sich
durch die tautologische Zeile `0 <= 0` darstellen. Zeilen und Spalten behalten
ihre ursprüngliche Reihenfolge in allen ausgegebenen Vektoren.

| Zertifikat | Unabhängig nachgerechnete Bedingungen | Aussage |
| --- | --- | --- |
| `Infeasible(source,y)` | `y >= 0`, `A^T y = 0`, `b^T y < 0` | Die Nebenbedingungen sind widersprüchlich. Die Suche normiert zusätzlich auf `b^T y = -1`. |
| `Optimal(source,x,y)` | `Ax <= b`, `y >= 0`, `A^T y = c`, `c^T x = b^T y` | `x` erreicht das globale Maximum. |
| `Unbounded(source,x,v)` | `Ax <= b`, `Av <= 0`, `c^T v = 1` | `x + t v` ist für alle `t >= 0` zulässig und verbessert das Ziel um `t`. |

Die Bedingungen und ihre Folgerungen werden auch im bestehenden
[Zertifikatsvertrag](linear-program-certificates.md) beschrieben. Insbesondere
bindet auch ein Unzulässigkeitsbeleg die vollständige Quelle einschließlich
der Zielfunktion. `VERIFIED` bezeichnet ausschließlich eine erfolgreich
nachgerechnete Ausgabe. `UNAVAILABLE` enthält kein Zertifikat und lässt die
mathematische Klassifikation offen.

## Numerische Solver-Ergebnisse über das Java-SDK nachprüfen

Wenn ein externer Solver bereits einen primalen Punkt und duale Multiplikatoren
liefert, kann der Verbraucher daraus einen exakten Optimalitätsbeleg gewinnen.
Das SDK erwartet die ursprüngliche Spalten- und Zeilenreihenfolge der Form
`max cᵀx` unter `Ax ≤ b` mit freien Variablen. Schranken an einzelnen Variablen
gehören als eigene Zeilen ins Originalproblem. Hat der Solver `min −cᵀx`
gerechnet, brauchen die zugehörigen Marginalwerte für obere Ungleichungen
beim Wechsel zu diesem Maximierungsproblem das umgekehrte Vorzeichen.

```java
// Das Beispiel aus scipy.optimize.linprog mit den letzten beiden Zeilen
// um 3 bzw. 7 skaliert. Das verändert den optimalen Punkt und Wert nicht.
var problem = new LinearProgramCertificates.Problem(
    List.of(List.of(integer(-3), ONE), List.of(integer(3), integer(6)), List.of(ZERO, integer(-7))),
    List.of(integer(6), integer(12), integer(21)), List.of(ONE, integer(-4)));
var result = LinearProgramSdk.reconstructOptimal(problem,
    List.of(10.0, -3.0), List.of(0.0, 0.3333333333333333, 0.8571428571428571),
    10, OptimizationBudget.DEFAULT, CancellationToken.NONE);
```

Der rekonstruierte Punkt ist `(10, −3)`, die Multiplikatoren sind
`(0, 1/3, 6/7)`. Beide Seiten der Dualitätsgleichung ergeben exakt 22.
Bei einer vermuteten Unzulässigkeit akzeptiert `reconstructInfeasible`
einen Vektor von Farkas-Multiplikatoren. Eine gültige Skalierung genügt.
[Originalbeispiel und Vorzeichenkonvention bei SciPy](https://docs.scipy.org/doc/scipy/reference/generated/scipy.optimize.linprog.html#examples)

Der gemeinsame Mathematikkern liest jeden endlichen binary64-Wert exakt ein.
Für die Nennergrenzen 1, 2, 4, … und abschließend die angegebene Obergrenze
bestimmt er je Koordinate einen nächstgelegenen Bruch über Kettenbrüche.
Jede Stufe erzeugt einen Kandidaten. Der bestehende Prüfer rechnet alle
Bedingungen am rationalen Originalproblem nach. Bei Erfolg enthält das
Ergebnis wie bei der exakten Suche einen Beleg vom Typ `Optimal` oder `Infeasible`.
`UNAVAILABLE` enthält den Abbruchgrund und lässt die Klassifikation des LPs offen.
Der Aufrufer kann anschließend die exakte Suche mit einem eigenen Budget verwenden.
Eine kleine numerische Abweichung allein berechtigt zu keiner Aussage über
Zulässigkeit oder Optimalität.

Der Aufrufer begrenzt den Nenner jeder Komponente und die Zahl der Kandidaten.
Rekonstruktion und Prüfung teilen sich die Grenzen für Arbeit, gleichzeitig
gehaltene Zellen, Zeit und Abbruch. Stufenweise komponentenweise Rundung ist
unvollständig. Ein mathematisch gültiger Zeuge kann andere Koordinaten
erfordern als die so erzeugten Kandidaten.

Die Idee der gestuften Rationalisierung stammt aus Stefan Szeiders Arbeit
über VIPR-Zertifikate für ganzzahlige Optimierung. Dieser SDK-Einstieg
behandelt rationale lineare Programme und verwendet den vorhandenen LP-Prüfer.
[Publikation bei Dagstuhl, CP 2026](https://doi.org/10.4230/LIPIcs.CP.2026.52)

### Messung und unabhängig erzeugte Lösungsvorschläge

Für den JMH-Vergleich starteten beide vollständigen Verfahren beim gleichen
rationalen Problem. Apache Commons Math 3.6.1 berechnete den primalen Punkt
und die Dualmultiplikatoren in zwei Gleitkomma-Simplexläufen. Die Gesamtzeit
umfasst Konvertierung, beide Läufe, Rekonstruktion und exakte Prüfung.
Der dritte Messpfad beginnt mit vorberechneten Vorschlägen.

| Fall | Exakter Simplex mit Prüfung | Numerischer Gesamtweg mit Prüfung | Prüfung ab vorhandenen Vorschlägen |
| --- | ---: | ---: | ---: |
| Skaliertes SciPy-Beispiel, Optimum 22 | 64,84 ± 2,48 µs | 51,06 ± 1,27 µs | 48,01 ± 1,64 µs |
| Transport mit zwei Quellen und drei Zielen, Mindestkosten 9 | 2.344,73 ± 52,39 µs | 153,33 ± 4,32 µs | 146,59 ± 9,93 µs |

JMH 1.36, OpenJDK 25.0.5, ein Messthread, zwei JVM-Forks je Verfahren und
Fall, je drei Aufwärm- und fünf Messintervalle zu 500 ms. Angegeben sind der
Mittelwert pro Aufruf und die von JMH ausgewiesene 99,9-Prozent-Fehlerspanne.
Gemessen wurden zwei kleine, erfolgreich rekonstruierte Optima. Die Kosten
eines zusätzlichen exakten Suchlaufs nach einem Fehlschlag sind offen.
[Rohmessungen und JVM-Parameter](../../research/benchmarks/lp-reconstruction/observations.json)

Separat lieferte SciPy 1.17.0 mit HiGHS (`highs-ds`, ein Thread) numerische
Vorschläge für je 20 generierte Produktionsplanungs-, Transport- und
Unzulässigkeitsfälle (Zufallsstartwert 17071). Für die Unzulässigkeitsfälle
lieferte ein numerisches Hilfs-LP einen Zeugen mit `Aᵀy = 0`, `bᵀy = −1`,
`y ≥ 0`. Das SDK rekonstruierte bei maximalem Nenner 4096 alle 60 Belege.
Eine unabhängige Python-Prüfung mit `Fraction` bestätigte die Bedingungen
an den ursprünglichen Daten. Die gespeicherten Solver-Ausgaben ermöglichen
eine Wiederholung der SDK-Prüfung allein mit Java und Maven.
[Alle 60 Eingaben und Vergleichswerte](../../research/benchmarks/lp-reconstruction/src/test/resources/scipy-highs-hints.jsonl)

Die folgenden Maven-Aufrufe starten im Repository-Stamm mit Java 25.

```sh
mvn -B -pl regelsuche-bom,regelsuche-optimization-sdk -am \
  '-Dtest=LinearProgram*,AffineImplication*' -Dsurefire.failIfNoSpecifiedTests=false install
mvn -B -f research/benchmarks/lp-reconstruction/pom.xml -Djacoco.skip=true test
```

## Zweiphasen-Simplex und Rückübersetzung

Jede freie Variable wird als `x_j = z_j - z_(n+j)` mit zwei nichtnegativen
Variablen dargestellt. Die Ungleichungen erhalten ursprüngliche
Schlupfvariablen:

\[
[A,-A,I]z=b,\qquad z\geq0.
\]

Eine Zeile mit negativer rechter Seite wird einschließlich ihres
Schlupfkoeffizienten mit `-1` multipliziert. Für jede Zeile kommt eine
künstliche Variable hinzu. Deren Einheitsmatrix liefert eine unmittelbar
zulässige Anfangsbasis für das Hilfsproblem. Phase eins maximiert das
Negative der Summe aller künstlichen Variablen.

Ein negativer optimaler Hilfswert liefert den Farkas-Multiplikator. Bei
Hilfswert null haben alle noch basischen künstlichen Variablen den Wert
null. Sie werden durch Pivots auf nichtkünstliche Spalten aus der Basis
entfernt. Solche Spalten existieren: Die ursprünglichen Schlupfspalten
machen `[A,-A,I]` auch bei redundanten oder degenerierten Eingabezeilen
vollzeilenrangig. Ein Pivot in einer Zeile mit rechter Seite null bewahrt
die Zulässigkeit unabhängig vom Vorzeichen des gewählten Koeffizienten.
Danach optimiert Phase zwei die ursprüngliche Zielfunktion; künstliche
Variablen dürfen nicht mehr eintreten.

Der Tableauzustand enthält `B^-1 M`, `B^-1 b`, die Basisindizes und die
negativen reduzierten Kosten. Die ursprünglich vorzeichenbehafteten
Schlupfspalten bewahren die Transformation der Originalzeilen. Ihre
Zielfunktionskoeffizienten sind deshalb unmittelbar die Multiplikatoren
`y` der Originalquelle. Für einen unbeschränkten Eintritt ist die
Standardformrichtung eins in der eintretenden Variablen und das Negative
der Eintrittsspalte in den Basisvariablen. Nach Rückübersetzung aus
`x+ - x-` wird sie auf `c^T v = 1` skaliert.

Beide Optimierungsphasen wählen den kleinsten Index mit verbessernden
reduzierten Kosten. Bei gleichem minimalem Quotienten verlässt die Variable
mit dem kleinsten Basisindex die Basis. Diese Bland-Regel vermeidet Zyklen
auch bei degenerierten Pivots. Die Suche setzt keine Ecke im ursprünglichen
Variablenraum voraus: Gerade vorzeichenfreie Variablen, Streifen, affine
Unterräume und Linealität werden durch die Standardform erfasst.

Die Implementierung ist ein dichter klassischer Simplex mit potenziell
exponentiell vielen Pivots und wachsenden rationalen Zwischenwerten. Sie
implementiert keine der neuen streng polynomialen LP-Komplexitätsaussagen.
Es wird kein Laufzeitvorteil gegenüber etablierten LP-Paketen behauptet.

## Der tatsächliche Verbraucher: affine Implikation

`AffineImplication.Request(problem, upperBound)` fragt nach

\[
Ax\leq b\quad\Longrightarrow\quad c^T x\leq\mathrm{upperBound}.
\]

Affine Konstanten stehen auf den rechten Seiten: `a^T x + alpha <= beta`
wird als `a^T x <= beta - alpha` eingegeben. Die vollständige typisierte
Anfrage `(A,b,c,upperBound)` ist die Quelle jedes Belegs. Änderungen an
Nebenbedingungen, Zielfunktion oder Schlussgrenze machen einen zuvor
erzeugten Beleg für die geänderte Anfrage ungültig.

| Suchausgabe | Beleg | Nachprüfung |
| --- | --- | --- |
| `PROVED` | `Proof(request, Infeasible(...))` | Widersprüchliche Prämissen erlauben die Folgerung; der Farkas-Beleg wird geprüft. |
| `PROVED` | `Proof(request, Optimal(...))` | Das geprüfte Maximum ist höchstens die Schlussgrenze. |
| `REFUTED` | `Counterexample(request,x)` | Alle ursprünglichen Prämissen gelten, aber `c^T x` liegt strikt über der Schlussgrenze. |
| `UNAVAILABLE` | Kein Beleg | Das gemeinsame Budget genügte nicht für die vollständige Suche und Prüfung. |

Liegt ein endliches Maximum oberhalb der Grenze, liefert dessen Primalpunkt
die Gegenbelegung. Bei einem unbeschränkten LP benutzt der Verbraucher den
geprüften Einheitsstrahl. Ist der Startpunkt noch kein Gegenbeispiel, setzt
er `t = upperBound - c^T x + 1` und gibt `x + t v` aus. Die unabhängige
`AffineImplicationVerifier`-Prüfung rechnet anschließend die ursprünglichen
Ungleichungen und die strikte Verletzung direkt nach. Sie benötigt dafür
weder das Simplextableau noch den Entstehungsweg der Gegenbelegung.

Der Verbraucher benötigt keine vom Aufrufer vorgegebenen Multiplikatoren,
Primalpunkte oder Strahlen. Er behandelt geschlossene affine Ungleichungen;
ein Vertrag für strikte Prämissen oder ganzzahlige Variablen ist nicht Teil
dieser Schnittstelle.

### Beispiel über das SDK

```java
var source = new LinearProgramCertificates.Problem(
    List.of(List.of(ONE, ONE), List.of(NEGATIVE_ONE, ZERO), List.of(ZERO, NEGATIVE_ONE)),
    List.of(ExactRational.integer(4), ZERO, ZERO),
    List.of(ONE, ONE));
var request = new AffineImplication.Request(source, ExactRational.integer(4));
var result = LinearProgramSdk.imply(request, OptimizationBudget.DEFAULT, CancellationToken.NONE);
// PROVED: x >= 0, y >= 0 und x + y <= 4 implizieren x + y <= 4.

var stronger = new AffineImplication.Request(source,
    new ExactRational(BigInteger.valueOf(39), BigInteger.TEN));
var counterexample = LinearProgramSdk.imply(
    stronger, OptimizationBudget.DEFAULT, CancellationToken.NONE);
// REFUTED: Die ausgegebene zulässige Gegenbelegung erreicht x + y = 4 > 39/10.
```

`LinearProgramSdk.search` liefert die allgemeinen LP-Zertifikate.
`LinearProgramSdk.verifyImplication` prüft gespeicherte Implikationsbelege
unabhängig nach. Die SDK-Methoden delegieren ohne eigene Mathematik. Sie
übernehmen `maximumWork`, `maximumStates` als Zellgrenze und `timeoutMillis`;
`maximumCandidates` ist für diesen deterministischen Simplex ohne
Kandidatenkatalog nicht maßgeblich.

## Gemeinsame Ressourcenrechnung

Tableauaufbau, Pivots, Rückübersetzung und LP-Ausgabeprüfung verwenden
dasselbe `CertificateWork`-Objekt. Beim Implikationsaufruf gehören auch
Schlussgrenze, Gegenbeispielkonstruktion und unabhängige Verbraucherprüfung
zu demselben Arbeits- und Zeitbudget. Ein verschachtelter Aufruf beginnt
kein neues Budget. Vor der Ausgabe liegt ein letzter Abbruch- und Zeittest.

Vor der Tableauallokation werden die Quellgröße und die Dimensionen
geprüft, bevor sie verengt oder multipliziert werden. Für `m` Prämissen
und `n` freie Variablen gibt es `m+1` Tableauzeilen mit jeweils
`2n+2m+1` Einträgen. Die Reservierung zählt zusätzlich Zeilenreferenzen,
Basisindizes, Originalquelle, Ausgabearrays und unveränderliche Kopien.
Die Implikation reserviert ihre zusätzlich erhaltene Schlussgrenze und die
gegebenenfalls erzeugte Gegenbelegung. Die Grenze ist konservativ und
zählt logische Zellen, keine Java-Heap-Bytes. Die globale Obergrenze des
gemeinsamen Zählers beträgt eine Million Zellen.

Eingaben, Operanden und rationale Ergebnisse unterliegen der bestehenden
65.536-Bit-Grenze für Zähler und Nenner. Die Arbeitszählung berücksichtigt
deren Bitlängen. Einzelne `BigInteger`-Operationen werden nicht mitten im
Aufruf unterbrochen; Zeit und Abbruch sind Kontrollpunktgrenzen. Ein
Arbeits-, Zell-, Zeit-, Abbruch- oder Bitlimit ergibt ausschließlich
`UNAVAILABLE`. Auch eine unerwartete interne Tableauinvariante oder ein
ungültiger erzeugter Beleg wird niemals als mathematische Unzulässigkeit
ausgegeben.

## Unabhängige Kontrollen und Reproduktion

`LinearProgramSearchTest` enthält:

- einen gekoppelten Zweivariablenfall mit eindeutigem Optimum `(3,1)` und
  Wert 11 sowie einen rationalen Fall mit negativem freien Variablenwert;
- Farkas-Erzeugung für widersprüchliche Zeilen und eine unmögliche Nullzeile;
- einen Strahl mit negativem zulässigem Start, Streifen ohne Ecken,
  vollständig freie Ebenen, redundante Gleichungen und degenerierte Zeilen;
- einen degenerierten Vier-Variablen-Fall mit getrennt angegebenem
  Primalpunkt und Dualmultiplikator, beide mit Wert eins;
- alle 243 Einvariablenprobleme mit zwei Nebenbedingungen und
  Koeffizienten aus `{-1,0,1}`, unabhängig durch Intervallgrenzen klassifiziert;
- 48 gekoppelte Fälle mit zwei bis fünf Variablen: 16 invertierbar
  transformierte rationale Boxen mit unabhängig berechnetem Optimalwert,
  16 Widersprüche aus einer umgekehrten Intervallgrenze und 16
  unbeschränkte Fälle durch Entfernen einer relevanten oberen Grenze;
- verfälschte und quellenfremde erzeugte Belege, knappe Arbeitsgrenzen,
  Zellgrenzen, sofortigen und späten Abbruch, Zeitablauf, übergroße Eingaben
  und Bitwachstum aus zunächst zugelassenen Eingaben.

`AffineImplicationTest` prüft bewiesene und widerlegte Schlussgrenzen,
vakuose Folgerungen, endliche Gegenbelegungen aus Strahlen, geänderte
Prämissen und Schlussgrenzen, gefälschte Belege und die gemeinsame
Ressourcenrechnung. Die SDK-Kontrollen rufen denselben Such- und
Verbraucherpfad mit SDK-Budgets auf. Die bisherigen 13 Zertifikats- und
Trägerreduktionstests bleiben Bestandteil des gezielten Testlaufs.

Mit Java 25 und Maven 3.9.9 oder neuer:

```sh
mvn -B -ntp -pl regelsuche-optimization-sdk -am \
  -Dtest=LinearProgramSearchTest,AffineImplicationTest,LinearProgramSearchSdkTest,LinearProgramSdkTest,LinearProgramCertificatesTest \
  -Dsurefire.failIfNoSpecifiedTests=false -Dmaven.compiler.failOnWarning=true test
```

Die Suchverfahren sind implementierte, unabhängig nachgerechnete
Standardverfahren. Die endlichen Kontrollen belegen weder eine formale
Implementierungskorrespondenz noch eine allgemeine Laufzeit- oder
Skalierungsverbesserung.
