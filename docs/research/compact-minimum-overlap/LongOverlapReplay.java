import de.regelsuche.sdk.optimization.signals.MinimumOverlapSdk;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

/** Replay a little-endian signed 64-bit equal-cell witness through the public Java SDK. */
class LongOverlapReplay {
    public static void main(String[] args) throws Exception {
        if (args.length != 4 && args.length != 6)
            throw new IllegalArgumentException(
                    "usage: file.i64le[.gz] cell-count denominator workspace-bytes [scale coefficients.csv]");
        Path path = Path.of(args[0]);
        int n = Integer.parseInt(args[1]);
        long denominator = Long.parseLong(args[2]), budget = Long.parseLong(args[3]);
        if (n < 1 || n > (1 << 24) || denominator <= 0 || budget < 1)
            throw new IllegalArgumentException("invalid dimensions or budget");
        long[] cells = new long[n];
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream raw = Files.newInputStream(path);
                InputStream decoded =
                        path.toString().endsWith(".gz") ? new GZIPInputStream(raw) : raw;
                var data =
                        new DataInputStream(
                                new BufferedInputStream(new DigestInputStream(decoded, digest)))) {
            for (int i = 0; i < n; i++) cells[i] = Long.reverseBytes(data.readLong());
            if (data.read() != -1)
                throw new IllegalArgumentException("unexpected trailing witness data");
        }
        if (args.length == 6) {
            long[] coefficients = Arrays.stream(Files.readString(Path.of(args[5])).trim().split(","))
                    .map(String::trim).mapToLong(Long::parseLong).toArray();
            cells = MinimumOverlapSdk.refinePairs(cells, denominator, Long.parseLong(args[4]), coefficients);
        }
        var cert = MinimumOverlapSdk.certify(cells, denominator, budget);
        System.out.println("uncompressed_sha256=" + HexFormat.of().formatHex(digest.digest()));
        System.out.println("cells=" + n);
        System.out.println("signed_cell_shift=" + cert.signedCellShift());
        System.out.println("numerator=" + cert.maximum().numerator());
        System.out.println("denominator=" + cert.maximum().denominator());
    }
}
