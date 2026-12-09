package de.regelsuche.math.algorithms.scientific;

/** Fixed inverse links linearize an unknown affine combination. A branch is fixed for the whole fit. */
enum CoordinateResponse {
    LINEAR, RECIPROCAL, ROOT, INVERSE_ROOT, EXPONENTIAL, LOGARITHMIC, HYPERBOLIC_TANGENT, SINE, COSINE;
    record Target(double[] values, int sign) {}

    Target transform(double[] y, double[] factor) {
        if (factor == null) return null;
        double[] values = new double[y.length];
        int sign = 0;
        for (int i = 0; i < y.length; i++) {
            double v = y[i] / factor[i];
            if (!Double.isFinite(v)) return null;
            int branch = (int) Math.signum(v);
            if (requiresBranch() && branch != 0) {
                if (sign != 0 && sign != branch) return null;
                sign = branch;
            }
            values[i] = switch (this) {
                case LINEAR -> v;
                case RECIPROCAL -> 1 / v;
                case ROOT -> v * v;
                case INVERSE_ROOT -> (1 / v) * (1 / v);
                case EXPONENTIAL -> Math.log(Math.abs(v));
                case LOGARITHMIC -> Math.exp(v);
                // Only the principal inverse branch is proposed. Both holdouts check the forward law.
                case SINE -> Math.asin(v);
                case COSINE -> Math.acos(v);
                case HYPERBOLIC_TANGENT -> 0.5 * (Math.log1p(v) - Math.log1p(-v));
            };
            if (!Double.isFinite(values[i]) || (this == LOGARITHMIC && values[i] == 0)) return null;
        }
        return new Target(values, sign);
    }

    ScientificFormula restore(ScientificFormula coordinate, int sign) {
        ScientificFormula result = switch (this) {
            case LINEAR -> coordinate;
            case RECIPROCAL -> ScientificFormula.literal(1).divide(coordinate);
            case ROOT -> coordinate.sqrt();
            case INVERSE_ROOT -> ScientificFormula.literal(1).divide(coordinate.sqrt());
            case EXPONENTIAL -> coordinate.exp();
            case LOGARITHMIC -> coordinate.log();
            case SINE -> coordinate.sin();
            case COSINE -> coordinate.cos();
            case HYPERBOLIC_TANGENT -> coordinate.tanh();
        };
        return requiresBranch() && sign < 0 ? ScientificFormula.literal(-1).multiply(result) : result;
    }

    private boolean requiresBranch() { return this == ROOT || this == INVERSE_ROOT || this == EXPONENTIAL; }
}
