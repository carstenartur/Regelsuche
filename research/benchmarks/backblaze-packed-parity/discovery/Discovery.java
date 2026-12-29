import de.regelsuche.math.algorithms.iteration.TableXorLoopInterchange.Guard;
import de.regelsuche.math.algorithms.iteration.TableXorPacking;
import java.util.*;
import java.util.function.IntBinaryOperator;

/** Synthesize a word from separate results under a lookup-count and array-payload budget.
 * Increasing offsets break output-permutation symmetry. Never calls TableXorPacking.plan. */
final class Discovery {
    enum Op {
        AND((a,b) -> a & b), OR((a,b) -> a | b), ADD(Integer::sum), XOR((a,b) -> a ^ b);
        final IntBinaryOperator fn;
        Op(IntBinaryOperator fn) { this.fn = fn; }
    }

    record Candidate(LoopReader.Match match, TableXorPacking.Plan proof, Op merge, Op fold, int probes,
                     long originalReads, long candidateReads, long payload) {
        /** Interpret the inferred plan on the original table, including its access orientation. */
        int[][] build(byte[][] table, byte[][] matrix, int inputs) {
            var words = new int[inputs][256];
            var offsets = proof.shifts();
            for (int i = 0; i < inputs; i++) {
                for (int x = 0; x < 256; x++) {
                    for (int o = 0; o < offsets.size(); o++) {
                        int c = Byte.toUnsignedInt(matrix[o][i]);
                        byte value = match.transposed() ? table[x][c] : table[c][x];
                        words[i][x] = merge.fn.applyAsInt(words[i][x], Byte.toUnsignedInt(value) << offsets.get(o));
                    }
                }
            }
            return words;
        }

        // Test interpreter for the agreed stable, valid, disjoint buffer contract.
        void run(int[][] words, byte[][] data, byte[][] out, int start, int count) {
            var shifts = proof.shifts();
            for (int j = start; j < start + count; j++) {
                int word = 0;
                for (int i = 0; i < words.length; i++) word = fold.fn.applyAsInt(word, words[i][data[i][j] & 255]);
                for (int o = 0; o < shifts.size(); o++) out[o][j] = (byte) (word >>> shifts.get(o));
            }
        }
    }

    private int probes;
    private final ArrayList<Integer> positions = new ArrayList<>();

    static Optional<Candidate> propose(LoopReader.Match match, int inputs, int outputs, long budget) {
        long payload = 256L * Integer.BYTES * inputs;
        if (inputs <= 0 || outputs <= 1 || outputs > Integer.SIZE / Byte.SIZE || payload > budget)
            return Optional.empty();
        var search = new Discovery();
        for (Op merge : Op.values()) {
            if (!search.place(outputs, 0, merge)) continue;
            for (Op fold : Op.values()) {
                if (!search.preservesReduction(fold)) continue;
                // The independent existing verifier certifies disjoint lanes and XOR only.
                // On disjoint supports OR, XOR and addition coincide. AND loses a single bit.
                // The source requires the XOR truth table, including cancellation.
                if (merge.fn.applyAsInt(0, -1) != -1) continue;
                var proof = new TableXorPacking.Plan(match.source(), search.positions, EnumSet.allOf(Guard.class));
                if (!TableXorPacking.verify(match.source(), proof)) throw new IllegalStateException("layout rejected");
                return Optional.of(new Candidate(match, proof, merge, fold, search.probes,
                        (long) inputs * outputs, inputs, payload));
            }
            search.positions.clear();
        }
        return Optional.empty();
    }

    // Reject a shift when an isolated input bit does not round-trip in its
    // own output or becomes visible in a different one. Try unaligned shifts too.
    private boolean place(int remaining, int from, Op merge) {
        if (remaining == 0) return true;
        for (int shift = from; shift < Integer.SIZE; shift++) {
            probes++;
            positions.add(shift);
            if (roundTrips(merge) && place(remaining - 1, shift + 1, merge)) return true;
            positions.removeLast();
        }
        return false;
    }

    private boolean roundTrips(Op merge) {
        for (int origin : positions) {
            for (int bit = 1; bit <= 128; bit <<= 1) {
                int word = 0;
                for (int pos : positions)
                    word = merge.fn.applyAsInt(word, pos == origin ? bit << pos : 0);
                for (int pos : positions)
                    if (((word >>> pos) & 255) != (pos == origin ? bit : 0)) return false;
            }
        }
        return true;
    }

    private boolean preservesReduction(Op fold) {
        for (int pos : positions) {
            for (int bit = 1; bit <= 128; bit <<= 1) {
                int mask = bit << pos;
                if (fold.fn.applyAsInt(0, mask) != mask || fold.fn.applyAsInt(mask, 0) != mask
                        || fold.fn.applyAsInt(mask, mask) != 0 || fold.fn.applyAsInt(0, 0) != 0)
                    return false;
            }
        }
        return true;
    }
}
