# Mathematical Algorithms

Regelsuche kombiniert Rewrite-Suche mit optionalen mathematischen
Validierungs-, Faktorisierungs- und Discovery-Backends. Direkte Rewrite-Regeln
bleiben von algorithmischen Backends getrennt: Ein Backend liefert ein
mathematisches Ergebnis oder einen Vorschlag, aber nicht automatisch eine
autorisierte Suchkante oder einen wissenschaftlichen Claim.

## Registry und Verantwortung

Der aktuelle Registry-Fokus liegt auf:

- `polynomialEquivalence`;
- `groebnerBasis`;
- `jasBackend`;
- `singularBackend`;
- `knuthBendix`;
- `criticalPairs`;
- `pslq`;
- `numericRelationSearch`.

Zusätzlich besitzt die domänenbewusste Polynomfaktorisierung eigene typisierte
Verträge. Sie ist kein untypisierter Registry-Aufruf, sondern trennt
Koeffizientendomäne, Polynomring, Request, Algorithmusstufe, Engine-Proposal und
Verifier-Evidence.

## Domänenbewusste Polynomfaktorisierung

Der Faktorisierungskern verwendet folgenden Trust Flow:

```text
CoefficientDomain
  -> PolynomialRing mit expliziter Monomordnung
  -> kanonisches SparsePolynomial
  -> FactorizationRequest
       -> Strukturgrenzen
       -> Kandidatenbudget
       -> nicht zurücksetzbares Arbeitsbudget
  -> allgemeine Algorithmusstufen
  -> FactorizationEngine: untrusted Proposal und BackendClaim
  -> FactorizationVerifier: Vertrags- und Produktprüfung
  -> verifier-ausgestellte Kandidaten und Report-Evidence
```

### Exakte Koeffizientendomänen

Implementiert sind:

```text
regelsuche.coefficients.integer/v1
regelsuche.coefficients.rational/v1
regelsuche.coefficients.prime-field/v1/p=<p>
```

`BigIntegerDomain` und `ExactRationalField` bilden `Z` beziehungsweise `Q`
exakt ab. `PrimeField` repräsentiert `F_p` für eine deterministisch geprüfte
positive `int`-Primzahl. Alle `BigInteger`-Repräsentanten werden modulo `p`
kanonisiert; Division verwendet die exakte modulare Inverse. Die Primzahl ist
Bestandteil der stabilen Domain-ID und damit der Polynomringidentität.

Es gibt keine zweite Brucharithmetik und keinen `double`-Einstieg in die exakte
Polynomdomäne.

### Polynomring, Sparse-IR und univariate View

`PolynomialRing` bindet Koeffizientendomäne, Variablenreihenfolge und eine
explizite Monomordnung. Implementiert sind lexikographische,
graduiert-lexikographische und graduiert-revers-lexikographische Ordnung.

`SparsePolynomial` ist die kanonische mathematische Identität. Die
`UnivariatePolynomialView` ist eine verlustfreie dichte
Koeffizientendarstellung für allgemeine Algorithmen:

```text
[a0, a1, ..., an]  <=>  a0 + a1*x + ... + an*x^n
```

Sie implementiert exakte Addition, Subtraktion, Skalierung, Multiplikation,
Ableitung, monische Normierung, Division mit Rest und exakt geprüfte
Quotientenbildung.

### Inhalt und primitiver Teil

`UnivariateContentNormalization` verarbeitet einen
`FactorizationRequest<BigInteger>` oder
`FactorizationRequest<ExactRational>` und erzeugt

```text
source = scalar * primitivePart
```

mit einem exakten rationalen Skalar und einem primitiven ganzzahligen Polynom
mit positivem Leitkoeffizienten. Nenner-LCM, ganzzahliger Inhalt,
Vorzeichenkanonisierung und beide Rekonstruktionsstufen sind budgetiert und in
der Evidence gebunden.

Source-Struktur und Gesamtarbeit bleiben Eigentum des `FactorizationRequest`.
`UnivariateContentPolicy` ergänzt ausschließlich die für diese Stufe neue
Zwischenkoeffizienten-Bitgrenze.

### Euklidischer GGT und quadratfreie Zerlegung

`UnivariatePolynomialAlgorithms.gcd` berechnet über einem exakten Feld einen
monischen euklidischen Polynom-GGT. `gcd(0, 0)` bleibt ausdrücklich
undefiniert. Unsupported Domain, Unsupported Shape, Budgeterschöpfung und
technischer Fehler sind getrennte Ergebnisse.

