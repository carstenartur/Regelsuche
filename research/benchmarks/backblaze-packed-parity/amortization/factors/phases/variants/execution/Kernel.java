package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;
import jdk.incubator.vector.ByteVector;
import jdk.incubator.vector.VectorSpecies;

/** Fixed 17+3, non-overlapping arrays, offset zero. One instance per worker. */
abstract class Kernel {
    static final VectorSpecies<Byte> SPECIES = ByteVector.SPECIES_PREFERRED;
    private static final VarHandle WORD = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);
    private static final long LOW = 0x0101010101010101L;
    final long[] planes = new long[8];
    private final ReedSolomon fallback = ReedSolomon.create(17,3);

    abstract void encode(byte[][] a, int n);

    final void tail(byte[][] a, int start, int end) {
        fallback.encodeParity(a,start,end-start);
    }

    // Each plane contains one bit from each of 64 successive bytes.
    final void split(byte[] a, int start) {
        for (int bit=0;bit<8;bit++) {
            long plane = 0;
            for (int k=0;k<64;k+=8) {
                long word = (long) WORD.get(a,start+k);
                plane |= Long.compress(word,LOW<<bit) << k;
            }
            planes[bit] = plane;
        }
    }

    final void join(byte[] a, int start, boolean accumulate) {
        for (int k=0;k<64;k+=8) {
            long word = accumulate ? (long) WORD.get(a,start+k) : 0;
            for (int bit=0;bit<8;bit++) word ^= Long.expand(planes[bit]>>>k,LOW<<bit);
            WORD.set(a,start+k,word);
        }
    }

    static Kernel create(String name) {
        return switch (name) {
            case "ScalarPlain" -> new ScalarPlain();
            case "ScalarShared" -> new ScalarShared();
            case "SlicePlain" -> new SlicePlain();
            case "SliceShared" -> new SliceShared();
            case "VectorPlain" -> new VectorPlain();
            case "VectorShared" -> new VectorShared();
            case "Packed", "Backblaze" -> new Kernel() {
                final ReedSolomon codec = name.equals("Packed")
                        ? new ReedSolomon(17,3,new PackedCodingLoop()) : ReedSolomon.create(17,3);
                @Override void encode(byte[][] a, int n) { codec.encodeParity(a,0,n); }
            };
            default -> throw new IllegalArgumentException(name);
        };
    }
}
