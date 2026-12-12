package de.regelsuche.sdk.discovery.cli;

import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.discovery.scientific.EquationProviderPlan;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.discovery.scientific.ScientificSearchReport;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchDeadline;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.RepeatedEquationValidation;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

/** Fits one anonymous big-endian matrix from standard input with the public scientific SDK. */
public final class EquationFitCli {
    private EquationFitCli() { }

    /** Cumulative generator ablations, independent of how the validated ranking is read. */
    enum Profile {
        JOINT(EquationSearchOptions.broadSearch().withJointCoordinatePairs()),
        RECOMBINED(JOINT.options.withRecombinedResponses()),
        EXPANDED(RECOMBINED.options.withExpandedCoordinateLaws()),
        PROJECTED(EXPANDED.options.withProjectedCoordinateLaws()),
        DECIMAL(PROJECTED.options.withShortDecimalCoefficients()),
        NESTED(DECIMAL.options.withNestedCoordinateLaws()),
        INNER(NESTED.options.withInnerCoordinateCoefficients()),
        SHARED(INNER.options.withSharedSubexpressions()),
        ROBUST(SHARED.options.withRobustFitting()),
        TRANSLATED(SHARED.options.withTranslatedResponses()),
        RECOVERED(TRANSLATED.options.withSymbolicCoefficientRecovery());

        final EquationSearchOptions options;

        Profile(EquationSearchOptions options) {
            this.options = options;
        }
    }

    enum Selection {
        PARSIMONIOUS, BEST, RELATIVE, EXTRAPOLATION, GUARDED, BOUNDED, CV, CV_SYMBOLIC, CV_STABLE, CV_REGULARIZED;

        boolean crossValidated() {
            return this == CV || this == CV_SYMBOLIC || this == CV_STABLE || this == CV_REGULARIZED;
        }

        Optional<RankedEquation> choose(EquationSearchResult result, double[][] x, double[] y) {
            return switch (this) {
                case PARSIMONIOUS -> result.parsimonious().or(result::best);
                case BEST -> result.best();
                case RELATIVE -> result.relativeErrorSelection();
                case EXTRAPOLATION -> result.selectForExtrapolation(x, y);
                case GUARDED -> guarded(result, x);
                case BOUNDED -> RepeatedEquationValidation.bounded(result, x, y);
                case CV, CV_SYMBOLIC, CV_STABLE, CV_REGULARIZED ->
                        throw new IllegalStateException("Cross-validation requires fresh fold fits");
            };
        }

        // A stress assumption, not a physical domain. Reject indeterminate bounds as well
        // as poles. Never silently restore the rejected winner if no alternative passes.
        private static Optional<RankedEquation> guarded(EquationSearchResult result, double[][] x) {
            double[] lower = x[0].clone();
            double[] upper = x[0].clone();
            for (double[] row : x) {
                for (int j = 0; j < row.length; j++) {
                    lower[j] = Math.min(lower[j], row[j]);
                    upper[j] = Math.max(upper[j], row[j]);
                }
            }
            for (int j = 0; j < lower.length; j++) {
                double margin = upper[j] * 0.5 - lower[j] * 0.5;
                lower[j] = Math.max(-Double.MAX_VALUE, lower[j] - margin);
                upper[j] = Math.min(Double.MAX_VALUE, upper[j] + margin);
            }
            return result.selectForBox(lower, upper, -Double.MAX_VALUE, Double.MAX_VALUE);
        }
    }

