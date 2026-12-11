package de.regelsuche.math.algorithms.scientific;

/** Compact portable polynomial-phase graphs; large coordinate origins remain centered. */
final class ModulationFormula {
    private ModulationFormula() {}

    static ScientificFormula materialize(PolynomialModulationFit.State state, double origin, double scale,
                                         double responseScale, ModulationWork work) {
        work.reserve(8_000);
        boolean shifted = Math.abs(origin) > 4 * scale;
        var coordinate = shifted ? ScientificFormula.input(0).subtract(ScientificFormula.literal(origin))
                : ScientificFormula.input(0);
        double translation = shifted ? 0 : -origin / scale;
        double[] slopes = state.fit().slopes();
        double[] trend = {state.fit().intercept(), slopes[0], slopes[1]};
        var graph = polynomial(convert(trend, translation, scale, responseScale), coordinate);
        for (int mode = 0; mode < state.phases().length; mode++) {
            int degree = state.envelopeDegree();
            double[] sine = new double[degree + 1], cosine = new double[degree + 1];
            int anchor = 0;
            double greatest = 0;
            for (int j = 0; j <= degree; j++) {
                int at = 2 + 2 * (mode * (degree + 1) + j);
                sine[j] = slopes[at]; cosine[j] = slopes[at + 1];
                double norm = Math.hypot(sine[j], cosine[j]);
                if (norm > greatest) { greatest = norm; anchor = j; }
            }
            // A common phase is proposed from the strongest envelope coefficient. The
            // common original-data fitter and holdouts check this rank-one compression;
            // independently varying quadratures need not admit such an exact compression.
            double shift = Math.atan2(-sine[anchor], cosine[anchor]);
            double[] envelope = new double[degree + 1];
            for (int j = 0; j <= degree; j++) envelope[j] = -Math.sin(shift) * sine[j] + Math.cos(shift) * cosine[j];
            double[] phase = new double[state.phases()[mode].length + 1];
            phase[0] = shift;
            System.arraycopy(state.phases()[mode], 0, phase, 1, phase.length - 1);
            var amplitude = polynomial(convert(envelope, translation, scale, responseScale), coordinate);
            var angle = polynomial(convert(phase, translation, scale, 1), coordinate);
            graph = graph.add(amplitude.multiply(angle.cos()));
        }
        return graph;
    }

    private static double[] convert(double[] coefficients, double translation, double scale, double responseScale) {
        double[] result = new double[coefficients.length];
        for (int degree = 0; degree < coefficients.length; degree++) {
            double choose = 1;
            for (int power = 0; power <= degree; power++) {
                result[power] += responseScale * coefficients[degree] * choose
                        * Math.pow(translation, degree - power) / Math.pow(scale, power);
                choose = choose * (degree - power) / (power + 1);
            }
        }
        return result;
    }

    private static ScientificFormula polynomial(double[] coefficients, ScientificFormula coordinate) {
        int last = coefficients.length - 1;
        while (last > 0 && coefficients[last] == 0) last--;
        var result = ScientificFormula.literal(coefficients[last]);
        for (int j = last - 1; j >= 0; j--) {
            result = result.multiply(coordinate);
            if (coefficients[j] != 0) result = result.add(ScientificFormula.literal(coefficients[j]));
        }
        return result;
    }
}
