package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;

/** Fits complete digit-transition tables with visible states or states inferred from descendant outputs. */
final class DigitSequenceAutomata {
    private DigitSequenceAutomata() {}

    static List<SequenceGenerators.Law> learn(int first, List<BigInteger> terms, GeneratorBudget budget) {
        if (first != 0) return List.of();
        var alphabet = new HashSet<BigInteger>();
        for (BigInteger term : terms) {
            budget.spend(1);
            alphabet.add(term);
            if (alphabet.size() > 8) return List.of();
        }
        var results = new LinkedHashSet<SequenceGenerators.Law>();
        for (int base = 2; base <= 4; base++) {
            for (int depth = 0; depth <= 2; depth++) {
                var law = infer(terms, base, depth, budget);
                if (law != null && law.generate(0, terms.size(), BigInteger.ZERO, budget).equals(terms)) {
                    results.add(law);
                }
            }
        }
        return List.copyOf(results);
    }

    private static Automaton infer(List<BigInteger> terms, int base, int depth, GeneratorBudget budget) {
        int block = switch (depth) { case 0 -> 1; case 1 -> base; default -> base * base; };
        int nodes = terms.size() / block;
        if (nodes < 2 * base) return null;
        budget.buffer(nodes);
        var nodeState = new int[nodes];
        var labels = new HashMap<List<BigInteger>, Integer>();
        var outputs = new ArrayList<BigInteger>();
        for (int n = 0; n < nodes; n++) {
            var signature = new ArrayList<BigInteger>();
            for (int width = 1; width <= block; width *= base) {
                budget.spend(width);
                signature.addAll(terms.subList(n * width, (n + 1) * width));
            }
            Integer state = labels.putIfAbsent(signature, labels.size());
            if (state == null) {
                state = outputs.size();
                outputs.add(terms.get(n));
                // Every state needs two independent observations of each digit transition.
                if ((long) outputs.size() * base * 2 > nodes) return null;
            }
            nodeState[n] = state;
        }
        return transitions(base, nodeState, outputs, budget);
    }

    private static Automaton transitions(int base, int[] states, List<BigInteger> outputs, GeneratorBudget budget) {
        int size = outputs.size() * base;
        budget.buffer(size);
        budget.buffer(size);
        var target = new int[size];
        var support = new int[size];
        Arrays.fill(target, -1);
        for (int n = 0; n < states.length; n++) {
            budget.spend(1);
            int key = states[n / base] * base + n % base;
            if (target[key] != -1 && target[key] != states[n]) return null;
            target[key] = states[n];
            support[key]++;
        }
        for (int count : support) if (count < 2) return null;
        return new Automaton(base, List.copyOf(outputs), Arrays.stream(target).boxed().toList());
    }

    private record Automaton(int base, List<BigInteger> outputs, List<Integer> targets) implements SequenceGenerators.Law {
        @Override public SequenceGenerators.Family family() { return SequenceGenerators.Family.DIGIT_AUTOMATON; }
        @Override public String description() {
            return "digit(base=" + base + ",initial=0,outputs=" + outputs + ",rowMajorTransitions=" + targets + ")";
        }
        @Override public List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget) {
            budget.buffer(count);
            var values = new ArrayList<BigInteger>(count);
            for (long index = start; index < start + count; index++) {
                long place = 1;
                while (place <= index / base) { budget.spend(1); place *= base; }
                int state = 0;
                for (; place > 0; place /= base) {
                    budget.spend(1);
                    int digit = (int) ((index / place) % base);
                    state = targets.get(state * base + digit);
                }
                values.add(outputs.get(state));
            }
            return values;
        }
    }
}
