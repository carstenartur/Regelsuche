package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.TransientEquationFit.Event;
import de.regelsuche.math.algorithms.scientific.TransientEquationFit.Shape;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/** Bounded, time-local search on residuals. Only the detection pass uses a running median. */
final class TransientSearch {
    private static final int MAX_PROPOSALS = 8;
    private final Integer[] order;
    private final double[] time;
    private final double[] residual;
    private final double[] smooth;
    private final double sigma;
    private final double pitch;

    private TransientSearch(Integer[] order, double[] time, double[] residual, double sigma, double pitch) {
        this.order = order;
        this.time = time;
        this.residual = residual;
        this.sigma = sigma;
        this.pitch = pitch;
        smooth = new double[time.length];
        for (int i = 1; i < time.length - 1; i++) {
            double a = residual[i - 1], b = residual[i], c = residual[i + 1];
            smooth[i] = Math.max(Math.min(a, b), Math.min(Math.max(a, b), c));
        }
    }

    static TransientSearch ordered(double[][] x, double[] y, int axis, RobustEquationFit.Result fit) {
        if (y.length < 24) return null;
        Integer[] order = IntStream.range(0, y.length).boxed().toArray(Integer[]::new);
        Arrays.sort(order, Comparator.comparingDouble(i -> x[i][axis]));
        var time = new double[y.length];
        var residual = new double[y.length];
        var gaps = new double[y.length - 1];
        for (int i = 0; i < order.length; i++) {
            int row = order[i];
            time[i] = x[row][axis];
            residual[i] = y[row] - fit.model().predict(x[row]);
            if (!Double.isFinite(residual[i])) return null;
            if (i > 0) {
                gaps[i - 1] = time[i] - time[i - 1];
                if (!(gaps[i - 1] > 0)) return null;
            }
        }
        if (!Double.isFinite(time[time.length - 1] - time[0])) return null;
        Arrays.sort(gaps);
        return new TransientSearch(order, time, residual, fit.sigma(), gaps[gaps.length / 2]);
    }

    Event find(List<Event> prior) {
        var peaks = new ArrayList<Integer>();
        for (int i = 1; i < time.length - 1; i++) {
            double height = Math.abs(smooth[i]);
            if (height >= 5 * sigma && height > Math.abs(smooth[i - 1]) && height >= Math.abs(smooth[i + 1])) {
                peaks.add(i);
            }
        }
        peaks.sort(Comparator.comparingDouble((Integer i) -> Math.abs(smooth[i])).reversed());
        for (int i = 0; i < Math.min(peaks.size(), MAX_PROPOSALS); i++) {
            var window = window(peaks.get(i));
            if (window == null) continue;
            var event = window.refine();
            if (event != null && prior.stream().allMatch(e ->
                    Math.abs(e.center() - event.center()) > 2 * (e.width() + event.width()))) return event;
        }
        return null;
    }

    private Window window(int peak) {
        double height = smooth[peak];
        double threshold = Math.max(.12, 2.5 * sigma / Math.abs(height));
        int left = peak, right = peak;
        while (left > 0 && smooth[left - 1] / height >= threshold) left--;
        while (right < time.length - 1 && smooth[right + 1] / height >= threshold) right++;
        if (left < 2 || right >= time.length - 2 || right - left < 4) return null;
        double span = time[right] - time[left];
        if (span > .25 * (time[time.length - 1] - time[0])) return null;
        for (int i = left; i <= right + 1; i++) {
            if (time[i] - time[i - 1] > 3.5 * pitch) return null;
        }
        // Both flanks must be resolved. A flat offset with abrupt edges is ambiguous.
        if (smooth[left] / height > .8 || smooth[right] / height > .8) return null;
        int support = 0;
        for (int i = left; i <= right; i++) {
            double relative = residual[i] / height;
            if (relative >= threshold && relative <= 1.8) support++;
        }
        if (support < 5 || support < .7 * (right - left + 1)) return null;
        int pad = (right - left + 1) / 2;
        return new Window(Math.max(0, left - pad), Math.min(time.length - 1, right + pad),
                height, support, time[left] + span / 2, span);
    }

