# Mathematische Funktionen: Quelle, Release und Oberfläche

Stand: 4. Dezember 2026. Diese Seite beschreibt die **Verfügbarkeit** der
genannten Funktionen. Mathematische Verträge und ausgeführte Vergleiche stehen
in den verlinkten Fachseiten; der [Strategien-Index](research/strategies.md)
führt Hypothesen, Befunde und Folgerungen.

Der veröffentlichte Maven-Einstieg ist
`io.github.carstenartur:regelsuche-optimization-sdk:0.5.3`.
Dieser Checkout entwickelt `0.5.5-SNAPSHOT`. Ein Quellcode-Einstieg, eine
vorhandene Demo und ein veröffentlichter Binärstand sind getrennte Aussagen.
Ein eigener Build dieses Checkouts ist für die neuen APIs erforderlich.
Die [Mathematikbeispiele als Maven-Projekt](../examples/external-consumers/checked-math-java25/README.md)
bieten dafür einen vollständigen Installations- und Ausführungspfad. Das
SDK-Paket enthält dieses Projekt mit einer an seine Archivversion gebundenen
Konfiguration; ein erzeugtes Archiv ist noch keine Veröffentlichung.

## Neuere Verfahren in diesem Checkout

| Fähigkeit | Java-Kern | Typisierter SDK-Zugang | In Release 0.5.3 | Workbench in diesem Checkout |
| --- | --- | --- | --- | --- |
| Aktivierte Kongruenzen, CRT, exakte Überdeckung und Bonferroni | `CongruenceCoverage` | `CongruenceCoverageSdk` | nein | Java-/SDK-Beispiele; keine eigene Eingabemaske |
| Hunter-Survivor-Untergrenze | `HunterCoverage` | `HunterCoverageSdk` | nein | ausführbares Java-Beispiel |
| Maximales bipartites Matching und Hall-Zeuge | `BipartiteMatching` | `BipartiteMatchingSdk` | nein | Live-Zertifikatsdemo |
| Matching-Schranken mit unvereinbaren Kanten | `ConflictMatching`, `ConflictMatchingVerifier` | `ConflictMatchingSdk` | nein | [exakte gewichtete Belege](research/conflict-matching.md); keine eigene Eingabemaske |
| Endliche Polynomkongruenzen | `PolynomialCongruence` | `PolynomialCongruenceSdk` | nein | Java-/SDK-Beispiele |
| Modulare Kernsubstitution mit exakter Prüfung | `ModularKernel`, `ModularKernelVerifier` | `ModularKernelSdk` | nein | Java-/SDK-Beispiele |
| Beschränkte nichtkommutative Identitätsprüfung | `NoncommutativeIdentity` | `NoncommutativeIdentitySdk` | nein | experimenteller Java-Einstieg |
| Endliche Montgomery-Pläne | `MontgomerySchedule`, `MontgomeryReductionPlanner` | `MontgomeryScheduleSdk` | nein | Live-Zertifikatsdemo |
| Gemeinsame Potenzen unter exakten oder gelockerten Ausgabebeobachtungen | `SharedPowerSearch`, `SharedPowerVerifier`, `SharedPowerEvaluation` | `SharedPowerSdk` | nein | quellengetriebene Suche mit unabhängiger Exponentenprüfung; sechs reproduzierbare Vergleichsfälle |
| Gekoppelte Wurzelprogramme in quadratischen Erweiterungen | `QuadraticRootSearch`, `QuadraticRootVerifier`, `QuadraticRootNormalization`, `PrimeEvidenceVerifier` | `QuadraticRootSdk` | nein | ausführbares Original, exakte Primzahlbelege und getrennte Beobachtungen für exakte Paare und gemeinsame Negation sowie exakte Ausgabe nach quellgebundener Vorzeichenwahl; Java-Quellprüfung bleibt Consumer-Aufgabe |
| Rationale Bernstein-Schranken und Positivitätsbeweise | `BernsteinPositivity` | `PolynomialPositivitySdk` | nein | Java-/SDK-Beispiele |
| Exakte Gram-Matrix und Polynomidentität | `GramPositivity` | `PolynomialPositivitySdk` | nein | Java-/SDK-Beispiele |
| Begrenzte SOS- und polynomielle Potentialsuche | `SosSynthesis`, `SosVerifier`, `PolynomialPotential` | `SosSynthesisSdk` | nein | ausführbares Java-Beispiel; keine eigene Eingabemaske |
| Gemeinsame bilineare Programme aus Formenkatalogen | `BilinearProgramSearch`, `BilinearProgramVerifier` | `BilinearProgramSdk` | nein | ausführbares Java-Beispiel; keine eigene Eingabemaske |
| Rationale nichtkommutative Formeln auf gegebenen Matrizen | `RationalFormulaRealization`, `RationalFormulaVerifier` | `RationalFormulaSdk` | nein | Java-Beispiel ohne eigene Eingabemaske |
| Dynamische Auswertung über quadratfreien Primkörperquotienten | `DynamicAlgebraEvaluation`, `DynamicAlgebraVerifier` | `DynamicAlgebraSdk` | nein | Java-Beispiel ohne eigene Eingabemaske |
| Quellengebundener endlicher Beweis-DAG | `FiniteProofDag` | `FiniteProofDagSdk`, `FiniteProofDagJson` | nein | versionierter JSON-Transport; Java-/SDK-Beispiele |
| Exakte gewichtete lokale Constraint-Zählung und kompakte CNF | `FiniteConstraintCounter`, `FiniteConstraintCnf`, unabhängige Prüfer | `FiniteConstraintSdk`, einschließlich `countCnf` und `countIndexed` | nein | editierbare CNF mit Fixwerten, Budget, Abbruch und JSON-Beleg |
| Kostengebundene feste oder gelernte Planwahl | `BoundedPlanSelection` | `FiniteConstraintSdk.countWithPolicy`, `BilinearProgramSdk.selectIntegerWithReuse` | nein | Java-/SDK-Aufruf mit Auswahl- und Kostenprotokoll |
| Rationalfunktionsvorschläge auf der Originaldomäne | `RationalFunctionPlanner` | `RationalFunctionSdk.simplify`, `verify` | nein | Java-/SDK-Aufruf mit expliziten Nichtnullbedingungen |
| Rationaler 2×2×2-Rangnachweis und Eingabebasiswechsel | `BilinearRankBound`, `BilinearProductLearning` | `BilinearProgramSdk` | nein | ausführbare, unabhängig geprüfte Studie |
| Exakte LP-Suche, affine Implikation und Farkas-Trägerreduktion | `LinearProgramSearch`, `AffineImplication`, unabhängige Prüfer, `FarkasSparsifier` | `LinearProgramSdk.search`, `imply`, `verifyImplication`, `sparsify` | nein | begrenzter klassischer rationaler Simplex; Java-/SDK-Aufruf |
| Automatische rationale Operatorreparatur, vorbereitete Ausführung und belegte Hilfsregister | `OperatorResidualSearch`, `PreparedOperator`, `OperatorResidualPlans`, `OccupiedWorkspace` | `OperatorPlanSdk.discover`, `prepare`, `apply` und Prüfeinstiege | nein | Java-/SDK-Aufruf mit starker direkter Vergleichsrechnung und getrennten Erwerbskosten |
| Rationale nichtkommutative Vergleiche und automatische Skalar-/Matrixzentrumssuche | `RationalFormulaComparison`, `RationalFormulaMatrixComparison`, `RationalFormulaCenterSearch` | `RationalFormulaSdk.compare`, `verifyComparison` | nein | begrenzte generische Zentrumssuche; Gleichheit auf gemeinsamem ursprünglichem Definitionsbereich in allen Matrixordnungen |
| Exakte spektrale Batch-Reparatur rationaler Involutionen | `SpectralBatchRepair`, `SpectralBatchRepairVerifier`, `PreparedSpectralBatch` | `SpectralBatchSdk` | nein | ausführbares Java-Beispiel mit wechselnden Ausnahmeträgern, vollständigen Kosten und starker direkter Kontrolle |
| Zusammengesetzte bilineare und lineare Suchpläne | `ComposedBilinearSearch`, `ComposedBilinearVerifier`, `ComposedBilinearPrepared` | `ComposedBilinearSdk` | nein | ausführbare U/V/W-Unterpläne mit gemeinsamem Budget und unabhängigem Gesamtprüfer |
| Block- und Tensorstruktur mit exakter Residualreparatur entdecken | `StructuredOperatorSearch`, `PreparedOperator` | `StructuredOperatorSdk.discover` | nein | aus Quellkoordinaten gewonnene Faktoren, ganze Identitätsprüfung und ausgeführte Kostenkontrolle; [Vertrag](research/structured-operator-discovery.md) |
| Primkörperfaktorisierung mit Vielfachheiten | `PrimeFieldMultiplicity` | `PrimeFieldFactorizationSdk` | nein | Java-/SDK-Aufruf unter der bestehenden Feld- und Arbeitsgrenze |
| Vollständige Polynomfaktorisierung über großen Primmoduli | `BigPrimeField`, `LargePrimeFactorization`, `LargePrimeFactorizationVerifier` | zusätzliche `PrimeFieldFactorizationSdk.factor`-/`verify`-Überladungen | nein | echter `BigInteger`-Modulus; bei angenommener Primzahleigenschaft ausdrücklich bedingtes Ergebnis |
| Parametrische schwach reversible Reaktionsnetze | `MassActionRealization`, `MassActionVerifier` | `MassActionSdk.discover`, `search`, `verify` | nein | affine Raten auf geschlossenen Boxen, begrenzte Trägersuche und unabhängige Vektorfeld-/Graphprüfung; Java-Beispiel |
| Endlicher Mehrmarginaltransport und deterministische Gegenkontrolle | `FiniteTransport`, `FiniteTransportVerifier` | `FiniteTransportSdk.search`, `verify`, `compareDeterministic` | nein | exakte primale/duale Optima auf expliziten Trägern; vollständig begrenzte Zuordnungsenumeration; Java-Beispiel |
| Garantierte endliche Informationsvergleiche | `FiniteInformation`, `FiniteInformationVerifier` | `FiniteInformationSdk.analyze`, `compare`, `verify` | nein | beliebige rationale Quellen und Kanäle, boolesche Beobachtungen, rationale Logarithmusintervalle; Java-Beispiel |
| Endliche Spektrallücken mit Rangnachweis | `FiniteSpectralGap`, `FiniteSpectralGapVerifier` | `FiniteSpectralGapSdk.certify`, `search`, `verify` | nein | reelle rationale Matrizen und unabhängige LDL-Prüfung, keine Aussage über unendliche Systemgrößen; Java-Beispiel |
| Rekursive Bäume mit Flussbeleg für alle Tiefen | `RecursiveTreeCapacity`, unabhängiger Prüfer | `RecursiveTreeSdk` | nein | begrenzte Verzweigungsgrammatik und exakte unendliche Reihen; [Beispiel](research/certified-family-design.md) |
| Potentialentwurf mit unendlichen Gitterenergieschranken | `LatticeEnergySearch`, `LatticeEnergyVerifier` | `LatticeEnergySdk` | nein | exakte Restabschätzung, dichtegleiche Konkurrenten, sichtbare externe Theoremabhängigkeit; [Vertrag](research/certified-family-design.md) |
| Uniforme Kettenlücken und komprimierte Grundzustände | `LocalProjectorChains`, `MatrixProductStates`, unabhängige Prüfer | `QuantumChainSdk` | nein | alle deklarierten Ringlängen/Kopplungen; rationale MPS-Synthese, Norm, Energie und Grundraumgewicht; [Vertrag](research/certified-family-design.md) |
| Automatische trennende Polynombeobachtungen für Sprungprozesse | `JumpObservationSearch`, `JumpObservationVerifier` | `JumpObservationSdk.search`, `verify` | nein | gesamte nichtnegative Population; vollständige Gradgleichheit oder konkreter Trennzeuge; [ausführbares Beispiel](research/observation-synthesis.md) |
| Boolesche Informationsbeobachtungen selbst synthetisieren | `InformationSynthesis`, `InformationSynthesisVerifier` | `InformationSynthesisSdk.search`, `verify` | nein | vollständige kleine Tabellenklasse, garantierte Optimumintervalle und getrennte Epsilon-/Striktheitsaussagen; [Vergleich](research/observation-synthesis.md) |
| Binäre Signale mit geprüfter Kontinuumsleistung synthetisieren | `BinarySignalSearch`, `BinarySignalVerifier` | `BinarySignalSdk.search`, `verify` | nein | begrenzte vollständige Korrelationssuche und unabhängige Bernstein-Frequenzschranken; [Vertrag](research/certified-signal-design.md) |
| Günstigere Polynomoperatoren mit garantierter Fehlergrenze | `PolynomialApproximationSearch`, `PolynomialApproximationVerifier`, `RationalHornerPlan` | `PolynomialApproximationSdk` | nein | Einzelmatrix oder ganze Eintragsbox, exakte rationale Anwendung mit Domänenprüfung; [Vertrag](research/certified-signal-design.md) |
| Bedingte Rangintervalle und geprüfte Stichprobenspuren | `ConditionalCountSampler`, `ConstraintAdapters`, unabhängige Prüfer | `ConditionalCountSdk` | nein | Graphgrade und beschränkte Marginaltabellen; Zielgesetz nur bei fairen Bits und unzensierter Ausführung; [Vertrag](research/constrained-sampling-networks.md) |
| Selektionsbewusste endliche Nulltests | `SelectionAwareNullTest`, `SelectionAwareNullVerifier` | `SelectionAwareNullSdk` | nein | vollständige Regelwahl auf jeder Nullkonfiguration; exakte rationale Tails, Stichproben nur empirisch; [Beispiel](research/constrained-sampling-networks.md) |
| Reguläre Netzwerktopologien mit exakten Spektralschranken | `RegularGraphSearch`, `RegularGraphVerifier` | `RegularGraphSdk` | nein | erlaubte Kanten, rationale Kosten, unabhängiger Zulässigkeits- und endlicher Optimalitätsbeleg; [Beispiel](research/constrained-sampling-networks.md) |
| Zyklische Energie-/Kreditzertifikate | `EnergyGame`, `EnergyGameVerifier` | `EnergyGameSdk` | nein | ausführbares Java-Beispiel; keine eigene Eingabemaske |

