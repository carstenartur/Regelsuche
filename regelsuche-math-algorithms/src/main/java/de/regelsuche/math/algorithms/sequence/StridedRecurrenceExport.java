package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import static de.regelsuche.math.algorithms.sequence.LodaRecurrences.emit;

/** The residue selects a window of initial values. Each loop advances the corresponding subsequence. */
final class StridedRecurrenceExport {
    private StridedRecurrenceExport() {}

    static String export(CertifiedStridedRecurrences.Certificate proof, int first) {
        int stride = proof.stride();
        var out = new StringBuilder("#offset ").append(first).append('\n');
        if (first != 0) emit(out, "sub", 0, first);
        emit(out, "mov", 2, "$0");
        emit(out, "mod", 2, stride);
        emit(out, "div", 0, stride);
        var weights = proof.weights();
        for (int j = 0; j < weights.size(); j++) {
            initial(out, j + 5, proof.initial().subList(j*stride, (j+1)*stride));
        }
        out.append("lpb $0\n");
        emit(out, "sub", 0, 1);
        var groups = new LinkedHashMap<BigInteger, List<Integer>>();
        for (int j = 0; j < weights.size(); j++) {
            if (weights.get(j).signum() != 0)
                groups.computeIfAbsent(weights.get(j).abs(), ignored -> new ArrayList<>()).add(j);
        }
        boolean firstGroup = true;
        for (var group : groups.entrySet()) {
            int destination = firstGroup ? 1 : 3;
            var indices = group.getValue();
            int sign = weights.get(indices.getFirst()).signum();
            emit(out, "mov", destination, "$" + (5 + indices.getFirst()));
            for (int pos = 1; pos < indices.size(); pos++) {
                int j = indices.get(pos);
                emit(out, weights.get(j).signum() == sign ? "add" : "sub", destination, "$" + (5 + j));
            }
            var factor = firstGroup && sign < 0 ? group.getKey().negate() : group.getKey();
            if (!factor.equals(BigInteger.ONE)) emit(out, "mul", destination, factor);
            if (!firstGroup) emit(out, sign < 0 ? "sub" : "add", 1, "$3");
            firstGroup = false;
        }
        for (int j = 1; j < weights.size(); j++) emit(out, "mov", j + 4, "$" + (j + 5));
        emit(out, "mov", 4 + weights.size(), "$1");
        out.append("lpe\nmov $0,$5\n");
        return out.toString();
    }

    private static void initial(StringBuilder out, int register, List<BigInteger> seeds) {
        var base = seeds.getFirst();
        var step = seeds.get(1).subtract(base);
        boolean affine = true;
        for (int r = 2; r < seeds.size(); r++)
            if (!seeds.get(r).equals(base.add(step.multiply(BigInteger.valueOf(r))))) affine = false;
        if (affine && step.signum() != 0) {
            emit(out, "mov", register, "$2");
            if (!step.equals(BigInteger.ONE)) emit(out, "mul", register, step);
            if (base.signum() != 0) emit(out, "add", register, base);
            return;
        }
        emit(out, "mov", register, base);
        for (int r = 1; r < seeds.size(); r++) {
            var delta = seeds.get(r).subtract(base);
            if (delta.signum() == 0) continue;
            emit(out, "mov", 3, "$2");
            emit(out, "equ", 3, r);
            if (!delta.equals(BigInteger.ONE)) emit(out, "mul", 3, delta);
            emit(out, "add", register, "$3");
        }
    }

    // Rank certified alternatives on a fixed 256-index horizon. Native steps are measured separately.
    static long cost(String code, int stride) {
        int setup = 0, body = 0;
        boolean loop = false;
        for (String line : code.lines().toList()) {
            if (line.startsWith("#")) continue;
            if (line.startsWith("lpb ")) loop = true;
            if (loop) body++; else setup++;
            if (line.equals("lpe")) loop = false;
        }
        long total = 256L * setup;
        for (int i = 0; i < 256; i++) total += (1L + i / stride) * body;
        return total;
    }
}
