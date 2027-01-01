package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/**
 * Continuous harmonic reconstruction. Every nonlinear step re-solves
 * amplitudes, phases, an optional trend and the intercept on fitting rows.
 * The search has no persistent state or dependence on evaluation targets.
 */
public final class ContinuousWaveSearch {
    public record Proposal(ScientificFormula formula, String stage) {}

    private record Wave(int axis, int other, int envelope, double omega, double cross) {
        double phase(double[] row) {
            return omega * row[axis] + (other < 0 ? 0 : cross * row[other]);
        }
    }
    private record Peak(Wave wave, double power) {}
    private record Noise(double rho, double[] weights) {}
    private record Fit(Wave[] waves, int trend, double[] beta, double[] residual,
                       double error, double weighted, double[] step) {}

    public Proposal propose(double[][] x, double[] y, double[] prediction,
                            String incumbent, EquationSearchDeadline deadline) {
        EquationCandidateContext.checkObservations(x, y);
        int n = y.length, d = x[0].length;
        if (prediction.length != n) throw new IllegalArgumentException("Prediction length");
        if (n < 10 || n > 160 || d > 4 || deadline.stopRequested()) return null;
        double mean = 0, loss = 0;
        boolean integral = true;
        for (int i = 0; i < n; i++) {
            double e = y[i] - prediction[i];
            mean += y[i];
            loss += e * e;
            integral &= x[i][0] == Math.rint(x[i][0]);
        }
        mean /= n;
        double variance = 0;
        for (double t : y) variance += (t - mean) * (t - mean);
        if (integral || !(variance > 0 && Double.isFinite(loss + variance))) return null;
        boolean harmonic = incumbent.contains("sin(") || incumbent.contains("cos(");
        if (loss <= variance * 1e-26 || !harmonic && loss < variance * 1e-9) return null;
        int ops = 0;
        for (int i = 0; i < incumbent.length(); i++) {
            char c = incumbent.charAt(i);
            if ("+-*/".indexOf(c) >= 0 || c == '(' && i > 0 && Character.isLetter(incumbent.charAt(i-1))) ops++;
        }
        return new Search(x, y, variance, loss, ops, deadline).run();
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += a[i] * b[i];
        return sum;
    }

    /** Modified Gram-Schmidt. Keep orthonormal columns for projecting
     * variable-projection derivatives into the residual subspace. */
    private static double[] solve(double[][] columns, double[] target) {
        int p = columns.length;
        double[][] r = new double[p][p];
        double[] b = new double[p];
        for (int j = 0; j < p; j++) {
            double[] v = columns[j];
            double original = dot(v, v);
            for (int k = 0; k < j; k++) {
                double coefficient = dot(columns[k], v);
                r[k][j] = coefficient;
                for (int i = 0; i < v.length; i++) v[i] -= coefficient * columns[k][i];
            }
            double norm = Math.sqrt(dot(v, v));
            if (!(norm > 1e-8 * Math.sqrt(original) && Double.isFinite(norm))) return null;
            r[j][j] = norm;
            for (int i = 0; i < v.length; i++) v[i] /= norm;
            b[j] = dot(v, target);
        }
        for (int j = p-1; j >= 0; j--) {
            for (int k = j+1; k < p; k++) b[j] -= r[j][k] * b[k];
            b[j] /= r[j][j];
        }
        return b;
    }

    private static void whiten(double[] a, Noise noise) {
        if (noise == null) return;
        for (int i = a.length - 1; i > 0; i--)
            a[i] = noise.weights[i] * a[i] - noise.rho * noise.weights[i-1] * a[i-1];
        a[0] *= noise.weights[0] * Math.sqrt(1 - noise.rho * noise.rho);
    }

    private static final class Search {
        final double[][] x;
        final double[] y, lo, hi;
        final int n, d, ops;
        final double variance, baseline;
        final EquationSearchDeadline deadline;
        double best;
        Proposal result;

        Search(double[][] x, double[] y, double variance, double loss,
               int ops, EquationSearchDeadline deadline) {
            this.x = x; this.y = y; this.ops = ops;
            this.variance = variance; this.baseline = loss; this.deadline = deadline;
            n = y.length; d = x[0].length;
            lo = x[0].clone(); hi = lo.clone();
            for (var row : x) for (int j = 0; j < d; j++) {
                lo[j] = Math.min(lo[j], row[j]);
                hi[j] = Math.max(hi[j], row[j]);
            }
            best = Math.min(.035 * variance, loss * Math.exp(Math.min(ops, 12) * Math.log(n) / n));
        }

