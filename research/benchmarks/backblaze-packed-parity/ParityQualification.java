package qualification;

import com.backblaze.erasure.CodingLoop;
import com.backblaze.erasure.ReedSolomon;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

/** Each process measures one codec, including its normal public entry point, on changing data. */
public final class ParityQualification {
    private ParityQualification() {}

    public static void main(String[] args) {
        int arm = Integer.parseInt(args[0]);
        int data = Integer.parseInt(args[1]);
        int parity = Integer.parseInt(args[2]);
        int size = Integer.parseInt(args[3]);
        int offset = Integer.parseInt(args[4]);
        int seed = Integer.parseInt(args[5]);
        int windowMs = Integer.parseInt(args[6]);
        CodingLoop loop = arm == 12 ? new PackedCodingLoop() : CodingLoop.ALL_CODING_LOOPS[arm];
        var codec = new ReedSolomon(data, parity, loop);
        var reference = ReedSolomon.create(data, parity);
        var random = new Random(seed);
        byte[][] shards = new byte[data + parity][size + offset + 11];
        for (byte[] row : shards) random.nextBytes(row);
        byte[][] expected = Arrays.stream(shards).map(byte[]::clone).toArray(byte[][]::new);
        reference.encodeParity(expected, offset, size);
        long prepareStart = System.nanoTime();
        codec.encodeParity(shards, offset, size);
        long firstCall = System.nanoTime() - prepareStart;
        if (!Arrays.deepEquals(expected, shards)) throw new AssertionError("Parity mismatch");
        boolean[] present = new boolean[shards.length];
        Arrays.fill(present, true);
        present[0] = false;
        present[data + parity - 1] = false;
        Arrays.fill(shards[0], offset, size + offset, (byte) 0);
        Arrays.fill(shards[data + parity - 1], offset, size + offset, (byte) 0);
        codec.decodeMissing(shards, present, offset, size);
        if (!Arrays.deepEquals(expected, shards)) throw new AssertionError("Recovery mismatch");
        double[] rates = new double[5];
        int calls = 0;
        for (int window = -3; window < rates.length; window++) {
            long begin = System.nanoTime();
            int count = 0;
            long elapsed;
            do {
                shards[0][offset + (calls % size)]++;
                codec.encodeParity(shards, offset, size);
                calls++;
                count++;
                elapsed = System.nanoTime() - begin;
            } while (elapsed < windowMs * 1_000_000L);
            if (window >= 0) rates[window] = (double) count * size * data * 1000 / elapsed;
        }
        if (!reference.isParityCorrect(shards, offset, size)) throw new AssertionError("Final parity mismatch");
        double[] sorted = rates.clone();
        Arrays.sort(sorted);
        System.out.printf(Locale.ROOT,"%d,%s,%d,%d,%d,%d,%d,%.3f",arm,loop.getClass().getSimpleName(),
                data,parity,size,seed,firstCall,sorted[2]);
        for (double rate : rates) System.out.printf(Locale.ROOT,",%.3f",rate);
        System.out.println();
    }
}
