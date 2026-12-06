package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static de.regelsuche.math.algorithms.sequence.LodaRecurrences.emit;

/** Fits an independent low-degree difference law or integer affine step in each residue class. */
final class InterleavedSequences {
    private InterleavedSequences() {}

    static List<SequenceGenerators.Law> learn(int first, List<BigInteger> training, int validation,
                                              GeneratorBudget budget) {
        var laws = new ArrayList<SequenceGenerators.Law>();
        for (int period = 2; period <= Math.min(4, validation) && training.size() >= 4 * period; period++) {
            var lanes = new ArrayList<Lane>();
            for (int residue = 0; residue < period; residue++) {
                var terms = new ArrayList<BigInteger>();
                for (int i = residue; i < training.size(); i += period) terms.add(training.get(i));
                budget.buffer(terms.size());
                var lane = fit(terms, budget);
                if (lane == null) break;
                lanes.add(lane);
            }
            if (lanes.size() == period) laws.add(new Model(first, training.size(), List.copyOf(lanes)));
        }
        return laws;
    }

    private static Lane fit(List<BigInteger> terms, GeneratorBudget budget) {
        List<BigInteger> row = terms;
        var last = new ArrayList<BigInteger>();
        for (int degree = 0; degree <= 3 && row.size() >= 4; degree++) {
            last.add(row.getLast());
            budget.spend(row.size());
            if (row.stream().allMatch(row.getFirst()::equals)) {
                return new Lane(List.copyOf(last), BigInteger.ONE, BigInteger.ZERO);
            }
            var diff = new ArrayList<BigInteger>();
            for (int i = 1; i < row.size(); i++) diff.add(budget.check(row.get(i).subtract(row.get(i - 1))));
            row = diff;
        }
        if (terms.size() < 5) return null;
        BigInteger initial = budget.check(terms.get(1).subtract(terms.getFirst()));
        if (initial.signum() == 0) return null;
        var ratio = budget.check(terms.get(2).subtract(terms.get(1))).divideAndRemainder(initial);
        if (ratio[1].signum() != 0) return null;
        var multiplier = ratio[0];
        var bias = budget.check(terms.get(1).subtract(budget.check(terms.getFirst().multiply(multiplier))));
        var step = new Lane(List.of(terms.getLast()), multiplier, bias);
        for (int i = 2; i < terms.size(); i++) {
            if (!step.top(terms.get(i - 1), budget).equals(terms.get(i))) return null;
        }
        return step;
    }

    // Last backward differences fix the polynomial; an affine lane uses a single evolving value.
    private record Lane(List<BigInteger> differences, BigInteger multiplier, BigInteger bias) {
        BigInteger top(BigInteger value, GeneratorBudget budget) {
            return budget.check(budget.check(value.multiply(multiplier)).add(bias));
        }

        Optional<BigInteger> periodicSuccessor(BigInteger seed) {
            // Degree zero and integer affine involutions are the only periodic lanes fitted here.
            if (differences.size() != 1) return Optional.empty();
            if (multiplier.equals(BigInteger.ONE.negate())) return Optional.of(bias.subtract(seed));
            if (multiplier.equals(BigInteger.ONE) && bias.signum() == 0) return Optional.of(seed);
            return Optional.empty();
        }

        void emitSteps(StringBuilder output, BigInteger seed) {
            if (differences.size() == 1 && multiplier.equals(BigInteger.ONE.negate())) {
                // x -> bias - x is an involution. Select the other value at odd local indices.
                emit(output, "mod", 0, 2);
                emit(output, "mul", 0, bias.subtract(seed.shiftLeft(1)));
                emit(output, "add", 3, "$0");
                return;
            }
            if (differences.size() == 1 && multiplier.equals(BigInteger.ONE) && bias.signum() == 0) return;
            output.append("lpb $0\n");
            emit(output, "sub", 0, 1);
            for (int j = 1; j < differences.size(); j++) emit(output, "add", 2 + j, "$" + (3 + j));
            if (!multiplier.equals(BigInteger.ONE)) emit(output, "mul", 3, multiplier);
            if (bias.signum() != 0) emit(output, "add", 3, bias);
            output.append("lpe\n");
        }

        BigInteger next(List<BigInteger> state, GeneratorBudget budget) {
            int last = state.size() - 1;
            state.set(last, top(state.get(last), budget));
            for (int i = last - 1; i >= 0; i--) state.set(i, budget.check(state.get(i).add(state.get(i + 1))));
            return state.getFirst();
        }
    }

    private record Model(int first, int cut, List<Lane> lanes) implements SequenceGenerators.Law {
        public SequenceGenerators.Family family() { return SequenceGenerators.Family.INTERLEAVED; }
        public String description() { return "period=" + lanes.size() + ", origin=" + first + ", lanes=" + lanes; }

        public Optional<String> lodaProgram(List<BigInteger> observed) {
            var compact = periodicProgram(observed);
            return compact.isPresent() ? compact : Optional.of(residueProgram(observed));
        }

        private Optional<String> periodicProgram(List<BigInteger> observed) {
            var cycle = new ArrayList<>(observed.subList(0, lanes.size()));
            for (int residue = 0; residue < lanes.size(); residue++) {
                var next = lanes.get(residue).periodicSuccessor(cycle.get(residue));
                if (next.isEmpty()) return Optional.empty();
                cycle.add(next.get());
            }
            return PeriodicLodaExport.encode(first, cycle);
        }

        private String residueProgram(List<BigInteger> observed) {
            var output = new StringBuilder("#offset ").append(first).append('\n');
            if (first != 0) emit(output, "sub", 0, first);
            emit(output, "mov", 1, "$0");
            emit(output, "mod", 1, lanes.size());
            emit(output, "div", 0, lanes.size());
            for (int residue = 0; residue < lanes.size(); residue++) {
                emit(output, "mov", 2, "$1");
                emit(output, "equ", 2, residue);
                output.append("lpb $2\n");
                emit(output, "mov", 2, 0);
                Lane lane = lanes.get(residue);
                var row = new ArrayList<BigInteger>();
                for (int k = 0; k < lane.differences().size(); k++) row.add(observed.get(residue + k * lanes.size()));
                // The forward differences at the first observation generate every term, including the seeds.
                for (int k = 0; !row.isEmpty(); k++) {
                    emit(output, "mov", 3 + k, row.getFirst());
                    for (int j = 0; j + 1 < row.size(); j++) row.set(j, row.get(j + 1).subtract(row.get(j)));
                    row.removeLast();
                }
                lane.emitSteps(output, observed.get(residue));
                output.append("lpe\n");
            }
            return output.append("mov $0,$3\n").toString();
        }

        public List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget) {
            var states = lanes.stream().map(l -> new ArrayList<>(l.differences())).toList();
            var result = new ArrayList<BigInteger>(count);
            for (long i = (long) first + cut; i < start + count; i++) {
                int lane = (int) ((i - first) % lanes.size());
                var term = lanes.get(lane).next(states.get(lane), budget);
                if (i >= start) result.add(term);
            }
            return result;
        }
    }
}
