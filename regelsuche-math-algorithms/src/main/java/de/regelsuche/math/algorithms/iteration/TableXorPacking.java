package de.regelsuche.math.algorithms.iteration;

import de.regelsuche.ast.iteration.TableXorReduction;
import de.regelsuche.math.algorithms.iteration.TableXorLoopInterchange.Guard;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Conditional byte-lane packing of arbitrary lookup contributions, without field assumptions. */
public final class TableXorPacking {
    public static final int MAX_OUTPUTS = Integer.BYTES;
    private static final Set<Guard> REQUIRED = Set.copyOf(EnumSet.allOf(Guard.class));

    /** A layout for any positive output count at most shifts.size(), using its ordered prefix.
     * The frontend must establish that count bound and every guard, including the validity
     * of all lookup reads moved into preparation. No executable source is proved here.
     */
    public record Plan(TableXorReduction source, List<Integer> shifts, Set<Guard> guards) {
        public Plan {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(shifts, "shifts");
            // Bound even a list whose advertised size differs from its iterator.
            var bounded = new ArrayList<Integer>(MAX_OUTPUTS);
            for (Integer shift : shifts) {
                if (bounded.size() == MAX_OUTPUTS) throw new IllegalArgumentException("too many packed outputs");
                bounded.add(Objects.requireNonNull(shift, "shift"));
            }
            shifts = List.copyOf(bounded);
            guards = Set.copyOf(guards);
        }
    }

    private TableXorPacking() {}

    /** Propose one int containing the first one to four outputs, in source-output order. */
    public static Optional<Plan> plan(TableXorReduction source, int maximumOutputCount) {
        if (source == null || maximumOutputCount < 1 || maximumOutputCount > MAX_OUTPUTS) return Optional.empty();
        var shifts = new ArrayList<Integer>(maximumOutputCount);
        for (int output = 0; output < maximumOutputCount; output++) shifts.add(Byte.SIZE * output);
        return Optional.of(new Plan(source, shifts, REQUIRED));
    }

    /** Independently replay the layout, source binding and guards, without calling plan().
     * Disjoint byte projections and the bit-XOR truth table establish the identity for
     * arbitrary bytes and every finite input count. In particular T[c][0] may be nonzero
     * and T[c][a XOR b] need not equal T[c][a] XOR T[c][b]. The maps are evaluated first.
     */
    public static boolean verify(TableXorReduction source, Plan plan) {
        if (source == null || plan == null || !source.equals(plan.source()) || !REQUIRED.equals(plan.guards())) return false;
        var shifts = plan.shifts();
        if (!verifyLayout(shifts)) return false;
        for (int output = 0; output < shifts.size(); output++) {
            if (!verifyByteProjection(shifts, output) || !verifyXorTruthTable(shifts.get(output))) return false;
        }
        return true;
    }

    private static boolean verifyLayout(List<Integer> shifts) {
        if (shifts.isEmpty() || shifts.size() > MAX_OUTPUTS) return false;
        int occupied = 0;
        for (int output = 0; output < shifts.size(); output++) {
            int shift = shifts.get(output);
            if (shift != output * Byte.SIZE) return false; // Also excludes Java's masked shift distances.
            int mask = 0xff << shift;
            if (Integer.bitCount(mask) != Byte.SIZE || (occupied & mask) != 0) return false;
            occupied |= mask;
        }
        return true;
    }

    private static boolean verifyByteProjection(List<Integer> shifts, int output) {
        int shift = shifts.get(output);
        // Exhaust each unsigned source byte, including the signed top int lane.
        for (int value = 0; value < 256; value++) {
            int packed = value << shift;
            for (int lane = 0; lane < shifts.size(); lane++) {
                int extracted = (packed >>> shifts.get(lane)) & 0xff;
                if (extracted != (lane == output ? value : 0)) return false;
            }
        }
        return true;
    }

    private static boolean verifyXorTruthTable(int shift) {
        // Each bit has all four XOR assignments. Distinct projected positions do
        // not interact, so this is a universal bitwise identity, not sampled data.
        for (int bit = 0; bit < Byte.SIZE; bit++) {
            for (int left = 0; left < 2; left++) {
                for (int right = 0; right < 2; right++) {
                    int packed = (left << (shift + bit)) ^ (right << (shift + bit));
                    if (((packed >>> shift) & 0xff) != ((left ^ right) << bit)) return false;
                }
            }
        }
        return true;
    }
}
