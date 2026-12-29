package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.util.Random;

/** Compare target and sham eviction of an equal number of private table rows. */
public final class Locality {
    private static native boolean touch(int[] row,boolean evict);

    private static Object field(Object owner, String name) throws Exception {
        var f = owner.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }

    private static void visit(int[][] table, boolean evict) {
        for (int[] row:table) if (!touch(row,evict)) throw new IllegalStateException("JNI copy");
    }

    public static void main(String[] args) throws Exception {
        System.loadLibrary("evict");
        int fork = Integer.parseInt(args[0]);
        Random random = new Random(64187+fork);
        var adapter = new PackedCodingLoop();
        var codec = new ReedSolomon(17,3,adapter);
        var reference = ReedSolomon.create(17,3);
        byte[][] data = new byte[20][4096];
        byte[] check = new byte[4096];
        for (var row:data) random.nextBytes(row);
        for (int i=0;i<4096;i++) codec.encodeParity(data,0,4096);
        int[][] table = (int[][])field(field(field(adapter,"cached"),"plan"),"products");
        int[][] dummy = new int[table.length][];
        for (int i=0;i<table.length;i++) dummy[i] = table[i].clone();
        var out = new StringBuilder();
        for (int pair=-100;pair<401;pair++) {
            data[0][(pair+100)%4096]++;
            boolean first = random.nextBoolean();
            for (int pos=0;pos<2;pos++) {
                boolean cold = first == (pos==0);
                visit(dummy,false);
                visit(table,false);
                visit(cold ? table : dummy,true);
                long start = System.nanoTime();
                codec.encodeParity(data,0,4096);
                long ns = System.nanoTime()-start;
                if (!reference.isParityCorrect(data,0,4096,check)) throw new AssertionError();
                if (pair>=0) out.append(Runtime.version().feature()).append(',').append(fork)
                    .append(',').append(pair).append(',').append(pos).append(',').append(cold?1:0)
                    .append(',').append(ns).append('\n');
            }
        }
        System.out.print(out);
    }
}