        // Trend codes 0..d-1 are linear and d..2d-1 are quadratic.
        double trendValue(int t, int i) {
            double a = x[i][t % d];
            return t < d ? a : a*a;
        }

        Fit fit(Wave[] waves, int trend, Noise noise) {
            int p = 1 + 2 * waves.length + (trend < 0 ? 0 : 1);
            double[][] cols = new double[p][n];
            int dim = 0;
            Arrays.fill(cols[0], 1);
            for (int k = 0; k < waves.length; k++) {
                Wave w = waves[k];
                dim += w.other < 0 ? 1 : 2;
                for (int i = 0; i < n; i++) {
                    double phase = w.phase(x[i]);
                    double a = w.envelope < 0 ? 1 : x[i][w.envelope];
                    cols[2*k+1][i] = a * Math.sin(phase);
                    cols[2*k+2][i] = a * Math.cos(phase);
                }
            }
            if (trend >= 0) for (int i = 0; i < n; i++) cols[p-1][i] = trendValue(trend, i);
            double[][] q = new double[p][];
            for (int j = 0; j < p; j++) {
                q[j] = cols[j].clone();
                whiten(q[j], noise);
            }
            double[] target = y.clone();
            whiten(target, noise);
            double[] beta = solve(q, target);
            if (beta == null) return null;
            double[] residual = y.clone();
            for (int j = 0; j < p; j++) for (int i = 0; i < n; i++) residual[i] -= beta[j] * cols[j][i];
            double error = dot(residual, residual);
            if (!Double.isFinite(error)) return null;
            double[][] jac = new double[dim][n];
            int index = 0;
            for (int k = 0; k < waves.length; k++) {
                Wave w = waves[k];
                for (int i = 0; i < n; i++) {
                    double derivative = beta[2*k+1]*cols[2*k+2][i] - beta[2*k+2]*cols[2*k+1][i];
                    jac[index][i] = derivative*x[i][w.axis];
                    if (w.other >= 0) jac[index+1][i] = derivative*x[i][w.other];
                }
                index += w.other < 0 ? 1 : 2;
            }
            for (double[] column : jac) {
                whiten(column, noise);
                for (double[] direction : q) {
                    double projection = dot(column, direction);
                    for (int i = 0; i < n; i++) column[i] -= projection * direction[i];
                }
            }
            double[] wr = residual.clone();
            whiten(wr, noise);
            return new Fit(waves, trend, beta, residual, error, dot(wr, wr), solve(jac, wr));
        }

        double move(double w, double delta, int axis) {
            double radius = 2 / (hi[axis] - lo[axis]);
            return w + Math.clamp(delta, -radius, radius);
        }

        Fit refine(Wave[] start, int trend, Noise noise) {
            Fit current = fit(start, trend, noise);
            for (int iter = 0; iter < 14 && current != null && current.step != null; iter++) {
                if (current.error < 1e-28 * variance || deadline.stopRequested()) break;
                Fit better = null;
                for (double fraction = 1; fraction >= .125; fraction *= .5) {
                    Wave[] next = new Wave[start.length];
                    int j = 0;
                    for (int k = 0; k < next.length; k++) {
                        Wave w = current.waves[k];
                        double a = move(w.omega, fraction*current.step[j++], w.axis);
                        double b = w.other < 0 ? 0 : move(w.cross, fraction*current.step[j++], w.other);
                        next[k] = new Wave(w.axis, w.other, w.envelope, a, b);
                    }
                    Fit trial = fit(next, trend, noise);
                    if (trial != null && trial.weighted < current.weighted) { better = trial; break; }
                }
                if (better == null) break;
                double change = current.weighted - better.weighted;
                current = better;
                if (change <= 1e-10 * current.weighted) break;
            }
            return current;
        }

        // Feasible GLS: update heteroscedastic scale and an AR(1) whitening
        // coefficient on each new set of residuals. Use acquisition order.
        Fit reweight(Fit f) {
            Fit initial = f;
            for (int round = 0; round < 3; round++) {
                if (f.error < 1e-23 * variance || deadline.stopRequested()) break;
                double[] prediction = new double[n];
                for (int i = 0; i < n; i++) prediction[i] = y[i] - f.residual[i];
                var profile = WaveSearch.profile(x, y, prediction);
                double rho = Math.abs(profile.lag()) > 2.5/Math.sqrt(n) ? Math.clamp(profile.lag(), -.85, .85) : 0;
                boolean relative = profile.amplitudeCorrelation() > Math.max(.38, 2.5/Math.sqrt(n));
                if (!relative && rho == 0) break;
                double scale = Math.sqrt(dot(prediction, prediction)/n);
                double[] weights = new double[n];
                for (int i = 0; i < n; i++)
                    weights[i] = relative ? scale/Math.max(.1*scale, Math.abs(prediction[i])) : 1;
                Fit next = refine(f.waves, f.trend, new Noise(rho, weights));
                if (next == null || next.error > 1.5*initial.error) break;
                f = next;
            }
            return f;
        }

