package tuning;

import com.backblaze.erasure.*;
import java.util.Arrays;
import java.util.Random;

/** Post-selection validation only. Run in a separate JVM, never inside JMH. */
public final class Audit {
    private static void same(byte[][] a, byte[][] b) {
        if (!Arrays.deepEquals(a,b)) throw new AssertionError("different results");
    }

    private static byte[][] cloneRows(byte[][] src) {
        return Arrays.stream(src).map(byte[]::clone).toArray(byte[][]::new);
    }

    public static void main(String[] args) {
        var candidate = (Guarded) Choices.make(args[0]);
        var tuned = new ReedSolomon(17,3,candidate);
        var original = ReedSolomon.create(17,3);
        byte[][] data = new byte[20][256];
        for (int i=0; i<17; i++) {
            for (int a=0; a<256; a++) data[i][a]=(byte)a;
            var expected = cloneRows(data);
            original.encodeParity(expected,0,256);
            tuned.encodeParity(data,0,256);
            same(data,expected);
            Arrays.fill(data[i],(byte)0);
        }
        var random = new Random(9001);
        for (var row:data) random.nextBytes(row);
        tuned.encodeParity(data,0,256);
        if (!original.isParityCorrect(data,0,256) || candidate.executions != 18)
            throw new AssertionError("preflight or fallback");
        int recoveries=0;
        for (int a=0;a<20;a++) for (int b=a+1;b<20;b++) for (int c=b+1;c<20;c++) {
            var damaged=cloneRows(data);
            var present=new boolean[20];
            Arrays.fill(present,true);
            for (int lost : new int[]{a,b,c}) {
                Arrays.fill(damaged[lost],(byte)0);
                present[lost]=false;
            }
            original.decodeMissing(damaged,present,0,256);
            same(damaged,data);
            recoveries++;
        }
        // The guard must decline this matrix even though its dimensions still fit.
        var changed = cloneRows(Choices.MATRIX);
        changed[0][0] ^= 1;
        var a = new byte[3][256];
        var b = new byte[3][256];
        candidate.codeSomeShards(changed,data,17,a,3,0,256);
        new InputOutputByteTableCodingLoop().codeSomeShards(changed,data,17,b,3,0,256);
        same(a,b);
        if (candidate.executions != 18 || recoveries != 1140) throw new AssertionError("coverage");
        System.out.printf("%s: 4352 isolated input bytes, %d recoveries, changed-matrix fallback OK%n",
                args[0], recoveries);
    }
}
