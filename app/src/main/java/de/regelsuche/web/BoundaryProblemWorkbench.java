package de.regelsuche.web;

import de.regelsuche.json.JsonWriter;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.linalg.PolynomialBoundaryProblem;
import de.regelsuche.math.algorithms.linalg.PolynomialBoundaryProblem.Condition;
import de.regelsuche.representation.RepresentationBridge.Budget;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

final class BoundaryProblemWorkbench {
    private BoundaryProblemWorkbench() {}

    static String analyze(Map<String, Object> input) {
        if (!input.keySet().equals(Set.of("degree", "forcing", "conditions"))) {
            throw new IllegalArgumentException("Grad, Koeffizienten und Bedingungen angeben.");
        }
        int degree = Integer.parseInt(field(input, "degree"));
        var forcing = Arrays.stream(field(input, "forcing").split(",", -1))
            .map(BoundaryProblemWorkbench::integer).toList();
        var conditions = new ArrayList<Condition>();
        for (String line : field(input, "conditions").lines().filter(s -> !s.isBlank()).toList()) {
            String[] parts = line.trim().split("\\s+");
            if (parts.length != 3) throw new IllegalArgumentException("Je Zeile Ordnung, Stelle und Wert angeben.");
            conditions.add(new Condition(Integer.parseInt(parts[0]), integer(parts[1]), integer(parts[2])));
        }
        var result = PolynomialBoundaryProblem.solve(degree, forcing, conditions, new Budget(100000));
        var json = new JsonWriter().beginObject();
        if (result.reduction().isEmpty()) {
            json.property("status", result.status().name());
        } else {
            var reduction = result.reduction().orElseThrow();
            json.property("status", reduction.solutionClassification().name());
            reduction.particularSolution().ifPresent(vector ->
                json.property("coefficients", vector.values().toString()));
        }
        return json.endObject().toString();
    }

    private static String field(Map<String, Object> input, String key) {
        if (input.get(key) instanceof String value && value.length() <= 1024) return value.trim();
        throw new IllegalArgumentException("Ungültiges Eingabefeld");
    }

    private static Rational integer(String text) {
        if (!text.trim().matches("-?[0-9]{1,9}")) throw new IllegalArgumentException("Bis zu neun Ziffern je Ganzzahl.");
        return Rational.of(Long.parseLong(text.trim()));
    }
}
