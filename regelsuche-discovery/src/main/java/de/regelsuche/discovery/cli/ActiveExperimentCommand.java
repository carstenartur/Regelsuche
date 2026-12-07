package de.regelsuche.discovery.cli;

import de.regelsuche.discovery.scientific.ActiveEquationExperiments;
import de.regelsuche.discovery.scientific.ActiveEquationExperiments.Offer;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/** Replays an affordable subset of an offline menu; each response is decoded only at purchase. */
public final class ActiveExperimentCommand {
    private ActiveExperimentCommand() {}

    public static int run(String[] args, PrintStream out) {
        if (args.length != 4) {
            out.println("domains experiment TRAIN.csv MENU.csv BUDGET SEED");
            out.println("Headerless CSV: training x0,...,xN,y; menu x0,...,xN,cost,absoluteError,reading.");
            return args.length == 1 && args[0].equals("--help") ? 0 : 1;
        }
        try {
            var points = new ArrayList<double[]>();
            var targets = new ArrayList<Double>();
            for (var row : rows(Path.of(args[0]))) {
                points.add(point(row, 1));
                targets.add(Double.parseDouble(row[row.length - 1]));
            }
            var offers = new ArrayList<Offer>();
            var readings = new IdentityHashMap<Offer, String>();
            for (var row : rows(Path.of(args[1]))) {
                double[] inputs = point(row, 3);
                var offer = new Offer(inputs, Integer.parseInt(row[inputs.length]),
                        Double.parseDouble(row[inputs.length + 1]));
                offers.add(offer);
                readings.put(offer, row[inputs.length + 2]);
            }
            var options = new ActiveEquationExperiments.Options(EquationSearchOptions.standard(), .05, 16, 2,
                    ActiveEquationExperiments.Policy.DISAGREEMENT_PER_COST, Long.parseLong(args[3]));
            var result = ActiveEquationExperiments.run(points.toArray(double[][]::new),
                    targets.stream().mapToDouble(Double::doubleValue).toArray(), offers, Long.parseLong(args[2]),
                    options, paid -> Double.parseDouble(readings.get(paid)));
            for (var round : result.rounds()) {
                out.printf("menuIndex=%d cost=%d observed=%s%n", round.menuIndex(), round.cost(), round.observed());
                round.forecast().ifPresent(f -> f.predictions().forEach(p ->
                        out.printf("  forecast=%s model=%s%n", p.value(), p.equation().model().expression())));
            }
            out.println("spent=" + result.spent());
            return 0;
        } catch (IOException | IllegalArgumentException ex) {
            out.println("Experiment: " + ex.getMessage());
            return 1;
        }
    }

    private static List<String[]> rows(Path file) throws IOException {
        return Files.readAllLines(file).stream().filter(line -> !line.isBlank()).map(line -> line.strip().split("\\s*,\\s*", -1)).toList();
    }

    private static double[] point(String[] row, int trailingFields) {
        if (row.length <= trailingFields) throw new IllegalArgumentException("missing coordinates or columns");
        var point = new double[row.length - trailingFields];
        for (int i = 0; i < point.length; i++) point[i] = Double.parseDouble(row[i]);
        return point;
    }
}
