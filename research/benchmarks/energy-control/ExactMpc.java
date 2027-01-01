import java.util.ArrayList;
import java.util.List;

/** Continuous scalar Bellman reference for convex piecewise-linear costs on a fixed forecast. */
final class ExactMpc {
    private ExactMpc() {}

    /** Next state y = retention * x + delta. Slopes give marginal cost in increasing delta. */
    record Stage(double retention, double minDelta, double maxDelta, double[] breaks, double[] slopes) {
        Stage {
            if (!(retention > 0 && retention <= 1 && minDelta <= 0 && maxDelta >= 0)
                    || !Double.isFinite(maxDelta - minDelta) || slopes.length != breaks.length + 1) {
                throw new IllegalArgumentException("Invalid dynamics or piece count");
            }
            breaks = breaks.clone();
            slopes = slopes.clone();
            double left = minDelta;
            for (double point : breaks) {
                if (!(left < point && point < maxDelta)) throw new IllegalArgumentException("Invalid breakpoint");
                left = point;
            }
            for (int i = 0; i < slopes.length; i++) {
                if (!Double.isFinite(slopes[i]) || (i > 0 && slopes[i - 1] > slopes[i])) {
                    throw new IllegalArgumentException("Expected a finite convex cost");
                }
            }
        }

        @Override public double[] breaks() { return breaks.clone(); }
        @Override public double[] slopes() { return slopes.clone(); }
    }

    private record Piece(double width, double slope, boolean fromFuture) {}

    /** Returns the smallest optimal next state for states in [0,1] and linear terminal cost. */
    static double next(double state, Stage[] horizon, double terminalSlope) {
        return next(state, horizon, terminalSlope, false);
    }

    /** Prefer the largest optimal first state only if explicitly requested. */
    static double next(double state, Stage[] horizon, double terminalSlope, boolean highOnTies) {
        if (!(state >= 0 && state <= 1) || horizon.length == 0 || !Double.isFinite(terminalSlope)) {
            throw new IllegalArgumentException("Invalid state, horizon or terminal cost");
        }
        List<Piece> future = List.of(new Piece(1, terminalSlope, true));
        for (int i = horizon.length - 1; i > 0; i--) {
            future = restrict(horizon[i], merge(horizon[i], future, false));
        }
        Stage first = horizon[0];
        double retained = first.retention * state;
        double remaining = retained + first.maxDelta;
        double y = 0;
        for (Piece part : merge(first, future, highOnTies)) {
            if (part.fromFuture) y += Math.min(part.width, remaining);
            remaining -= part.width;
            if (remaining <= 0) break;
        }
        return Math.clamp(y, Math.max(0, retained + first.minDelta), Math.min(1, retained + first.maxDelta));
    }

    // Minimize V(y) + cost(-z) with y + z = r*x. Starting at y=0, z=-maxDelta,
    // take marginal increments in ascending price order. Consume z first on ties by default.
    private static List<Piece> merge(Stage stage, List<Piece> future, boolean highOnTies) {
        var merged = new ArrayList<Piece>(future.size() + stage.slopes.length);
        double high = stage.maxDelta;
        int j = 0;
        for (int i = stage.slopes.length - 1; i >= 0; i--) {
            double price = -stage.slopes[i];
            while (j < future.size()) {
                double marginal = future.get(j).slope;
                if (marginal > price || (!highOnTies && marginal == price)) break;
                merged.add(future.get(j++));
            }
            double low = i == 0 ? stage.minDelta : stage.breaks[i - 1];
            merged.add(new Piece(high - low, price, false));
            high = low;
        }
        while (j < future.size()) merged.add(future.get(j++));
        return merged;
    }

    // Only 0 <= y+z <= r is reachable. Express this interval in x rather than r*x.
    private static List<Piece> restrict(Stage stage, List<Piece> merged) {
        var result = new ArrayList<Piece>(merged.size());
        double start = -stage.maxDelta;
        for (Piece piece : merged) {
            double end = start + piece.width;
            double span = Math.min(end, stage.retention) - Math.max(start, 0);
            if (span > 0) result.add(new Piece(span / stage.retention, piece.slope * stage.retention, true));
            if (end >= stage.retention) break;
            start = end;
        }
        return result;
    }
}
