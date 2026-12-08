package de.regelsuche.math.algorithms.iteration;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/** Finds shared two-input XORs across the bit equations of one joint linear byte map. */
final class SharedByteXor {
    private SharedByteXor() {}

    /** Compile and evaluate the discovered circuit for all possible source bytes. */
    static int[] compile(int[] basis, int outputs) {
        var equations = new ArrayList<BitSet>();
        for (int bit = 0; bit < Byte.SIZE * outputs; bit++) {
            var terms = new BitSet();
            for (int input = 0; input < Byte.SIZE; input++) {
                if (((basis[input] >>> bit) & 1) != 0) terms.set(input);
            }
            equations.add(terms);
        }
        var gates = new ArrayList<int[]>();
        while (true) {
            int variables = Byte.SIZE + gates.size();
            int[] pair = bestPair(equations, variables);
            if (pair == null) break;
            gates.add(pair);
            for (BitSet terms : equations) {
                if (terms.get(pair[0]) && terms.get(pair[1])) {
                    terms.clear(pair[0]);
                    terms.clear(pair[1]);
                    terms.set(variables);
                }
            }
        }
        int[] products = new int[256];
        int[] wires = new int[Byte.SIZE + gates.size()];
        for (int value = 0; value < products.length; value++) {
            for (int bit = 0; bit < Byte.SIZE; bit++) wires[bit] = (value >>> bit) & 1;
            for (int i = 0; i < gates.size(); i++) {
                int[] pair = gates.get(i);
                wires[Byte.SIZE + i] = wires[pair[0]] ^ wires[pair[1]];
            }
            for (int i = 0; i < equations.size(); i++) {
                int parity = 0;
                var terms = equations.get(i);
                for (int j = terms.nextSetBit(0); j >= 0; j = terms.nextSetBit(j + 1)) parity ^= wires[j];
                products[value] |= parity << i;
            }
        }
        return products;
    }

    private static int[] bestPair(List<BitSet> equations, int variables) {
        int[][] counts = new int[variables][variables];
        int best = 1;
        int[] pair = null;
        for (BitSet terms : equations) {
            for (int i = terms.nextSetBit(0); i >= 0; i = terms.nextSetBit(i + 1)) {
                for (int j = terms.nextSetBit(i + 1); j >= 0; j = terms.nextSetBit(j + 1)) {
                    int count = ++counts[i][j];
                    if (count > best) {
                        best = count;
                        pair = new int[]{i, j};
                    }
                }
            }
        }
        return pair;
    }
}
