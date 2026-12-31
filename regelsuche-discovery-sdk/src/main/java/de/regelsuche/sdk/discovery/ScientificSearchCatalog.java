package de.regelsuche.sdk.discovery;

import de.regelsuche.json.JsonWriter;
import de.regelsuche.math.algorithms.scientific.ActivationMode;
import de.regelsuche.math.algorithms.scientific.FormulaConstant;
import de.regelsuche.math.algorithms.scientific.FormulaOperator;
import de.regelsuche.math.algorithms.scientific.SearchCapability;
import de.regelsuche.math.algorithms.scientific.SearchProfile;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Shared catalog for Java clients, the Workbench and the standalone measurement tool. */
public final class ScientificSearchCatalog {
    private ScientificSearchCatalog() {}

    /** Optional preference for experiments, independent of the selected search profile. */
    public static final List<String> ERBENCH_PRESET = List.of("ADD", "SUBTRACT", "MULTIPLY", "DIVIDE",
            "SIN", "COS", "TAN", "LOG", "EXP");

    public static String catalogJson() {
        var writer = new JsonWriter().beginObject()
            .stringArray("operators", Arrays.stream(FormulaOperator.values()).map(Enum::name).toList())
            .stringArray("constants", Arrays.stream(FormulaConstant.values()).map(Enum::name).toList())
            .stringArray("erbenchPreset", ERBENCH_PRESET)
            .stringArray("modes", Arrays.stream(ActivationMode.values()).map(Enum::name).toList());
        writer.array("profiles", profiles -> {
            for (var profile : SearchProfile.values()) {
                profiles.objectValue(item -> item.property("name", profile.name()).object("defaults", defaults -> {
                    var modes = profile.modes();
                    for (var cap : SearchCapability.values()) defaults.property(cap.name(), modes.get(cap).name());
                }));
            }
        });
        writer.array("capabilities", list -> {
            for (var cap : SearchCapability.values()) {
                list.objectValue(item -> item.property("name", cap.name()).property("phase", cap.phase().name())
                        .property("titleDe", TITLES.get(cap)).property("description", cap.description()));
            }
        });
        return writer.endObject().toString();
    }