        static double simplify(double value, double tolerance) {
            for (double unit = 1; unit <= 1e10; unit *= 10) {
                double simple = Math.rint(value * unit) / unit;
                if (Math.abs(simple - value) <= tolerance) return simple;
            }
            return value;
        }

        static ScientificFormula scaled(double c, ScientificFormula f) {
            return c == 1 ? f : literal(c).multiply(f);
        }

        static ScientificFormula append(ScientificFormula f, ScientificFormula term) {
            return f == null ? term : f.add(term);
        }

        // Test a compact decimal representation and the free fit separately.
        // Never silently change the coefficients of a scored expression.
        void export(Fit f, boolean compact) {
            double noise = Math.sqrt(f.error/(n-f.beta.length));
            double se = noise / Math.sqrt(n);
            double[] b = f.beta.clone();
            ScientificFormula formula = null;
            int extra = 0;
            for (int k = 0; k < f.waves.length; k++) {
                Wave w = f.waves[k];
                double a = b[2*k+1], c = b[2*k+2];
                double envelope = 1;
                if (w.envelope >= 0) {
                    double ss = 0;
                    for (var row : x) ss += row[w.envelope]*row[w.envelope];
                    envelope = Math.sqrt(ss/n);
                }
                double amp = Math.hypot(a,c)*envelope;
                if (!(amp > 3*se && Double.isFinite(amp))) return;
                double tol = compact ? Math.min(.13, 4*se/envelope) : 0;
                double eps = compact ? Math.max(tol, 2e-11*Math.max(1,amp/envelope)) : 0;
                a = simplify(a, eps); c = simplify(c, eps);
                if (a == 0 && c == 0) return;
                double phaseError = compact ? Math.max(2e-11, 3*se/amp) : 0;
                double u = simplify(w.omega, Math.min(.09, phaseError/(hi[w.axis]-lo[w.axis])));
                double v = w.other < 0 ? 0 : simplify(w.cross, Math.min(.09, phaseError/(hi[w.other]-lo[w.other])));
                // A fraction of a cycle far from the origin often acts as
                // a local polynomial and extrapolates poorly.
                double span = hi[w.axis]-lo[w.axis];
                double coverage = Math.abs(u)*span + (w.other < 0 ? 0 : Math.abs(v)*(hi[w.other]-lo[w.other]));
                if (coverage < 2.5 && f.error > 1e-14*variance) return;
                var phase = scaled(u, input(w.axis));
                if (v != 0) phase = phase.add(scaled(v, input(w.other)));
                ScientificFormula carrier = null;
                if (a != 0) carrier = scaled(a, phase.sin());
                if (c != 0) carrier = append(carrier, scaled(c, phase.cos()));
                if (w.envelope >= 0) carrier = input(w.envelope).multiply(carrier);
                formula = append(formula, carrier);
                for (double z : new double[]{a,c,u,v}) {
                    if (Math.rint(z*1000)/1000 != z) extra += 2;
                    else if (z != Math.rint(z)) extra++;
                }
            }
            if (f.trend >= 0) {
                double norm = 0;
                for (int i = 0; i < n; i++) norm += Math.pow(trendValue(f.trend,i), 2);
                double coef = simplify(b[b.length-1], compact ? Math.max(1e-11, Math.min(.12, 5*noise/Math.sqrt(norm))) : 0);
                if (coef == 0) return;
                var t = input(f.trend % d);
                formula = append(formula, scaled(coef, f.trend < d ? t : t.multiply(t)));
            }
            double offset = simplify(b[0], compact ? Math.max(1e-11, Math.min(.13, 4*se)) : 0);
            if (offset != 0) formula = formula.add(literal(offset));
            int size = formula.boundedOperationCount() + extra;
            if (ops <= 5 && size >= ops && f.error > .3*baseline) return;
            double error = 0;
            for (int i = 0; i < n; i++) {
                double e = y[i] - formula.applyAsDouble(x[i]);
                error += e*e;
            }
            if (!(error <= 1.45*f.error + 1e-22*variance)) return;
            double score = Math.max(error, 1e-24*variance)*Math.exp(size*Math.log(n)/n);
            if (score < best && FormulaDomain.finiteOn(formula, lo, hi)) {
                best = score;
                Wave w = f.waves[0];
                String type = f.waves.length > 1 ? "recursive" : w.other >= 0 ? "vector" :
                        w.envelope >= 0 ? "envelope" : f.trend >= 0 ? "trend" : "line";
                result = new Proposal(formula, type);
            }
        }