`SquareFreeDecomposition` führt über einem exakten Feld der Charakteristik null
eine Yun-artige Zerlegung aus. Sie bewahrt Multiplizitäten, rekonstruiert das
Quellpolynom und prüft für jeden ausgegebenen Faktor
`gcd(f, f') = 1`.

Quadratfrei bedeutet nicht irreduzibel.

## Deterministische Faktorisierung über `F_p[x]`

`FiniteFieldFactorization` implementiert die vollständige Faktorisierung eines
nichtkonstanten, quadratfreien univariaten Polynoms über dem ausdrücklich
deklarierten `PrimeField`.

### Algorithmischer Ablauf

```text
FactorizationRequest<BigInteger> über PrimeField(p)
  -> Struktur-, Kandidaten- und Work-Prüfung
  -> Monisierung und bewahrte Feldeinheit
  -> Ableitung und Quadratfreiheits-GGT
  -> Frobenius-Potenzen x^(p*j) mod f
  -> Berlekamp-Matrix Q - I
  -> deterministische RREF und Nullraumbasis
  -> unabhängige Nullraumprüfung
  -> deterministisches Splitting nach Basis und Restklassen
  -> exakte Rekonstruktion und paarweise Koprimheit
  -> Rabin-/Frobenius-Irreduzibilitätsprüfung
  -> issuer-owned vollständige F_p-Evidence
```

Die Berlekamp-Matrix wird spaltenweise aus `x^(p*j) mod f` aufgebaut. Vor der
Allokation prüft die Stufenpolitik die konservative Peak-Schranke

```text
3 * degree² <= maxMatrixCells
```

für Ausgangsmatrix, vollständige RREF-Kopie und Nullraumbasis im Worst Case.
RREF, Nullraumbasis und jeder Basisvektor werden unter demselben nicht
zurücksetzbaren Arbeitsbudget verarbeitet.

Das Splitting ist deterministisch: Basisvektoren werden kanonisch geordnet,
Restklassen in der Reihenfolge `0 .. p-1` betrachtet und Zwischenfaktoren nach
dem kanonischen Sparse-Polynommaterial sortiert. Dadurch stimmt die interne
Reihenfolge mit der Reihenfolge der ausgestellten Resultat-Evidence überein.

### Unabhängige Abschlussprüfung

Ein positives Resultat entsteht erst nach folgenden zusätzlichen Prüfungen:

- Einheit und Faktoren rekonstruieren exakt die Quelle im deklarierten
  `F_p[x]`;
- alle Faktoren sind monisch und nichtkonstant;
- unterschiedliche Faktoren sind paarweise koprim;
- die Faktoranzahl entspricht der Berlekamp-Nullität;
- für jeden Faktor erfüllt `x^(p^n) = x mod f` die Frobenius-Endbedingung;
- für jeden Primteiler `q` des Faktorgrades `n` gilt
  `gcd(f, x^(p^(n/q)) - x) = 1`.

Der letzte Punkt ist der Rabin-Irreduzibilitätstest. Bei zusammengesetzten
Faktorgraden werden alle unterschiedlichen Primteiler des Grades geprüft.

`COMPLETED` bedeutet damit vollständig und irreduzibel faktorisiert im
angegebenen Primkörper. Der Claim wird nicht auf ein ursprüngliches Polynom über
`Z[x]` oder `Q[x]` übertragen.

Das issuer-eigene Ergebnis exponiert außerdem den Hash des Quellpolynoms, das
bereits über den vollständigen `FactorizationRequest` in der v1-Zertifikats-ID
gebunden ist. Diese Projektion erlaubt einer äußeren Algorithmusstufe, die
Quellidentität des verschachtelten Zertifikats zu prüfen, ohne die bestehende
Zertifikatsidentität zu verändern.

### Grenzen und Budgets

`FiniteFieldFactorizationPolicy` bindet ausschließlich algorithmusspezifische
Grenzen:

- `Algorithm.DETERMINISTIC_BERLEKAMP_V1`;
- maximale Anzahl enumerierter Feldelemente;
- maximale Peak-Anzahl dichter Matrixzellen.

