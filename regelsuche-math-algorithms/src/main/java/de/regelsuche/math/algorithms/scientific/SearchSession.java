package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.SearchScript.Instruction;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;

/** Single-threaded debugger. A step is one command, including all of its candidate events.
 * Only active execution consumes process CPU, not time at the debugger prompt. */
public final class SearchSession {
    static final LongSupplier CPU = clock();
    private final SearchScript script;
    private final double[][] x;
    private final TransferLibrary library;
    private final Map<String,Object> values = new LinkedHashMap<>();
    private int pc;
    private int iteration;
    private long spent;
    private Object result;
    private final SearchScript.Evidence evidence;

    private static LongSupplier clock() {
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean bean
                && bean.getProcessCpuTime() >= 0) return bean::getProcessCpuTime;
        throw new UnsupportedOperationException("process CPU clock unavailable");
    }

    SearchSession(SearchScript script, double[][] x, double[] y, TransferLibrary library, SearchScript.Evidence evidence) {
        long start = CPU.getAsLong();
        this.script = script;
        this.library = Objects.requireNonNull(library);
        this.evidence = evidence;
        checkInputs(script, x, evidence);
        if (x.length != y.length) throw new IllegalArgumentException("Expected paired rows");
        this.x = Arrays.stream(x).map(double[]::clone).toArray(double[][]::new);
        for (var row : this.x) {
            if (row.length != x[0].length || row.length == 0) throw new IllegalArgumentException("Invalid width");
            for (double v : row) finite(v);
        }
        for (double v : y) finite(v);
        if (x.length > 0) values.put("data", y.clone());
        spent = CPU.getAsLong() - start;
    }

    private static void checkInputs(SearchScript script, double[][] x, SearchScript.Evidence evidence) {
        if (x.length == 0 && (evidence != null || script.needsData()))
            throw new IllegalArgumentException("Expected paired rows");
        if (evidence != null) {
            if (evidence.radii.length != x.length) throw new IllegalArgumentException("Expected one radius per row");
            for (double v : evidence.radii) CoefficientMeasurement.checkError(v);
            FormulaValidation.validate(evidence.probes, evidence.uncertainty, x[0].length);
        } else if (script.needsEvidence()) {
            throw new IllegalArgumentException("Missing measurement radii and probes");
        }
    }

    private SearchSession(SearchScript script, Checkpoint snapshot) {
        this.script = script;
        pc = snapshot.prefix.size();
        iteration = snapshot.iteration;
        if (script.milliseconds() != snapshot.budget || script.instructions().size() <= snapshot.executed.size()
                || !script.instructions().subList(0, snapshot.executed.size()).equals(snapshot.executed))
            throw new IllegalArgumentException("Changed executed prefix or budget");
        x = snapshot.x;
        library = snapshot.library;
        evidence = snapshot.evidence;
        checkInputs(script, x, evidence);
        spent = snapshot.spent;
        values.putAll(snapshot.values);
    }

    /** In-memory snapshots share immutable values, including non-portable evaluators. */
    public static final class Checkpoint {
        final long budget;
        final List<Instruction> prefix;
        final List<Instruction> executed;
        final int iteration;
        final double[][] x;
        final TransferLibrary library;
        final SearchScript.Evidence evidence;
        final Map<String,Object> values;
        final long spent;

        Checkpoint(SearchSession session) {
            budget = session.script.milliseconds();
            prefix = List.copyOf(session.script.instructions().subList(0, session.pc));
            iteration = session.iteration;
            // After a back edge even the remainder of this loop has already executed.
            executed = iteration == 0 ? prefix :
                    List.copyOf(session.script.instructions().subList(0, session.loopEnd() + 1));
            x = session.x;
            library = session.library;
            evidence = session.evidence;
            values = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(session.values));
            spent = session.spent;
        }

        public SearchSession resume(SearchScript target) { return new SearchSession(target, this); }
    }

    /** Local binary checkpoint including training data. Native evaluators stay in memory. */
    public byte[] save() throws java.io.IOException {
        return ScriptState.encode(checkpoint());
    }

    /** Restore a trusted local checkpoint, allowing edits to the unexecuted suffix. */
    public static SearchSession restore(SearchScript target, byte[] bytes) throws java.io.IOException {
        var state = ScriptState.decode(target, bytes);
        var session = target.debug(state.x(), (double[]) state.values().getOrDefault("data", new double[0]),
                state.library(), state.evidence());
        session.values.clear();
        session.values.putAll(state.values());
        session.pc = state.position();
        session.iteration = state.iteration();
        session.spent = state.spent();
        return session;
    }

    public Checkpoint checkpoint() {
        if (result != null) throw new IllegalStateException("Already returned");
        return new Checkpoint(this);
    }

    /** Zero-based index of the current formula in an archive iteration. */
    public int iteration() { return iteration; }
    public long spentNanos() { return spent; }
    public long remainingNanos() { return Math.max(0, script.milliseconds() * 1_000_000L - spent); }
    public Optional<Instruction> next() {
        return result == null ? Optional.of(script.instructions().get(pc)) : Optional.empty();
    }
    public Optional<ScientificFormula> result() { return result instanceof ScientificFormula f ? Optional.of(f) : Optional.empty(); }
    public Optional<Object> output() { return Optional.ofNullable(result); }
    public List<String> names() { return List.copyOf(values.keySet()); }

    /** A fresh vector for a prediction, residual or target column. Archives expose only immutable scores. */
    public Object inspect(String name) {
        return switch (values.get(name)) {
            case null -> throw new IllegalArgumentException("Unavailable: " + name);
            case double[] v -> v.clone();
            case ScriptArchive a -> a.leaders();
            default -> values.get(name);
        };
    }

    /** A local SVG for the current binding. Names originate in the checked grammar. */
    public String plot(String name) {
        if (values.get(name) instanceof SearchScript.Series series) {
            double[] ys = series.coefficients().stream().mapToDouble(java.math.BigInteger::doubleValue).toArray();
            double[] xs = java.util.stream.IntStream.range(0, ys.length).asDoubleStream().toArray();
            return new ScriptPlot().draw(name, "Index n", xs, ys, "", new double[0]);
        }
        if (!(values.get(name) instanceof double[] v)) throw new IllegalArgumentException("Expected a visible series");
        var source = script.instructions().subList(0, pc).reversed().stream()
                .filter(i -> i.target().equals(name)).findFirst().orElse(null);
        int column = 0;
        String label = "";
        double[] reference = new double[0];
        if (source != null) {
            if (source.command().equals("inverse")) {
                column = Integer.parseInt(source.inputs().get(2));
                label = "Gemessene Eingabe";
                reference = inputColumn(column);
            } else if (source.command().equals("apply") || source.command().equals("predict")) {
                label = source.inputs().getFirst();
                reference = (double[]) values.get(label);
            }
        }
        return new ScriptPlot().draw(name, "Eingabe x" + column, inputColumn(column), v, label, reference);
    }

    private double[] inputColumn(int column) {
        return Arrays.stream(x).mapToDouble(row -> row[column]).toArray();
    }

    /** Stops after an explicit breakpoint or immediately before a requested source line.
     * Step once to leave a source breakpoint. */
    public void runUntil(Set<Integer> lines) {
        while (result == null && !lines.contains(script.instructions().get(pc).line())) {
            if (step().command().equals("breakpoint")) break;
        }
    }

    public ScientificFormula finish() {
        if (script.resultType() != SearchScript.Type.Formula) throw new IllegalStateException("Use run() for " + script.resultType());
        return (ScientificFormula) run();
    }

    /** Return the declared Formula, Validation report or exact Series. */
    public Object run() {
        while (result == null) step();
        return result;
    }

    public Instruction step() { return stepWithin(null); }

    Instruction stepWithin(EquationSearchDeadline concurrent) {
        var instruction = next().orElseThrow(() -> new IllegalStateException("Already returned"));
        long start = CPU.getAsLong();
        try {
            var limit = new EquationSearchDeadline(remainingNanos(), CPU, concurrent);
            if (limit.stopRequested()) throw new IllegalStateException("Budget exhausted at line " + instruction.line());
            SearchResources.within(Long.MAX_VALUE, () -> {
                execute(instruction, limit);
                return true;
            });
            pc++;
            return instruction;
        } finally {
            spent += CPU.getAsLong() - start;
        }
    }

    private int loopEnd() {
        int end = pc;
        while (!script.instructions().get(end).command().equals("end")) end++;
        return end;
    }

    private List<FormulaLeaders.Entry> candidates(Instruction start) {
        return ((ScriptArchive) values.get(start.inputs().getFirst())).leaders().entries();
    }

    private void endLoop(int start) {
        var code = script.instructions();
        for (var local : code.subList(start, pc)) values.remove(local.target());
        if (++iteration < candidates(code.get(start)).size()) pc = start - 1;
        else iteration = 0;
    }

    private void execute(Instruction i, EquationSearchDeadline limit) {
        switch (i.command()) {
            case "return" -> result = values.get(i.inputs().getFirst());
            case "for" -> {
                var entries = candidates(i);
                if (entries.isEmpty()) pc = loopEnd();
                else values.put(i.target(), entries.get(iteration).formula());
            }
            case "end" -> endLoop(Integer.parseInt(i.inputs().getFirst()));
            case "watch", "plot" -> {
                var value = values.get(i.inputs().getFirst());
                SearchTrace.record("watch/" + i.inputs().getFirst(), "WATCH",
                        value instanceof ScientificFormula f ? f : null, value instanceof Double d ? d : Double.NaN);
            }
            case "breakpoint" -> { }
            default -> values.put(i.target(), evaluate(i, limit));
        }
    }

    private Object evaluate(Instruction i, EquationSearchDeadline limit) {
        var left = values.get(i.inputs().getFirst());
        if (i.milliseconds() > 0) requireComplete((double[])values.get(i.dataset()));
        else if (left instanceof double[] data && !i.command().equals("inverse")) requireComplete(data);
        if (i.milliseconds() > 0) {
            var op = SearchFlow.Operation.valueOf(i.command().toUpperCase(Locale.ROOT));
            var step = new SearchFlow.Step(op, i.milliseconds());
            return ScriptArchive.run(x, (double[]) values.get(i.dataset()),
                    left instanceof ScriptArchive a ? a : null, step, limit, library);
        }
        var right = values.get(i.inputs().getLast());
        return switch (i.command()) {
            case "validate", "accepted", "graphs", "trees", "thermal", "reservoir" -> research(i, left, limit);
            case "sort", "top", "filter" -> ((ScriptArchive) left).select(i.command(), i.inputs().getLast());
            case "best" -> ((ScriptArchive) left).leaders().bestKnown().orElseThrow(SearchSession::empty).formula();
            case "simplest" -> ((ScriptArchive) left).leaders().simplest().orElseThrow(SearchSession::empty).formula();
            case "union" -> ((ScriptArchive) left).union((ScriptArchive) right);
            case "add" -> ((ScientificFormula) left).add((ScientificFormula) right);
            case "offer" -> ScriptArchive.offer(x, (double[]) left, (ScientificFormula) right);
            case "rmse" -> finite(FormulaError.measure((ScientificFormula) right, x, (double[]) left, v -> v).rmse());
            case "inverse" -> ScriptInverse.solve(x, (double[]) left, (ScientificFormula) values.get(i.inputs().get(1)), i.inputs(), limit);
            case "apply", "predict", "residuals" -> vector((double[]) left, (ScientificFormula) right, i.command().equals("residuals"), limit);
            default -> throw new AssertionError(i.command());
        };
    }

    private Object research(Instruction i, Object value, EquationSearchDeadline limit) {
        Runnable guard = () -> {
            if (limit.stopRequested()) throw new IllegalStateException("Budget exhausted at line " + i.line());
        };
        return switch (i.command()) {
            case "validate" -> FormulaValidation.check(((ScriptArchive)value).leaders().entries().stream()
                    .map(FormulaLeaders.Entry::formula).toList(), x, (double[])values.get("data"), evidence.radii,
                    evidence.probes, evidence.uncertainty, limit);
            case "accepted" -> {
                var report = (FormulaValidation.Report) value;
                yield report.formula().orElseThrow(() -> new IllegalArgumentException("No accepted model: " + report.status()));
            }
            case "reservoir" -> BalancedFlows.reservoir(x, (double[])value, guard);
            case "thermal" -> BalancedFlows.thermal(x, (double[])value, guard);
            case "graphs" -> new SearchScript.Series(ImplicitSeries.planarSquares(Integer.parseInt(i.inputs().getFirst()), guard));
            case "trees" -> new SearchScript.Series(ImplicitSeries.rootedTrees(Integer.parseInt(i.inputs().getFirst()), guard));
            default -> throw new AssertionError(i.command());
        };
    }

    private static IllegalArgumentException empty() { return new IllegalArgumentException("No matching candidates"); }

    private static void requireComplete(double[] data) {
        for (double value : data) if (!Double.isFinite(value))
            throw new IllegalArgumentException("Missing inverse values. Inspect the interval before fitting.");
    }

    private double[] vector(double[] y, ScientificFormula f, boolean residual, EquationSearchDeadline limit) {
        double[] out = new double[y.length];
        for (int j = 0; j < out.length; j++) {
            if (limit.stopRequested()) throw new IllegalStateException("Budget exhausted");
            double prediction = f.applyAsDouble(x[j]);
            out[j] = finite(residual ? y[j] - prediction : prediction);
        }
        return out;
    }

    private static double finite(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Nonfinite value");
        return value;
    }
}