    private record Trial(double center, double width, Shape shape, double loss) {}

    private final class Window {
        private final int from, to, support;
        private final double height, middle, span;

        Window(int from, int to, double height, int support, double middle, double span) {
            this.from = from;
            this.to = to;
            this.height = height;
            this.support = support;
            this.middle = middle;
            this.span = span;
        }

        Event refine() {
            Trial best = null;
            int rounds = sigma < 1e-6 * Math.abs(height) ? 80 : 16;
            for (var shape : Shape.values()) {
                var fit = trial(middle, span / 3, shape);
                double step = span / 6;
                for (int round = 0; round < rounds; round++) {
                    var previous = fit;
                    for (int direction : new int[] {-1, 1}) {
                        double center = previous.center + direction * step;
                        double width = previous.width + direction * step;
                        var shifted = trial(center, previous.width, shape);
                        if (shifted.loss < fit.loss) fit = shifted;
                        if (width >= pitch && width <= span) {
                            var resized = trial(previous.center, width, shape);
                            if (resized.loss < fit.loss) fit = resized;
                        }
                    }
                    if (fit == previous) step *= .5;
                }
                if (best == null || fit.loss < best.loss) best = fit;
            }
            if (best == null || !Double.isFinite(best.loss) || best.width < pitch
                    || Math.abs(best.center - middle) > .4 * span) return null;
            return new Event(best.center, best.width, best.shape, support);
        }

        // Fit a provisional amplitude in units of the median-filtered peak. Gross spikes
        // do not steer the geometry. The final Huber regression still sees every row.
        private static double value(Shape shape, double z) {
            return shape == Shape.GAUSSIAN ? Math.exp(-.5 * z * z) : 1 / (1 + z * z);
        }

        private Trial trial(double center, double width, Shape shape) {
            double cross = 0, energy = 0;
            for (int i = from; i <= to; i++) {
                double r = residual[i] / height;
                if (Math.abs(r) > 1.8) continue;
                double value = value(shape, (time[i] - center) / width);
                cross += value * r;
                energy += value * value;
            }
            double amplitude = cross / energy;
            if (!(amplitude > .5 && amplitude < 1.8)) {
                return new Trial(center, width, shape, Double.POSITIVE_INFINITY);
            }
            // Compare residuals directly. Subtracting two almost equal projections loses
            // the bits needed to locate a narrow event in virtually noiseless data.
            double loss = 0;
            for (int i = from; i <= to; i++) {
                double r = residual[i] / height;
                if (Math.abs(r) > 1.8) continue;
                double error = r - amplitude * value(shape, (time[i] - center) / width);
                loss += error * error;
            }
            return new Trial(center, width, shape, loss);
        }
    }

    // Require both interleaved subsets to benefit. This is a fit-set consistency
    // check, not an independent validation fold. Bound the influence of a single spike.
    boolean improves(double[][] x, double[] y, EquationModel model, Event event) {
        double[] before = new double[2], after = new double[2];
        // A noise-only cap would saturate both errors on nearly exact measurements.
        // Use the supported peak as a second scale rather than the largest raw residual.
        double scale = 8 * sigma;
        for (int i = 0; i < order.length; i++) {
            if (Math.abs(time[i] - event.center()) <= event.width()) {
                scale = Math.max(scale, .5 * Math.abs(smooth[i]));
            }
        }
        for (int i = 0; i < order.length; i++) {
            if (Math.abs(time[i] - event.center()) > 3 * event.width()) continue;
            int row = order[i];
            before[i % 2] += boundedSquare(residual[i] / scale);
            after[i % 2] += boundedSquare((y[row] - model.predict(x[row])) / scale);
        }
        return after[0] < .5 * before[0] && after[1] < .5 * before[1];
    }

    private static double boundedSquare(double value) {
        return Math.min(1, value * value);
    }
}
