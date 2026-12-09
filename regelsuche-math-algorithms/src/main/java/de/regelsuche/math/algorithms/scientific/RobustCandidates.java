package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Additional fits on the training fold. Ordinary candidates remain available for validation. */
final class RobustCandidates {
    private static final int MAX_AXES = 8;

    private RobustCandidates() {}

    static List<EquationModel> fit(double[][] x, double[] y, List<EquationModel> seeds) {
        return fit(x, y, seeds, false);
    }

    static List<EquationModel> fit(double[][] x, double[] y, List<EquationModel> seeds, boolean transients) {
        if (y.length < 8) return List.of();
        var result = new ArrayList<EquationModel>();
        var linear = new ArrayList<ScientificFormula>();
        for (int j = 0; j < x[0].length && linear.size() < MAX_AXES; j++) {
            int column = j;
            var range = Arrays.stream(x).mapToDouble(row -> row[column]).summaryStatistics();
            double center = .5 * range.getMin() + .5 * range.getMax();
            double scale = Math.max(range.getMax() - center, center - range.getMin());
            if (!(scale > 0) || !Double.isFinite(scale)) continue;
            var z = ScientificFormula.normalizedInput(column, center, scale);
            var powers = List.of(z, z.multiply(z), z.multiply(z).multiply(z));
            addPolynomials(x, y, powers, transients, result);
            for (var other : linear) {
                refit(x, y, List.of(other, z, other.multiply(z)), "robust_interaction", 0,
                        Optional.empty()).ifPresent(result::add);
            }
            linear.add(z);
            for (var seed : seeds) {
                if (!seed.tones().isEmpty() && seed.signalComponent().orElse(null) instanceof SignalComponent.Periodic wave
                        && wave.coordinate() == column) {
                    var terms = new ArrayList<>(powers.subList(0, 2));
                    for (var tone : seed.tones()) {
                        var phase = ScientificFormula.input(column).subtract(ScientificFormula.literal(tone.reference()))
                                .multiply(ScientificFormula.literal(tone.angularFrequency()));
                        terms.add(phase.sin());
                        terms.add(phase.cos());
                    }
                    refit(x, y, terms, "robust_" + seed.family(), seed.complexity(),
                            seed.signalComponent()).ifPresent(result::add);
                }
            }
        }
        if (linear.size() > 1) {
            refit(x, y, linear, "robust_linear", 0, Optional.empty()).ifPresent(result::add);
        }
        return List.copyOf(result);
    }

    private static void addPolynomials(double[][] x, double[] y, List<ScientificFormula> powers,
            boolean transients, List<EquationModel> result) {
        int axis = x[0].length == 1 ? 0 : -1;
        for (int degree = 1; degree <= powers.size(); degree++) {
            var terms = powers.subList(0, degree);
            var baseline = RobustEquationFit.fit(x, y, axis, terms);
            if (baseline.isEmpty()) continue;
            var model = baseline.get().model();
            // Charge the same Horner complexity as UnivariateEquationSearch.
            result.add(new EquationModel("robust_polynomial_" + degree, model.expression(), 3 * degree + 1,
                    model.fittedParameterCount(), model.evaluator()));
            if (transients && axis >= 0) {
                var extended = TransientEquationFit.extend(x, y, axis, terms, baseline.get());
                if (!extended.events().isEmpty()) result.add(extended.fit().model());
            }
        }
    }

    private static Optional<EquationModel> refit(double[][] x, double[] y, List<ScientificFormula> terms,
            String family, int complexity, Optional<SignalComponent> signal) {
        int frequencies = signal.orElse(null) instanceof SignalComponent.Periodic wave ? wave.angularFrequencies().size() : 0;
        return RobustEquationFit.fit(x, y, x[0].length == 1 ? 0 : -1, terms).map(fit -> {
            var model = fit.model();
            // The frequencies were estimated on this same fold, though fixed during the refit.
            return new EquationModel(family, model.expression(), complexity > 0 ? complexity : model.complexity(),
                    model.fittedParameterCount() + frequencies, model.evaluator(), signal);
        });
    }
}
