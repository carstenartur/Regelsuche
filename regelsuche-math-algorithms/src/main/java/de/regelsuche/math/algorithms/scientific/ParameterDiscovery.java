package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.IntStream;

/** Greedy grammar compression on a topologically sorted, already shared program.
 * Fuse repeated operator pairs only across single-use edges. Leaves (including
 * exact coefficients) stay in the caller. No reassociation or numerical fitting. */
final class ParameterDiscovery {
    private static final String STAGE = "abstract";
    private record Symbol(ScientificFormula.Op op, String name, int arity) {
        String apply(List<String> terms) {
            if (op == null || arity == 1) return name + "(" + String.join(", ", terms) + ")";
            String sign = op == ScientificFormula.Op.POWER ? "^" : op.symbol;
            return "(" + terms.getFirst() + " " + sign + " " + terms.getLast() + ")";
        }
    }

    private record Pattern(Symbol outer, int position, Symbol inner) {
        int arity() { return outer.arity + inner.arity - 1; }

        String definition(String name) {
            var params = IntStream.range(0, arity()).mapToObj(i -> "p" + i).toList();
            var args = new ArrayList<>(params);
            var nested = args.subList(position, position + inner.arity);
            String call = inner.apply(nested);
            nested.clear();
            args.add(position, call);
            return "  def " + name + " (" + String.join(" ", params) + " : Real) : Real := " + outer.apply(args) + "\n";
        }
    }

    private record Call(Symbol symbol, int[] args) {}
    private record Match(Pattern pattern, List<Integer> sites, int gain) {}
    private final Call[] calls;
    private final int[] uses;
    private final java.util.BitSet fused = new java.util.BitSet();
    private final StringBuilder definitions = new StringBuilder();

    private ParameterDiscovery(SharedFormula dag) {
        calls = new Call[dag.nodes()];
        uses = new int[calls.length];
        int i = 0;
        for (var slot : dag.slots()) {
            var op = slot.op();
            if (op != null) {
                int[] args = op.symbol.equals(op.key) ? new int[]{slot.left()} : new int[]{slot.left(), slot.right()};
                calls[i] = new Call(new Symbol(op, op.key, args.length), args);
                for (int arg : args) uses[arg]++;
            }
            i++;
        }
    }

    private Match best(EquationSearchDeadline clock) {
        var groups = new LinkedHashMap<Pattern, List<Integer>>();
        for (int i = 0; i < calls.length; i++) {
            var outer = calls[i];
            if (outer == null) continue;
            for (int p = 0; p < outer.args.length; p++) {
                int child = outer.args[p];
                if (uses[child] != 1 || calls[child] == null) continue;
                var pattern = new Pattern(outer.symbol, p, calls[child].symbol);
                if (pattern.arity() <= 8) groups.computeIfAbsent(pattern, k -> new ArrayList<>()).add(i);
            }
        }
        Match best = null;
        for (var group : groups.entrySet()) {
            var pattern = group.getKey();
            // Each site removes two graph symbols, but only one when a single-use
            // binding would be inlined anyway. Charge the full declaration in both cases.
            int overhead = 3 + 2 * pattern.arity();
            if (group.getValue().size() <= overhead) continue;
            if (clock.stopRequested()) break;
            var used = new java.util.BitSet();
            var sites = new ArrayList<Integer>();
            for (int i : group.getValue()) {
                int child = calls[i].args[pattern.position];
                if (used.get(child)) continue;
                used.set(i);
                sites.add(i);
            }
            int gain = sites.size() - overhead;
            if (gain > 0 && (best == null || gain > best.gain)) best = new Match(pattern, sites, gain);
        }
        return best;
    }

    private void replace(Match match, String name) {
        var pattern = match.pattern;
        definitions.append(pattern.definition(name));
        var symbol = new Symbol(null, name, pattern.arity());
        for (int i : match.sites) {
            int[] outer = calls[i].args;
            int p = pattern.position;
            int child = outer[p];
            int[] inner = calls[child].args;
            int[] args = new int[symbol.arity];
            System.arraycopy(outer, 0, args, 0, p);
            System.arraycopy(inner, 0, args, p, inner.length);
            System.arraycopy(outer, p + 1, args, p + inner.length, outer.length - p - 1);
            // The operands move once, so their reference counts are invariant.
            calls[child] = null;
            fused.set(child);
            calls[i] = new Call(symbol, args);
        }
    }

    private String source(SharedFormula dag) {
        var substitutions = new LinkedHashMap<Integer, String>();
        for (int i = 0; i < calls.length; i++) {
            var call = calls[i];
            if (call != null && call.symbol.op == null) {
                substitutions.put(i, call.symbol.apply(Arrays.stream(call.args).mapToObj(a -> "t" + a).toList()));
            }
        }
        return dag.source(definitions.toString(), substitutions, fused);
    }

    static String discover(ScientificFormula f, EquationSearchDeadline clock) {
        if (f.portableTree().isEmpty() || f.depth() > 128 || f.operationCount() > 8192) {
            SearchTrace.record(STAGE, "UNSUPPORTED", f, Double.NaN);
            return null;
        }
        var dag = SharedFormula.compile(f);
        String original = dag.source();
        var program = new ParameterDiscovery(dag);
        int gain = 0;
        int inlineGain = 0;
        for (int i = 0; i < 32 && !clock.stopRequested(); i++) {
            Match match = program.best(clock);
            if (match == null || clock.stopRequested()) break;
            program.replace(match, "f" + i);
            inlineGain += match.gain;
            gain += match.gain + match.sites.size();
            SearchTrace.record(STAGE + "/f" + i, "SITES", f, match.sites.size());
        }
        if (gain > 0 && !clock.stopRequested()) {
            String result = program.source(dag);
            if (result.length() < original.length()
                    && SearchFlow.parse(result).bindings().getFirst().formula().tree().equals(f.tree())
                    && !clock.stopRequested()) {
                SearchTrace.record(STAGE, "SAVED_INLINE_SYMBOLS", f, inlineGain);
                SearchTrace.record(STAGE, "SAVED_SYMBOLS", f, gain);
                return result;
            }
        }
        SearchTrace.record(STAGE, clock.stopRequested() ? "BUDGET" : "NO_REDUCTION", f, 0);
        return null;
    }
}