        void consider(Fit f) {
            if (f == null || f.error > 1.05 * best) return;
            Fit adjusted = reweight(f);
            export(adjusted, true);
            export(adjusted, false);
        }

        // A regular grid of trial frequencies, not of sample locations.
        // Generate the basis by rotations. Final scoring uses the AST.
        Peak scan(double[] target, int axis, int envelope) {
            double span = hi[axis]-lo[axis];
            if (!(span > 1e-7 && span <= 250)) return null;
            double step = Math.min(1, 2.8/span);
            double[] s = new double[n], c = new double[n], ds = new double[n], dc = new double[n];
            for (int i = 0; i < n; i++) {
                ds[i] = Math.sin(step*x[i][axis]); dc[i] = Math.cos(step*x[i][axis]);
                c[i] = envelope < 0 ? 1 : x[i][envelope];
            }
            double power = 0, omega = 0;
            int bins = Math.min(48, Math.max(18, n/2));
            for (int j = 1; j <= bins; j++) {
                for (int i = 0; i < n; i++) {
                    double a = s[i]*dc[i]+c[i]*ds[i];
                    c[i] = c[i]*dc[i]-s[i]*ds[i]; s[i] = a;
                }
                double value = WaveSearch.power(target,s,c);
                if (value > power) { power = value; omega = j*step; }
            }
            return power > 0 ? new Peak(new Wave(axis,-1,envelope,omega,0),power) : null;
        }

        Peak strongest(double[] target) {
            Peak winner = null;
            for (int j = 0; j < d; j++) {
                Peak p = scan(target,j,-1);
                if (p != null && (winner == null || p.power > winner.power)) winner = p;
            }
            return winner;
        }

        void decompose(Fit current) {
            if (current == null || deadline.stopRequested()) return;
            consider(current);
            if (current.waves.length >= 3 || current.error < variance*1e-18 ||
                    current.error > .78*variance || n < 12*(current.waves.length+1)) return;
            Peak p = strongest(current.residual);
            if (p == null || p.power < Math.max(.24,8.0/n)) return;
            Wave[] group = Arrays.copyOf(current.waves,current.waves.length+1);
            group[group.length-1] = p.wave;
            Fit next = refine(group,current.trend,null);
            if (next != null && next.error < .65*current.error) decompose(next);
        }

        // Seed an oblique wave even if its marginal axis spectra cancel.
        Peak plane(int a, int b) {
            double da = hi[a]-lo[a], db = hi[b]-lo[b];
            if (!(da > .1 && db > .1 && da <= 16 && db <= 16)) return null;
            double stepA = 3.6/da, stepB = 3.6/db;
            int bins = Math.min(16,n/4);
            double[][] sa = new double[bins+1][n], ca = new double[bins+1][n];
            double[][] sb = new double[bins+1][n], cb = new double[bins+1][n];
            for (int j = 1; j <= bins; j++) for (int i = 0; i < n; i++) {
                sa[j][i] = Math.sin(j*stepA*x[i][a]); ca[j][i] = Math.cos(j*stepA*x[i][a]);
                sb[j][i] = Math.sin(j*stepB*x[i][b]); cb[j][i] = Math.cos(j*stepB*x[i][b]);
            }
            double[] s = new double[n], c = new double[n];
            double bestPower = 0;
            Wave seed = null;
            for (int j = 1; j <= bins; j++) for (int k = 1; k <= bins; k++) {
                for (int sign = -1; sign <= 1; sign += 2) {
                    for (int i = 0; i < n; i++) {
                        s[i] = sa[j][i]*cb[k][i]+sign*ca[j][i]*sb[k][i];
                        c[i] = ca[j][i]*cb[k][i]-sign*sa[j][i]*sb[k][i];
                    }
                    double power = WaveSearch.power(y,s,c);
                    if (power > bestPower) {
                        bestPower = power;
                        seed = new Wave(a,b,-1,j*stepA,sign*k*stepB);
                    }
                }
            }
            return seed == null ? null : new Peak(seed,bestPower);
        }

