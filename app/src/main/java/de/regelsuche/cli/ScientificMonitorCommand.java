package de.regelsuche.cli;

import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.discovery.scientific.EquationProviderPlan;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.discovery.scientific.ScientificSearchReport;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.sdk.discovery.PreparedEquation;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.awt.GraphicsEnvironment;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;

/** Fits a model once on a separate file, then compares its predictions with a live numeric CSV stream. */
final class ScientificMonitorCommand {
    static final String USAGE = "domains monitor TRAIN.csv [--series] [--window N] [--png FILE] [--provider NAME[,NAME...]|--provider-config CANONICAL] < STREAM.csv";
    private ScientificMonitorCommand() {}

    static int run(String[] args, InputStream input, PrintStream out) {
        if (args.length == 0 || args[0].equals("--help")) {
            out.println(USAGE);
            out.println("UTF-8, ohne Kopfzeile: x0,...,xN,y. --series setzt eine ganzzahlige Serien-ID vor die Trainingszeilen.");
            return args.length == 0 ? 1 : 0;
        }
        try {
            Path train = Path.of(args[0]);
            Path png = null;
            int capacity = 512;
            boolean grouped = false;
            EquationProviderPlan providers = null;
            for (int i = 1; i < args.length; i++) {
                switch (args[i]) {
                    case "--series" -> grouped = true;
                    case "--window" -> capacity = Integer.parseInt(value(args, ++i));
                    case "--png" -> png = Path.of(value(args, ++i));
                    case "--provider", "--provider-config" -> {
                        if (providers != null) throw new IllegalArgumentException("Doppelte Anbieteroption");
                        boolean canonical = args[i].equals("--provider-config");
                        String selected = value(args, ++i);
                        providers = canonical ? EquationProviderPlan.parse(selected)
                                : EquationProviderPlan.named(selected);
                    }
                    default -> throw new IllegalArgumentException("Unbekannte Option " + args[i]);
                }
            }
            var trace = new PredictionTrace(capacity);
            if (png == null && GraphicsEnvironment.isHeadless()) {
                throw new IllegalArgumentException("Ohne Bildschirm bitte --png FILE angeben.");
            }
            if (png != null && Files.exists(png) && Files.isSameFile(train, png)) {
                throw new IllegalArgumentException("Die PNG-Datei muss sich von den Trainingsdaten unterscheiden.");
            }
            if (providers == null) providers = EquationProviderConfiguration.none();
            var fitted = fit(train, grouped, providers);
            if (providers.enabled()) {
                if (providers instanceof EquationProviderConfiguration) ScientificSearchReport.print(fitted.diagnostics(), out);
                else ScientificSearchReport.printIndexed(fitted.diagnostics(), out, "");
            }
            out.println("Modell: " + fitted.formula());
            var plan = fitted.plan();
            out.println("Auswertung: " + plan.representation() + (plan.selectedOperations().isPresent()
                    ? " (" + plan.sourceOperations().orElseThrow() + " → " + plan.selectedOperations().orElseThrow()
                        + " Rechenoperationen je Messpunkt)" : ""));
            var evaluator = plan.newEvaluator();
            var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            if (png == null) {
                return PredictionPlot.show(fitted.formula(), trace,
                        () -> consume(reader, fitted.features(), evaluator, trace), out);
            }
            consume(reader, fitted.features(), evaluator, trace);
            if (trace.count() == 0) throw new IllegalArgumentException("Der Messstrom enthält keine Daten.");
            PredictionPlot.write(png, fitted.formula(), trace);
            out.println(trace.count() + " Messpunkte verarbeitet, " + trace.snapshot().size() + " im Diagramm.");
            return 0;
        } catch (IOException | IllegalArgumentException ex) {
            out.println("Messdatenmonitor: " + ex.getMessage());
            return 1;
        }
    }

    private record Fitted(String formula, int features, PreparedEquation plan, EquationSearchEvidence diagnostics) {}

    private static Fitted fit(Path train, boolean grouped, EquationProviderPlan providers) throws IOException {
        var rows = new ArrayList<Row>();
        try (var reader = Files.newBufferedReader(train, StandardCharsets.UTF_8)) {
            read(reader, grouped, -1, rows::add);
        }
        double[][] x = rows.stream().map(Row::inputs).toArray(double[][]::new);
        double[] y = rows.stream().mapToDouble(Row::observed).toArray();
        var configuration = new EquationSearchConfiguration(EquationSearchOptions.broadSearch(), providers);
        var run = grouped ? RegelsucheDiscovery.discoverConfiguredEquations(x, y,
                rows.stream().mapToLong(Row::series).toArray(), configuration)
                : RegelsucheDiscovery.discoverConfiguredEquations(x, y, configuration);
        var search = run.result();
        var model = search.best().orElseThrow(() -> new IllegalArgumentException("Keine validierte Formel.")).model();
        return new Fitted(model.expression(), search.featureCount(), RegelsucheDiscovery.prepareEquation(model), run.evidence());
    }

    private static String value(String[] args, int index) {
        if (index >= args.length || args[index].startsWith("--")) {
            throw new IllegalArgumentException("Fehlender Wert für " + args[index - 1]);
        }
        return args[index];
    }

    static void consume(BufferedReader reader, int features, ToDoubleFunction<double[]> evaluator,
                        PredictionTrace trace) throws IOException {
        read(reader, false, features, row -> trace.add(row.observed(), evaluator.applyAsDouble(row.inputs())));
    }

    private record Row(long series, double[] inputs, double observed) {}

    private static void read(BufferedReader reader, boolean grouped, int expected, Consumer<Row> receiver) throws IOException {
        int start = grouped ? 1 : 0;
        long number = 0;
        for (String line; !Thread.currentThread().isInterrupted() && (line = reader.readLine()) != null;) {
            number++;
            if (line.isBlank()) continue;
            String[] fields = line.split(",", -1);
            int width = fields.length - start - 1;
            if (expected < 0) expected = width;
            if (width < 1 || width != expected) {
                throw new IllegalArgumentException("Zeile " + number + ": unerwartete Spaltenzahl.");
            }
            try {
                long id = grouped ? Long.parseLong(fields[0].trim()) : 0;
                double[] inputs = new double[width];
                for (int i = 0; i < width; i++) inputs[i] = finite(fields[start + i]);
                receiver.accept(new Row(id, inputs, finite(fields[fields.length - 1])));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Zeile " + number + ": endliche Zahlen erwartet.", ex);
            }
        }
    }

    private static double finite(String text) {
        double value = Double.parseDouble(text.trim());
        if (!Double.isFinite(value)) throw new NumberFormatException("non-finite");
        return value;
    }
}
