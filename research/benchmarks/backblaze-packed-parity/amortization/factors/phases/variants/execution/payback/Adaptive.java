package qualification;

import com.backblaze.erasure.ReedSolomon;
import de.regelsuche.sdk.optimization.iteration.TableXorReductionSdk.ParityCalibration;
import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Random;
import java.util.function.Supplier;

/** Opt-in fixed Backblaze 17+3 encoder. The calibration and build inputs must be trusted. */
public final class Adaptive {
    private final HotKernel selected;
    private final int size;
    private final String route;
    private static Class<? extends HotKernel> defined;
    private static String identity;

    private Adaptive(HotKernel selected, int size, String route) {
        this.selected = selected;
        this.size = size;
        this.route = route;
    }

    private static Adaptive packed(int size, String reason) {
        try {
            return new Adaptive(HotKernel.open(false), size, reason);
        } catch (ReflectiveOperationException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static String sha256(byte[] code) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(code));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static synchronized HotKernel load(byte[] code, String expected) throws ReflectiveOperationException {
        if (!sha256(code).equals(expected)) throw new IllegalArgumentException("Unrecognized vector bytecode");
        if (defined == null) {
            defined = MethodHandles.lookup().defineClass(code).asSubclass(HotKernel.class);
            identity = expected;
        }
        if (!expected.equals(identity)) throw new IllegalArgumentException("Different class already loaded");
        return defined.getDeclaredConstructor().newInstance();
    }

    /** Choose before the series. No compiler calls for small jobs or unmeasured shapes. */
    public static Adaptive open(Path profile, int size, long expectedCalls, Path stored,
                                Supplier<Path> build) {
        if (size <= 0 || expectedCalls < 0) throw new IllegalArgumentException();
        try {
            for (String line : Files.readAllLines(profile)) {
                if (line.startsWith("bytes,")) continue;
                String[] t = line.split(",");
                if (t.length != 5 || Integer.parseInt(t[0]) != size) continue;
                if (!Runtime.version().toString().equals(t[3]) || size % HotKernel.SPECIES.length() != 0) {
                    return packed(size, "packed-incompatible");
                }
                var rule = new ParityCalibration(size, Long.parseLong(t[1]), Long.parseLong(t[2]));
                boolean hit = Files.isRegularFile(stored);
                if (!rule.useGenerated(size, expectedCalls, hit)) return packed(size, "packed");
                Path file = hit ? stored : build.get();
                byte[] code = Files.readAllBytes(file);
                return new Adaptive(load(code,t[4]), size, hit ? "vector-stored" : "vector-built");
            }
        } catch (IOException | ReflectiveOperationException | LinkageError | RuntimeException e) {
            return packed(size, "packed-fallback");
        }
        return packed(size, "packed-unmeasured");
    }

    public String route() { return route; }

    /** Twenty disjoint arrays. The fixed source tables must not be modified. */
    public void encode(byte[][] shards) {
        if (shards.length != 20) throw new IllegalArgumentException("Expected 17+3 rows");
        for (int i=0;i<20;i++) {
            if (shards[i].length != size) throw new IllegalArgumentException("Wrong shard length");
            for (int j=0;j<i;j++) if (shards[i]==shards[j]) throw new IllegalArgumentException("Aliased rows");
        }
        selected.encode(shards,size);
    }

    /** Example client: validate the chosen path once, not a timing harness. */
    public static void main(String[] args) throws Exception {
        int n = Integer.parseInt(args[1]);
        var file = Path.of(args[3]);
        long start = System.nanoTime();
        var encoder = open(Path.of(args[0]), n, Long.parseLong(args[2]), file, () -> {
            try {
                var child = new ProcessBuilder("python3","populate.py",args[4],args[5],args[6])
                        .inheritIO().start();
                if (child.waitFor()!=0) throw new IllegalStateException("Build failed");
                return file;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        long setup = System.nanoTime()-start;
        byte[][] data = new byte[20][n];
        var random = new Random(93217);
        for (byte[] row:data) random.nextBytes(row);
        encoder.encode(data);
        if (!ReedSolomon.create(17,3).isParityCorrect(data,0,n)) throw new AssertionError();
        System.out.println(encoder.route()+" "+setup);
    }
}