Alle übrigen Grenzen stammen aus dem `FactorizationRequest`. Ein
paketinterner Einstieg akzeptiert ein bereits belastetes
`PolynomialWorkBudget`; eine abweichende Budgetautorität wird als technischer
Fehler abgelehnt. Unterläufe und Policy-Grenzen bleiben
`BUDGET_INCONCLUSIVE`, nicht Irreduzibilität.

Details und Reproduktionsbefehle stehen unter
[Deterministische Faktorisierung über Primkörpern](finite-field-factorization.md).

## Deterministische Auswahl einer geeigneten Primzahl

`SuitablePrimeSelection` übernimmt ein kanonisches primitives, nichtkonstantes
Polynom in `Z[x]` mit positivem Leitkoeffizienten. Die Stufe wählt keine
Primzahl über ein verborgenes CAS-Verhalten, sondern konsumiert eine vollständig
gebundene `SuitablePrimeSelectionPolicy`.

Die Policy besitzt eine streng aufsteigende Liste zulässiger Primzahlen. Der
konkrete `FactorizationRequest.maxCandidates()` autorisiert davon höchstens
einen Präfix für den jeweiligen Lauf. Eine längere Policyliste verleiht dem
Request daher keine zusätzliche Kandidatenautorität.

### Algorithmischer Ablauf

```text
FactorizationRequest<BigInteger> über Z[x]
  -> Struktur-, Domain-, Primitivitäts- und Work-Prüfung
  -> request-autorisierten Präfix der Policy-Kandidatenfolge
  -> exakte Reduktion nach PrimeField(p)[x]
  -> Gradtreue prüfen
  -> quadratfreie modulare Quelle verlangen
  -> vorhandene FiniteFieldFactorization mit demselben WorkBudget
  -> ersten vollständig faktorisierten Kandidaten auswählen
  -> alle Versuche und terminalen Gründe binden
```

Primzahlen, die den Leitkoeffizienten teilen, werden mit
`LEADING_COEFFICIENT_VANISHES_MOD_PRIME` abgelehnt. Nicht quadratfreie
Reduktionen erhalten `MODULAR_REDUCTION_NOT_SQUARE_FREE`.

Wird die vollständige Policyliste ohne geeigneten Kandidaten verarbeitet,
lautet der Detailcode `NO_SUITABLE_PRIME_WITHIN_POLICY`. Endet der
autorisierte Präfix dagegen bereits an `maxCandidates()`, obwohl die Policy
weitere Kandidaten enthält, lautet er `PRIME_CANDIDATE_BUDGET_EXHAUSTED`.
Beide Ergebnisse bleiben `BUDGET_INCONCLUSIVE`; keines beweist, dass keine
geeignete Primzahl existiert.

Kanonische Restklassen können mehr Bits benötigen als ein negativer
Quellkoeffizient. Die verschachtelte modulare Requestgrenze wird deshalb exakt
als

```text
max(sourceCoefficientBitLimit, bitLength(p - 1))
```

abgeleitet. Sie erweitert nicht den zulässigen ganzzahligen Eingang.

Jeder `PrimeAttempt` bindet Primzahl, Disposition, Detailcode, modularen
Quellhash, verschachtelte Zertifikats-ID und Versuchskosten. Ein positiver
Abschluss verlangt zusätzlich, dass
`FiniteFieldFactorizationResult.sourcePolynomialHash()` exakt mit dem Hash der
ausgewählten modularen Quelle übereinstimmt. Dadurch wird ein Zertifikat für ein
anderes Polynom desselben Primkörpers abgelehnt.

Die ausgewählte modulare Quelle wird außerdem unabhängig erneut aus der
ursprünglichen ganzzahligen Quelle reduziert. Auch diese Prüfung läuft unter
dem gemeinsamen nicht zurücksetzbaren Arbeitsbudget. Eine Erschöpfung während
dieser Stufe bewahrt den aktuellen Primversuch samt verschachteltem Zertifikat
als terminal inconclusive.

`COMPLETED` autorisiert nur die ausgewählte, gradtreue und vollständig
faktorisierte modulare Ausgangslage. Hensel-Lifting, ganzzahlige Rekombination
und ein vollständiger `Z[x]`-/`Q[x]`-Claim bleiben Folgearbeiten.

Details und Reproduktionsbefehle stehen unter
[Deterministische Auswahl einer geeigneten Primzahl](suitable-prime-selection.md).

## Erste Engine: binäre homogene Quartiken

Die bestehende Engine