Die bestehenden [Paarsummen-Demos](demo-gallery.md) ergänzen ihre kleine
direkte Gegenrechnung nun um eine tatsächlich ausgeführte Reduktion über
100.000 Werte. Die angezeigten 4.999.950.000 Paare bleiben die berechnete
Arbeitsmenge des quadratischen Referenzverfahrens; dieser große Referenzlauf
wird nicht ausgeführt und es wird daraus keine gemessene Zeitersparnis abgeleitet.

## Verträge und Reproduktion

- [Automatische Messgrößen- und Informationssuche](research/observation-synthesis.md).

- [Signalsynthese und geprüfte Operatornäherungen](research/certified-signal-design.md).

- [Rekursive Familien, Gitterenergien und komprimierte Zustände](research/certified-family-design.md), [quellengesteuerte Operatorstruktur](research/structured-operator-discovery.md).

- [Reaktionen, Transport, Information und endliche Spektrallücken](research/cross-domain-certificates.md): Eingabeverträge, Beweise, Gegenproben und ausführbare SDK-Beispiele.

- [LP-Zertifikate und Farkas-Reduktion](research/linear-program-certificates.md),
  [automatische LP-Suche und affine Implikation](research/linear-program-search.md),
  [Operatorreparatur und belegter Speicher](research/operator-residual-repair.md),
  [spektrale Reparatur, Matrixzentren und Plan-Komposition](research/spectral-matrix-composition.md),
  [rationale Formelvergleiche](research/rational-formula-realization.md),
  [Primkörperfaktoren mit Vielfachheiten](research/prime-field-multiplicities.md),
  [Faktorisierung über großen Primmoduli](research/large-prime-factorization.md).

