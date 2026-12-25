package qualification;

import com.backblaze.erasure.ReedSolomon;
import jdk.incubator.vector.ByteVector;
import jdk.incubator.vector.VectorSpecies;

/** The specialized class is loaded lazily from the selected local class path. */
abstract class HotKernel {
    static final VectorSpecies<Byte> SPECIES = ByteVector.SPECIES_PREFERRED;
    abstract void encode(byte[][] a, int n);
    final void tail(byte[][] a, int start, int end) {
        throw new IllegalArgumentException("Only whole vector groups are supported");
    }

    static HotKernel open(boolean vector) throws ReflectiveOperationException {
        if (vector) {
            return Class.forName("qualification.VectorShared").asSubclass(HotKernel.class)
                    .getDeclaredConstructor().newInstance();
        }
        return new HotKernel() {
            private final ReedSolomon codec = new ReedSolomon(17,3,new PackedCodingLoop());
            @Override void encode(byte[][] a, int n) { codec.encodeParity(a,0,n); }
        };
    }
}