        // Cheap low-description-length alternatives for undersampled
        // signals. Nonlinear coordinates model chirps and phase warping.
        record Basis(ScientificFormula f, double[] values) {}

        Basis basis(ScientificFormula f) {
            double[] v = new double[n];
            for (int i = 0; i < n; i++) {
                v[i] = f.applyAsDouble(x[i]);
                if (!Double.isFinite(v[i])) return null;
            }
            return new Basis(f, v);
        }

        void compact(Basis a, Basis b) {
            double sum = 0, yy = 0;
            for (int i = 0; i < n; i++) {
                sum += a.values[i] * (b == null ? 1 : b.values[i]);
                yy += y[i];
            }
            double mean = sum/n;
            double norm = 0, cov = 0;
            for (int i = 0; i < n; i++) {
                double z = a.values[i]*(b == null ? 1 : b.values[i])-mean;
                norm += z*z;
                cov += z*(y[i]-yy/n);
            }
            if (!(norm > 0 && cov*cov > (variance - best)*norm)) return;
            double m = Math.rint(4*cov/norm)/4;
            double offset = Math.rint(4*(yy/n-m*mean))/4;
            if (!(Math.abs(m)>0 && Math.abs(m)<=16 && Math.abs(offset)<=32)) return;
            double err = 0;
            for (int i = 0; i < n; i++) {
                double v = m*a.values[i]*(b == null ? 1 : b.values[i])+offset-y[i];
                err += v*v;
            }
            if (!(err < best && err <= .02*variance)) return;
            var f = scaled(m,b == null ? a.f : a.f.multiply(b.f));
            if (offset != 0) f = f.add(literal(offset));
            if (ops <= 5 && f.boundedOperationCount() >= ops && err > .3*baseline) return;
            double score = err*Math.exp(f.boundedOperationCount()*Math.log(n)/n);
            if (score < best && FormulaDomain.finiteOn(f,lo,hi)) {
                best = score;
                result = new Proposal(f,"warped");
            }
        }

        void warped() {
            for (int j = 0; j < d; j++) {
                if (deadline.stopRequested()) return;
                var t = input(j);
                var atoms = new java.util.ArrayList<Basis>();
                for (var phase : new ScientificFormula[]{t, t.multiply(t), t.sqrt(), t.log(),
                        literal(1).divide(t), t.sin(), t.cos()}) {
                    for (var f : new ScientificFormula[]{phase.sin(),phase.cos()}) {
                        var v = basis(f);
                        if (v == null) continue;
                        compact(v,null);
                        for (var u : atoms) compact(v,u);
                        atoms.add(v);
                    }
                }
                for (int k = 0; k < d; k++) {
                    var r = input(k);
                    for (var f : new ScientificFormula[]{r,r.multiply(r),r.log(),r.sqrt(),literal(1).divide(r)}) {
                        var v = basis(f);
                        if (v != null) for (var u : atoms) compact(u,v);
                    }
                }
            }
        }

        Proposal run() {
            if (d <= 2) warped();
            if (n < 18) return result;
            Peak p = strongest(y);
            if (p != null && p.power >= Math.max(.2, 6.0/n)) {
                decompose(refine(new Wave[]{p.wave},-1,null));
            }
            if (d == 1 || deadline.stopRequested()) return result;
            for (int t = 0; t < 2*d; t++) {
                double mean = 0, sum = 0;
                for (int i = 0; i < n; i++) { mean += trendValue(t,i); sum += y[i]; }
                double norm = 0, cov = 0;
                for (int i = 0; i < n; i++) {
                    double v = trendValue(t,i)-mean/n;
                    norm += v*v; cov += v*(y[i]-sum/n);
                }
                if (!(cov*cov > .08*variance*norm)) continue;
                double[] residual = new double[n];
                for (int i = 0; i < n; i++) residual[i] = y[i] - cov/norm*trendValue(t,i);
                Peak q = strongest(residual);
                if (q != null && q.power > .45) consider(refine(new Wave[]{q.wave},t,null));
            }
            for (int j = 0; j < d; j++) for (int k = 0; k < d; k++) if (k != j) {
                if (deadline.stopRequested()) return null;
                Peak q = scan(y,j,k);
                if (q != null && q.power > .58) consider(refine(new Wave[]{q.wave},-1,null));
                if (k < j && n >= 28 && d <= 3 && (p == null || p.power < .6)) {
                    Peak vector = plane(k,j);
                    if (vector != null && vector.power > .4)
                        consider(refine(new Wave[]{vector.wave},-1,null));
                }
            }
            return result;
        }
    }
}
