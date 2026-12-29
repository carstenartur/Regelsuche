import com.backblaze.erasure.Galois;
import jdk.incubator.vector.ByteVector;
import static jdk.incubator.vector.VectorOperators.*;

public class TwoBytes {
    static final byte[] t = Galois.MULTIPLICATION_TABLE[148];
    static final int lanes = ByteVector.SPECIES_PREFERRED.length();

    static ByteVector products(int shift) {
        byte[] values = new byte[lanes];
        for (int i = 0; i < lanes; i++) {
            values[i] = t[(i & 15) << shift];
        }
        return ByteVector.fromArray(ByteVector.SPECIES_PREFERRED, values, 0);
    }

    static ByteVector combine(ByteVector a, ByteVector b,
                              ByteVector low, ByteVector high) {
        var x = a.lanewise(XOR, b);
        var lo = x.and((byte) 15);
        var hi = x.lanewise(LSHR, 4).and((byte) 15);
        return lo.selectFrom(low).lanewise(XOR, hi.selectFrom(high));
    }

    public static void main(String[] args) {
        int a = 0x35, b = 0x63;
        int separate = (t[a] ^ t[b]) & 255;
        int grouped = t[a ^ b] & 255;
        int split = (t[0x06] ^ t[0x50]) & 255;
        if (grouped != separate || split != grouped) throw new AssertionError();
        System.out.printf("0x%02X ^ 0x%02X = 0x%02X, product 0x%02X%n", a,b,a^b,grouped);
        var low = products(0);
        var high = products(4);
        var species = ByteVector.SPECIES_PREFERRED;
        byte[] left = new byte[lanes], right = new byte[lanes], out = new byte[lanes];
        int tests=0;
        for (int i=0; i<65536; i+=lanes) {
            for (int j=0; j<lanes; j++) {
                left[j]=(byte)((i+j) >>> 8);
                right[j]=(byte)(i+j);
            }
            combine(ByteVector.fromArray(species,left,0),ByteVector.fromArray(species,right,0),
                    low,high).intoArray(out,0);
            for (int j=0; j<lanes && i+j<65536; j++) {
                int v = (t[left[j]&255]^t[right[j]&255]) & 255;
                if ((out[j]&255)!=v || (t[(left[j]^right[j])&255]&255)!=v) throw new AssertionError();
                tests++;
            }
        }
        System.out.println("Verified pairs: "+tests+", preferred lanes: "+lanes);
    }
}
