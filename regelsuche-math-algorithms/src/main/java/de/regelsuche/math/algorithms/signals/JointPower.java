package de.regelsuche.math.algorithms.signals;

/** Blind two-component power separation by whitening and joint diagonalization. */
public final class JointPower {
    private JointPower() {}

    /**
     * Returns two normalized component power series. Arguments are local second
     * moments E[x*x], E[y*y], E[x*y]. The first axis stays closest to x after
     * whitening. Perfectly collinear inputs have no identifiable second source.
     */
    public static double[][] separate(double[] xx, double[] yy, double[] xy) {
        int n = xx.length;
        if (n == 0 || yy.length != n || xy.length != n) {
            throw new IllegalArgumentException("Expected equally sized nonempty series");
        }
        double a = 0, b = 0, c = 0;
        for (int i = 0; i < n; i++) {
            if (!(xx[i] >= 0 && yy[i] >= 0 && Math.abs(xy[i]) <=
                    Math.sqrt(xx[i]) * Math.sqrt(yy[i]) * 1.000001)) {
                throw new IllegalArgumentException("Invalid second moments");
            }
            a += xx[i] / n;
            b += yy[i] / n;
            c += xy[i] / n;
        }
        double scale = Math.sqrt(a) * Math.sqrt(b);
        double rho = c / scale;
        double variance = 1 - rho * rho;
        if (!(variance > 1e-10 && Double.isFinite(scale))) {
            throw new IllegalArgumentException("Degenerate covariance");
        }
        double[] gap = new double[n], off = new double[n], mid = new double[n];
        double numerator = 0, denominator = 0;
        for (int i = 0; i < n; i++) {
            double x = xx[i] / a, y = yy[i] / b, z = xy[i] / scale;
            double d = (y - 2*rho*z + rho*rho*x) / variance;
            gap[i] = (x - d) / 2;
            mid[i] = (x + d) / 2;
            off[i] = (z - rho*x) / Math.sqrt(variance);
            numerator += 2*gap[i]*off[i];
            denominator += gap[i]*gap[i] - off[i]*off[i];
        }
        double angle = .5 * Math.atan2(numerator, denominator);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        double[][] power = new double[2][n];
        for (int i = 0; i < n; i++) {
            double delta = gap[i]*cos + off[i]*sin;
            power[0][i] = Math.max(0, mid[i] + delta);
            power[1][i] = Math.max(0, mid[i] - delta);
        }
        return power;
    }
}
