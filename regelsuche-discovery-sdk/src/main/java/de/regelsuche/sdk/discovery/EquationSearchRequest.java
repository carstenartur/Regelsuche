package de.regelsuche.sdk.discovery;

import de.regelsuche.json.JsonWriter;
import de.regelsuche.math.algorithms.scientific.ActivationMode;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificSearch;
import de.regelsuche.math.algorithms.scientific.SearchCapability;
import de.regelsuche.math.algorithms.scientific.SearchProfile;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Shared text and JSON boundary for the headless command and the Workbench.
 * For typed measurements and unrestricted policies use {@link RegelsucheDiscovery#equations()}.
 */
public record EquationSearchRequest(SearchProfile profile, Map<SearchCapability, ActivationMode> overrides,
        Duration cpuBudget, Duration wallBudget, boolean positiveRealReciprocals) {

    public EquationSearchRequest {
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

    public ScientificSearch search() {
        return ScientificSearch.builder().profile(profile).overrides(overrides)
                .cpuBudget(cpuBudget).wallBudget(wallBudget)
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
        var writer = new JsonWriter().beginObject()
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
                        .property("description", cap.description()));
            }
        });
        return writer.endObject().toString();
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
}
