# Mathematische Funktionen: Quelle, Release und Oberfläche

Stand: 6. Dezember 2026. Diese Seite beschreibt die **Verfügbarkeit** der
genannten Funktionen. Mathematische Verträge und ausgeführte Vergleiche stehen
in den verlinkten Fachseiten; der [Strategien-Index](research/strategies.md)
führt Hypothesen, Befunde und Folgerungen.

Der veröffentlichte Maven-Einstieg für die Optimierung ist
`io.github.carstenartur:regelsuche-optimization-sdk:0.5.4`
([Release vom 2. Dezember 2026](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.4)).
Dieser Checkout entwickelt `0.5.5-SNAPSHOT`. Ein Quellcode-Einstieg, eine
vorhandene Demo und ein veröffentlichter Binärstand sind getrennte Aussagen.
Ein eigener Build dieses Checkouts ist für die neuen APIs erforderlich.
Die [Mathematikbeispiele als Maven-Projekt](../examples/external-consumers/checked-math-java25/README.md)
bieten dafür einen vollständigen Installations- und Ausführungspfad. Das
SDK-Paket enthält dieses Projekt mit einer an seine Archivversion gebundenen
Konfiguration; ein erzeugtes Archiv ist noch keine Veröffentlichung.

Die Release-Spalte ist mit den öffentlichen Kern- und SDK-Einstiegen im
[Tag v0.5.4, Commit `40b39131`](https://github.com/carstenartur/Regelsuche/tree/40b391317f441f7b60292b67210e35767d81479c)
abgeglichen. „Ja“ bezeichnet die dort enthaltene Fähigkeit; die Oberflächenspalte
beschreibt gesondert den aktuellen Checkout.

## Was auf unabhängigen Quellen belegt ist

| Methode und Primärquelle | Befund auf fremden Eingaben | Geltungsgrenze | Erste reguläre SDK-Version |
| --- | --- | --- | --- |
| [Gleichungssuche auf LLM-SRBench](https://proceedings.mlr.press/v267/shojaee25a.html) | [Breites Profil, Hauptziehung](research/joint-wave-response.md): 190/240 numerisch gewählt, 198/240 mit geeignetem Kandidaten. 22/111 Transform-Identitäten. | Gepinnter Datenexport mit 240 Aufgaben, vier Ziehungen derselben Aufgaben. | Quellstand 0.5.5-SNAPSHOT |
| [Kameramessungen am Federpendel](https://doi.org/10.5281/zenodo.23121777) | [Zeitblocktest](research/external-source-validation/README.md): Dämpfung 0,046428 pro Sekunde. Prognosefehler 2,501 Pixel auf 680 späteren Messungen. | Referenzfit 2,253 Pixel. Eine unabhängige Aufnahme und zwei erzeugte Kontrolltöne. | Quellstand 0.5.5-SNAPSHOT |
| [SOS-Gegenbeispiel auf MathRepo](https://mathrepo.mis.mpg.de/soscounterexample/verifysoscertificate.html) | [Rationale 45×45-Matrix und vollständige Polynomidentität](research/external-source-validation/README.md) geprüft, verfälschte Identität verworfen. | Synthese ohne Referenzmatrix erreichte das Limit von einer Million Arbeitseinheiten. | 0.5.4 für die SDK-Einstiege, Fremdtest im Checkout |
| [Exakte Substitutionen und LP-Zertifikate, Familien 266 und 380](research/openai-math-transfer-audit.md) | [Zwei veröffentlichte LP-Lehrnetzwerke](forschungsnotizen/anwendungen/README.md): drei Optima und ein unzulässiger Fall mit separatem Gegenrechner. | Der LP-Sucher ist ein begrenzter rationaler Simplex. Der modulare Prüfer bindet die von ihm erfassten Zeilen an die Originalmatrix. | 0.5.4 für die typisierten Einstiege |
| [Endliche Messplanung in Audio Analyzer, Photographer und Fresnel](research/measurement-applications.md) | Drei Anwendungen benutzen denselben Java-25-Einstieg. Im Audio-Modell trennen zwei Differenzen 81 Rasterpositionen bei maximal vier Samples Fehler je Differenz. | Garantie für das Modell und dessen Fehlergrenze. Die Anwendung liefert die physikalisch erreichbaren Einstellungen. | Vorschau 0.5.5-preview.2 |

Die Versionsangaben betreffen den öffentlichen Aufruf. Die neuen Forschungsabnahmen wurden auf dem Quellstand ausgeführt. Die Release-Tags bis einschließlich [0.5.4](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.4) wurden auf die genannten SDK-Einstiege abgeglichen.

## Verfahren im Release und in diesem Checkout

| Fähigkeit | Java-Kern | Typisierter SDK-Zugang | In Release 0.5.4 | Workbench in diesem Checkout |
| --- | --- | --- | --- | --- |
| Wissenschaftliche Gleichungen aus Messreihen ableiten, Formeln vergleichen und eine Zusatzmessung planen | `ScientificEquationSearch` | `RegelsucheDiscovery.discoverEquations` im Discovery-SDK | nein | [Headless-Java-Beispiel und Versionsangabe](java-discovery-sdk.md#wissenschaftliche-gleichungen-aus-messreihen-suchen) · [LLM-SRBench und Kontrollversuche](research/strategies.md#wissenschaftliche-gleichungen-aus-mehreren-messgrößen) |
| Aktivierte Kongruenzen, CRT, exakte Überdeckung und Bonferroni | `CongruenceCoverage` | `CongruenceCoverageSdk` | ja | Java-/SDK-Beispiele; keine eigene Eingabemaske |
| Hunter-Survivor-Untergrenze | `HunterCoverage` | `HunterCoverageSdk` | ja | ausführbares Java-Beispiel |
| Maximales bipartites Matching und Hall-Zeuge | `BipartiteMatching` | `BipartiteMatchingSdk` | ja | Live-Zertifikatsdemo |
| Matching-Schranken mit unvereinbaren Kanten | `ConflictMatching`, `ConflictMatchingVerifier` | `ConflictMatchingSdk` | ja | [exakte gewichtete Belege](research/conflict-matching.md); keine eigene Eingabemaske |
| Endliche Polynomkongruenzen | `PolynomialCongruence` | `PolynomialCongruenceSdk` | ja | Java-/SDK-Beispiele |
| Modulare Kernsubstitution mit exakter Prüfung | `ModularKernel`, `ModularKernelVerifier` | `ModularKernelSdk` | ja | Java-/SDK-Beispiele |
| Beschränkte nichtkommutative Identitätsprüfung | `NoncommutativeIdentity` | `NoncommutativeIdentitySdk` | ja | experimenteller Java-Einstieg |
| Endliche Montgomery-Pläne | `MontgomerySchedule`, `MontgomeryReductionPlanner` | `MontgomeryScheduleSdk` | ja | Live-Zertifikatsdemo |
| Gemeinsame Potenzen unter exakten oder gelockerten Ausgabebeobachtungen | `SharedPowerSearch`, `SharedPowerVerifier`, `SharedPowerEvaluation` | `SharedPowerSdk` | ja | quellengetriebene Suche mit unabhängiger Exponentenprüfung; sechs reproduzierbare Vergleichsfälle |
| Gekoppelte Wurzelprogramme in quadratischen Erweiterungen | `QuadraticRootSearch`, `QuadraticRootVerifier`, `QuadraticRootNormalization`, `PrimeEvidenceVerifier` | `QuadraticRootSdk` | ja | ausführbares Original, exakte Primzahlbelege und getrennte Beobachtungen für exakte Paare und gemeinsame Negation sowie exakte Ausgabe nach quellgebundener Vorzeichenwahl; Java-Quellprüfung bleibt Consumer-Aufgabe |
| Rationale Bernstein-Schranken und Positivitätsbeweise | `BernsteinPositivity` | `PolynomialPositivitySdk` | ja | Java-/SDK-Beispiele |
| Binäre Signale mit geprüfter Kontinuumsleistung synthetisieren | `BinarySignalSearch`, `BinarySignalVerifier` | `BinarySignalSdk.search`, `verify` | nein | begrenzte vollständige Korrelationssuche und unabhängige Bernstein-Frequenzschranken; [Vertrag](research/certified-signal-design.md) |
| Günstigere Polynomoperatoren mit garantierter Fehlergrenze | `PolynomialApproximationSearch`, `PolynomialApproximationVerifier`, `RationalHornerPlan` | `PolynomialApproximationSdk` | nein | Einzelmatrix oder ganze Eintragsbox, exakte rationale Anwendung mit Domänenprüfung; [Vertrag](research/certified-signal-design.md) |
| Exakte Gram-Matrix und Polynomidentität | `GramPositivity` | `PolynomialPositivitySdk` | ja | Java-/SDK-Beispiele |
| Begrenzte SOS- und polynomielle Potentialsuche | `SosSynthesis`, `SosVerifier`, `PolynomialPotential` | `SosSynthesisSdk` | ja | ausführbares Java-Beispiel; keine eigene Eingabemaske |
| Gemeinsame bilineare Programme aus Formenkatalogen | `BilinearProgramSearch`, `BilinearProgramVerifier` | `BilinearProgramSdk` | ja | ausführbares Java-Beispiel; keine eigene Eingabemaske |
| Rationale nichtkommutative Formeln auf gegebenen Matrizen | `RationalFormulaRealization`, `RationalFormulaVerifier` | `RationalFormulaSdk` | ja | Java-Beispiel ohne eigene Eingabemaske |
| Dynamische Auswertung über quadratfreien Primkörperquotienten | `DynamicAlgebraEvaluation`, `DynamicAlgebraVerifier` | `DynamicAlgebraSdk` | ja | Java-Beispiel ohne eigene Eingabemaske |
| Quellengebundener endlicher Beweis-DAG | `FiniteProofDag` | `FiniteProofDagSdk`, `FiniteProofDagJson` | ja | versionierter JSON-Transport; Java-/SDK-Beispiele |
| Exakte gewichtete lokale Constraint-Zählung und kompakte CNF | `FiniteConstraintCounter`, `FiniteConstraintCnf`, unabhängige Prüfer | `FiniteConstraintSdk`, einschließlich `countCnf` und `countIndexed` | ja | editierbare CNF mit Fixwerten, Budget, Abbruch und JSON-Beleg |
| Bedingte Rangintervalle und geprüfte Stichprobenspuren | `ConditionalCountSampler`, `ConstraintAdapters`, unabhängige Prüfer | `ConditionalCountSdk` | nein | Graphgrade und beschränkte Marginaltabellen; Zielgesetz nur bei fairen Bits und unzensierter Ausführung; [Vertrag](research/constrained-sampling-networks.md) |
| Selektionsbewusste endliche Nulltests | `SelectionAwareNullTest`, `SelectionAwareNullVerifier` | `SelectionAwareNullSdk` | nein | vollständige Regelwahl auf jeder Nullkonfiguration; exakte rationale Tails, Stichproben nur empirisch; [Beispiel](research/constrained-sampling-networks.md) |
| Reguläre Netzwerktopologien mit exakten Spektralschranken | `RegularGraphSearch`, `RegularGraphVerifier` | `RegularGraphSdk` | nein | erlaubte Kanten, rationale Kosten, unabhängiger Zulässigkeits- und endlicher Optimalitätsbeleg; [Beispiel](research/constrained-sampling-networks.md) |
| Kostengebundene feste oder gelernte Planwahl | `BoundedPlanSelection` | `FiniteConstraintSdk.countWithPolicy`, `BilinearProgramSdk.selectIntegerWithReuse` | ja | Java-/SDK-Aufruf mit Auswahl- und Kostenprotokoll |
| Rationalfunktionsvorschläge auf der Originaldomäne | `RationalFunctionPlanner` | `RationalFunctionSdk.simplify`, `verify` | ja | Java-/SDK-Aufruf mit expliziten Nichtnullbedingungen |
| Rationaler 2×2×2-Rangnachweis und Eingabebasiswechsel | `BilinearRankBound`, `BilinearProductLearning` | `BilinearProgramSdk` | ja | ausführbare, unabhängig geprüfte Studie |
| Exakte LP-Suche, affine Implikation und Farkas-Trägerreduktion | `LinearProgramSearch`, `AffineImplication`, unabhängige Prüfer, `FarkasSparsifier` | `LinearProgramSdk.search`, `imply`, `verifyImplication`, `sparsify` | ja | begrenzter klassischer rationaler Simplex; Java-/SDK-Aufruf |
| Exakte LP-Belege aus gerundeten primalen und dualen Lösungsvorschlägen | `LinearProgramReconstruction`, `LinearProgramVerifier` | `LinearProgramSdk.reconstructOptimal`, `reconstructInfeasible` | nein | Java-/SDK-Aufruf mit gestufter Nennergrenze und exakter Originalprüfung |
| Automatische rationale Operatorreparatur, vorbereitete Ausführung und belegte Hilfsregister | `OperatorResidualSearch`, `PreparedOperator`, `OperatorResidualPlans`, `OccupiedWorkspace` | `OperatorPlanSdk.discover`, `prepare`, `apply` und Prüfeinstiege | ja | Java-/SDK-Aufruf mit starker direkter Vergleichsrechnung und getrennten Erwerbskosten |
| Rationale nichtkommutative Vergleiche und automatische Skalar-/Matrixzentrumssuche | `RationalFormulaComparison`, `RationalFormulaMatrixComparison`, `RationalFormulaCenterSearch` | `RationalFormulaSdk.compare`, `verifyComparison` | ja | begrenzte generische Zentrumssuche; Gleichheit auf gemeinsamem ursprünglichem Definitionsbereich in allen Matrixordnungen |
| Exakte spektrale Batch-Reparatur rationaler Involutionen | `SpectralBatchRepair`, `SpectralBatchRepairVerifier`, `PreparedSpectralBatch` | `SpectralBatchSdk` | ja | ausführbares Java-Beispiel mit wechselnden Ausnahmeträgern, vollständigen Kosten und starker direkter Kontrolle |
| Zusammengesetzte bilineare und lineare Suchpläne | `ComposedBilinearSearch`, `ComposedBilinearVerifier`, `ComposedBilinearPrepared` | `ComposedBilinearSdk` | ja | ausführbare U/V/W-Unterpläne mit gemeinsamem Budget und unabhängigem Gesamtprüfer |
| Block- und Tensorstruktur mit exakter Residualreparatur entdecken | `StructuredOperatorSearch`, `PreparedOperator` | `StructuredOperatorSdk.discover` | nein | aus Quellkoordinaten gewonnene Faktoren, ganze Identitätsprüfung und ausgeführte Kostenkontrolle; [Vertrag](research/structured-operator-discovery.md) |
| Primkörperfaktorisierung mit Vielfachheiten | `PrimeFieldMultiplicity` | `PrimeFieldFactorizationSdk` | ja | Java-/SDK-Aufruf unter der bestehenden Feld- und Arbeitsgrenze |
| Vollständige Polynomfaktorisierung über großen Primmoduli | `BigPrimeField`, `LargePrimeFactorization`, `LargePrimeFactorizationVerifier` | zusätzliche `PrimeFieldFactorizationSdk.factor`-/`verify`-Überladungen | ja | echter `BigInteger`-Modulus; bei angenommener Primzahleigenschaft ausdrücklich bedingtes Ergebnis |
| Parametrische schwach reversible Reaktionsnetze | `MassActionRealization`, `MassActionVerifier` | `MassActionSdk.discover`, `search`, `verify` | nein | affine Raten auf geschlossenen Boxen, begrenzte Trägersuche und unabhängige Vektorfeld-/Graphprüfung; Java-Beispiel |
| Automatische trennende Polynombeobachtungen für Sprungprozesse | `JumpObservationSearch`, `JumpObservationVerifier` | `JumpObservationSdk.search`, `verify` | nein | gesamte nichtnegative Population; vollständige Gradgleichheit oder konkreter Trennzeuge; [ausführbares Beispiel](research/observation-synthesis.md) |
| Endlicher Mehrmarginaltransport und deterministische Gegenkontrolle | `FiniteTransport`, `FiniteTransportVerifier` | `FiniteTransportSdk.search`, `verify`, `compareDeterministic` | nein | exakte primale/duale Optima auf expliziten Trägern; vollständig begrenzte Zuordnungsenumeration; Java-Beispiel |
| Garantierte endliche Informationsvergleiche | `FiniteInformation`, `FiniteInformationVerifier` | `FiniteInformationSdk.analyze`, `compare`, `verify` | nein | beliebige rationale Quellen und Kanäle, boolesche Beobachtungen, rationale Logarithmusintervalle; Java-Beispiel |
| Boolesche Informationsbeobachtungen selbst synthetisieren | `InformationSynthesis`, `InformationSynthesisVerifier` | `InformationSynthesisSdk.search`, `verify` | nein | vollständige kleine Tabellenklasse, garantierte Optimumintervalle und getrennte Epsilon-/Striktheitsaussagen; [Vergleich](research/observation-synthesis.md) |
| Endliche Spektrallücken mit Rangnachweis | `FiniteSpectralGap`, `FiniteSpectralGapVerifier` | `FiniteSpectralGapSdk.certify`, `search`, `verify` | nein | reelle rationale Matrizen und unabhängige LDL-Prüfung, keine Aussage über unendliche Systemgrößen; Java-Beispiel |
| Rekursive Bäume mit Flussbeleg für alle Tiefen | `RecursiveTreeCapacity`, unabhängiger Prüfer | `RecursiveTreeSdk` | nein | begrenzte Verzweigungsgrammatik und exakte unendliche Reihen; [Beispiel](research/certified-family-design.md) |
| Potentialentwurf mit unendlichen Gitterenergieschranken | `LatticeEnergySearch`, `LatticeEnergyVerifier` | `LatticeEnergySdk` | nein | exakte Restabschätzung, dichtegleiche Konkurrenten, sichtbare externe Theoremabhängigkeit; [Vertrag](research/certified-family-design.md) |
| Uniforme Kettenlücken und komprimierte Grundzustände | `LocalProjectorChains`, `MatrixProductStates`, unabhängige Prüfer | `QuantumChainSdk` | nein | alle deklarierten Ringlängen/Kopplungen; rationale MPS-Synthese, Norm, Energie und Grundraumgewicht; [Vertrag](research/certified-family-design.md) |
| Optische Masken und elektrische Klemmenmessungen entwerfen | `MeasurementDesign`, `OpticalMaskDesign`, `ResistorDiagnosisDesign` | `ExactDesignSdk.measurements`, `verifyMeasurements` | nein | exakte Kosten, Fehlerschranken, Aliase und Vergleich mit Greedy. [Modelle](research/finite-discovery-designs.md) |
| Codes und gemeinsame Marker bei unabhängigen Löschungen | `DeletionChannelDesign`, `SynchronizationMarkerSearch` | `ExactDesignSdk.codebooks`, `marker`, `replay` | nein | Einspur-Decodiergüte und paarweise Totalvariationsdistanz |
| Optimale Edit-Einbettungen und kleinste Hindernisse | `EditMetricEmbedding`, `EditObstructionSearch` | `ExactDesignSdk.embedding`, `smallestObstruction`, `within` | nein | exakte Schnitt- und Dualbelege für den Eingabekatalog. Radiusabfragen mit exaktem Rückfall |
| Lokale XOR-Prüfungen mit begrenzter Sensorlast | `SensorCheckDesign`, `SensorCheckVerifier` | `ExactDesignSdk.sensorChecks`, `verifySensorChecks` | nein | Histogramm aller zulässigen Testmengen und schlechteste Kantenbelegung |
| Zyklische Energie-/Kreditzertifikate | `EnergyGame`, `EnergyGameVerifier` | `EnergyGameSdk` | ja | ausführbares Java-Beispiel; keine eigene Eingabemaske |

Die bestehenden [Paarsummen-Demos](demo-gallery.md) ergänzen ihre kleine
direkte Gegenrechnung nun um eine tatsächlich ausgeführte Reduktion über
100.000 Werte. Die angezeigten 4.999.950.000 Paare bleiben die berechnete
Arbeitsmenge des quadratischen Referenzverfahrens; dieser große Referenzlauf
wird nicht ausgeführt und es wird daraus keine gemessene Zeitersparnis abgeleitet.

### Zusammengesetzte wissenschaftliche Formeln

Der [Vergleich auf dem gepinnten LLM-SRBench-Export](research/composed-coordinate-laws.md) gibt getrennt an, wie oft das breite und das zusätzliche Profil eine numerisch gültige Formel wählen, ein Kandidat im Bestand vorhanden ist und die exakte Identität geprüft wurde. Das gesonderte [Transferpanel](research/composed-coordinate-transfer/README.md) verwendet dieselbe Modellauswahl auf weiteren Messgesetzen. Der Zugriff erfolgt mit Java 25 über `RegelsucheDiscovery.discoverEquationsWithOptions` und `withComposedCoordinateLaws()` im Quellstand 0.5.5-SNAPSHOT. Das reguläre Release 0.5.4 enthält diesen Einstieg noch nicht.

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

## Vergleiche zur Auswahl und zum Lernen

| Fragestellung und Quelle | Beobachtung | Grenze und verfügbare Version |
| --- | --- | --- |
| [Physikalische Referenzgleichungen von LLM-SRBench](https://proceedings.mlr.press/v267/shojaee25a.html) | Bei gleicher Auswahlregel lösen auf 111 Transform-Aufgaben das breite Profil 77, das zusätzliche Koordinatenprofil 79 und PySR im 12.000er-Budget eine Aufgabe. Die einfache SDK-Gesetzeshypothese erreicht am breiten Profil 25 exakte Identitäten. [Rohdaten je Auswahl](research/source-qualified-comparison/README.md) | Ein bekannter Korpus und unterschiedliche interne Suchbudgets. Der gepaarte SDK-Aufruf erfordert den Java-25-Quellstand 0.5.5-SNAPSHOT. |
| [FPBench-Rosa und Original-Enumo](../research/benchmarks/enumo-horner-v2/README.md) | Bei sechs gemeinsam unterstützten Eingaben benötigen allgemeines Horner-Verfahren, Enumo und gelernter Arm insgesamt 41, 61 und 67 sichtbare Operatoren. | Sechs von 37 Originalprogrammen liegen im gemeinsamen Geltungsbereich. Das Solverprofil `POLYNOMIAL_HORNER_V1` ist ab Quelltag 0.5.4 vorhanden. |
| [Vorab festgelegter Transfer erworbener Gleichungen](https://github.com/carstenartur/Regelsuche/pull/1497) | Im zweiten Drei-Arm-Versuch lösen die festen Verfahren 0/12, die Residualsuche mit dem erworbenen Gesetz 6/12 Ziehungen. | Zwei von vier Zielfamilien, inklusive Erwerbskosten. Der geänderte SDK-Pfad liegt im dort geprüften 0.5.5-SNAPSHOT. |

## Verbraucherstand

Der [geprüfte Sandbox-Quellstand `201afa27`](https://github.com/carstenartur/sandbox/tree/201afa278c5dcaf65357fed1b0fd98d34ff9433a)
bindet den veröffentlichten SDK-Stand 0.5.4 ein. Die mit „nein“ markierten
Funktionen sind darin noch nicht enthalten. Auch ein vorhandener SDK-Einstieg
belegt erst zusammen mit einem qualifizierten Quelladapter eine gelieferte
Sandbox-Refaktorierung. Neue SDK-Versionen und ihre Consumer-Qualifikation
bleiben eigene Integrationsschritte.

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