- [Exakte lokale Constraint-Zählung](research/finite-constraint-counting.md),
  [vollständiger Erwerbs-/Anfragevergleich](../research/benchmarks/constraint-lifecycle-v1/README.md),
  [kostengebundene Planwahl](research/bounded-plan-selection.md),
  [zyklische Energiespiel-Zertifikate](research/energy-game-certificates.md).
- [Rationalfunktionen und vollständiges Fremdinventar](../research/benchmarks/rational-functions-v1/README.md),
  [rationale Basiswechsel und feste Kontrollen](research/bilinear-input-basis-study.md),
  [fortsetzbare Beweispläne](research/resumable-proof-plans.md).

- [Kongruenzüberdeckung](research/congruence-coverage.md),
  [Hunter und endliche Beweis-DAGs](research/hunter-finite-proofs.md),
  [Hall-Zertifikate](research/bipartite-matching.md).
- [Polynompositivität](research/polynomial-positivity.md),
  [SOS- und Potentialsuche](research/sos-synthesis.md),
  [bilineare Programmsuche](research/bilinear-program-search.md),
  [modulare Kernrekonstruktion](research/modular-kernel-profile-recovery.md),
  [Polynomkongruenzen](research/polynomial-congruences.md).
- [Rationale Matrixformeln und Definitionsbedingungen](research/rational-formula-realization.md),
  [dynamische Quotientenalgebren](research/dynamic-algebra-evaluation.md).
