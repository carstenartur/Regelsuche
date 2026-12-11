package de.regelsuche.egraph;

import de.regelsuche.assumption.AssumptionSignature;
import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.value.ExprValueArena;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * An e-graph: a data structure that compactly represents many equivalent
 * expressions by sharing common sub-terms across an explicit
 * equivalence-class membership relation.
 *
 * <p>This is the core data structure required by the roadmap's PR 2
 * (Equality Saturation). The implementation follows the
 * <a href="https://egraphs-good.github.io/">egg</a> playbook:
 * <ol>
 *   <li>{@link #add(ENode)} hash-conses an e-node into the graph, either
 *       returning the existing e-class that already contains it (via
 *       {@code hashCons}) or creating a fresh one;</li>
 *   <li>{@link #addExpression(Expr)} walks an AST and adds every
 *       sub-expression bottom-up, returning the id of the top-level
 *       e-class;</li>
 *   <li>{@link #union(EClassId, EClassId)} marks two classes as
 *       equivalent — the change is queued in a worklist;</li>
 *   <li>{@link #rebuild()} replays the worklist, restoring two invariants:
 *       hash-cons consistency (each canonical e-node lives in exactly one
 *       class) and congruence closure (if {@code a≡b} then {@code
 *       f(a)≡f(b)});</li>
 *   <li>{@link #extract(EClassId, java.util.function.ToIntFunction)}
 *       extracts the lowest-cost representative as a plain AST.</li>
 * </ol>
 * The class is single-threaded by design — concurrent saturation on a
 * shared e-graph is out of scope for this iteration.</p>
 *
 * <p><b>Roadmap PR 2 split:</b> this commit delivers the foundation
 * (data structures, add/union/rebuild/extract). The follow-up will adapt
 * the existing {@link de.regelsuche.transform.AstRewriteTransformationEngine}
 * rules into egg-style {@code Searcher}/{@code Applier} adapters and
 * expose an {@code EqualitySaturationStrategy}. See
 * {@code docs/search-intelligence-roadmap.md}.</p>
 */
public final class EGraph {

    private final UnionFind unionFind;
    /** Map id → e-class. Stale ids (post-union) point to the merged class. */
    private final Map<EClassId, EClass> classes = new HashMap<>();
    /** Assumption signature associated with each canonical e-class. */
    private final Map<EClassId, AssumptionSignature> assumptionsByClass = new HashMap<>();
    /** Hash-cons of canonical e-nodes to their owning class. */
    private final Map<ENode, EClassId> hashCons = new HashMap<>();
    /** Signature index: symbol/arity → candidate e-classes containing such nodes. */
    private final Map<ENodeSignature, LinkedHashSet<EClassId>> signatureIndex = new HashMap<>();
    /** Pending unions waiting for the next {@link #rebuild()} call. */
    private final Deque<EClassId> worklist = new ArrayDeque<>();
    /** E-classes touched by add/union/rebuild, consumed by worklist saturation. */
    private final LinkedHashSet<EClassId> dirtyClasses = new LinkedHashSet<>();
    /** Last structural version that touched each canonical e-class. */
    private final Map<EClassId, Long> classChangeVersions = new HashMap<>();
    /** Version increments whenever the graph structure changes. */
    private long version = 0L;
    /** Number of currently canonical e-classes. */
    private int canonicalClassCount = 0;
    private int insertionLimit = Integer.MAX_VALUE;
    private final EGraphProofCapture proofCapture;

    private final boolean arithmeticAc;
    private final boolean observeNativeWork;
    private final java.util.function.BiConsumer<String, Long> beforeNativeWork;
    private long observedStructureWork;
    private long observedExtractionWork;

    /** Exact scalar addition and multiplication, with n-ary AC identity (profile v1). */
    public static EGraph exactScalarAcV1() { return exactScalarAcV1(false); }

    static EGraph exactScalarAcV1(boolean observeWork) { return new EGraph(null, true, observeWork); }

    static EGraph exactScalarAcV1(java.util.function.BiConsumer<String, Long> beforeWork) {
        return new EGraph(null, true, false, Objects.requireNonNull(beforeWork));
    }

    public EGraph() { this(null); }

    /** Only a fresh owned runner can request capture; existing graphs cannot acquire proofs. */
    EGraph(EGraphProofCapture proofCapture) { this(proofCapture, false); }

    private EGraph(EGraphProofCapture proofCapture, boolean arithmeticAc) {
        this(proofCapture, arithmeticAc, false);
    }

    private EGraph(EGraphProofCapture proofCapture, boolean arithmeticAc, boolean observeNativeWork) {
        this(proofCapture, arithmeticAc, observeNativeWork, null);
    }

    private EGraph(EGraphProofCapture proofCapture, boolean arithmeticAc, boolean observeNativeWork,
                   java.util.function.BiConsumer<String, Long> beforeNativeWork) {
        this.proofCapture = proofCapture;
        this.arithmeticAc = arithmeticAc;
        this.observeNativeWork = observeNativeWork;
        this.beforeNativeWork = beforeNativeWork;
        this.unionFind = new UnionFind(observeNativeWork,
            beforeNativeWork == null ? null : units -> beforeNativeWork.accept("representativeForest", units));
    }

    long observedStructureWork() { return observedStructureWork; }
    long observedRepresentativeWork() { return unionFind.observedWork(); }
    long observedExtractionWork() { return observedExtractionWork; }

    private void chargeStructure(long units) {
        if (beforeNativeWork != null) beforeNativeWork.accept("graphStructure", units);
        if (observeNativeWork) observedStructureWork += units;
    }

    boolean usesArithmeticAc() { return arithmeticAc; }

    /** Inserts a reachable compact value DAG directly into the exact scalar graph. */
    public EClassId addArenaValue(ExprValueArena arena, ExprValueArena.ValueId root, int maxOperands) {
        if (!arithmeticAc || maxOperands < 1) throw new IllegalArgumentException("requires exact scalar AC and a positive operand limit");
        record Frame(ExprValueArena.ValueId id, ExprValueArena.NodeView node) { }
        var pending = new ArrayDeque<Frame>();
        var resolved = new HashMap<ExprValueArena.ValueId,EClassId>();
        pending.push(new Frame(root, arena.describe(root)));
        while (!pending.isEmpty()) {
            Frame frame = pending.peek();
            chargeStructure(1);
            if (resolved.containsKey(frame.id())) { pending.pop(); continue; }
            var operands = frame.node().operands();
            chargeStructure(operands.size());
            long arity = operands.stream().mapToLong(ExprValueArena.Operand::multiplicity).sum();
            if (arity > maxOperands) throw new IllegalArgumentException("e-node operand limit exceeded");
            boolean complete = true;
            for (var operand : operands) {
                if (!resolved.containsKey(operand.value())) {
                    pending.push(new Frame(operand.value(), arena.describe(operand.value())));
                    complete = false;
                }
            }
            if (!complete) continue;
            chargeStructure(arity);
            var children = new ArrayList<EClassId>((int) arity);
            for (var operand : operands) children.addAll(Collections.nCopies(operand.multiplicity(), resolved.get(operand.value())));
            String symbol = switch (frame.node().kind()) {
                case NUMBER -> "num:" + frame.node().atom();
                case VARIABLE, SCOPED -> "var:" + frame.node().atom();
                case FUNCTION -> "fn:" + frame.node().atom();
                case ADD, MUL -> "ac:" + frame.node().kind().name();
                case SUB, DIV, POW -> "op:" + frame.node().kind().name();
            };
            resolved.put(frame.id(), add(new ENode(symbol, children)));
            pending.pop();
        }
        return resolved.get(root);
    }

    /** Saturation-local insertion cap; restoring the previous limit is the caller's responsibility. */
    int setInsertionLimit(int limit) {
        int previous = insertionLimit;
        insertionLimit = limit;
        return previous;
    }

    static final class NodeBudgetExceeded extends RuntimeException {
        private static final long serialVersionUID = 1L;
        NodeBudgetExceeded() { super("e-graph node budget exhausted"); }
    }


    /**
     * Add an e-node. Children must already be present in the graph (use
     * {@link #addExpression(Expr)} for full AST insertion). Returns the
     * canonical id of the class that now contains this node.
     */
    public EClassId add(ENode node) {
        Objects.requireNonNull(node, "node");
        chargeStructure(1L + node.children().size());
        if (arithmeticAc ? isBinaryAcSymbol(node.symbol()) : ENode.isArithmeticAcSymbol(node.symbol())) {
            throw new IllegalArgumentException("Node operator is incompatible with this graph profile: " + node.symbol());
        }
        ENode canonical = node.canonicalize(unionFind);
        EClassId existing = hashCons.get(canonical);
        if (existing != null) {
            return unionFind.find(existing);
        }
        // Check before mutation. An interrupted RHS may leave valid disconnected
        // subterms, but never an incomplete node or a union with that RHS.
        if (nodeCount() >= insertionLimit) throw new NodeBudgetExceeded();
        EClassId id = unionFind.makeSet();
        if (proofCapture != null) proofCapture.allocated(this, id, canonical);
        EClass eclass = new EClass(id, canonical);
        classes.put(id, eclass);
        canonicalClassCount++;
        putHashCons(canonical, id);
        markDirty(id);
        bumpVersion();
        return id;
    }

    /**
     * Walk {@code expression} bottom-up and add every sub-term. The
     * returned id is the e-class for the whole expression.
     */
    public EClassId addExpression(Expr expression) {
        return addExpression(expression, List.of());
    }

    /**
     * Walk {@code expression} bottom-up under an explicit assumption context.
     *
     * <p>Throws {@link IllegalArgumentException} if the same top-level e-class
     * already carries a <em>different</em> non-empty assumption fingerprint —
     * re-adding an expression under a conflicting context would silently collapse
     * distinct assumption-gated identities.</p>
     */
    public EClassId addExpression(Expr expression, List<String> assumptions) {
        return bindAssumptions(addExpressionInternal(expression), assumptions);
    }

    EClassId bindAssumptions(EClassId id, List<String> assumptions) {
        EClassId canonical = unionFind.find(id);
        AssumptionSignature newSig = AssumptionSignature.ofExpressions(assumptions);
        AssumptionSignature existing = assumptionsByClass.get(canonical);
        if (existing != null && !existing.fingerprint().isEmpty()
                && !existing.fingerprint().equals(newSig.fingerprint())) {
            throw new IllegalArgumentException(
                "Cannot add expression under a different assumption context: "
                    + existing.fingerprint() + " vs " + newSig.fingerprint());
        }
        assumptionsByClass.put(canonical, newSig);
        return id;
    }

    private static boolean isBinaryAcSymbol(String symbol) {
        return symbol.equals("op:ADD") || symbol.equals("op:MUL");
    }

    private EClassId addExpressionInternal(Expr expression) {
        if (expression instanceof NumberExpr number) {
            return add(ENode.leaf("num:" + format(number.value())));
        }
        if (expression instanceof VariableExpr variable) {
            return add(ENode.leaf("var:" + variable.name()));
        }
        if (expression instanceof BinaryExpr binary) {
            if (arithmeticAc && (binary.operator() == BinaryOperator.ADD || binary.operator() == BinaryOperator.MUL)) {
                return addAcExpression(binary);
            }
            EClassId left = addExpressionInternal(binary.left());
            EClassId right = addExpressionInternal(binary.right());
            return add(new ENode("op:" + binary.operator().name(), List.of(left, right)));
        }
        if (expression instanceof FunctionExpr function) {
            List<EClassId> arguments = new ArrayList<>(function.arguments().size());
            for (Expr argument : function.arguments()) {
                arguments.add(addExpressionInternal(argument));
            }
            return add(new ENode("fn:" + function.name(), arguments));
        }
        throw new IllegalArgumentException("Unsupported expression: " + expression.getClass());
    }

    /** Flatten the actual syntax only. Following alternative representatives could traverse a cycle. */
    private EClassId addAcExpression(BinaryExpr expression) {
        Deque<Expr> pending = new ArrayDeque<>();
        List<EClassId> operands = new ArrayList<>();
        pending.push(expression);
        while (!pending.isEmpty()) {
            Expr next = pending.pop();
            if (next instanceof BinaryExpr binary && binary.operator() == expression.operator()) {
                pending.push(binary.right());
                pending.push(binary.left());
            } else {
                operands.add(addExpressionInternal(next));
            }
        }
        return add(new ENode("ac:" + expression.operator().name(), operands));
    }

    /** Canonical id for {@code id} (i.e. the surviving root after merges). */
    public EClassId find(EClassId id) {
        return unionFind.find(id);
    }

    /** {@code true} iff {@code a} and {@code b} are in the same e-class. */
    public boolean areEquivalent(EClassId a, EClassId b) {
        return unionFind.inSameSet(a, b);
    }

    /**
     * Merge the classes of {@code a} and {@code b}. The change is queued;
     * {@link #rebuild()} restores hash-cons consistency and congruence
     * closure afterward. Returns the surviving canonical id.
     */
    public EClassId union(EClassId a, EClassId b) {
        chargeStructure(1);
        EClassId rootA = unionFind.find(a);
        EClassId rootB = unionFind.find(b);
        if (rootA.equals(rootB)) {
            return rootA;
        }
        AssumptionSignature assumptionsA = assumptionsFor(rootA);
        AssumptionSignature assumptionsB = assumptionsFor(rootB);
        if (!assumptionsA.fingerprint().equals(assumptionsB.fingerprint())) {
            throw new IllegalArgumentException("Cannot merge e-classes with incompatible assumptions: "
                + assumptionsA.fingerprint() + " vs " + assumptionsB.fingerprint());
        }
        EClassId survivor = mergeClasses(rootA, rootB);
        assumptionsByClass.put(survivor, assumptionsA);
        worklist.add(survivor);
        return survivor;
    }

    /** Assumptions attached to the canonical e-class for {@code id}. */
    public AssumptionSignature assumptionsFor(EClassId id) {
        return assumptionsByClass.getOrDefault(unionFind.find(id), new AssumptionSignature(List.of(), ""));
    }

    /**
     * Restore the two invariants violated by recent {@link #union} calls:
     * hash-cons consistency and congruence closure. Idempotent: calling
     * twice in a row is a no-op the second time.
     */
    public void rebuild() {
        chargeStructure(1);
        while (!worklist.isEmpty()) {
            // De-duplicate by canonical id — multiple unions may target
            // the same class.
            LinkedHashSet<EClassId> todo = new LinkedHashSet<>();
            while (!worklist.isEmpty()) {
                chargeStructure(1);
                todo.add(unionFind.find(worklist.pop()));
            }
            for (EClassId id : todo) {
                repair(id);
            }
        }
    }

    /** Snapshot of every <em>canonical</em> e-class. */
    public Collection<EClass> classes() {
        chargeStructure(1L + classes.size());
        LinkedHashSet<EClassId> seen = new LinkedHashSet<>();
        List<EClass> result = new ArrayList<>();
        for (EClassId raw : classes.keySet()) {
            EClassId canonical = unionFind.find(raw);
            if (seen.add(canonical)) {
                result.add(classes.get(canonical));
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Direct O(1) lookup of the canonical e-class for {@code id}. */
    public EClass classOrThrow(EClassId id) {
        return classOf(id);
    }

    /** E-graph change counter used to invalidate matcher memoization. */
    public long version() {
        return version;
    }

    /** Signature index lookup for candidate selection in pattern matching. */
    public Collection<EClassId> classesWith(ENodeSignature signature) {
        chargeStructure(1);
        Objects.requireNonNull(signature, "signature");
        LinkedHashSet<EClassId> indexed = signatureIndex.get(signature);
        if (indexed == null || indexed.isEmpty()) {
            return List.of();
        }
        return dedupeCanonical(indexed);
    }

    /** Prefix lookup (e.g. {@code num:*}) for pattern candidate selection. */
    public Collection<EClassId> classesWithSymbolPrefix(String symbolPrefix, int arity) {
        chargeStructure(1L + signatureIndex.size());
        Objects.requireNonNull(symbolPrefix, "symbolPrefix");
        LinkedHashSet<EClassId> hits = new LinkedHashSet<>();
        for (Map.Entry<ENodeSignature, LinkedHashSet<EClassId>> entry : signatureIndex.entrySet()) {
            ENodeSignature signature = entry.getKey();
            if (signature.arity() == arity && signature.symbol().startsWith(symbolPrefix)) {
                hits.addAll(entry.getValue());
            }
        }
        return dedupeCanonical(hits);
    }

    /** Consume changes and include ancestors whose patterns may now match. */
    public Collection<EClassId> consumeDirtyClasses() {
        Collection<EClassId> snapshot = classesWithAncestors(dirtyClasses);
        dirtyClasses.clear();
        return snapshot;
    }

    /**
     * Classes whose own nodes or dependent parents may have changed after {@code versionExclusive}.
     *
     * <p>This is intentionally independent of {@link #consumeDirtyClasses()} so matchers can do
     * fine-grained cache invalidation without stealing the saturation worklist.</p>
     */
    public Collection<EClassId> affectedClassesChangedAfter(long versionExclusive) {
        LinkedHashSet<EClassId> changed = new LinkedHashSet<>();
        chargeStructure(1L + classChangeVersions.size());
        for (Map.Entry<EClassId, Long> entry : classChangeVersions.entrySet()) {
            if (entry.getValue() > versionExclusive) {
                changed.add(unionFind.find(entry.getKey()));
            }
        }
        return classesWithAncestors(changed);
    }

    private Collection<EClassId> classesWithAncestors(Collection<EClassId> changed) {
        LinkedHashSet<EClassId> affected = new LinkedHashSet<>(dedupeCanonical(changed));
        ArrayDeque<EClassId> queue = new ArrayDeque<>(affected);
        while (!queue.isEmpty()) {
            EClassId id = queue.removeFirst();
            EClass eclass = classOf(id);
            var parents = eclass.parents();
            chargeStructure(1L + parents.size());
            for (ENode parent : parents) {
                // Backlinks use the current hash-cons key even before rebuild.
                EClassId owner = unionFind.find(hashCons.get(parent));
                if (affected.add(owner)) {
                    queue.addLast(owner);
                }
            }
        }
        return dedupeCanonical(affected);
    }

    /** Number of distinct e-classes (after rebuild). */
    public int classCount() {
        return canonicalClassCount;
    }

    /** Number of distinct e-nodes currently hash-consed. */
    public int nodeCount() {
        return hashCons.size();
    }

    /**
     * Extract the lowest-cost AST representative of the e-class for
     * {@code id}. {@code costOfNode} is invoked once per e-node (not
     * counting any recursive children) and the per-class cost is the
     * minimum over its nodes of {@code costOfNode(node) + Σ child costs}.
     *
     * <p>This is the classic dynamic-programming extraction described in
     * the egg paper; cycles are handled by initialising every class with
     * {@link Integer#MAX_VALUE} and iterating until the cost table
     * stabilises.</p>
     */
    public Expr extract(EClassId id, java.util.function.ToIntFunction<ENode> costOfNode) {
        EClassId canonical = unionFind.find(id);
        ExtractionChoices choices = extractionChoices(costOfNode);
        if (!choices.nodes().containsKey(canonical)) {
            throw new IllegalStateException("No extractable node in e-class " + canonical
                + " — every node has unavailable cost or unresolved children");
        }
        return buildExpression(canonical, choices.nodes());
    }

    int extractProofTerm(EClassId id, java.util.function.ToIntFunction<ENode> costOfNode) {
        if (proofCapture == null) throw new IllegalStateException("proof capture was not requested");
        return proofCapture.selectedTerm(this, id, extractionChoices(costOfNode).nodes());
    }

    /**
     * One finite AST per root e-node, using cheapest child representatives.
     * This deliberately does not enumerate all combinations of child alternatives.
     * Alternatives with unavailable node/child costs are skipped. A wholly
     * unavailable class has an empty representative list.
     */
    public List<Expr> representatives(EClassId id, java.util.function.ToIntFunction<ENode> costOfNode) {
        EClass eclass = classOf(id);
        ExtractionChoices choices = extractionChoices(costOfNode);
        LinkedHashSet<Expr> result = new LinkedHashSet<>();
        for (ENode node : eclass.nodes()) {
            if (extractionCost(node, costOfNode, choices.costs()) < Integer.MAX_VALUE) {
                result.add(nodeToExpr(node, choices.nodes()));
            }
        }
        return List.copyOf(result);
    }

    private record ExtractionChoices(Map<EClassId, Integer> costs, Map<EClassId, ENode> nodes) {}

    private ExtractionChoices extractionChoices(java.util.function.ToIntFunction<ENode> costOfNode) {
        Objects.requireNonNull(costOfNode, "costOfNode");
        Map<EClassId, Integer> bestCost = new HashMap<>();
        Map<EClassId, ENode> bestNode = new HashMap<>();
        for (EClass eclass : extractionClasses()) {
            chargeExtraction(1);
            bestCost.put(eclass.id(), Integer.MAX_VALUE);
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (EClass eclass : extractionClasses()) {
                chargeExtraction(1);
                for (ENode node : eclass.nodes()) {
                    int totalInt = extractionCost(node, costOfNode, bestCost);
                    if (totalInt < bestCost.get(eclass.id())) {
                        bestCost.put(eclass.id(), totalInt);
                        bestNode.put(eclass.id(), node);
                        changed = true;
                    }
                }
            }
        }
        return new ExtractionChoices(bestCost, bestNode);
    }

    /** Validate the objective without requiring an initially extractable root. */
    void validateNodeCosts(java.util.function.ToIntFunction<ENode> costOfNode) {
        Objects.requireNonNull(costOfNode, "costOfNode");
        for (EClass eclass : extractionClasses()) {
            for (ENode node : eclass.nodes()) {
                chargeExtraction(1);
                validatedNodeCost(node, costOfNode);
            }
        }
    }

    private Collection<EClass> extractionClasses() {
        if (proofCapture == null) return classes();
        var seen = new LinkedHashSet<EClassId>();
        List<EClass> result = new ArrayList<>();
        for (EClassId raw : classes.keySet()) {
            chargeExtraction(1);
            EClassId canonical = unionFind.find(raw);
            if (seen.add(canonical)) result.add(classes.get(canonical));
        }
        return result;
    }

    private static int validatedNodeCost(ENode node, java.util.function.ToIntFunction<ENode> costOfNode) {
        int cost = costOfNode.applyAsInt(node);
        if (cost < 0) throw new IllegalArgumentException("Additive extraction requires non-negative node costs");
        return cost;
    }

    private int extractionCost(ENode node, java.util.function.ToIntFunction<ENode> costOfNode,
            Map<EClassId, Integer> bestCost) {
        chargeExtraction(1L + node.children().size());
        long total = validatedNodeCost(node, costOfNode);
        if (total == Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        for (EClassId child : node.children()) {
            Integer cost = bestCost.get(unionFind.find(child));
            if (cost == null || cost == Integer.MAX_VALUE) {
                return Integer.MAX_VALUE;
            }
            total += cost;
            if (total >= Integer.MAX_VALUE) {
                return Integer.MAX_VALUE;
            }
        }
        return (int) Math.min(total, Integer.MAX_VALUE - 1);
    }

    private void chargeExtraction(long units) {
        if (proofCapture != null) proofCapture.charge(units);
        chargeNativeExtraction(units);
    }

    private void chargeNativeExtraction(long units) {
        if (beforeNativeWork != null) beforeNativeWork.accept("extraction", units);
        if (observeNativeWork) observedExtractionWork += units;
    }

    // --- internal -----------------------------------------------------------

    private EClass classOf(EClassId id) {
        chargeStructure(1);
        EClass eclass = classes.get(unionFind.find(id));
        if (eclass == null) {
            throw new IllegalStateException("Unknown e-class " + id);
        }
        return eclass;
    }

    /**
     * Re-canonicalize every parent of {@code id} (which may produce new
     * congruences) and rebuild the class' own node set so hash-cons
     * uniqueness is restored.
     */
    private void repair(EClassId id) {
        EClass eclass = classOf(id);
        // 1. re-canonicalize the parents, looking for new congruences.
        for (ENode parent : new ArrayList<>(eclass.parents())) {
            repairParent(parent);
        }
        // 2. re-canonicalize this class' own nodes so each canonical node
        // appears exactly once across the whole graph.
        eclass = classOf(id);
        LinkedHashSet<ENode> dedup = new LinkedHashSet<>();
        for (ENode node : eclass.nodes()) {
            chargeStructure(1L + node.children().size());
            ENode canonical = node.canonicalize(unionFind);
            dedup.add(canonical);
            EClassId owner = hashCons.get(canonical);
            if (owner == null) {
                putHashCons(canonical, eclass.id());
            } else if (!unionFind.find(owner).equals(eclass.id())) {
                // Merging can change this node set. Repair the survivor
                // before replacing its nodes so absorbed nodes are retained.
                worklist.add(mergeClasses(eclass.id(), owner));
                return;
            }
        }
        eclass.replaceNodes(dedup);
        markDirty(eclass.id());
    }

    private void repairParent(ENode parent) {
        chargeStructure(1L + parent.children().size());
        ENode canonical = parent.canonicalize(unionFind);
        EClassId owner = hashCons.get(parent);
        if (parent.equals(canonical)) {
            markDirty(owner);
            return;
        }
        EClassId existing = hashCons.get(canonical);
        if (existing != null && !unionFind.inSameSet(owner, existing)) {
            worklist.add(mergeClasses(owner, existing));
        }
        removeHashCons(parent, owner);
        if (existing == null) {
            putHashCons(canonical, unionFind.find(owner));
        } else {
            addSignatureMembership(canonical, existing);
        }
        markDirty(owner);
    }

    private Expr buildExpression(EClassId canonical, Map<EClassId, ENode> bestNode) {
        ENode node = bestNode.get(canonical);
        return nodeToExpr(node, bestNode);
    }

    private Expr nodeToExpr(ENode node, Map<EClassId, ENode> bestNode) {
        chargeNativeExtraction(1L + node.children().size());
        String symbol = node.symbol();
        if (symbol.startsWith("num:")) {
            return new NumberExpr(de.regelsuche.scalar.ExactRational.fromCanonicalText(symbol.substring(4)));
        }
        if (symbol.startsWith("var:")) {
            return new VariableExpr(symbol.substring(4));
        }
        if (ENode.isArithmeticAcSymbol(symbol)) {
            BinaryOperator operator = BinaryOperator.valueOf(symbol.substring(3));
            Expr result = buildExpression(find(node.children().getFirst()), bestNode);
            for (int i = 1; i < node.children().size(); i++) {
                result = new BinaryExpr(result, operator, buildExpression(find(node.children().get(i)), bestNode));
            }
            return result;
        }
        if (symbol.startsWith("op:")) {
            de.regelsuche.ast.BinaryOperator operator = de.regelsuche.ast.BinaryOperator.valueOf(symbol.substring(3));
            Expr left = buildExpression(unionFind.find(node.children().get(0)), bestNode);
            Expr right = buildExpression(unionFind.find(node.children().get(1)), bestNode);
            return new BinaryExpr(left, operator, right);
        }
        if (symbol.startsWith("fn:")) {
            String name = symbol.substring(3);
            List<Expr> arguments = new ArrayList<>(node.children().size());
            for (EClassId argument : node.children()) {
                arguments.add(buildExpression(unionFind.find(argument), bestNode));
            }
            return new FunctionExpr(name, arguments);
        }
        throw new IllegalStateException("Unknown e-node symbol: " + symbol);
    }

    private static String format(de.regelsuche.scalar.ExactRational value) {
        return value.canonicalText();
    }

    /** Diagnostic dump — useful in tests. */
    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder("EGraph{classes=").append(classCount())
            .append(", nodes=").append(nodeCount()).append('}');
        for (EClass eclass : classes()) {
            builder.append("\n  ").append(eclass);
        }
        return builder.toString();
    }

    private EClassId mergeClasses(EClassId left, EClassId right) {
        EClassId rootLeft = unionFind.find(left);
        EClassId rootRight = unionFind.find(right);
        if (rootLeft.equals(rootRight)) {
            return rootLeft;
        }
        // Read assumptions BEFORE the union-find merge; after unionFind.union() the
        // "merged" id resolves to the survivor via find(), so a post-merge read would
        // always return the survivor's assumptions and the check would be vacuous.
        AssumptionSignature leftAssumptions = assumptionsFor(rootLeft);
        AssumptionSignature rightAssumptions = assumptionsFor(rootRight);
        if (!leftAssumptions.fingerprint().equals(rightAssumptions.fingerprint())) {
            throw new IllegalStateException(
                "Congruence closure attempted to merge e-classes with incompatible assumptions: "
                    + leftAssumptions.fingerprint() + " vs " + rightAssumptions.fingerprint());
        }
        EClassId survivor = unionFind.union(rootLeft, rootRight);
        EClassId merged = survivor.equals(rootLeft) ? rootRight : rootLeft;
        EClass survivorClass = classes.get(survivor);
        EClass mergedClass = classes.get(merged);
        if (survivorClass == null || mergedClass == null) {
            throw new IllegalStateException("Unknown merge classes: " + survivor + " / " + merged);
        }
        if (survivorClass != mergedClass) {
            chargeStructure(1L + mergedClass.nodes().size() + mergedClass.parents().size());
            survivorClass.absorb(mergedClass);
        }
        classes.put(merged, survivorClass);
        AssumptionSignature survivorAssumptions = survivor.equals(rootLeft) ? leftAssumptions : rightAssumptions;
        assumptionsByClass.put(survivor, survivorAssumptions);
        assumptionsByClass.put(merged, survivorAssumptions);
        canonicalClassCount--;
        markDirty(survivor);
        markDirty(merged);
        bumpVersion();
        return survivor;
    }

    private void removeHashCons(ENode node, EClassId owner) {
        chargeStructure(1L + node.children().size());
        hashCons.remove(node);
        removeSignatureMembership(node, owner);
        for (EClassId child : node.children()) {
            classOf(child).removeParent(node);
        }
    }

    private void putHashCons(ENode node, EClassId owner) {
        chargeStructure(1L + node.children().size());
        hashCons.put(node, owner);
        addSignatureMembership(node, owner);
        for (EClassId child : node.children()) {
            classOf(child).addParent(node);
        }
    }

    private void addSignatureMembership(ENode node, EClassId owner) {
        ENodeSignature signature = ENodeSignature.of(node);
        signatureIndex.computeIfAbsent(signature, ignored -> new LinkedHashSet<>())
            .add(unionFind.find(owner));
    }

    private void removeSignatureMembership(ENode node, EClassId owner) {
        ENodeSignature signature = ENodeSignature.of(node);
        LinkedHashSet<EClassId> owners = signatureIndex.get(signature);
        if (owners == null) {
            return;
        }
        owners.remove(unionFind.find(owner));
        owners.remove(owner);
        if (owners.isEmpty()) {
            signatureIndex.remove(signature);
        }
    }

    private Collection<EClassId> dedupeCanonical(Collection<EClassId> ids) {
        chargeStructure(1L + ids.size());
        LinkedHashSet<EClassId> canonical = new LinkedHashSet<>();
        for (EClassId id : ids) {
            canonical.add(unionFind.find(id));
        }
        List<EClassId> sorted = new ArrayList<>(canonical);
        Collections.sort(sorted);
        return Collections.unmodifiableList(sorted);
    }

    private void markDirty(EClassId id) {
        EClassId canonical = unionFind.find(id);
        dirtyClasses.add(canonical);
        classChangeVersions.put(canonical, version + 1);
    }

    private void bumpVersion() {
        version++;
    }
}
