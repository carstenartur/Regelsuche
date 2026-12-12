package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/** Prespecified supplied-formula controls. This component check does not discover laws. */
public final class StableMechanismStudy {
    private static final ScientificFormula X = input(0), Y = input(1), Z = input(2);
    private static final double[] AS = {-2.25, -0.75, 0.375, 1.625};
    private static final double[] BS = {-0.625, 0.875};
    private static final ObjectMapper JSON = new ObjectMapper();

    private StableMechanismStudy() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("NEW_JSON_OUTPUT");
        var records = new ArrayList<Map<String, Object>>();
        for (int pattern = 0; pattern < 6; pattern++) {
            int pair = 0;
            for (double a : AS) for (double b : BS) records.add(positive(pattern, pair++, a, b));
        }
        for (double c : new double[]{0.375, 1.625, -2.25}) {
            var inner = X.exp().multiply(literal(Math.exp(c))).log();
            List<ScientificFormula> forbidden = List.of(
                    X.multiply(Y).log(), X.log().exp(), X.exp().add(Y).log(),
                    X.exp().divide(Y).log().tanh(), X.exp().log().divide(literal(1).divide(Y)),
                    inner.subtract(X).subtract(Z).sqrt(), inner.subtract(X).pow(literal(0.5)),
                    X.multiply(X).multiply(Y).sqrt());
            for (int i = 0; i < forbidden.size(); i++) {
                var source = model(forbidden.get(i));
                var row = new LinkedHashMap<String, Object>();
                row.put("kind", "rejection"); row.put("pattern", i); row.put("coefficient", c);
                row.put("source", source.expression());
                row.put("rejected", StableFormulaCandidates.variant(source) == null);
                records.add(row);
            }
        }
        Files.writeString(Path.of(args[0]), JSON.writerWithDefaultPrettyPrinter().writeValueAsString(records) + "\n",
                StandardOpenOption.CREATE_NEW);
        System.out.println("STABILITY\tMECHANISMS\t" + records.size());
    }

    private static Map<String, Object> positive(int pattern, int pair, double a, double b) {
        double c = Math.abs(a) + Math.abs(b) + 0.25;
        var x = literal(a).multiply(X).add(literal(b));
        var v = literal(a).multiply(Y).add(literal(b));
        var source = model(sourceFormula(pattern, x, v, c));
        long seed = 20261212000L + 100L * pattern + pair;
        var random = new SplittableRandom(seed);
        double[][] fitX = new double[64][2];
        double[] fitY = new double[64];
        for (int i = 0; i < fitX.length; i++) {
            double u = switch (pattern) {
                case 1 -> random.nextDouble(0.23, 2.4);
                case 2 -> random.nextDouble(-0.8, 0.8);
                case 4 -> Math.exp(random.nextDouble(0.2, 2)) / c;
                default -> random.nextDouble(-8, 8);
            };
            double denominator = random.nextDouble(2, 18) * (random.nextBoolean() ? 1 : -1);
            fitX[i] = new double[]{u, denominator};
            fitY[i] = expected(pattern, a, b, c, fitX[i]);
        }
        var additions = StableFormulaCandidates.fit(List.of(source), fitX, fitY);
        var revised = additions.isEmpty() ? null : additions.getFirst();
        var row = new LinkedHashMap<String, Object>();
        row.put("kind", "rewrite"); row.put("pattern", pattern); row.put("pair", pair);
        row.put("a", a); row.put("b", b); row.put("seed", seed);
        row.put("source", source.expression()); row.put("proposal_count", additions.size());
        row.put("revised", revised == null ? null : revised.expression());
        var points = new ArrayList<Map<String, Object>>();
        int rawInvalid = 0, revisedInvalid = 0, rawFailures = 0, revisedFailures = 0, rawZero = 0;
        double[] qs = {-200, -180, 180, 200};
        for (int i = 0; i < 128; i++) {
            double[] point = stressPoint(pattern, i, a, b, c, qs);
            double target = expected(pattern, a, b, c, point);
            double rawValue = source.predict(point), value = revised == null ? Double.NaN : revised.predict(point);
            if (!Double.isFinite(rawValue)) rawInvalid++;
            if (!Double.isFinite(value)) revisedInvalid++;
            if (!agrees(rawValue, target)) rawFailures++;
            if (!agrees(value, target)) revisedFailures++;
            if (rawValue == 0 && target != 0) rawZero++;
            var p = new LinkedHashMap<String, Object>();
            p.put("x", point); p.put("target", target); p.put("raw", rawValue); p.put("revised", value);
            points.add(p);
        }
        row.put("external_points", 128); row.put("raw_nonfinite", rawInvalid);
        row.put("revised_nonfinite", revisedInvalid); row.put("raw_failures", rawFailures);
        row.put("revised_failures", revisedFailures); row.put("raw_zero_at_nonzero_target", rawZero);
        var domain = new ArrayList<Map<String, Object>>();
        for (double[] point : invalidPoints(pattern, c)) {
            double before = source.predict(point), after = revised == null ? Double.NaN : revised.predict(point);
            domain.add(Map.of("x", point, "raw", before, "revised", after,
                    "preserved", revised != null && !Double.isFinite(before) && !Double.isFinite(after)));
        }
        row.put("domain_points", domain); row.put("stress_predictions", points);
        return row;
    }

    private static ScientificFormula sourceFormula(int pattern, ScientificFormula x,
                                                    ScientificFormula v, double c) {
        return switch (pattern) {
            case 0 -> x.exp().log();
            case 1 -> v.exp().multiply(X.sin()).log().divide(Y);
            case 2 -> X.cos().divide(v.exp()).log().divide(Y);
            case 3 -> x.multiply(x).sqrt();
            case 4 -> literal(c).multiply(X).log().divide(Y.multiply(Y)).sqrt();
            case 5 -> x.multiply(x).divide(Y.multiply(Y)).sqrt();
            default -> throw new IllegalArgumentException("pattern");
        };
    }

    private static double[] stressPoint(int pattern, int i, double a, double b, double c, double[] qs) {
        double sign = i % 2 == 0 ? 1 : -1;
        return switch (pattern) {
            case 0 -> new double[]{(sign * (760 + 4*i) - b)/a, 1};
            case 1 -> new double[]{0.31 + 1.7 * i/127.0, (sign * (760 + 4*i) - b)/a};
            case 2 -> new double[]{-0.7 + 1.4 * i/127.0, (sign * (760 + 4*i) - b)/a};
            case 3 -> new double[]{sign * Math.pow(10, 160 + i), 1};
            case 4 -> new double[]{Math.exp(0.3 + 1.4*i/127.0)/c, sign*Math.pow(10, qs[i%4])};
            case 5 -> new double[]{0.3 + 1.4*i/127.0, sign*Math.pow(10, qs[i%4])};
            default -> throw new IllegalArgumentException("pattern");
        };
    }

    private static boolean agrees(double value, double target) {
        return Double.isFinite(value) && Double.isFinite(target)
                && Math.abs(value - target)/Math.max(1e-300, Math.abs(target)) <= 5e-13;
    }

    private static double expected(int pattern, double a, double b, double c, double[] row) {
        double u = row[0], v = row[1];
        return switch (pattern) {
            case 0 -> a*u+b;
            case 1 -> (a*v+b+Math.log(Math.sin(u)))/v;
            case 2 -> (Math.log(Math.cos(u))-(a*v+b))/v;
            case 3 -> Math.abs(a*u+b);
            case 4 -> Math.sqrt(Math.log(c*u))/Math.abs(v);
            case 5 -> Math.abs(a*u+b)/Math.abs(v);
            default -> throw new IllegalArgumentException("pattern");
        };
    }

    private static List<double[]> invalidPoints(int pattern, double c) {
        return switch (pattern) {
            case 1 -> List.of(new double[]{-0.7, 3}, new double[]{0, 3},
                    new double[]{0.7, +0.0}, new double[]{0.7, -0.0});
            case 2 -> List.of(new double[]{Math.PI, 3},
                    new double[]{0.7, +0.0}, new double[]{0.7, -0.0});
            case 4 -> List.of(new double[]{0.5/c, 3}, new double[]{0, 3},
                    new double[]{Math.E/c, +0.0}, new double[]{Math.E/c, -0.0});
            case 5 -> List.of(new double[]{0.7, +0.0}, new double[]{0.7, -0.0});
            default -> List.of();
        };
    }

    private static EquationModel model(ScientificFormula formula) {
        return new EquationModel("prespecified_component", formula.expression(), formula.operationCount()+1, 2, formula);
    }
}
