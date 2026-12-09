import de.regelsuche.math.algorithms.scientific.SensorLag;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

/** Only study measurements and estimates are processed here. Never prints a trace. */
public final class RealLagStudy {
    private static final int HZ = 360;
    private static final int N = 5 * HZ;
    private static final int RANGE = 36;
    private static final int[] OFFSETS = {-19, 7, 19, -7};
    private static final double[] TIME = new double[N];

    private static double[][] load(Path dir, int record) throws Exception {
        var header = Files.readAllLines(dir.resolve(record + ".hea"));
        var data = Files.readAllBytes(dir.resolve(record + ".dat"));
        if (!header.getFirst().equals(record + " 2 360 650000") || data.length != 1_950_000) {
            throw new IllegalStateException("Unexpected record format");
        }
        var signals = new double[2][data.length / 3];
        for (int channel = 0; channel < 2; channel++) {
            var fields = header.get(channel + 1).split(" +");
            if (!fields[1].equals("212")) throw new IllegalStateException("WFDB 212 required");
            int sum = 0;
            for (int i = 0; i < signals[channel].length; i++) {
                int bits = ((data[3 * i + 1] & 255) >> (4 * channel)) & 15;
                int sample = (bits << 8) | (data[3 * i + 2 * channel] & 255);
                if (sample >= 2048) sample -= 4096;
                signals[channel][i] = sample;
                sum += sample;
            }
            if ((short) sum != Integer.parseInt(fields[6]) || signals[channel][0] != Integer.parseInt(fields[5])) {
                throw new IllegalStateException("WFDB channel verification failed");
            }
        }
        return signals;
    }

    private static double[] window(double[] series, int start) {
        return Arrays.copyOfRange(series, start, start + N);
    }

    private static double pearson(double[] a, double[] b, int lag) {
        int begin = Math.max(0, -lag), end = Math.min(N, N - lag);
        double sx = 0, sy = 0, xx = 0, yy = 0, xy = 0;
        for (int i = begin; i < end; i++) {
            double x = a[i], y = b[i + lag];
            sx += x;
            sy += y;
            xx += x * x;
            yy += y * y;
            xy += x * y;
        }
        double count = end - begin;
        return (xy - sx * sy / count) / Math.sqrt((xx - sx * sx / count) * (yy - sy * sy / count));
    }

    private static int raw(double[] a, double[] b) {
        int best = 0;
        double peak = -1;
        for (int lag = -RANGE; lag <= RANGE; lag++) {
            double correlation = Math.abs(pearson(a, b, lag));
            if (correlation > peak) {
                best = lag;
                peak = correlation;
            }
        }
        if (peak < 0) throw new IllegalStateException("No finite raw comparison");
        return best;
    }

    // One percent of the grid, randomly located with replacement in each trace.
    private static double[] corrupted(double[] values, long seed) {
        var noisy = values.clone();
        var stats = Arrays.stream(noisy).summaryStatistics();
        double sigma = Math.sqrt(Arrays.stream(noisy).map(x -> Math.pow(x - stats.getAverage(), 2)).average().orElseThrow());
        var random = new Random(seed);
        for (int i = 0; i < N / 100; i++) noisy[random.nextInt(N)] += random.nextBoolean() ? 15 * sigma : -15 * sigma;
        return noisy;
    }

    private static void measure(int record, int window, String scenario, int shift, double[] x, double[] y) {
        var fit = SensorLag.estimate(TIME.clone(), x.clone(), TIME.clone(), y.clone(), (double) RANGE / HZ);
        var estimate = fit.map(result -> Double.toString(HZ * result.lag())).orElse("-");
        System.out.println(record + "\t" + window + "\t" + scenario + "\t" + shift + "\t" + raw(x, y) + "\t" + estimate);
    }

    private static void experiment(int record, int j, double[][] pair, double[] unrelated) {
        int start = (20 + 145 * j) * HZ;
        int offset = OFFSETS[j % OFFSETS.length];
        long seed = record * 1_000_003L + 31L * j;
        var primary = window(pair[0], start);
        var copy = window(pair[0], start - offset);
        var shifted = window(pair[1], start - offset);
        measure(record, j, "native", 0, primary, window(pair[1], start));
        measure(record, j, "copy", offset, primary, copy);
        measure(record, j, "pair", offset, primary, shifted);
        measure(record, j, "spike_copy", offset, corrupted(primary, seed), corrupted(copy, seed + 1));
        measure(record, j, "spike_pair", offset, corrupted(primary, seed), corrupted(shifted, seed + 1));
        measure(record, j, "unrelated", 0, primary, window(unrelated, start));
    }

    public static void main(String[] args) throws Exception {
        Arrays.setAll(TIME, i -> (double) i / HZ);
        Path dir = Path.of(args[0]);
        System.out.println("record\twindow\tcase\toffset\tpearson\tsensor");
        for (int record = 100; record <= 105; record++) {
            var pair = load(dir, record);
            var other = load(dir, record == 105 ? 100 : record + 1);
            for (int j = 0; j < 12; j++) experiment(record, j, pair, other[0]);
        }
    }
}
