package de.regelsuche.math.algorithms.iteration;

import com.backblaze.erasure.Galois;
import com.backblaze.erasure.ReedSolomon;
import java.util.Arrays;
import java.util.stream.Collectors;

/** Emit the actual circuit and its source basis for an independent unshared control. */
public class Discover {
    public static void main(String[] args) throws Exception {
        var f = ReedSolomon.class.getDeclaredField("parityRows");
        f.setAccessible(true);
        var rows = (byte[][]) f.get(ReedSolomon.create(17, 3));
        var workspace = new SharedByteXor.Workspace();
        for (int i=0;i<17;i++) {
            int[] basis = new int[8];
            for (int bit=0;bit<8;bit++) {
                for (int o=0;o<3;o++) {
                    int value = Galois.MULTIPLICATION_TABLE[rows[o][i]&255][1<<bit]&255;
                    basis[bit] |= value << (8*o);
                }
            }
            var circuit = SharedByteXor.discover(basis, 3, workspace);
            System.out.println(Arrays.toString(basis));
            System.out.println(circuit.gates().stream().map(Arrays::toString).collect(Collectors.joining(",", "[", "]")));
            System.out.println(circuit.equations().stream().map(t -> Arrays.toString(t.stream().toArray()))
                    .collect(Collectors.joining(",", "[", "]")));
        }
    }
}
