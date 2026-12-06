package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.discovery.domain.LinearRecurrenceSequenceDomain;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Scores fixed open-loop predictions. Only the outer evaluator opens the answer resource. */
class OeisBlindRecurrencePanelTest {
    private static final int HORIZON = 6;
    private static final PolynomialRecurrences.Limits LIMITS =
            new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000L, 32_768);

    @Test
    void predictsFromAnonymousPrefixesBeforeOpeningAnswers() throws IOException {
        var output = Path.of("target", "oeis-recurrences");
        Files.createDirectories(output);
        var frozen = freezePredictions();
        Files.write(output.resolve("forecasts.tsv"), forecastTable(frozen));
        var scores = score(frozen, readAnswers());
        Files.write(output.resolve("scores.tsv"), scores);
        assertEquals(16 * 3 + 1, scores.size());
        assertTrue(scores.contains("q20\tconstant\tEXACT\t6"));
        assertTrue(scores.contains("q01\tdifferences\tEXACT\t6"));
        assertTrue(scores.contains("q19\tconstant\tWRONG\t2"));
        assertTrue(scores.contains("q11\tpolynomial\tEXACT\t6"));
        assertTrue(scores.contains("q19\tpolynomial\tWRONG\t2"));
    }

    private static Map<String, List<Forecast>> freezePredictions() throws IOException {
        var frozen = new LinkedHashMap<String, List<Forecast>>();
        for (var row : readRows("prefixes.tsv")) {
            var prefix = numbers(row[2]);
            assertEquals(14, prefix.size());
            var predictions = List.of(constant(prefix), differences(prefix),
                    polynomial(Integer.parseInt(row[1]), prefix));
            assertFalse(frozen.containsKey(row[0]));
            frozen.put(row[0], predictions);
        }
        return frozen;
    }

    private static Forecast constant(List<BigInteger> prefix) {
        var observed = prefix.stream().map(BigInteger::longValueExact).toList();
        var result = LinearRecurrenceSequenceDomain.inferUniqueRecurrence(observed, 4);
        if (result.isEmpty()) return new Forecast("constant", "NO_MATCH", "-", List.of());
        var model = result.orElseThrow();
        var history = new ArrayList<>(observed);
        for (int step = 0; step < HORIZON; step++) {
            try {
                history.add(model.predictNext(history).longValueExact());
            } catch (ArithmeticException nonIntegralOrOutsideLong) {
                break;
            }
        }
        var predicted = history.subList(observed.size(), history.size()).stream().map(BigInteger::valueOf).toList();
        return new Forecast("constant", model.canonicalForm().replace('\n', ';'), "-", predicted);
    }

    private static Forecast differences(List<BigInteger> prefix) {
        var row = prefix;
        var last = new ArrayList<BigInteger>();
        for (int degree = 0; degree <= 4; degree++) {
            last.add(row.getLast());
            if (row.stream().distinct().limit(2).count() == 1) {
                var predicted = new ArrayList<BigInteger>();
                var descriptor = "degree=" + degree + ";last=" + join(last);
                for (int step = 0; step < HORIZON; step++) {
                    for (int k = degree - 1; k >= 0; k--) last.set(k, last.get(k).add(last.get(k + 1)));
                    predicted.add(last.getFirst());
                }
                return new Forecast("differences", descriptor, "-", predicted);
            }
            var next = new ArrayList<BigInteger>();
            for (int i = 1; i < row.size(); i++) next.add(row.get(i).subtract(row.get(i - 1)));
            row = next;
        }
        return new Forecast("differences", "NO_MATCH", "-", List.of());
    }

    private static Forecast polynomial(int startIndex, List<BigInteger> prefix) {
        var sample = new PolynomialRecurrences.Sample(BigInteger.ZERO, startIndex, prefix);
        var result = RegelsucheDiscovery.discoverPolynomialRecurrence(List.of(sample), LIMITS);
        var work = String.valueOf(result.work());
        if (result.model().isEmpty()) return new Forecast("polynomial", result.status().name(), work, List.of());
        var model = result.model().orElseThrow();
        var history = new ArrayList<>(prefix);
        for (int step = 0; step < HORIZON; step++) {
            int start = history.size() - model.order();
            var next = model.next(startIndex + start, BigInteger.ZERO, history.subList(start, history.size()));
            if (next.isEmpty()) break;
            history.add(next.orElseThrow());
        }
        return new Forecast("polynomial", describe(model), work, history.subList(prefix.size(), history.size()));
    }

    private static String describe(PolynomialRecurrences.Model model) {
        var coefficients = new ArrayList<String>();
        for (int j = 0; j <= model.order(); j++) {
            var powers = new ArrayList<BigInteger>();
            for (int k = 0; k <= model.indexDegree(); k++) powers.add(model.coefficient(j, k, 0));
            coefficients.add("[" + join(powers) + "]");
        }
        return "order=" + model.order() + ";degree=" + model.indexDegree() + ";rows=" + String.join(",", coefficients);
    }

    private static List<String> forecastTable(Map<String, List<Forecast>> frozen) {
        var rows = new ArrayList<>(List.of("case\tarm\tmodel\twork\tpredicted"));
        frozen.forEach((id, arms) -> arms.forEach(f -> rows.add(String.join("\t", id, f.arm(),
                f.description(), f.work(), f.values().isEmpty() ? "-" : join(f.values())))));
        return rows;
    }

    private static List<String> score(Map<String, List<Forecast>> frozen, Map<String, List<BigInteger>> answers) {
        assertEquals(frozen.keySet(), answers.keySet());
        var rows = new ArrayList<>(List.of("case\tarm\tstatus\tcorrect_initial_steps"));
        frozen.forEach((id, arms) -> {
            var suffix = answers.get(id);
            for (var forecast : arms) {
                int matched = 0;
                while (matched < forecast.values().size() && forecast.values().get(matched).equals(suffix.get(matched))) {
                    matched++;
                }
                String status = forecast.values().size() < HORIZON ? "ABSTAIN" : matched == HORIZON ? "EXACT" : "WRONG";
                rows.add(String.join("\t", id, forecast.arm(), status, Integer.toString(matched)));
            }
        });
        return rows;
    }

    private static Map<String, List<BigInteger>> readAnswers() throws IOException {
        var answers = new LinkedHashMap<String, List<BigInteger>>();
        for (var row : readRows("answers.tsv")) {
            var suffix = numbers(row[1]);
            assertEquals(HORIZON, suffix.size());
            assertFalse(answers.containsKey(row[0]));
            answers.put(row[0], suffix);
        }
        return answers;
    }

    private static List<String[]> readRows(String resource) throws IOException {
        try (var input = OeisBlindRecurrencePanelTest.class.getResourceAsStream("/oeis-recurrences/" + resource)) {
            assertNotNull(input);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8).lines().skip(1)
                    .map(line -> line.split("\t", -1)).toList();
        }
    }

    private static List<BigInteger> numbers(String csv) {
        return Arrays.stream(csv.split(",")).map(BigInteger::new).toList();
    }

    private static String join(List<BigInteger> numbers) {
        return numbers.stream().map(BigInteger::toString).collect(Collectors.joining(","));
    }

    private record Forecast(String arm, String description, String work, List<BigInteger> values) {
        private Forecast { values = List.copyOf(values); }
    }
}
