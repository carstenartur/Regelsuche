import com.backblaze.erasure.Galois;
import com.backblaze.erasure.ReedSolomon;
import de.regelsuche.math.algorithms.iteration.PackedParityPlan;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/** Count two-input XORs in the actual discovered equations, outside JMH. */
public class Circuit {
    public static void main(String[] args) throws Exception {
        var f = ReedSolomon.class.getDeclaredField("parityRows");
        f.setAccessible(true);
        var rows = (byte[][]) f.get(ReedSolomon.create(17,3));
        var plan = PackedParityPlan.prepare(Galois.MULTIPLICATION_TABLE,rows,17,3).orElseThrow();
        var p = PackedParityPlan.class.getDeclaredField("products");
        p.setAccessible(true);
        int[][] words = (int[][]) p.get(plan);
        var type = Class.forName("de.regelsuche.math.algorithms.iteration.SharedByteXor");
        var workspace = Class.forName(type.getName()+"$Workspace");
        var constructor = workspace.getDeclaredConstructor();
        constructor.setAccessible(true);
        var best = type.getDeclaredMethod("bestPair",List.class,int.class,workspace);
        best.setAccessible(true);
        System.out.println("input,naive,shared,gates,initial_a,initial_b,occurrences");
        for (int i=0;i<17;i++) {
            var equations = equationsFor(words[i]);
            int cost = cost(equations);
            var gates = new ArrayList<int[]>();
            Object state = constructor.newInstance();
            int occurrences = 0;
            while (true) {
                int next = 8+gates.size();
                int[] pair = (int[])best.invoke(null,equations,next,state);
                if (pair==null) break;
                gates.add(pair);
                for (var t:equations) {
                    if (t.get(pair[0]) && t.get(pair[1])) {
                        if (next==8) occurrences++;
                        t.clear(pair[0]);
                        t.clear(pair[1]);
                        t.set(next);
                    }
                }
            }
            verifyColumn(words[i], equations, gates);
            System.out.printf("%d,%d,%d,%d,%d,%d,%d%n",i,cost,cost(equations)+gates.size(),
                    gates.size(),gates.isEmpty() ? -1 : gates.get(0)[0],
                    gates.isEmpty() ? -1 : gates.get(0)[1],occurrences);
        }
    }

    private static List<BitSet> equationsFor(int[] column) {
        var equations = new ArrayList<BitSet>();
        for (int bit=0;bit<24;bit++) {
            var terms = new BitSet();
            for (int x=0;x<8;x++) if (((column[1<<x]>>>bit)&1)!=0) terms.set(x);
            equations.add(terms);
        }
        return equations;
    }

    private static void verifyColumn(int[] expected, List<BitSet> equations, List<int[]> gates) {
        for (int x=0;x<256;x++) {
            var wires = BitSet.valueOf(new long[]{x});
            int next = 8;
            for (var pair:gates) wires.set(next++,wires.get(pair[0]) ^ wires.get(pair[1]));
            int word = 0;
            for (int bit=0;bit<24;bit++) {
                var set = (BitSet)equations.get(bit).clone();
                set.and(wires);
                word |= (set.cardinality()&1)<<bit;
            }
            if (word!=expected[x]) throw new AssertionError();
        }
    }

    private static int cost(List<BitSet> equations) {
        return equations.stream().mapToInt(t -> Math.max(0,t.cardinality()-1)).sum();
    }
}
