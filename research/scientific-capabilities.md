# Welche Verfahren laufen bei der wissenschaftlichen Formelsuche?

Die Tabelle ordnet alle 76 Einträge aus [SearchCapability](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchCapability.java) ihren Aufrufstellen zu.
Für eine konkrete Suche zeigt `result.plan().decisions()` den angeforderten Modus,
die Freigabe und den Grund. Ein freigegebenes Verfahren kann wegen seiner eigenen
Datenanforderungen oder wegen des Zeitlimits ohne Vorschlag bleiben. Die
[Versuchsberichte](strategies.md) bewerten einzelne Verfahren auf festgelegten Daten.

## Vom Aufruf zum Ergebnis

1. [ScientificSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificSearch.java) übernimmt ein Profil, explizite Einstellungen und Budgets.
   [ScientificEquationSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificEquationSearch.java) prüft die Messungen und bildet aus höchstens 1.024
   ausgewählten Zeilen eine Anpassungsmenge und zwei interne Prüfmengen.
   [ValidationDesign](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ValidationDesign.java) hält bei Gruppierung ganze Gruppen zusammen.
2. [SearchRegistry](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchRegistry.java) entscheidet anhand der Anpassungsdaten, der Gruppierung und
   deklarierter Voraussetzungen. [SearchPlan](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchPlan.java) hält die Entscheidung je Verfahren fest.
   `DISABLED` sperrt das Verfahren, `AUTO` prüft zusätzlich die Eignung der Daten,
   `ENABLED` fordert es unter Beachtung der Voraussetzungen an.
3. `fitSample` startet die Familien, [ModelValidation](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java) bewertet die Vorschläge.
   Die bisherige Rangfolge bleibt über `run().result().ranked()` abrufbar.
   Der Mittelwert der Anpassungsmenge steht auch bei leeren Familien oder
   erschöpftem Zeitbudget als Rückfall zur Verfügung.
4. Bei einer ausführbaren Formel kann [FormulaRefinement](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaRefinement.java) Darstellungen prüfen.
   `bestFormula()` enthält die endgültige Wahl, `selectionReason()` die Begründung.
   Ist keine Formel verfügbar, bleibt der Prädiktor über `run().result().best()`
   zugänglich. Die internen Prüfmengen fließen in die Auswahl ein.
   Eine unabhängige Gütemessung erfordert separate Daten.

## Formelsprache pro Aufruf