```text
regelsuche.factorization.binary-quartic-2x2/v1
```

löst die allgemeinen Koeffizientenbedingungen

```text
(a*A^2 + b*A*B + c*B^2)
*
(d*A^2 + e*A*B + f*B^2)
```

für binäre homogene Quartiken unter expliziten Koeffizienten-, Kandidaten- und
Work-Budgets. Sie speichert weder die Sophie-Germain-Identität noch andere
benannte Einzelfälle. Teiler der äußeren Koeffizienten werden begrenzt
enumeriert; die verbleibenden linearen Bedingungen werden exakt gelöst.

Eine Engine-Ausgabe autorisiert keine Suchkante. `FactorizationVerifier` prüft
Engine-ID, Koeffizientendomäne, Request, Budgets, Ringe und die exakte
Rückmultiplikation von Einheit, Faktoren, Multiplizitäten und ungelöstem Rest.
Backend-Claims zu Vollständigkeit oder Irreduzibilität bleiben von unabhängig
zertifizierter Evidence getrennt.

## Integrierte begrenzte `Z[x]`-/`Q[x]`-Faktorisierung

`NativeUnivariateFactorizationEngine` und `NativeUnivariateFactorizationPipeline`
verbinden inzwischen Inhaltsnormalisierung, quadratfreie Zerlegung, geeignete
Primzahlauswahl, Primkörperfaktorisierung, multifaktorielles Hensel-Lifting,
Zassenhaus-Rekombination und exakte rationale Reassemblierung. Die frühere
Auflistung dieser vorhandenen Stufen als fehlende Folgearbeiten war überholt.

Der `FactorizationVerifier` rekonstruiert das Produkt unabhängig. Ein
Backend-Abschluss autorisiert für sich weder Irreduzibilität noch
`COMPLETE_FACTORIZATION`. Die inzwischen vorhandenen begrenzten unabhängigen
Originaldomänen-Prüfer können diese stärkeren Claims bei vollständigem Erfolg
ausstellen; Ressourcenlimits oder ein Engine-Miss liefern keinen solchen Beweis.
[Domänenbewusste Polynomfaktorisierung](domain-aware-polynomial-factorization.md)
beschreibt diese Trennung und die aktuelle Engine-/Verifier-Grenze.
LLL-/van-Hoeij-Rekombination für größere Fälle und allgemeine multivariate
Faktorisierung sind damit nicht implementiert.

## Gröbner-Basen

`groebnerBasis` nutzt die interne `pureJavaSmallGroebner`-Reduktion für kleine
Polynomideale mit mehreren Generatoren, Nicht-Null-Rest, Budget- und
Unsupported-Domain-Status.

Der interne Buchberger-Kern:

- priorisiert kritische Paare nach dem Totalgrad ihres kleinsten gemeinsamen
  Vielfachen;
- verwirft teilerfremde Leitmonome über das Produktkriterium;
- verwendet das Kettenkriterium nur nach vollständig erledigten Teilketten;
- reduziert Eingabegeneratoren deterministisch vor der Paarbildung;
- eliminiert Nullreste und bereits vorhandene monische Reste;
- misst betrachtete, reduzierte und verworfene Paare sowie
  `maxPendingPairs`.

Vollständig berechnete Basen werden nach kanonisiertem Generatorensatz und
Monomordnung in einer begrenzten LRU-Struktur wiederverwendet. Geeignete echte
Generator-Teilmengen können als inkrementelle Basis dienen. Ein konservativer
Kostenvergleich verwirft inkrementelle Wiederverwendung, wenn ihre obere
Paargrenze schlechter als eine kalte Initialisierung ist.

Reduktorstrukturen und vollständig berechnete Interreduktionen werden ebenfalls
memoisiert. Unvollständige oder budget-abgebrochene Zustände werden nicht
gecacht.

Die Ergebnis-Evidence weist unter anderem Basis-Cache-Hits,
Wiederverwendungsmodus, Vorbereitungs- und Reduktionsschritte,
Interreduktionsarbeit, eingesparte Arbeit, Generatorreduktionen und
Paarmetriken getrennt aus.

Der integrierte Kern bleibt auf kleine Ideale über rationalen Koeffizienten
begrenzt. F4/F5, modulare Gröbner-Basen, Signaturen und spezialisierte
Datenstrukturen etablierter Computer-Algebrasysteme sind nicht implementiert.

## Externe und optionale Backends

