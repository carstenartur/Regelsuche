package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Grouped prediction with independent searches. A stage may contribute several
 * structures, but only identical ordered structures can pool validation errors.
 * Scalar leaves are parameters except for literal powers. IDs are local to one run.
 * The flow CPU allocation is divided among searches including the final refit.
 * Menu fitting, structural matching and validation are additional work.
 */
public final class StructureValidation {
    private StructureValidation() {}

    public record Key(String stage, int structure) {}
    public enum Status { ELIGIBLE, MISSING_FOLD, MISSING_REFIT, NONFINITE, NO_GROUPS }
    /** NaN marks a missing fold. Infinite loss marks a failed prediction. */
    public record Score(Key key, List<Double> errors, double total, Status status) {
        public Score { errors = List.copyOf(errors); }
    }
    public record Result(ScientificFormula model, Score winner, List<Score> scores, int opaque) {
        public Result { scores = List.copyOf(scores); }
    }

    static final class Shapes {
        private record Node(ScientificFormula.Op op, int left, int right, long exponent) {}
        private final Map<Node,Integer> ids = new HashMap<>();

        int id(ScientificFormula formula) {
            var slots = SharedFormula.compile(formula).slots();
            int[] keys = new int[slots.size()];
            for (int i = 0; i < keys.length; i++) {
                var s = slots.get(i);
                Node node;
                if (s.op() == null) node = new Node(null,s.left(),-1,0);
                else {
                    var r = slots.get(s.right());
                    long exponent = s.op() == ScientificFormula.Op.POWER && r.op() == null && r.left() < 0
                            ? Double.doubleToRawLongBits(r.literal()) : 0;
                    node = new Node(s.op(),keys[s.left()],keys[s.right()],exponent);
                }
                keys[i] = ids.computeIfAbsent(node,k -> ids.size()+1);
            }
            return keys[keys.length-1];
        }
    }

    private static final class History {
        final List<Double> errors;
        ScientificFormula refit;

        History(int folds) {
            errors = new ArrayList<>(java.util.Collections.nCopies(folds,Double.NaN));
        }

        Score score(Key key) {
            double total = errors.stream().mapToDouble(Double::doubleValue).sum();
            Status status = errors.isEmpty() ? Status.NO_GROUPS :
                    errors.contains(Double.NaN) ? Status.MISSING_FOLD :
                    refit == null ? Status.MISSING_REFIT :
                    !Double.isFinite(total) ? Status.NONFINITE : Status.ELIGIBLE;
            return new Score(key,errors,total,status);
        }
    }

    public static Result select(SearchFlow plan, double[][] x, double[] y, TransferLibrary library) {
        return select(plan,x,y,library,ignored -> {});
    }

    static Result select(SearchFlow plan, double[][] x, double[] y, TransferLibrary library,
                         Consumer<FormulaLeaders> observe) {
        TransferFit.check(x,y);
        if (!plan.bindings().isEmpty()) throw new IllegalArgumentException("Expected an unbound predictive plan");
        var folds = TransferFit.folds(x,y);
        var sliceMillis = plan.milliseconds() / (folds.size() + 1);
        boolean search = sliceMillis > 0 && !folds.isEmpty() && folds.stream().allMatch(f -> f.y().length >= 8);
        var slice = search ? new SearchFlow(sliceMillis,plan.steps(),
                plan.language(),List.of(),plan.operationLimit()) : null;
        var menu = TransferFit.menu(library.select(plan.language(),18));
        if (folds.isEmpty()) menu = menu.subList(0,1);
        var shapes = new Shapes();
        var histories = new LinkedHashMap<Key,History>();
        int opaque = 0;
        for (int i = 0; i <= folds.size(); i++) {
            var fold = i == folds.size() ? new TransferFit.Fold(x,y,new int[0]) : folds.get(i);
            var candidates = fitMenu(plan,fold,menu,shapes);
            if (slice != null) {
                var archive = slice.fit(fold.x(),fold.y(),library);
                observe.accept(archive);
                opaque += includeArchive(archive,shapes,candidates);
            }
            for (var e : candidates.entrySet()) {
                var h = histories.computeIfAbsent(e.getKey(),k -> new History(folds.size()));
                if (i == folds.size()) h.refit = e.getValue();
                else {
                    double loss = 0;
                    for (int row : fold.validation()) {
                        double diff = e.getValue().applyAsDouble(x[row])-y[row];
                        loss += diff*diff;
                    }
                    h.errors.set(i,Double.isFinite(loss) ? loss : Double.POSITIVE_INFINITY);
                }
            }
        }
        var scores = new ArrayList<Score>();
        Score best = null;
        for (var e : histories.entrySet()) {
            var score = e.getValue().score(e.getKey());
            scores.add(score);
            if ((score.status() == Status.ELIGIBLE || score.status() == Status.NO_GROUPS)
                    && (best == null || score.total() < best.total())) best = score;
        }
        if (best == null) throw new IllegalStateException("No admissible stable formula");
        return new Result(histories.get(best.key()).refit,best,scores,opaque);
    }

    private static Map<Key,ScientificFormula> fitMenu(SearchFlow plan, TransferFit.Fold fold,
                                                       List<TransferFit.Recipe> menu, Shapes shapes) {
        var candidates = new LinkedHashMap<Key,ScientificFormula>();
        for (int j = 0; j < menu.size(); j++) {
            try {
                var model = TransferFit.fit(fold.x(),fold.y(),menu.get(j),true);
                if (model.directOperationCount() <= plan.operationLimit() && plan.language().allows(model))
                    candidates.put(new Key("menu/"+j,shapes.id(model)),model);
            } catch (ArithmeticException ignored) {
                // A failed fit cannot supply a validation or refit slot.
            }
        }
        return candidates;
    }

    private static int includeArchive(FormulaLeaders archive, Shapes shapes, Map<Key,ScientificFormula> candidates) {
        int opaque = 0;
        var local = new LinkedHashMap<Key,FormulaLeaders.Entry>();
        for (var entry : archive.entries()) {
            if (entry.formula().portableTree().isEmpty()) { opaque++; continue; }
            var key = new Key(entry.stage(),shapes.id(entry.formula()));
            local.merge(key,entry,StructureValidation::better);
        }
        local.forEach((key,entry) -> candidates.put(key,entry.formula()));
        return opaque;
    }

    private static FormulaLeaders.Entry better(FormulaLeaders.Entry a, FormulaLeaders.Entry b) {
        int cmp = Double.compare(a.knownRmse(),b.knownRmse());
        return cmp < 0 || (cmp == 0 && a.formula().compareSize(b.formula()) <= 0) ? a : b;
    }
}
