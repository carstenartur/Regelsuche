package de.regelsuche.sdk.discovery;

import de.regelsuche.json.JsonWriter;
import de.regelsuche.math.algorithms.scientific.ActivationMode;
import de.regelsuche.math.algorithms.scientific.FormulaConstant;
import de.regelsuche.math.algorithms.scientific.FormulaLanguage;
import de.regelsuche.math.algorithms.scientific.FormulaLeaders;
import de.regelsuche.math.algorithms.scientific.FormulaOperator;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificSearch;
import de.regelsuche.math.algorithms.scientific.SearchCapability;
import de.regelsuche.math.algorithms.scientific.SearchProfile;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Shared text and JSON boundary for the headless command and the Workbench.
 * For typed measurements and unrestricted policies use {@link RegelsucheDiscovery#equations()}.
 */
public record EquationSearchRequest(SearchProfile profile, Map<SearchCapability, ActivationMode> overrides,
        Duration cpuBudget, Duration wallBudget, boolean positiveRealReciprocals, FormulaLanguage language) {

    private static final Set<String> REQUIRED = Set.of("profile", "data", "cpuMillis", "overrides", "positiveRealReciprocals");
    private static final Set<String> LANGUAGE_FIELDS = Set.of("allowedOperators", "preferredOperators", "allowedConstants");

    /** Retain the five-argument constructor for existing clients. */
    public EquationSearchRequest(SearchProfile profile, Map<SearchCapability, ActivationMode> overrides,
            Duration cpuBudget, Duration wallBudget, boolean positiveRealReciprocals) {
        this(profile, overrides, cpuBudget, wallBudget, positiveRealReciprocals, FormulaLanguage.unrestricted());
    }

    public EquationSearchRequest {
        Objects.requireNonNull(language);
        Objects.requireNonNull(profile);
        overrides = Map.copyOf(overrides);
        if (!cpuBudget.isPositive() || !wallBudget.isPositive()) {
            throw new IllegalArgumentException("CPU and wall limits must be positive");
        }
    }

    /** Names are enum identifiers, with case and hyphens normalized. Conflicting requests fail. */
    public static EquationSearchRequest parse(String profile, Map<String, String> overrides, long cpuMillis,
                                              long wallMillis, boolean positiveRealReciprocals) {
        var modes = new EnumMap<SearchCapability, ActivationMode>(SearchCapability.class);
        overrides.forEach((name, value) -> {
            var key = SearchCapability.valueOf(identifier(name));
            if (modes.putIfAbsent(key, ActivationMode.valueOf(identifier(value))) != null) {
                throw new IllegalArgumentException("Duplicate capability " + key);
            }
        });
        return new EquationSearchRequest(SearchProfile.valueOf(identifier(profile)), modes,
                Duration.ofMillis(cpuMillis), Duration.ofMillis(wallMillis), positiveRealReciprocals);
    }

    private static String identifier(String name) {
        return name.strip().toUpperCase(Locale.ROOT).replace('-', '_');
    }

    /** Replace the vocabulary. Missing limits allow all symbols, explicit empty lists allow none. */
    public EquationSearchRequest withLanguage(Map<String, ?> fields) {
        if (!LANGUAGE_FIELDS.containsAll(fields.keySet())) {
            throw new IllegalArgumentException("Unknown formula language setting");
        }
        var all = FormulaLanguage.unrestricted();
        var vocabulary = new FormulaLanguage(
                selection(fields, "allowedOperators", FormulaOperator.class, all.allowedOperators()),
                selection(fields, "preferredOperators", FormulaOperator.class, Set.of()),
                selection(fields, "allowedConstants", FormulaConstant.class, all.allowedConstants()));
        return new EquationSearchRequest(profile, overrides, cpuBudget, wallBudget, positiveRealReciprocals, vocabulary);
    }

    private static <E extends Enum<E>> Set<E> selection(Map<String, ?> fields, String key, Class<E> type, Set<E> fallback) {
        if (!fields.containsKey(key)) return fallback;
        if (!(fields.get(key) instanceof List<?> entries)) throw new IllegalArgumentException("Expected list for " + key);
        var selected = EnumSet.noneOf(type);
        for (Object entry : entries) {
            if (!(entry instanceof String name)) throw new IllegalArgumentException("Expected a name in " + key);
            E symbol;
            try {
                symbol = Enum.valueOf(type, identifier(name));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Unknown name in " + key, ex);
            }
            if (!selected.add(symbol)) throw new IllegalArgumentException("Duplicate name in " + key);
        }
        return selected;
    }

    /** Execute a Formellabor job with the common Workbench feature, row and runtime limits. */
    public static String runJob(Map<String, Object> input) {
        if (!(input.get("profile") instanceof String profile)
                || !(input.get("data") instanceof String data) || !(input.get("overrides") instanceof Map<?, ?> modes)
                || !(input.get("positiveRealReciprocals") instanceof Boolean positive)
                || !(input.get("cpuMillis") instanceof Number cpu)) {
            throw new IllegalArgumentException("Profilauswahl, Messwerte und CPU-Limit von 1 bis 2000 ms prüfen");
        }
        // Preserve the exact JSON value. A double conversion can hide fractional milliseconds.
        long millis;
        try {
            millis = new BigDecimal(cpu.toString()).longValueExact();
        } catch (ArithmeticException | NumberFormatException invalid) {
            throw new IllegalArgumentException("CPU-Limit muss eine ganze Zahl sein", invalid);
        }
        if (millis < 1 || millis > 2000) {
            throw new IllegalArgumentException("CPU-Limit muss zwischen 1 und 2000 ms liegen");
        }
        var values = new LinkedHashMap<String, String>();
        modes.forEach((key, mode) -> {
            if (!(key instanceof String name) || !(mode instanceof String value)) {
                throw new IllegalArgumentException("Ungültige Verfahrensauswahl");
            }
            values.put(name, value);
        });
        var language = new LinkedHashMap<>(input);
        language.keySet().removeAll(REQUIRED);
        var request = EquationSearchRequest.parse(profile, values, millis, 5000, positive).withLanguage(language);
        return request.reportJson(request.fit(data, 1024, 16));
    }

    public ScientificSearch search() {
        return ScientificSearch.builder().profile(profile).overrides(overrides)
                .allowedOperators(language.allowedOperators()).preferredOperators(language.preferredOperators())
                .allowedConstants(language.allowedConstants()).cpuBudget(cpuBudget).wallBudget(wallBudget)
                .positiveRealReciprocals(positiveRealReciprocals).build();
    }

    /** One finite numeric observation per row, features followed by the target. No header. */
    public ScientificSearch.Result fit(String text, int maxRows, int maxFeatures) {
        var rows = new ArrayList<double[]>();
        var values = new ArrayList<Double>();
        for (String line : (Iterable<String>) text.lines()::iterator) {
            if (line.isBlank()) continue;
            if (rows.size() >= maxRows) throw new IllegalArgumentException("Row limit exceeded");
            String[] cells = line.strip().split("[,;\\t]", -1);
            int features = cells.length - 1;
            if (features < 1 || features > maxFeatures || !rows.isEmpty() && features != rows.getFirst().length) {
                throw new IllegalArgumentException("Invalid feature count in observation " + (rows.size() + 1));
            }
            double[] x = new double[features];
            for (int i = 0; i < features; i++) x[i] = number(cells[i], rows.size() + 1);
            values.add(number(cells[features], rows.size() + 1));
            rows.add(x);
        }
        if (rows.size() < 8) throw new IllegalArgumentException("At least eight observations required");
        return search().discover(rows.toArray(double[][]::new), values.stream().mapToDouble(Double::doubleValue).toArray());
    }

    private static double number(String text, int row) {
        if (text.length() <= 128) {
            try {
                double d = Double.parseDouble(text.strip());
                if (Double.isFinite(d)) return d;
            } catch (NumberFormatException ignored) {
                // Keep untrusted field contents out of the error response.
            }
        }
        throw new IllegalArgumentException("Expected a finite number in observation " + row);
    }

    public static String catalogJson() {
        return ScientificSearchCatalog.catalogJson();
    }

    private void reportLanguage(JsonWriter out) {
        if (language.allowedOperators().size() < FormulaOperator.values().length) {
            out.stringArray("allowedOperators", language.allowedOperators().stream().sorted().map(Enum::name).toList());
        }
        if (!language.preferredOperators().isEmpty()) {
            out.stringArray("preferredOperators", language.preferredOperators().stream().sorted().map(Enum::name).toList());
        }
        if (language.allowedConstants().size() < FormulaConstant.values().length) {
            out.stringArray("allowedConstants", language.allowedConstants().stream().sorted().map(Enum::name).toList());
        }
    }

    /** Selection decisions describe the plan. Actual measured work is reported separately. */
    public String reportJson(ScientificSearch.Result result) {
        var ranking = result.run().result();
        var out = new JsonWriter().beginObject().property("profile", profile.name())
                .property("cpuMillis", cpuBudget.toMillis()).property("wallMillis", wallBudget.toMillis())
                .property("positiveRealReciprocals", positiveRealReciprocals)
                .property("termination", ranking.diagnostics().termination().name())
                .property("selectionReason", result.selectionReason())
                .property("refinementArchiveSize", result.archive().size())
                .property("ranked", ranking.ranked().size());
        reportLanguage(out);
        var leaders = result.leaders();
        out.object("leaders", item -> {
            item.property("evaluated", leaders.entries().size());
            leader(item, "bestKnown", leaders.bestKnown());
            leader(item, "forecast", leaders.forecast());
            item.property("diverseCandidates", leaders.assessments().size());
            item.property("calibrationFits", leaders.assessments().stream()
                    .mapToInt(a -> a.refits()).sum());
            leader(item, "bestValidation", leaders.bestValidation());
            leader(item, "simplest", leaders.simplest());
            leader(item, "robust", leaders.robust());
        });
        var display = result.bestFormula().map(ScientificFormula::expression)
                .or(() -> ranking.best().map(r -> r.model().expression()));
        display.ifPresentOrElse(formula -> out.property("formula", formula), () -> out.nullProperty("formula"));
        out.array("decisions", list -> result.plan().decisions().forEach(d ->
                list.objectValue(item -> item.property("name", d.capability().name()).property("mode", d.mode().name())
                        .property("active", d.active()).property("reason", d.reason()))));
        out.array("costs", list -> result.costs().forEach(cost ->
                list.objectValue(item -> item.property("procedure", cost.procedure()).property("calls", cost.calls())
                        .property("generated", cost.generated()).property("admitted", cost.admitted())
                        .property("validated", cost.validated()).property("winner", cost.winner())
                        .property("cpuNanos", cost.cpuNanos()))));
        out.array("stages", list -> ranking.diagnostics().stages().forEach(stage ->
                list.objectValue(item -> item.property("name", stage.generator()).property("proposed", stage.proposed())
                        .property("accepted", stage.accepted()))));
        return out.endObject().toString();
    }

    private static void leader(JsonWriter out, String key, java.util.Optional<FormulaLeaders.Entry> candidate) {
        candidate.ifPresentOrElse(e -> out.object(key, item -> {
            item.property("formula", e.formula().expression()).property("stage", e.stage())
                    .property("operations", e.formula().boundedOperationCount()).property("knownRmse", e.knownRmse());
            if (e.formula().boundedOperationCount() == Integer.MAX_VALUE)
                item.property("exactOperations", e.formula().exactOperationCount().toString());
            if (Double.isFinite(e.validationRmse())) item.property("validationRmse", e.validationRmse());
            else item.nullProperty("validationRmse");
            if (Double.isFinite(e.stress())) item.property("stress", e.stress());
            else item.nullProperty("stress");
        }), () -> out.nullProperty(key));
    }
}