    record Settings(Profile profile, Selection selection, EquationProviderPlan providers,
                    boolean exportCandidates, boolean providerRequested, boolean exportNative, Long searchMillis) {
        Settings {
            if (searchMillis != null && (searchMillis < 0 || searchMillis > 3_600_000)) {
                throw new IllegalArgumentException("--search-millis expects 0 to 3600000");
            }
        }
        Settings(Profile profile, Selection selection, EquationProviderPlan providers,
                 boolean exportCandidates, boolean providerRequested, boolean exportNative) {
            this(profile, selection, providers, exportCandidates, providerRequested, exportNative, null);
        }
        Settings(Profile profile, Selection selection) {
            this(profile, selection, EquationProviderConfiguration.none(), false, false, false);
        }
        Settings(Profile profile, Selection selection, EquationProviderPlan providers) {
            this(profile, selection, providers, false, true, false);
        }
        Settings(Profile profile, Selection selection, EquationProviderPlan providers, boolean exportCandidates) {
            this(profile, selection, providers, exportCandidates, true, false);
        }
        EquationSearchConfiguration configuration() {
            return new EquationSearchConfiguration(profile.options, providers);
        }
        static Settings parse(String... args) {
            Profile profile = null;
            Selection selection = null;
            EquationProviderPlan providers = null;
            Boolean exportCandidates = null;
            Boolean exportNative = null;
            Long searchMillis = null;
            for (int i = 0; i < args.length; i += 2) {
                if (i + 1 == args.length) throw new IllegalArgumentException("Missing value for " + args[i]);
                if (args[i].equals("--profile") && profile == null) {
                    profile = named(Profile.values(), args[i + 1]);
                } else if (args[i].equals("--selection") && selection == null) {
                    selection = named(Selection.values(), args[i + 1]);
                } else if (args[i].equals("--provider") && providers == null) {
                    providers = EquationProviderPlan.named(args[i + 1]);
                } else if (args[i].equals("--provider-config") && providers == null) {
                    providers = EquationProviderPlan.parse(args[i + 1]);
                } else if (args[i].equals("--export-candidates") && exportCandidates == null) {
                    if (!args[i + 1].equals("true") && !args[i + 1].equals("false")) {
                        throw new IllegalArgumentException("--export-candidates expects true or false");
                    }
                    exportCandidates = Boolean.valueOf(args[i + 1]);
                } else if (args[i].equals("--export-native") && exportNative == null) {
                    exportNative = booleanOption(args[i], args[i + 1]);
                } else if (args[i].equals("--search-millis") && searchMillis == null) {
                    searchMillis = Long.valueOf(args[i + 1]);
                } else {
                    throw new IllegalArgumentException("Unknown or duplicate argument " + args[i]);
                }
            }
            return new Settings(profile == null ? Profile.JOINT : profile,
                    selection == null ? Selection.PARSIMONIOUS : selection,
                    providers == null ? EquationProviderConfiguration.none() : providers,
                    Boolean.TRUE.equals(exportCandidates), providers != null, Boolean.TRUE.equals(exportNative), searchMillis);
        }

        private static boolean booleanOption(String option, String value) {
            if (!value.equals("true") && !value.equals("false")) {
                throw new IllegalArgumentException(option + " expects true or false");
            }
            return Boolean.parseBoolean(value);
        }

        private static <T extends Enum<T>> T named(T[] values, String name) {
            for (T value : values) {
                if (value.name().toLowerCase(Locale.ROOT).equals(name)) return value;
            }
            throw new IllegalArgumentException("Unknown " + values[0].getDeclaringClass().getSimpleName() + ": " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        var settings = Settings.parse(args);
        var deadline = deadline(settings);
        try (var input = new DataInputStream(new BufferedInputStream(System.in))) {
            int rows = input.readInt();
            int columns = input.readInt();
            if (rows < 8 || columns < 1) {
                throw new IllegalArgumentException("Expected at least eight rows and one input column");
            }
            if (settings.selection().crossValidated() && rows < 12) {
                throw new IllegalArgumentException("Cross-validation requires at least twelve training rows");
            }
            double[][] x = new double[rows][];
            double[] y = new double[rows];
            for (int i = 0; i < rows; i++) {
                x[i] = new double[columns];
                for (int j = 0; j < columns; j++) x[i][j] = input.readDouble();
                y[i] = input.readDouble();
            }
            if (input.read() != -1) throw new IllegalArgumentException("Unexpected trailing matrix data");
            fit(settings, x, y, args.length > 0, System.out, deadline);
        }
    }

    static void fit(Settings settings, double[][] x, double[] y, boolean diagnostics, PrintStream out) {
        fit(settings, x, y, diagnostics, out, deadline(settings));
    }

    private static EquationSearchDeadline deadline(Settings settings) {
        return settings.searchMillis() == null ? EquationSearchDeadline.unlimited()
                : EquationSearchDeadline.afterMillis(settings.searchMillis());
    }

    private static void fit(Settings settings, double[][] x, double[] y, boolean diagnostics, PrintStream out,
                            EquationSearchDeadline deadline) {
        var selected = settings.selection().crossValidated()
                ? fitCrossValidated(settings, x, y, diagnostics, out, deadline)
                : fitConfigured(settings, x, y, diagnostics, out, deadline);
        if (settings.searchMillis() != null) {
            out.println("SEARCH_MILLIS\t" + settings.searchMillis());
            out.println("SEARCH_TERMINATION\t" + deadline.termination());
        }
        if (diagnostics) {
            out.println("PROFILE\t" + settings.profile().name().toLowerCase(Locale.ROOT));
            out.println("SELECTION\t" + settings.selection().name().toLowerCase(Locale.ROOT));
            out.println("CANDIDATES\t" + selected.symbolicCount());
            out.println("FAMILY\t" + selected.model().family());
            out.println("RANK\t" + selected.symbolicRank());
        }
        out.println("FORMULA\t" + selected.model().expression());
        if (settings.exportNative()) EquationNativeExport.print(selected.model(), x[0].length, out);
    }

    // Keep the native selected model and legacy symbolic metadata separate from pool indices.
    private record FitSelection(EquationModel model, int symbolicRank, int symbolicCount) { }

    private static FitSelection fitCrossValidated(Settings settings, double[][] x, double[] y,
                                                  boolean diagnostics, PrintStream out, EquationSearchDeadline deadline) {
        var options = settings.profile().options;
        RepeatedEquationValidation.Result validation;
        if (settings.exportCandidates() || settings.providerRequested() || deadline.limited()) {
            var mode = switch (settings.selection()) {
                case CV_REGULARIZED -> RepeatedEquationValidation.Mode.REGULARIZED;
                case CV_STABLE -> RepeatedEquationValidation.Mode.STABLE;
                case CV -> RepeatedEquationValidation.Mode.LINEAR;
                default -> RepeatedEquationValidation.Mode.SYMBOLIC;
            };
            var run = RegelsucheDiscovery.validateConfiguredEquations(x, y, settings.configuration(), mode, deadline);
            validation = run.validation().result();
            if (diagnostics && settings.providerRequested()) printValidationSearches(settings, run.searches(), out);
            if (settings.exportCandidates()) printPool(run.validation(), out);
        } else {
            validation = switch (settings.selection()) {
                case CV_REGULARIZED -> RepeatedEquationValidation.fitRegularized(x, y, options);
                case CV_STABLE -> RepeatedEquationValidation.fitStable(x, y, options);
                default -> RepeatedEquationValidation.fit(x, y, options, settings.selection() == Selection.CV);
            };
        }
        var selected = new FitSelection(validation.model(), validation.rank(), validation.candidates());
        if (diagnostics) printValidation(settings.selection(), validation, out);
        return selected;
    }

    private static void printValidationSearches(Settings settings, List<EquationSearchEvidence> searches,
                                                PrintStream out) {
        out.println("PROVIDER_CONFIGURATION\t" + settings.providers().canonical());
        out.println("PROVIDER_NAMES\t" + settings.providers().name());
        out.println("CV_SEARCHES\t" + searches.size());
        for (int i = 0; i < searches.size(); i++) {
            ScientificSearchReport.printIndexed(searches.get(i), out, "CV_SEARCH_" + (i + 1) + "_");
        }
    }

    private static void printValidation(Selection selection, RepeatedEquationValidation.Result validation,
                                         PrintStream out) {
        out.println("CV_WINNER\t" + validation.winner());
        out.println("CV_PREDICTIONS\t" + validation.predictions());
        if (selection == Selection.CV_STABLE || selection == Selection.CV_REGULARIZED) {
            out.println("CV_REJECTED\t" + String.join(",", new TreeSet<>(validation.rejected())));
        }
        if (selection == Selection.CV_REGULARIZED) {
            new TreeMap<>(validation.alternatives()).forEach((rule, candidate) ->
                    out.println("CV_MODEL_" + rule + "\t" + candidate.expression()));
        }
        new TreeMap<>(validation.mse()).forEach((rule, score) -> out.println("CV_MSE_" + rule + "\t" + score));
    }

    private static FitSelection fitConfigured(Settings settings, double[][] x, double[] y,
                                               boolean diagnostics, PrintStream out, EquationSearchDeadline deadline) {
        var run = RegelsucheDiscovery.discoverConfiguredEquations(x, y, settings.configuration(), deadline);
        var result = run.result();
        if (diagnostics && settings.providerRequested()) {
            out.println("PROVIDER_NAMES\t" + settings.providers().name());
            if (run.evidence().configuration().isEmpty()) out.println("PROVIDER_CONFIGURATION\t" + settings.providers().canonical());
            if (settings.providers() instanceof EquationProviderConfiguration) ScientificSearchReport.print(run.evidence(), out);
            else ScientificSearchReport.printIndexed(run.evidence(), out, "");
        }
        var candidate = settings.selection().choose(result, x, y)
                .orElseThrow(() -> new IllegalStateException("No validated equation for " + settings.selection()));
        var selected = new FitSelection(candidate.model(), result.ranked().indexOf(candidate) + 1, result.ranked().size());
        if (settings.exportCandidates()) {
            out.println("EXPORT_CANDIDATES\ttrue");
            for (int i = 0; i < selected.symbolicCount(); i++) {
                out.println("CANDIDATE_" + (i + 1) + "\t" + result.ranked().get(i).model().expression());
            }
        }
        return selected;
    }

    private static void printPool(RepeatedEquationValidation.DetailedResult validation, PrintStream out) {
        out.println("EXPORT_CANDIDATES\ttrue");
        out.println("POOL_SIZE\t" + validation.candidates().size());
        out.println("POOL_SELECTED_INDEX\t" + validation.selectedIndex());
        out.println("POOL_SYMBOLIC_COUNT\t" + validation.finalSearch().ranked().size());
        for (int i = 0; i < validation.candidates().size(); i++) {
            var candidate = validation.candidates().get(i);
            out.println("CANDIDATE_" + (i + 1) + "\t" + candidate.model().expression());
            out.println("POOL_SOURCE_" + (i + 1) + "\t" + candidate.source().label());
            out.println("POOL_SYMBOLIC_RANK_" + (i + 1) + "\t" + candidate.symbolicRank());
        }
    }
}
