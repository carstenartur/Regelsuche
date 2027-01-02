package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** Immutable continuation of a full-data fit. The caller owns the row binding. */
record ScriptArchive(FormulaLeaders leaders, List<TermSearch.Basis> bases, RegionCompression.State compression) {
    private static final SearchFlow.Engine ENGINE = new SearchFlow.Engine(FormulaLanguage.unrestricted(), Integer.MAX_VALUE);

    ScriptArchive {
        bases = List.copyOf(bases);
    }

    static ScriptArchive offer(double[][] x, double[] y, ScientificFormula f) {
        var data = ENGINE.sample(x, y, false);
        var book = ENGINE.book(data, false);
        ENGINE.checkedOffer(book, data, "offer", f);
        if (book.isEmpty()) throw new IllegalArgumentException("Formula outside the domain or nonfinite score");
        if (SearchTrace.active()) SearchFlow.explain(book.snapshot());
        return new ScriptArchive(book.snapshot(), List.of(), new RegionCompression.State(Set.of(), null, null));
    }

    static ScriptArchive run(double[][] x, double[] y, ScriptArchive previous, SearchFlow.Step step,
                             EquationSearchDeadline total, TransferLibrary library) {
        var data = ENGINE.sample(x, y, step.operation() == SearchFlow.Operation.SYMBOLIC);
        if (previous != null && previous.leaders.entries().isEmpty())
            throw new IllegalArgumentException("Cannot continue an empty archive");
        var book = ENGINE.book(data, previous == null);
        var terms = ENGINE.terms(data, book);
        var compression = new RegionCompression(data, ENGINE.language(), ENGINE.operationLimit());
        if (previous != null) {
            book.resume(previous.leaders);
            // Each traced branch compares every retained entry against its own winner.
            if (SearchTrace.active()) previous.leaders.entries().forEach(SearchFlow::admit);
            previous.bases.forEach(terms::append);
            compression.resume(previous.compression);
        }
        ENGINE.execute(step, data, total, book, terms, compression, library);
        var retained = book.snapshot();
        if (SearchTrace.active()) SearchFlow.explain(retained);
        return new ScriptArchive(retained, terms.snapshot(), compression.snapshot());
    }

    /** A selection view cannot reintroduce a removed fit via an old basis or compression state. */
    ScriptArchive select(String command, String parameter) {
        var stream = leaders.entries().stream();
        var chosen = switch (command) {
            case "sort" -> stream.sorted(parameter.equals("error") ? FormulaLeaders.BY_ERROR : FormulaLeaders.BY_SIZE);
            case "top" -> stream.limit(Integer.parseInt(parameter));
            case "filter" -> {
                double maximum = Double.parseDouble(parameter);
                yield stream.filter(e -> e.knownRmse() <= maximum);
            }
            default -> throw new IllegalArgumentException(command);
        };
        double minimum = Double.POSITIVE_INFINITY;
        var rows = new ArrayList<FormulaLeaders.Entry>();
        for (var entry : chosen.toList()) {
            minimum = Math.min(minimum, entry.knownRmse());
            rows.add(withMinimum(entry, minimum));
        }
        return new ScriptArchive(new FormulaLeaders(rows), List.of(), new RegionCompression.State(Set.of(), null, null));
    }

    /** Merge branches on the same rows. A common prefix counts once, independent discoveries stay distinct. */
    ScriptArchive union(ScriptArchive other) {
        if (leaders.entries().isEmpty()) return other;
        if (other.leaders.entries().isEmpty()) return this;
        var rows = new ArrayList<>(leaders.entries());
        var combined = new ArrayList<>(bases);
        combined.addAll(additions(bases, other.bases));
        double minimum = rows.getLast().runningMinimum();
        // The running minimum changes with order. It is not part of the candidate's identity.
        var prior = new java.util.HashSet<FormulaLeaders.Entry>();
        for (var entry : rows) prior.add(withMinimum(entry, Double.NaN));
        for (var entry : other.leaders.entries()) {
            if (prior.contains(withMinimum(entry, Double.NaN))) continue;
            minimum = Math.min(minimum, entry.knownRmse());
            rows.add(withMinimum(entry, minimum));
        }
        var result = new FormulaLeaders(rows);
        var winner = result.bestKnown().orElseThrow().formula();
        return new ScriptArchive(result, combined, winner == compression.accepted() ? compression : other.compression);
    }

    private static FormulaLeaders.Entry withMinimum(FormulaLeaders.Entry entry, double minimum) {
        return new FormulaLeaders.Entry(entry.stage(), entry.formula(), entry.knownRmse(),
                entry.validationRmse(), entry.stress(), minimum);
    }

    private static <T> List<T> additions(List<T> left, List<T> right) {
        var shared = Collections.newSetFromMap(new IdentityHashMap<T, Boolean>());
        shared.addAll(left);
        return right.stream().filter(e -> !shared.contains(e)).toList();
    }
}
