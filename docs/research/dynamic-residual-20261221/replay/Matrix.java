
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.function.ToDoubleFunction;

/** Shared binary matrix reader for both revisions. */
public class Matrix {
    record Data(double[][] x, double[] y) {}

    static Data read(String path) throws IOException {
        var file = Path.of(path);
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            int n = in.readInt(), d = in.readInt();
            if (n < 1 || n > 1024 || d < 1 || d > 16 || Files.size(file) != 8L + n * (d + 1) * 8L) {
                throw new IOException("Unexpected matrix shape");
            }
            double[][] x = new double[n][d];
            double[] y = new double[n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < d; j++) x[i][j] = in.readDouble();
                y[i] = in.readDouble();
                if (!Double.isFinite(y[i])) throw new IOException("Non-finite reference");
            }
            return new Data(x, y);
        }
    }

    static boolean passes(Data data, ToDoubleFunction<double[]> f) {
        for (int i = 0; i < data.y.length; i++) {
            double v = f.applyAsDouble(data.x[i]);
            if (!Double.isFinite(v) || Math.abs(v - data.y[i]) > 1e-8 + 1e-6 * Math.abs(data.y[i])) return false;
        }
        return true;
    }
}