`ScientificSearch.Builder` trennt das Profil der Verfahren von der [Auswahl mathematischer Operationen](../search-clients.md#welche-formeln-darf-ein-verfahren-vorschlagen).
Die unveränderliche `FormulaLanguage` gilt für einen synchronen Aufruf. Eigene Anbieter sehen sie in `EquationCandidateContext.language()`. Eine verschachtelte Suche hat ihre eigenen Einstellungen.

Bei aktiven elementaren Funktionen prüft `LanguageCandidates` bis zu 128 Grundterme. Bei einer reinen Präferenz muss ein zusätzlicher Grundterm die Summe der quadratischen Fehler gegenüber dem Mittelwert der Anpassungsdaten senken. Dieser Vorschlag erhält weder eine angepasste Steigung noch einen Achsenabschnitt. Bei einer harten Vorgabe kann die Stufe auch zulässige Skalierungen oder Verschiebungen anpassen. Rekursive Generatoren ordnen und beschränken ihre Operatoren. Die Suche kann ganze Potenz- und Quotientenfamilien auslassen und ungeeignete Spalten aus Wörterbüchern streichen. Einzelne spezialisierte Verfahren berechnen intern weitere Vorschläge. Der Kern prüft die verfügbaren ausführbaren Bäume vor der Aufnahme in die Rangliste und prüft auch Verfeinerungen. Ein Verbot beschränkt die Ergebnissprache. Es verbietet keine interne Rechenoperation des numerischen Lösers und garantiert keine kürzere Laufzeit.

Bei ausgeschaltetem `POWER` kann die exakte Polynominterpolation zu jeder Stufe des Horner-Schemas eine Multiplikation ausführen. In der dünn besetzten Regression können Produkte als eigene Spalten dienen. Diese Formeln werden in der geänderten Rechenreihenfolge geprüft. Guard- oder Blackbox-Modelle ohne prüfbaren Baum bleiben ausgeschlossen.

## Profile und Steuerung

| Profil aus [SearchProfile](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchProfile.java) | Ausgangsauswahl |
| --- | --- |
| `STANDARD` | Sieben Basisfamilien. Automatische Prüfung von `JOINT_SCALE`, `SYMBOLIC_CONSTANTS` und `RATIONAL_REFINEMENT`. |
| `SYMBOLIC_REGRESSION` | Zusätzlich kurze Konstanten, Koeffizientenrekonstruktion, exakte Polynome und Nachbearbeitung. |
| `SIGNAL_ANALYSIS` | Zusätzlich Wachstum, Spektren, Frequenzen, Versuchsbedingungen und Modulation. |
| `SYSTEM_IDENTIFICATION` | Zusätzlich Vorwärtsauswahl, Signaldiagnose, robuste und stabile Varianten, Residuen und gekoppelte Terme. |
| `EXPERIMENTAL` | Automatische Prüfung des gesamten Katalogs einschließlich der Basisfamilien. |

Die ergänzenden Verfahren laufen in den Profilen zunächst auf `AUTO`. Die vier
erweiterten Profile fordern die Suchdiagnose an. Kein Profil garantiert einen
positiven Definitionsbereich. `capabilities(set)` ersetzt die Familienauswahl.
`enable`, `auto` und `disable` ändern einzelne Einstellungen. `options` übernimmt
bestehende [EquationSearchOptions](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchOptions.java) einschließlich ihrer Quellmodelle.
Dabei bleiben neue Nachbearbeitungen zunächst aus.

## Verzeichnis der Verfahren

Die Gruppierung folgt [SearchPhase](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchPhase.java). Sie beschreibt die Aufgabe im Suchprozess.
Die Reihenfolge der Tabellenzeilen legt keinen Zeitplan fest. Die angegebenen
Methoden gehören zu [ScientificEquationSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificEquationSearch.java), sofern kein anderer Einstieg genannt ist.

### Basisfamilien (7)

| Kennung | Aufruf und Implementierung | Zweck |
| --- | --- | --- |
| `UNIVARIATE` | `initialCandidates` · [UnivariateEquationSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/UnivariateEquationSearch.java) | Spalten einzeln mit Vorlagen und Polynomen beschreiben. |
| `POWER_PRODUCTS` | `initialCandidates` · [PowerProductSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PowerProductSearch.java) | Produkte gelernter Potenzen anpassen. |
| `SHIFTED_POWERS` | `initialCandidates` · [ShiftedPowerSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ShiftedPowerSearch.java) | Verschobene Potenzen prüfen. |
| `ELEMENTARY_FUNCTIONS` | `initialCandidates` · [PowerProductSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PowerProductSearch.java) | Mit fitElementary elementare Funktionen der Eingaben testen. |
| `SPARSE_ADDITIVE` | `initialCandidates` · [SparseAdditiveSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SparseAdditiveSearch.java) | Summen aus wenigen Termen anpassen. |
| `SPARSE_RATIONAL` | `initialCandidates` · [SparseRationalSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SparseRationalSearch.java) | Kompakte Quotienten bilden. |
| `SEPARABLE_FUNCTIONS` | `initialCandidates` · [SeparableEquationSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SeparableEquationSearch.java) | Separierbare Terme aus den Eingabespalten kombinieren. |

### Erzeugung weiterer Hypothesen (27)

| Kennung | Aufruf und Implementierung | Zweck |
| --- | --- | --- |
| `OUTPUT_POWERS` | `initialCandidates` · [OutputPowerSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OutputPowerSearch.java) | Potenzen der Zielgröße einschließlich des Vorzeichens testen. |
| `SEPARABLE_CONSTRAINTS` | `initialCandidates` · [SeparableEquationSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SeparableEquationSearch.java) | Beschränkte Varianten mit freien vergleichen. Erfordert `SEPARABLE_FUNCTIONS`. |
| `OUTER_FUNCTIONS` | `addForwardCandidates` · [OuterFunctionSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OuterFunctionSearch.java) | Eine äußere Funktion auf eine gelernte Summe anwenden. |
| `FORWARD_SEARCH` | `addForwardCandidates` · [ForwardEquationSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ForwardEquationSearch.java) | Terme schrittweise ergänzen und konkurrierende Pfade vergleichen. |
| `SIGNAL_DIAGNOSTICS` | `fitSample` · [GrowthProfileSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GrowthProfileSearch.java) · [ResidualSpectrumSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualSpectrumSearch.java) | Wachstumsprofile und Spektren der Residuen untersuchen. |
| `DYNAMIC_SIGNAL_DIAGNOSTICS` | `fitSample` · [ResidualSpectrumSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualSpectrumSearch.java) · [DynamicHarmonicSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicHarmonicSearch.java) | Veränderliche Schwingungen untersuchen. Erfordert `SIGNAL_DIAGNOSTICS`. |
| `RECURSIVE_SEARCH` | `fitSample` · [EquationCandidatePipeline](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationCandidatePipeline.java) · [RecursiveFormulaSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveFormulaSearch.java) | Formelbäume innerhalb des gemeinsamen Budgets variieren. Erfordert `SEARCH_DIAGNOSTICS`. |
| `COUPLED_TERMS` | `addStructuralCandidates` · [CoupledTermSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CoupledTermSearch.java) | Potenzen und nichtlineare Faktoren koppeln. |
| `IMPLICIT_POWER_RELATIONS` | `addStructuralCandidates` · [ImplicitPowerSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ImplicitPowerSearch.java) · [TwoPowerProductSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TwoPowerProductSearch.java) | Implizite Potenzbeziehungen und Paare von Potenzprodukten prüfen. |
| `FACTORED_RESPONSES` | `addStructuralCandidates` · [FactoredResponseSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FactoredResponseSearch.java) | Einen beobachteten Faktor der Zielgröße abspalten. |
| `SIMPLE_EXPONENTS` | `addStructuralCandidates` · [PowerProductSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PowerProductSearch.java) | Mit fitSimplePowers nahe rationale Exponenten testen. |
| `JOINT_FREQUENCIES` | `addStructuralCandidates` · [JointFrequencySearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/JointFrequencySearch.java) | Frequenzen gemeinsam anpassen. Mindestens 48 Anpassungszeilen und höchstens vier Spalten. |
| `CONDITION_FREQUENCY_LAWS` | `fitSample` · [ConditionFrequencySearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConditionFrequencySearch.java) | Frequenz als Funktion der Versuchsbedingungen bestimmen. Benötigt geeignete gruppierte Messreihen. |
| `NESTED_ARGUMENTS` | `addStructuralCandidates` · [NestedArgumentSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedArgumentSearch.java) | Arithmetische Argumente in nichtlinearen Funktionen testen. |
| `MODULATED_HARMONICS` | `addStructuralCandidates` · [NestedArgumentSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedArgumentSearch.java) · [ModulatedHarmonicSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModulatedHarmonicSearch.java) | Modulierte Schwingungen prüfen. |
| `COMPOSED_COORDINATE_LAWS` | `addStructuralCandidates` · [ComposedCoordinateSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ComposedCoordinateSearch.java) | Verknüpfungen abgeleiteter Koordinaten testen. |
| `JOINT_COORDINATE_PAIRS` | `fitSample` · [ComposedCoordinateSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ComposedCoordinateSearch.java) | Zwei Koordinaten gemeinsam anpassen und rationale Varianten prüfen. |
| `EXACT_OBSERVED_POLYNOMIALS` | `observedCandidates` · [ExactObservedPolynomial](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExactObservedPolynomial.java) | Eindimensionale rationale Polynome an den Beobachtungen prüfen. |
| `EXACT_MULTIVARIATE_POLYNOMIALS` | `observedCandidates` · [ExactMultivariateSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExactMultivariateSearch.java) | Mehrdimensionale rationale Polynome prüfen. |
| `RECOMBINED_RESPONSES` | `addStructuralCandidates` · [RecombinedResponseSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecombinedResponseSearch.java) | Gelernte Teilantworten neu kombinieren. |
| `EXPANDED_COORDINATE_LAWS` | `coordinateAdditions` · [ComposedCoordinateSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ComposedCoordinateSearch.java) | Das erweiterte Koordinatenwörterbuch verwenden. |
| `PROJECTED_COORDINATE_LAWS` | `coordinateAdditions` · [ProjectedCoordinateSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectedCoordinateSearch.java) | Gemeinsame Terme herausrechnen und Wechselwirkungen prüfen. |
| `TRANSLATED_RESPONSES` | `coordinateAdditions` · [TranslatedResponseSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TranslatedResponseSearch.java) | Verschobene Antworten untersuchen. |
| `NESTED_COORDINATE_LAWS` | `coordinateAdditions` · [NestedCoordinateSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedCoordinateSearch.java) | Verschachtelte Koordinaten bilden. |
| `INNER_COORDINATE_COEFFICIENTS` | `coordinateAdditions` · [InnerCoordinateSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InnerCoordinateSearch.java) | Koeffizienten innerer Koordinaten anpassen. |
| `SHARED_SUBEXPRESSIONS` | `coordinateAdditions` · [SharedCoordinateSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SharedCoordinateSearch.java) | Mehrfach verwendbare Teilausdrücke suchen. |
| `MULTI_COORDINATE_LAWS` | `addAdaptiveCandidates` · [AdaptiveCoordinateSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveCoordinateSearch.java) | Gekoppelte Koordinaten unter einem eigenen Zusatzbudget suchen. |

### Anpassung (4)

| Kennung | Aufruf und Implementierung | Zweck |
| --- | --- | --- |
| `RESIDUAL_REFINEMENT` | `addResidualCandidates` · [ResidualEquationSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualEquationSearch.java) | Zusätzliche Terme an Fehler der bisherigen Modelle anpassen. |
| `STABLE_FORMULA_CANDIDATES` | `addStableCandidates` · [StableFormulaCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StableFormulaCandidates.java) | Numerisch stabilere Ausdrücke auf Anpassungsdaten prüfen. |
| `ROBUST_FITTING` | `fitSample` · [RobustCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RobustCandidates.java) | Robuste Varianten verfügbarer Ansätze anpassen. |
| `TRANSIENT_FITTING` | `fitSample` · [RobustCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RobustCandidates.java) | Kurzzeitereignisse bei einer ungruppierten Achse testen. Erfordert `ROBUST_FITTING`. |

### Auswahl und Koeffizienten (4)

| Kennung | Aufruf und Implementierung | Zweck |
| --- | --- | --- |
| `SIMPLE_CONSTANTS` | `fitSample` · [SimpleConstantSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SimpleConstantSearch.java) | Einfache Konstanten gegen freie Parameter prüfen. |
| `EXTRAPOLATION_SELECTION` | `fitSample` · [ExtrapolationSelection](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExtrapolationSelection.java) | Eine zusätzliche Vorhersage für Extrapolation auswählen. |
| `SHORT_DECIMAL_COEFFICIENTS` | `refineCoefficientChoices` · [ShortDecimalCoefficients](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ShortDecimalCoefficients.java) | Kürzere Dezimaldarstellungen über alle Teilmengen prüfen. |
| `SYMBOLIC_COEFFICIENT_RECOVERY` | `refineCoefficientChoices` · [SymbolicCoefficientRecovery](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SymbolicCoefficientRecovery.java) | Koeffizienten schon bewerteter Modelle symbolisch rekonstruieren. |

### Protokollierung (1)

| Kennung | Aufruf und Implementierung | Zweck |
| --- | --- | --- |
| `SEARCH_DIAGNOSTICS` | `fitSample` · [SearchDiagnostics](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchDiagnostics.java) · [EquationSearchDiagnostics](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchDiagnostics.java) | Instrumentierte Stufen, Zähler und Abbruchgründe erfassen. Zeitlimits oder Anbieter lösen ebenfalls Diagnose aus. |

### Eingebaute Kandidatenanbieter (22)

[SearchRegistry](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchRegistry.java) erzeugt die aktivierten Anbieter je Suche neu. [EquationCandidatePipeline](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationCandidatePipeline.java)
ruft die Schnittstelle [EquationCandidateProvider](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationCandidateProvider.java) mit den Anpassungsdaten und dem
verbleibenden Budget auf. Die 22 Anbieter teilen dieses Budget mit der optionalen
rekursiven Suche. Eine eigene Fabrik lässt sich über `providerFactory` registrieren.
Pro Aufruf gibt es höchstens 16 Plätze. Explizite und eigene Anbieter erhalten Vorrang.
Die Automatik verteilt freie Plätze in Deklarationsreihenfolge und protokolliert Auslassungen.
Bei `provider(instance)` ist der Aufrufer für die Wiederverwendbarkeit verantwortlich.

| Kennung | Aufruf und Implementierung | Zweck |
| --- | --- | --- |
| `ADAPTIVE_BRANCHES` | `generate` · [AdaptiveBranchCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveBranchCandidates.java) | Verzweigungen adaptiv auswählen. |
| `ADAPTIVE_INVERSE` | `generate` · [AdaptiveInverseCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveInverseCandidates.java) | Umkehrungen abhängig vom beobachteten Verlauf kombinieren. |
| `ADDITIVE_KNOTS` | `generate` · [AdditiveKnotCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdditiveKnotCandidates.java) | Additive Funktionen mit Knickstellen anpassen. |
| `BIDIRECTIONAL_EQUATIONS` | `generate` · [BidirectionalEquationCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BidirectionalEquationCandidates.java) | Vorwärts- und Rückwärtssuche kombinieren. |
| `COUPLED_SUBTREES` | `generate` · [CoupledSubtreeCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CoupledSubtreeCandidates.java) | Abhängige Teilbäume gemeinsam anpassen. |
| `DYNAMIC_SPARSE` | `generate` · [DynamicSparseEquationCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicSparseEquationCandidates.java) | Kurze Summen und Produkte im logarithmischen Raum aufbauen. |
| `FREQUENCY_MODULATION` | `generate` · [FrequencyModulationCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FrequencyModulationCandidates.java) | Frequenzmodulation rekonstruieren. |
| `INVERSE_COMPOSITION` | `generate` · [InverseCompositionCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseCompositionCandidates.java) | Verkettete Transformationen umkehren. |
| `INVERSE_TREE` | `generate` · [InverseTreeCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseTreeCandidates.java) | Umkehrungen in Ausdrucksbäumen untersuchen. |
| `JOINT_BLOCKS` | `generate` · [JointBlockCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/JointBlockCandidates.java) | Wiederverwendbare Blöcke kombinieren. |
| `KNOT_INTERACTIONS` | `generate` · [KnotInteractionCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/KnotInteractionCandidates.java) | Wechselwirkungen zwischen Knickfunktionen testen. |
| `LOG_INTEGRAL` | `generate` · [LogIntegralEquationCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LogIntegralEquationCandidates.java) | Integralbeziehungen im logarithmischen Raum untersuchen. |
| `NESTED_DECOMPOSITION` | `generate` · [NestedDecompositionCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedDecompositionCandidates.java) | Verschachtelte Ausdrücke zerlegen. |
| `PHASE_BLOCKS` | `generate` · [PhaseBlockCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PhaseBlockCandidates.java) | Teilfunktionen der Phase rekonstruieren. |
| `POLYNOMIAL_MODULATION` | `generate` · [PolynomialModulationCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialModulationCandidates.java) | Polynomiale Modulation anpassen. |
| `PROJECTED_RESPONSES` | `generate` · [ProjectedResponseCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectedResponseCandidates.java) | Projektionen der Zielgröße testen. |
| `RECURSIVE_BRANCHES` | `generate` · [RecursiveBranchCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveBranchCandidates.java) | Verzweigungen rekursiv verfolgen. |
| `RECURSIVE_DENOMINATORS` | `generate` · [RecursiveDenominatorCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveDenominatorCandidates.java) | Mehrere voneinander abhängige Nenner untersuchen. |
| `RECURSIVE_STRUCTURE` | `generate` · [RecursiveStructureCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveStructureCandidates.java) | Teilstrukturen rekursiv kombinieren. |
| `SHIFTED_FACTORS` | `generate` · [ShiftedFactorCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ShiftedFactorCandidates.java) | Verschobene Faktoren rekonstruieren. |
| `STRUCTURE_RECONSTRUCTION` | `generate` · [StructureReconstructionCandidates](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructureReconstructionCandidates.java) | Ausdrucksstruktur aus Beobachtungen ableiten. |
| `VALIDATION_GUIDED` | `generate` · [ValidationGuidedSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ValidationGuidedSearch.java) | Vorschläge mit einem internen Teil der Anpassungsdaten ordnen. |

### Nachbearbeitung (11)

Die Aufrufstellen liegen in [RecoveryAlternatives](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryAlternatives.java). [RefinementArchive](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementArchive.java) bereitet Varianten
aus den Anpassungskandidaten vor. [FittingFormulaArchive](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FittingFormulaArchive.java) begrenzt die Auswahl.
Die Obergrenze ist das Minimum aus Populationsgröße und Kandidatenlimit.
Erst die abschließende Auswahl ordnet dem bestplatzierten Baum seine vorbereiteten
Varianten zu. Die beiden Prüfmengen können die Ersetzung verwerfen.

Für eine gespeicherte Formel führt `ScientificSearch.refine` ausschließlich die
Nachbearbeitung aus. Jede fünfte Trainingszeile dient der Bestätigung.
Mindestens zehn Zeilen und höchstens 16 Eingaben sind erforderlich.
Ohne deklarierte positive reelle Domäne entfällt RECIPROCAL_LOGS.
Die alte Vergleichsregel `selectedForReplay()` kann neue Kehrwerte einführen.
Sie bleibt auf den [historischen Vergleich](recovery-20261229/README.md) beschränkt.

| Kennung | Aufruf und Implementierung | Zweck |
| --- | --- | --- |
| `SYMBOLIC_CONSTANTS` | `explore` · [SymbolicRefinement](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SymbolicRefinement.java) · [ConstantDictionary](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConstantDictionary.java) | Konstanten und Exponentialbasen rekonstruieren. Dritte Wahl. |
| `COMMON_FACTORS` | `exploreTree` · [RecoveryAlternatives](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryAlternatives.java) | Gemeinsame Faktoren unter einer Wurzel isolieren und Beträge erhalten. Nur Diagnose. |
| `INTEGER_RELATIONS` | `exploreTree` · [RecoveryDiagnostics](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryDiagnostics.java) | Kleine ganzzahlige Beziehungen zu zwei Basiskonstanten suchen. Nur Diagnose. |
| `JOINT_SCALE` | `exploreTree` · [RecoveryAlternatives](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryAlternatives.java) | Gemeinsame Skalierung quadratischer und kubischer Nenner rekonstruieren. Erste Wahl. |
| `RECIPROCAL_LOGS` | `exploreTree` · [RecoveryDiagnostics](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryDiagnostics.java) | Vorhandene Kehrwerte in Logarithmen auflösen. Zweite Wahl bei garantierter positiver reeller Domäne. |
| `MISSING_VARIABLES` | `exploreTree` · [RecoveryDiagnostics](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryDiagnostics.java) | Die Abhängigkeit der Residuen von ausgelassenen Spalten prüfen. Nur Diagnose. |
| `RATIONAL_REFINEMENT` | `propose` · [RationalRefinement](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RationalRefinement.java) · [IntegralInterpolation](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/IntegralInterpolation.java) · [ExactObservedPolynomial](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExactObservedPolynomial.java) | Einfache Brüche und exakte Polynome rekonstruieren, beide Teilmengen auf Rundungsfehler prüfen. Vierte Wahl. |
| `REAL_NORMALIZATION` | `propose` · [RealFormulaNormalization](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RealFormulaNormalization.java) | Wurzeln und Logarithmen im gemeinsamen reellen Definitionsbereich umformen. Siebte Wahl, optional. |
| `INVERSE_RESIDUALS` | `propose` · [InverseResidual](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseResidual.java) | Fehlende Faktoren und Nenner aus den Restfehlern rekonstruieren. Sechste Wahl. |
| `COMPOSITE_CONSTANTS` | `propose` · [CompositeConstants](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositeConstants.java) | Gerundete Faktoren durch kurze Ausdrücke und Exponentialbasen ersetzen. Fünfte Wahl. |
| `HIGH_PRECISION` | `explore` · [RecoveryDiagnostics](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryDiagnostics.java) | Übergebene Exponentialterme mit höherer Genauigkeit auswerten. Nur Diagnose. |

## Budgets und Auswertung

- [SearchBudget](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchBudget.java) startet pro Aufruf eine gemeinsame Zeitmessung. Standardmäßig zählt
  die CPU-Zeit des aufrufenden Plattformthreads. `PROCESS` erfasst die gesamte JVM,
  einschließlich paralleler Arbeit. Für Vergleiche mit parallelen Anbietern empfiehlt
  sich eine isolierte JVM. [EquationSearchDeadline](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchDeadline.java) prüft CPU- und Laufzeitgrenzen
  kooperativ. Begonnene Operationen und erforderliche Prüfungen können überziehen.
- [EquationCandidateWorkBudget](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationCandidateWorkBudget.java) trennt Erzeugungsaufwand und numerische Anpassung.
  [EquationCandidateBudget](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationCandidateBudget.java) regelt die Aufteilung zwischen Anbietern und rekursiver
  Suche. Das adaptive Koordinatenverfahren hat zusätzlich ein [EquationSearchBudget](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchBudget.java).
  Arbeitseinheiten verschiedener Verfahren lassen sich nur bei identischer Definition
  addieren.
- [RefinementPlan](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementPlan.java) prüft bei `AUTO` den Ausdruck und die Anpassungsfehler.
  `skipped()` nennt die Gründe je Baum. [SearchCosts](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchCosts.java) protokolliert je Stufe die
  CPU-Zeit des aufrufenden Threads, Vorschläge und Auswahl. Die
  [Kalibrierung](adaptive-refinement-20261229/README.md) beschreibt den Vergleich.
- [FormulaRefinement](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaRefinement.java) führt die validierten Varianten mit Herkunft und Fehlerwerten.
  [FormulaFamily](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaFamily.java) trennt Darstellungen einer reellen Identität von empirischen Varianten.
  [RefinementPolicy](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementPolicy.java) prüft das Restbudget. Bei explizitem Abbruch bleibt die Eingangsformel.
  Ein numerisch passender Ausdruck kann bei einem externen symbolischen Vergleich
  abweichen. Die Akzeptanz auf den Trainingsdaten allein belegt keinen Recovery-Gewinn.

## Aufrufer und Grenzen

| Zugang | Weg zum Kern |
| --- | --- |
| Java und SDK | [RegelsucheDiscovery](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java) über `equations()` zu `ScientificSearch.builder()`. Mit `discover` neue Messwerte anpassen oder mit `refine` eine gespeicherte Formel prüfen. |
| Kommandozeile | [DiscoveryCli](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/DiscoveryCli.java) ruft [ScientificSearchCli](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/ScientificSearchCli.java) für `scientific list` und `scientific fit` auf. [EquationSearchRequest](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/EquationSearchRequest.java) liest Messzeilen ohne Kopfzeile, mit dem Zielwert in der letzten Spalte. |
| Workbench | [Browser](../../app/src/main/resources/web/scientific-search.js) und [ScientificSearchRoutes](../../app/src/main/java/de/regelsuche/web/ScientificSearchRoutes.java) verwenden `/api/scientific-search`. GET liefert den Katalog, POST nutzt dieselbe SDK-Anfrage wie die Kommandozeile. Gruppen-IDs und hochpräzise Exponentialterme lassen sich über die Java-API übergeben. |
| Bestehende Discovery-Aufrufe | [ScientificEquationDiscovery](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ScientificEquationDiscovery.java) und [ConfiguredEquationSearch](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ConfiguredEquationSearch.java) delegieren an die bisherigen Einstiegspunkte von [ScientificEquationSearch](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificEquationSearch.java). Ihre explizite Konfiguration über [EquationSearchConfiguration](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/EquationSearchConfiguration.java) und [EquationProviderPortfolio](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/EquationProviderPortfolio.java) bleibt über `toBuilder()` für einen neuen Lauf nutzbar. |
| Wiederholte Validierung und Messplanung | [RepeatedEquationValidation](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidation.java), [ConfiguredEquationValidation](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ConfiguredEquationValidation.java) und [ActiveEquationExperiments](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ActiveEquationExperiments.java) nutzen ihre bestehenden Suchaufrufe und verwalten eigene Aufteilungen bzw. Messbudgets. |

Die [Tests der Nachbearbeitung](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaRefinementTest.java) prüfen die getrennte Freigabe, die Validierung,
den Abbruch und die Ergebnisauswahl. Weitere Versuchsdaten liegen bei
[Komposition](scientific-capabilities/composition/README.md),
[Modulation](scientific-capabilities/modulation/README.md),
[Knickfunktionen](scientific-capabilities/hinges/README.md) und
[portablen Ausdrücken](scientific-capabilities/portable/README.md).