- `jasBackend` wurde gegen das verfügbare Maven-Central-Artefakt bewertet. Die
  GPL-3.0-or-later-Lizenz passt nicht in die MIT-Standarddistribution; ohne
  kompatiblen Adapter meldet die Schicht `UNAVAILABLE`.
- `singularBackend` bleibt optional. Ohne Adapter oder Installation wird kein
  nativer Erfolg simuliert.
- Externe Faktorisierungsresultate müssen künftig denselben typisierten
  Request-/Verifier-Vertrag durchlaufen und bleiben bis zur exakten
  Rekonstruktion untrusted Proposals.

## Numerische Relationen und Symbolic Regression

`numericRelationSearch` routet bei aktiviertem `pslq` über
`DomainAwareCasRouter` auf den internen `PslqNumericRelationService`.
Ergebnisse bleiben `HYPOTHESIS`, nie `PROOF`, und tragen Koeffizienten,
Residual, Sample-Anzahl und Informationsgrenze.

Symbolic Regression besitzt zwei Evidence-only Quellen:

- `HeuristicSymbolicRegressionHypothesisSource` für Shape-Wiederholungen;
- `TemplateSymbolicRegressionHypothesisSource` für kleine numerische
  Template-Fits.

Die Template-Quelle nutzt die stabile Backend-Schnittstelle
`SymbolicRegressionBackend`, sodass spätere PySR-, Operon- oder GP-Adapter ohne
Proof-Semantik angeschlossen werden können.

Für Messreihen mit mehreren Eingangsgrößen verwendet das Discovery-SDK den mathematischen
Kern direkt. Er prüft Produkte von Potenzen und zusammengesetzte Faktoren auf getrennten
Trainingsbereichen und kann eine Messung zum Vergleich konkurrierender Hypothesen vorschlagen.
[SDK-Einstieg und Vergleich auf LLM-SRBench](research/scientific-equation-discovery.md)

`DeterministicCounterexampleSearchService` greift Hypothesen mit festen
Boundary-Integer-Samples, optionalen rationalen Samples, seed-gebundenen
Zufallssamples, Domain-/Division-Kanten, komplexen Samples und kleinen
nichtkommutativen Matrix-Samples an. Ein begrenzter Nicht-Fund ist kein Beweis.

## Provenance

Provenance wird als typisierter Graph aufgebaut und kann über
`ProvenanceRepository` im Speicher oder im Neo4j-Adapter persistiert werden.
Der Graph enthält eigene Knoten für Counterexample-Search-Attempts,
Symbolic-Regression-Proposals, numerische Relationskandidaten und
CAS-Validierungsversuche sowie Queries für Quelle, Qualität und
CAS-Erfolgsraten.

## Prüfung

Fokussierte Primkörper- und Primzahlauswahlprüfung:

```bash
./gradlew :regelsuche-core:test \
  --tests de.regelsuche.polynomial.PrimeFieldTest

./gradlew :regelsuche-math-algorithms:test \
  --tests de.regelsuche.math.algorithms.polynomial.FiniteFieldFactorizationTest \
  --tests de.regelsuche.math.algorithms.polynomial.FiniteFieldFactorizationHigherDegreeTest \
  --tests de.regelsuche.math.algorithms.polynomial.SuitablePrimeSelectionTest \
  --tests de.regelsuche.math.algorithms.polynomial.SuitablePrimeSelectionEvidenceTest
```

Vollständiger Repositoryvertrag:

```bash
./gradlew --no-configuration-cache ciCheck
mvn --batch-mode --no-transfer-progress -Pfull verify
```

## Siehe auch

- [Domänenbewusste Polynomfaktorisierung](domain-aware-polynomial-factorization.md)
- [Univariate Polynomgrundlage, Inhalt und quadratfreie Zerlegung](univariate-polynomial-foundation.md)
- [Univariate Inhalts- und Primitivteilnormalisierung](univariate-content-normalization.md)
- [Deterministische Faktorisierung über Primkörpern](finite-field-factorization.md)
- [Deterministische Auswahl einer geeigneten Primzahl](suitable-prime-selection.md)
- [Semantische Polynomansicht und quartische Zerlegungsengine](polynomial-decomposition-synthesis.md)
- [Rule Discovery](rule-discovery.md)
- [Search Intelligence](search-intelligence.md)
- [Equality Saturation](equality-saturation.md)
