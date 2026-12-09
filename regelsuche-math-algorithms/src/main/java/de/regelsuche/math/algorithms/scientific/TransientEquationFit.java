package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Robust regression with optional localized terms on one ordered measurement axis.
 * These are hypotheses about the shape of the observations. A smooth sensor fault
 * can be indistinguishable from a genuine event.
 */
public final class TransientEquationFit {
    private static final int MAX_EVENTS = 2;

    private TransientEquationFit() {}

    public enum Shape { GAUSSIAN, LORENTZIAN }

    /**
     * Center and width in input units, and the number of supporting observations.
     * Width denotes Gaussian standard deviation or Lorentzian half width at half maximum.
     * The signed amplitude is fitted jointly with the other coefficients in the model.
     */
    public record Event(double center, double width, Shape shape, int support) {
        public Event {
            if (!Double.isFinite(center) || !(width > 0) || !Double.isFinite(width) || shape == null || support < 1) {
                throw new IllegalArgumentException("Invalid event geometry");
            }
        }

        private double halfWidth() {
            return shape == Shape.GAUSSIAN ? Math.sqrt(2 * Math.log(2)) * width : width;
        }

        // Match using each peak's half-height interval. Different sensors may reverse polarity.
        private boolean coincides(Event other, double referenceLag) {
            double narrow = Math.min(halfWidth(), other.halfWidth());
            double broad = Math.max(halfWidth(), other.halfWidth());
            return Math.abs((other.center - center) - referenceLag) <= narrow && broad <= 2 * narrow;
        }

        /** Unit-height basis, suitable for reuse in another fit on the same measurement axis. */
        public ScientificFormula basis(int timeColumn) {
            var z = ScientificFormula.normalizedInput(timeColumn, center, width);
            var square = z.multiply(z);
            return switch (shape) {
                case GAUSSIAN -> literal(-.5).multiply(square).exp();
                case LORENTZIAN -> literal(1).divide(literal(1).add(square));
            };
        }
    }

    /** Events are ordered by center. The fit reports weights in the original measurement order. */
    public record Result(RobustEquationFit.Result fit, List<Event> events) {
        public Result {
            java.util.Objects.requireNonNull(fit);
            events = List.copyOf(events);
        }
    }

    /**
     * Starts with the ordinary robust fit of the specified basis and an intercept. Tries up
     * to two separated excursions, then refits all coefficients using the original rows.
     * Pass a nonnegative time column. Duplicate times, short series or insufficient support
     * retain the baseline fit with an empty event list. An unavailable baseline returns empty.
     */
    public static Optional<Result> fit(double[][] x, double[] y, int timeColumn, List<ScientificFormula> terms) {
        if (timeColumn < 0) throw new IllegalArgumentException("A time column is required");
        return RobustEquationFit.fit(x, y, timeColumn, terms)
                .map(baseline -> extend(x, y, timeColumn, terms, baseline));
    }

    /**
     * Requires independent support from another fitted trace on the same clock, in the same time units.
     * Each center must fall inside the other's half-height interval and their widths may differ by at
     * most a factor of two. Refits the primary measurements with only the matching event terms. A missed
     * event in the reference can suppress a true signal. A shared disturbance can pass this check.
     */
    public static Optional<Result> fitConfirmed(double[][] x, double[] y, int timeColumn,
                                                 List<ScientificFormula> terms, Result reference) {
        return confirmed(x, y, timeColumn, terms, reference, 0);
    }

    /**
     * Compares centers after subtracting the calibrated delay from the reference times.
     * Calibrate on a separate interval. The measurement rows and primary fit are never shifted.
     */
    public static Optional<Result> fitConfirmed(double[][] x, double[] y, int timeColumn,
                                                 List<ScientificFormula> terms, Result reference,
                                                 SensorLag.Estimate alignment) {
        return confirmed(x, y, timeColumn, terms, reference, alignment.lag());
    }

    private static Optional<Result> confirmed(double[][] x, double[] y, int timeColumn,
                                              List<ScientificFormula> terms, Result reference, double referenceLag) {
        java.util.Objects.requireNonNull(reference);
        return fit(x, y, timeColumn, terms).flatMap(primary -> {
            var matched = primary.events().stream()
                    .filter(event -> reference.events().stream().anyMatch(other -> event.coincides(other, referenceLag))).toList();
            if (matched.size() == primary.events().size()) return Optional.of(primary);
            var basis = new ArrayList<>(terms);
            for (var event : matched) basis.add(event.basis(timeColumn));
            return RobustEquationFit.fit(x, y, timeColumn, basis).map(refit -> describe(refit, matched));
        });
    }

    static Result extend(double[][] x, double[] y, int timeColumn, List<ScientificFormula> terms,
                         RobustEquationFit.Result baseline) {
        var current = baseline;
        var basis = new ArrayList<>(terms);
        var events = new ArrayList<Event>();
        while (events.size() < MAX_EVENTS && basis.size() < 32 && current.sigma() > 0) {
            var series = TransientSearch.ordered(x, y, timeColumn, current);
            if (series == null) break;
            var proposal = series.find(events);
            if (proposal == null) break;
            basis.add(proposal.basis(timeColumn));
            var refined = RobustEquationFit.fit(x, y, timeColumn, basis);
            if (refined.isEmpty() || !series.improves(x, y, refined.get().model(), proposal)) break;
            current = refined.get();
            events.add(proposal);
        }
        events.sort(Comparator.comparingDouble(Event::center));
        return describe(current, events);
    }

    private static Result describe(RobustEquationFit.Result current, List<Event> events) {
        if (events.isEmpty()) return new Result(current, List.of());
        var model = current.model();
        // Amplitudes are already counted in the linear fit. Each location and width was learned too.
        var labeled = new EquationModel("robust_transient", model.expression(), model.complexity(),
                model.fittedParameterCount() + 2 * events.size(), model.evaluator());
        return new Result(new RobustEquationFit.Result(labeled, current.sigma(), current.source(),
                current.iterations(), current.weights()), events);
    }
}