    private static final Map<SearchCapability, String> TITLES = Map.ofEntries(
            Map.entry(SearchCapability.UNIVARIATE, "Kurven und Polynome je Eingabespalte anpassen"),
            Map.entry(SearchCapability.POWER_PRODUCTS, "Produkte von Potenzen anpassen"),
            Map.entry(SearchCapability.SHIFTED_POWERS, "Verschobene Potenzfunktionen anpassen"),
            Map.entry(SearchCapability.ELEMENTARY_FUNCTIONS, "Elementare Funktionen der Eingaben prüfen"),
            Map.entry(SearchCapability.SPARSE_ADDITIVE, "Summen mit wenigen Termen anpassen"),
            Map.entry(SearchCapability.SPARSE_RATIONAL, "Brüche mit wenigen Termen anpassen"),
            Map.entry(SearchCapability.SEPARABLE_FUNCTIONS, "Separierbare Funktionen anpassen"),
            Map.entry(SearchCapability.OUTPUT_POWERS, "Potenzen der Zielgröße mit Vorzeichen prüfen"),
            Map.entry(SearchCapability.SEPARABLE_CONSTRAINTS, "Separierbare Modelle mit Nebenbedingungen prüfen"),
            Map.entry(SearchCapability.OUTER_FUNCTIONS, "Eine äußere Funktion auf eine gelernte Summe anwenden"),
            Map.entry(SearchCapability.FORWARD_SEARCH, "Terme schrittweise hinzufügen"),
            Map.entry(SearchCapability.SIGNAL_DIAGNOSTICS, "Wachstum und Frequenzen der Restfehler untersuchen"),
            Map.entry(SearchCapability.DYNAMIC_SIGNAL_DIAGNOSTICS, "Zeitlich veränderliche Frequenzen untersuchen"),
            Map.entry(SearchCapability.RECURSIVE_SEARCH, "Formelbäume rekursiv weiterentwickeln"),
            Map.entry(SearchCapability.COUPLED_TERMS, "Potenzen und nichtlineare Faktoren kombinieren"),
            Map.entry(SearchCapability.IMPLICIT_POWER_RELATIONS, "Implizite und zweigliedrige Potenzgesetze prüfen"),
            Map.entry(SearchCapability.FACTORED_RESPONSES, "Eine Eingabe aus der Zielgröße ausklammern"),
            Map.entry(SearchCapability.SIMPLE_EXPONENTS, "Nahe gelegene rationale Exponenten prüfen"),
            Map.entry(SearchCapability.JOINT_FREQUENCIES, "Mehrere unabhängige Schwingungen gemeinsam anpassen"),
            Map.entry(SearchCapability.CONDITION_FREQUENCY_LAWS, "Frequenz aus Versuchsbedingungen ableiten"),
            Map.entry(SearchCapability.SIMPLE_CONSTANTS, "Einfache Konstanten mit freien Parametern vergleichen"),
            Map.entry(SearchCapability.NESTED_ARGUMENTS, "Rechenausdrücke als Funktionsargumente prüfen"),
            Map.entry(SearchCapability.RESIDUAL_REFINEMENT, "Zusätzliche Terme an die Restfehler anpassen"),
            Map.entry(SearchCapability.MODULATED_HARMONICS, "Modulierte harmonische Schwingungen anpassen"),
            Map.entry(SearchCapability.COMPOSED_COORDINATE_LAWS, "Verkettungen von Koordinatenfunktionen prüfen"),
            Map.entry(SearchCapability.JOINT_COORDINATE_PAIRS, "Zwei Koordinaten gemeinsam anpassen"),
            Map.entry(SearchCapability.EXACT_OBSERVED_POLYNOMIALS, "Polynome einer Variablen exakt prüfen"),
            Map.entry(SearchCapability.EXACT_MULTIVARIATE_POLYNOMIALS, "Polynome mehrerer Variablen exakt prüfen"),
            Map.entry(SearchCapability.EXTRAPOLATION_SELECTION, "Vorhersagen am Rand des Messbereichs vergleichen"),
            Map.entry(SearchCapability.RECOMBINED_RESPONSES, "Gelernte Teilfunktionen neu kombinieren"),
            Map.entry(SearchCapability.EXPANDED_COORDINATE_LAWS, "Zusätzliche Koordinatenfunktionen prüfen"),
            Map.entry(SearchCapability.PROJECTED_COORDINATE_LAWS, "Gemeinsame Terme aus den Koordinaten herausrechnen"),
            Map.entry(SearchCapability.SHORT_DECIMAL_COEFFICIENTS, "Koeffizienten mit weniger Nachkommastellen prüfen"),
            Map.entry(SearchCapability.SYMBOLIC_COEFFICIENT_RECOVERY, "Koeffizienten symbolisch rekonstruieren"),
            Map.entry(SearchCapability.TRANSLATED_RESPONSES, "Verschobene Zielgrößen prüfen"),
            Map.entry(SearchCapability.NESTED_COORDINATE_LAWS, "Verschachtelte Koordinatenfunktionen anpassen"),
            Map.entry(SearchCapability.INNER_COORDINATE_COEFFICIENTS, "Koeffizienten innerer Funktionen anpassen"),
            Map.entry(SearchCapability.SHARED_SUBEXPRESSIONS, "Wiederverwendbare Teilausdrücke suchen"),
            Map.entry(SearchCapability.MULTI_COORDINATE_LAWS, "Gekoppelte Koordinaten mit variablem Aufwand suchen"),
            Map.entry(SearchCapability.SEARCH_DIAGNOSTICS, "Suchaufwand und Abbruchgründe protokollieren"),
            Map.entry(SearchCapability.STABLE_FORMULA_CANDIDATES, "Numerisch stabilere Formeln prüfen"),
            Map.entry(SearchCapability.ROBUST_FITTING, "Modelle robust gegen Ausreißer anpassen"),
            Map.entry(SearchCapability.TRANSIENT_FITTING, "Kurzzeitige Ausschläge bei der Anpassung beachten"),
            Map.entry(SearchCapability.ADAPTIVE_BRANCHES, "Verzweigungen anhand der Daten auswählen"),
            Map.entry(SearchCapability.ADAPTIVE_INVERSE, "Umkehrfunktionen anhand der Daten kombinieren"),
            Map.entry(SearchCapability.ADDITIVE_KNOTS, "Summen mit Knickstellen anpassen"),
            Map.entry(SearchCapability.BIDIRECTIONAL_EQUATIONS, "Gleichungen vorwärts und rückwärts suchen"),
            Map.entry(SearchCapability.COUPLED_SUBTREES, "Abhängige Teilbäume gemeinsam anpassen"),
            Map.entry(SearchCapability.DYNAMIC_SPARSE, "Kurze Summen und Produkte im Logarithmusraum suchen"),
            Map.entry(SearchCapability.FREQUENCY_MODULATION, "Frequenzmodulation rekonstruieren"),
            Map.entry(SearchCapability.INVERSE_COMPOSITION, "Verkettete Transformationen umkehren"),
            Map.entry(SearchCapability.INVERSE_TREE, "Umkehrungen in Formelbäumen untersuchen"),
            Map.entry(SearchCapability.JOINT_BLOCKS, "Wiederverwendbare Formelblöcke suchen"),
            Map.entry(SearchCapability.KNOT_INTERACTIONS, "Wechselwirkungen zwischen Knickfunktionen prüfen"),
            Map.entry(SearchCapability.LOG_INTEGRAL, "Integralbeziehungen im logarithmischen Raum prüfen"),
            Map.entry(SearchCapability.NESTED_DECOMPOSITION, "Verschachtelte Ausdrücke zerlegen"),
            Map.entry(SearchCapability.PHASE_BLOCKS, "Wiederverwendbare Phasenterme rekonstruieren"),
            Map.entry(SearchCapability.POLYNOMIAL_MODULATION, "Polynomiale Modulation anpassen"),
            Map.entry(SearchCapability.PROJECTED_RESPONSES, "Projektionen der Zielgröße prüfen"),
            Map.entry(SearchCapability.RECURSIVE_BRANCHES, "Verzweigungen rekursiv verfolgen"),
            Map.entry(SearchCapability.RECURSIVE_DENOMINATORS, "Voneinander abhängige Nenner suchen"),
            Map.entry(SearchCapability.RECURSIVE_STRUCTURE, "Teilstrukturen rekursiv kombinieren"),
            Map.entry(SearchCapability.SHIFTED_FACTORS, "Verschobene Faktoren rekonstruieren"),
            Map.entry(SearchCapability.STRUCTURE_RECONSTRUCTION, "Formelstruktur aus Messwerten ableiten"),
            Map.entry(SearchCapability.VALIDATION_GUIDED, "Vorschläge auf internen Prüfdaten vergleichen"),
            Map.entry(SearchCapability.SYMBOLIC_CONSTANTS, "Einfache Konstanten und exakte Umformungen prüfen"),
            Map.entry(SearchCapability.COMMON_FACTORS, "Gemeinsame Faktoren unter Wurzeln suchen"),
            Map.entry(SearchCapability.INTEGER_RELATIONS, "Ganzzahlige Beziehungen zwischen Konstanten suchen"),
            Map.entry(SearchCapability.JOINT_SCALE, "Gemeinsame Skalierung von Quadraten und Kuben suchen"),
            Map.entry(SearchCapability.RECIPROCAL_LOGS, "Logarithmen positiver Kehrwerte umformen"),
            Map.entry(SearchCapability.MISSING_VARIABLES, "Restfehler auf fehlende Eingaben prüfen"),
            Map.entry(SearchCapability.RATIONAL_REFINEMENT, "Exakte Polynome und einfache Bruchkoeffizienten suchen"),
            Map.entry(SearchCapability.REAL_NORMALIZATION, "Wurzeln und ungerade Logarithmuspotenzen normalisieren"),
            Map.entry(SearchCapability.INVERSE_RESIDUALS, "Fehlende Eingabe aus dem Restfehler zurückrechnen"),
            Map.entry(SearchCapability.COMPOSITE_CONSTANTS, "Kurze Kombinationen reeller Konstanten prüfen"),
            Map.entry(SearchCapability.HIGH_PRECISION, "Exponentialterme mit höherer Genauigkeit prüfen"));
}