- [Montgomery-Pläne](research/montgomery-schedules.md),
  [gemeinsame Potenzen und Beobachtungsverträge](research/shared-power-relations.md),
  [nichtkommutative Identitäten](research/noncommutative-identity.md),
  [gemeinsame bilineare Vorschläge](research/bilinear-core-proposals.md).
- [Demo-Galerie](demo-gallery.md), [SDK-Referenz](../regelsuche-optimization-sdk/README.md)
  und [Release-Einstieg](java-sdk-quickstart.md).

## Verbraucherstand

Sandbox bindet derzeit den veröffentlichten SDK-Stand 0.5.3 ein; die
[Qualifikationsdatei](https://github.com/carstenartur/sandbox/blob/18694d92537c1008fcb35f7cddb63b565da3d601/sandbox_math_cleanup/lib/qualification.json)
bindet den ausgelieferten JAR-Stand. Die neuen Funktionen in der Tabelle sind
damit noch keine gelieferten Sandbox-Refactorings. Eine neue SDK-Version und
deren Consumer-Qualifikation sind eigene Integrationsschritte.

Die Bouncy-Castle-Optimierungen besitzen eigene Quellpatches und Messungen.
Die Montgomery-Demo prüft den endlichen mathematischen Plan. Sie ersetzt
weder den Review eines Kryptografiepatches noch Tests vollständiger
Kryptoperationen oder eine Prüfung des zeitlichen Seitenkanalverhaltens.

Primachsenraum verwendet für die neuen endlichen Vergleiche einen fest
gebundenen Quellbuild. Die Anwendung verantwortet die Herkunft der kleineren
Primzahlregeln, die Greedy-Chronologie und die Vollständigkeit möglicher
Blockierer. Positive endliche Zertifikate beweisen keine universelle
Primzahlfrist und keine unendliche Faktorisierungsvermutung.

## Dokumentationspflege

Eine neue Fähigkeit benötigt im selben Änderungsstand den Eingabevertrag,
ihren unabhängigen Prüfweg, Ressourcen- und Abbruchverhalten, mindestens einen
reproduzierbaren Vergleich mit Gegenproben und einen Strategieeintrag.
Ein Release ändert die entsprechende Spalte erst nach tatsächlicher
Veröffentlichung. Ein Consumer-Eintrag ändert sich nach dessen eigener
Qualifikation. Historische Korpuszahlen bleiben an ihren jeweiligen Quell-
und SDK-Stand gebunden.
