package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Study;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;


/**
 * Descriptive fitting on all supplied labels. See SearchProgram for syntax.
 * Each subsequent line names one operation and its process CPU slice in ms.
 * Operations run in written order, at most once each. The overall limit includes
 * refits and scoring. Deadlines stop generation. Finalizing previously scored
 * candidates is mandatory. REFIT removes shrinkage from active adaptive bases.
 * COMBINE fits across them. EXPAND searches a polynomial basis, also mixed with
 * adaptive terms when present. PARTITION grows piecewise constant models.
 * SHARE, MERGE and LOCAL cumulatively simplify the current winner on the given rows.
 * They may change values between observations. An optional direct-operation limit
 * applies at admission to the flow archive, including imported candidates.
 * Individual generators may have their own search budgets. Never use these scores as forecasts.
 */
public record SearchFlow(long milliseconds, List<Step> steps, FormulaLanguage language, List<Binding> bindings,
                         int operationLimit) {
    public SearchFlow(long milliseconds, List<Step> steps, FormulaLanguage language, List<Binding> bindings) {
        this(milliseconds, steps, language, bindings, Integer.MAX_VALUE);
    }

    public record Binding(String name, ScientificFormula formula, boolean watch) {
        public Binding {
            java.util.Objects.requireNonNull(name);
            formula = formula.shared();
        }
    }

    public SearchFlow(long milliseconds, List<Step> steps) {
        this(milliseconds, steps, FormulaLanguage.unrestricted(), List.of());
    }

    public SearchFlow withOperators(Set<FormulaOperator> operators) {
        return new SearchFlow(milliseconds, steps, new FormulaLanguage(operators, Set.of(), Set.of()), bindings, operationLimit);
    }

    public enum Operation { ADAPTIVE, STRUCTURE, LEARNED, SYMBOLIC, REFIT, COMBINE, EXPAND, POLYNOMIAL, PARTITION, SHARE, MERGE, LOCAL, TRANSFER, REWRITE, ABSTRACT;
        boolean compression() { return this == SHARE || this == MERGE || this == LOCAL; }
    }
    public record Step(Operation operation, long milliseconds) {
        public Step {
            java.util.Objects.requireNonNull(operation);
            checkTime(milliseconds);
        }
    }

    private static void checkTime(long ms) {
        if (ms <= 0 || ms > 3_600_000) throw new IllegalArgumentException("Expected 1..3600000 CPU ms");
    }

    public SearchFlow {
        checkTime(milliseconds);
        if (operationLimit < 1) throw new IllegalArgumentException("Expected a positive operation limit");
        steps = List.copyOf(steps);
        bindings = List.copyOf(bindings);
        java.util.Objects.requireNonNull(language);
        if (steps.isEmpty() && bindings.stream().allMatch(Binding::watch)) throw new IllegalArgumentException("Missing operation");
        var seen = EnumSet.noneOf(Operation.class);
        for (Step step : steps) {
            if (seen.contains(Operation.ABSTRACT)) throw new IllegalArgumentException("abstract must run last");
            if (needsBasis(step.operation) && !seen.contains(Operation.ADAPTIVE))
                throw new IllegalArgumentException(step.operation + " requires a preceding adaptive step");
            if (!seen.add(step.operation)) throw new IllegalArgumentException("Repeated " + step.operation);
        }
    }

    static boolean needsBasis(Operation op) {
        return op == Operation.REFIT || op == Operation.COMBINE;
    }

    /** Optional caller policy for direct operations in each admitted formula. */
    public SearchFlow withOperationLimit(int limit) {
        return new SearchFlow(milliseconds,steps,language,bindings,limit);
    }

    public static SearchFlow parse(String source) {
        return SearchProgram.parse(source);
    }

    /** Preserve any earlier source of terms, including the optional mixed dictionary for EXPAND. */
    public SearchFlow only(Operation operation) {
        Step adaptive = null;
        Step partition = null;
        for (Step step : steps) {
            if (step.operation == operation) {
                if (operation == Operation.ABSTRACT) return this;
                if (operation.compression() && partition != null)
                    return new SearchFlow(milliseconds, List.of(partition, step), language, bindings, operationLimit);
                boolean usesTerms = needsBasis(operation) || operation == Operation.EXPAND;
                return new SearchFlow(milliseconds, usesTerms && adaptive != null
                        ? List.of(adaptive, step) : List.of(step), language, bindings, operationLimit);
            }
            if (step.operation == Operation.PARTITION) partition = step;
            if (step.operation == Operation.ADAPTIVE) adaptive = step;
        }
        throw new IllegalArgumentException("Absent operation");
    }

    /** Predictive alternative to descriptive fitting. See {@link StructureValidation} for budget and eligibility. */
    public StructureValidation.Result validateStructures(double[][] x, double[] y, TransferLibrary library) {
        return StructureValidation.select(this,x,y,library);
    }

    public FormulaLeaders fit(double[][] x, double[] y) {
        return fit(x, y, TransferLibrary.empty());
    }

    public FormulaLeaders fit(double[][] x, double[] y, TransferLibrary library) {
        return SearchResources.within(Long.MAX_VALUE,
                () -> fit(x, y, new Engine(language, operationLimit).search(milliseconds).budget().start(), library));
    }

    FormulaLeaders fit(double[][] x, double[] y, EquationSearchDeadline total) {
        return fit(x,y,total,TransferLibrary.empty());
    }

    private FormulaLeaders fit(double[][] x, double[] y, EquationSearchDeadline total, TransferLibrary library) {
        var engine = new Engine(language, operationLimit);
        var data = engine.sample(x, y, steps.stream().anyMatch(s -> s.operation == Operation.SYMBOLIC));
        var book = engine.book(data, true);
        for (var binding : bindings) {
            var f = binding.formula();
            String stage = (binding.watch() ? "watch/" : "offer/") + binding.name();
            if (SharedFormula.compile(f).width() > x[0].length) throw new IllegalArgumentException("Unknown column");
            if (binding.watch()) SearchTrace.record(stage, "WATCH", f, Double.NaN);
            else if (total.stopRequested()) SearchTrace.record(stage, "SKIPPED", f, Double.NaN);
            else if (f.directOperationCount() > operationLimit) SearchTrace.record(stage, "OPERATION_LIMIT", f, f.directOperationCount());
            else if (!data.domain().accepts(f, operationLimit)) SearchTrace.record(stage, "DOMAIN", f, Double.NaN);
            else admit(book.offer(stage, f, Double.NaN));
        }
        var terms = engine.terms(data, book);
        var compression = new RegionCompression(data, language, operationLimit);
        for (var step : steps) engine.execute(step, data, total, book, terms, compression, library);
        if (SearchResources.exhausted()) SearchTrace.record("resources","ALLOCATION_LIMIT",null,SearchResources.remaining());
        var leaders = book.snapshot();
        if (SearchTrace.active()) explain(leaders);
        return leaders;
    }

    static void admit(FormulaLeaders.Entry e) {
        if (e != null) SearchTrace.record("flow/" + e.stage(), "ADMITTED", e.formula(), e.knownRmse());
    }

    /** One implementation for sequential plans and independently resumable script operations. */
    record Engine(FormulaLanguage language, int operationLimit) {
        private ScientificSearch search(long ms) {
            return ScientificSearch.builder().profile(SearchProfile.SYMBOLIC_REGRESSION)
                    .allowedOperators(language.allowedOperators()).preferredOperators(language.preferredOperators())
                    .allowedConstants(language.allowedConstants()).cpuBudget(Duration.ofMillis(ms)).cpuScope(SearchBudget.CpuScope.PROCESS).build();
        }

        Sample sample(double[][] x, double[] y, boolean symbolic) {
            if (x.length == 0 || x.length != y.length) throw new IllegalArgumentException("Expected paired rows");
            if (x.length < 8 && symbolic)
                throw new IllegalArgumentException("Symbolic search requires at least eight observations");
            for (int i = 0; i < x.length; i++) {
                if (x[i].length != x[0].length || !Double.isFinite(y[i])) throw new IllegalArgumentException("Invalid row");
            }
            var box = ExactReplay.bounds(x);
            return new Sample(x, y, new Domain(box.lo(), box.hi()));
        }

        FormulaLeaders.Book book(Sample data, boolean fallback) {
            var x = data.x();
            var y = data.y();
            var book = new FormulaLeaders.Book(x, y, data.domain(), v -> v, language,operationLimit);
            if (fallback) admit(book.offer("mean", ScientificFormula.literal(Arrays.stream(y).average().orElseThrow()), Double.NaN));
            return book;
        }

        TermSearch terms(Sample data, FormulaLeaders.Book book) {
            return new TermSearch(data, (name, f) -> admit(book.offer(name, f, Double.NaN)));
        }

        void checkedOffer(FormulaLeaders.Book book, Sample data, String name, ScientificFormula f) {
            if (!language.allows(f)) SearchTrace.record(name,"LANGUAGE",f,Double.NaN);
            else if (f.directOperationCount() > operationLimit) SearchTrace.record(name,"OPERATION_LIMIT",f,f.directOperationCount());
            else if (!data.domain().accepts(f,operationLimit)) SearchTrace.record(name,"DOMAIN",f,Double.NaN);
            else admit(book.offer(name,f,Double.NaN));
        }

        void execute(Step step, Sample data, EquationSearchDeadline total,
                     FormulaLeaders.Book book, TermSearch terms, RegionCompression compression, TransferLibrary library) {
            String stage = "flow/" + step.operation;
            if (total.stopRequested()) {
                SearchTrace.record(stage, "SKIPPED", null, Double.NaN);
                return;
            }
            SearchTrace.record(stage, "START", null, Double.NaN);
            var profile = search(step.milliseconds);
            var slice = profile.budget().start(total);
            switch (step.operation) {
                case ADAPTIVE -> {
                    var study = new Study(data, slice);
                    AdaptiveFormulaSearch.populate(study, data.y(), 3);
                    // Full-sample recipes already contain their cached fits.
                    study.refits(study.ranked(), () -> false, (s, f) -> admit(book.offer(s.family(), f, Double.NaN)), terms);
                }
                case REFIT -> terms.refit(slice);
                case COMBINE -> terms.combine(slice);
                case EXPAND -> terms.expand(slice);
                case TRANSFER -> {
                    int index = 0;
                    for (var family : library.select(language,18)) {
                        if (slice.stopRequested()) break;
                        String name = "transfer/" + index++;
                        SearchTrace.record(name,"FAMILY",family.body(),family.priority());
                        try {
                            var f = TransferFit.fit(data.x(),data.y(),family.body()).shared();
                            checkedOffer(book,data,name,f);
                        } catch (ArithmeticException ex) {
                            SearchTrace.record(name,"NUMERIC",family.body(),Double.NaN);
                        }
                    }
                    if (index == 0) SearchTrace.record("transfer","NO_FAMILY",null,Double.NaN);
                }
                case REWRITE -> {
                    var best = book.snapshot().bestKnown().orElseThrow().formula();
                    var f = ObservedRewrite.reduce(best,data.x(),slice::stopRequested);
                    SearchTrace.record("rewrite",f == best ? "UNCHANGED" : "ROW_EQUIVALENT",f,f.boundedOperationCount(),best);
                    if (f != best) checkedOffer(book,data,"rewrite",f);
                }
                case ABSTRACT -> book.abstractWinner(slice);
                case SHARE, MERGE, LOCAL -> compression.run(step.operation, slice, book.snapshot().bestKnown().orElseThrow(),
                        (name, f) -> admit(book.offer(name, f, Double.NaN)));
                case PARTITION -> PartitionPlan.run(data, slice, language, operationLimit,
                        (name, f) -> admit(book.offer(name, f, Double.NaN)));
                case POLYNOMIAL -> PolynomialPlan.run(data, slice, (name, f) -> admit(book.offer(name, f, Double.NaN)));
                case STRUCTURE -> ApproximateStructure.fit(data, slice, f -> admit(book.offer("structure", f, Double.NaN)));
                case LEARNED -> {
                    var report = LearnedStructureSearch.discover(new Study(data, slice), 20270101L,
                            LearnedStructureSearch.Routing.VALIDATED, (s, f) -> {});
                    for (var e : report.leaders().entries()) admit(book.importKnown(e.stage(), e));
                }
                case SYMBOLIC -> {
                    var result = profile.discover(data.x(), data.y(), null, slice, true);
                    for (var e : result.leaders().entries()) admit(book.importKnown("symbolic/" + e.stage(), e));
                }
            }
            SearchTrace.record(stage, slice.stopRequested() ? "BUDGET" : "DONE", null, Double.NaN);
        }
    }

    static void explain(FormulaLeaders leaders) {
        var best = leaders.bestKnown().orElseThrow();
        for (var e : leaders.entries()) {
            String reason = e == best ? "SELECTED" : e.knownRmse() > best.knownRmse() ? "HIGHER_RMSE" : "TIE_BREAK";
            SearchTrace.record("flow/" + e.stage(), reason, e.formula(), e.knownRmse(), best.formula());
        }
    }
}
