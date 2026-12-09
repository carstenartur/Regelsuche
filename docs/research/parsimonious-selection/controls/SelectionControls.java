import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

public final class SelectionControls {
    private enum Law { SATURATION, CANCELLATION, CLEAN, NOISY, WEAK, GROWTH }

    private static double value(Law law, double u, double v, boolean simple) {
        return switch (law) {
            case SATURATION -> 1 / (1.000000000001 - (simple ? u : Math.min(u, .8)));
            case CANCELLATION -> !simple && Math.abs(u) < 1e-6
                    ? Math.expm1(u) / u : (Math.exp(u) - 1) / u;
            case CLEAN, NOISY -> 1.3 * u - .18 * v + .76;
            case WEAK -> Math.cos(v) + .2 * u * u + (simple ? 0 : .0007 * v * v);
            case GROWTH -> Math.exp(6 * u) + (simple ? 0 : Math.sin(v));
        };
    }

    private static EquationSearchResult source(Law law, double scale, int col, boolean simple) {
        int complexity = switch (law) {
            case SATURATION -> simple ? 4 : 5;
            case CANCELLATION -> simple ? 5 : 8;
            case WEAK -> simple ? 6 : 9;
            case GROWTH -> simple ? 4 : 6;
            default -> throw new IllegalArgumentException();
        };
        var model = new EquationModel("control", law + (simple ? "_simple" : "_full"), complexity, 0,
                row -> scale * value(law, row[col], row[1 - col], simple));
        var entry = new RankedEquation(model, 0, 0, 0);
        return new EquationSearchResult(2, 0, 0, 0, List.of(entry), Optional.empty(), Optional.empty());
    }

    private static double coordinate(Law law, SplittableRandom random, int row, boolean external) {
        return switch (law) {
            case SATURATION -> external ? random.nextDouble(.85, 1.05)
                    : row == 0 ? 1 : random.nextDouble(-.45, .65);
            case CANCELLATION -> external ? random.nextDouble(1e-22, 1e-18)
                    : row == 0 ? 1e-20 : random.nextDouble(1, 2);
            default -> external ? random.nextDouble(-1.3, 1.3) : random.nextDouble(-1, 1);
        };
    }

    private static void run(Law law, long seed, double scale, int col) {
        boolean noisy = law == Law.NOISY || law == Law.WEAK;
        var random = new SplittableRandom(seed);
        double[][] x = new double[128][2];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double u = coordinate(law, random, i, false);
            double v = random.nextDouble(-1, 1);
            int k = col == 0 ? i : x.length - 1 - i;
            x[k][col] = u;
            x[k][1 - col] = v;
            y[k] = scale * (value(law, u, v, false) + (noisy ? random.nextDouble(-.02, .02) : 0));
        }
        var options = EquationSearchOptions.standard();
        if (law != Law.CLEAN && law != Law.NOISY) {
            options = options.withTransferSources(List.of(
                    source(law, scale, col, true), source(law, scale, col, false)));
        }
        var result = ScientificEquationSearch.discoverWithOptions(x, y, options);
        var chosen = result.parsimonious().or(result::best);
        var external = new SplittableRandom(seed + 1);
        double sum = 0;
        int fits = 0;
        for (int i = 0; i < 256; i++) {
            double u = coordinate(law, external, i, true), v = external.nextDouble(-1.3, 1.3);
            double[] point = col == 0 ? new double[]{u, v} : new double[]{v, u};
            double expected = value(law, u, v, false);
            double found = chosen.isPresent() ? chosen.get().model().predict(point) / scale : Double.NaN;
            double error = Math.abs(found - expected);
            if (error <= 1e-8 + 1e-6 * Math.abs(expected)) fits++;
            sum += error * error;
        }
        double rmse = Math.sqrt(sum / 256);
        boolean pass = noisy ? rmse <= .025 : fits == 256;
        System.out.println(String.join("\t", law.toString(), Long.toString(seed), Double.toString(scale),
                col == 0 ? "uv" : "vu-reversed", Integer.toString(result.ranked().size()),
                result.best().map(r -> r.model().expression()).orElse("-"),
                Integer.toString(chosen.map(r -> 1 + result.ranked().indexOf(r)).orElse(0)),
                chosen.map(r -> r.model().expression()).orElse("-"),
                Integer.toString(fits), Double.toString(rmse), Boolean.toString(pass)));
    }

    public static void main(String[] args) {
        System.out.println("law\tseed\tscale\torder\tranked\tbest\tchoice_rank\tchoice\tpoints\trmse\tpass");
        for (var law : Law.values()) {
            for (long seed : new long[]{20411, 38083, 65257}) {
                for (double scale : new double[]{1e-12, 1, 1e12}) {
                    for (int col = 0; col < 2; col++) run(law, seed, scale, col);
                }
            }
        }
    }
}
