package de.regelsuche.value;

import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.moves.enumerate.TreePosition;
import de.regelsuche.scalar.ExactRational;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.WeakHashMap;

/** Bounded owner-local semantic interning for the exact expression language. */
public final class ExprValueArena implements AutoCloseable {
    public static final String DIGEST_VERSION = "regelsuche.expr-value-digest/v1";

    /** Opaque local identity. The handle does not retain the arena or its other entries. */
    public static final class ValueId {
        private final Object owner;
        private final int index;

        private ValueId(Object owner, int index) {
            this.owner = owner;
            this.index = index;
        }
    }

    public enum Kind { VARIABLE, SCOPED, NUMBER, FUNCTION, ADD, MUL, SUB, DIV, POW }

    // Arrays are privately created and never mutated. A hash match is only a bucket lookup.
    private record Key(Kind kind, Object atom, int[] edges) {
        @Override public int hashCode() {
            return 31 * (31 * kind.hashCode() + atom.hashCode()) + Arrays.hashCode(edges);
        }

        @Override public boolean equals(Object other) {
            return other instanceof Key key && kind == key.kind && atom.equals(key.atom)
                && Arrays.equals(edges, key.edges);
        }

        boolean unordered() { return kind == Kind.ADD || kind == Kind.MUL; }
    }

    /** Exact immutable source occurrence. TreePosition performs selection and local replacement. */
    public static final class Occurrence {
        private final Expr source;
        private final TreePosition position;
        private final Expr syntax;
        private final ValueId value;

        private Occurrence(Expr source, TreePosition position, Expr syntax, ValueId value) {
            this.source = source;
            this.position = position;
            this.syntax = syntax;
            this.value = value;
        }

        public Expr source() { return source; }
        public TreePosition position() { return position; }
        public Expr syntax() { return syntax; }
        public ValueId value() { return value; }

        @Override public boolean equals(Object other) {
            return other instanceof Occurrence occurrence && source == occurrence.source
                && value == occurrence.value && position.path().equals(occurrence.position.path());
        }

        @Override public int hashCode() {
            return 31 * (31 * System.identityHashCode(source) + value.hashCode()) + position.path().hashCode();
        }
    }

    /** One identity-map entry per physical syntax node. Positions are resolved only on request. */
    public final class Projection {
        private Expr source;
        private final IdentityHashMap<Expr, ValueId> values;

        private Projection(Expr source, IdentityHashMap<Expr, ValueId> values) {
            this.source = source;
            this.values = values;
        }

        /** O(1) lookup for a node already obtained by walking this source. */
        public ValueId valueOf(Expr syntax) {
            synchronized (ExprValueArena.this) {
                requireOpen();
                var value = values.get(Objects.requireNonNull(syntax, "syntax"));
                if (value == null) throw new IllegalArgumentException("syntax is outside this projection");
                return value;
            }
        }

        /** Navigate the original AST by child index. The text remains the caller's display/staleness metadata. */
        public Optional<Occurrence> at(TreePosition position) {
            synchronized (ExprValueArena.this) {
                requireOpen();
                return position.subtreeAt(source).map(syntax ->
                    new Occurrence(source, position, syntax, values.get(syntax)));
            }
        }
    }

    /** Suspend one parent while resolving a child, even for a wide shared argument list. */
    private static final class Visit {
        final Expr syntax;
        final List<Expr> children;
        int nextChild;

        Visit(Expr syntax) {
            this.syntax = syntax;
            children = switch (syntax) {
                case BinaryExpr binary -> List.of(binary.left(), binary.right());
                case FunctionExpr function -> function.arguments();
                default -> List.of();
            };
        }
    }

    private record DigestCount(byte[] digest, int count) {}
    private static final int[] NO_EDGES = {};
    private final Object owner = new Object();
    private final int maximumEntries;
    private final List<Key> entries = new ArrayList<>();
    private final HashMap<Key, ValueId> index = new HashMap<>();
    private final List<byte[]> digests = new ArrayList<>();
    // The arena can invalidate live projections on close without retaining abandoned source trees.
    private final Set<Projection> projections = Collections.newSetFromMap(new WeakHashMap<>());
    private boolean closed;

    public ExprValueArena(int maximumEntries) {
        if (maximumEntries < 1) throw new IllegalArgumentException("maximumEntries must be positive");
        this.maximumEntries = maximumEntries;
    }

    /** Each syntax object is visited once per projection, including shared input DAGs. */
    public synchronized ValueId intern(Expr expression) {
        return resolve(expression, Integer.MAX_VALUE).get(expression);
    }

    /**
     * Keep the source identity map built during interning. The caller bounds distinct physical
     * syntax nodes separately from the arena's bound on distinct semantic values. Both limits
     * apply before publishing the projection; a failure rolls back all new arena entries.
     */
    public synchronized Projection project(Expr expression, long maximumSyntaxNodes) {
        if (maximumSyntaxNodes < 1) throw new IllegalArgumentException("maximumSyntaxNodes must be positive");
        var projection = new Projection(expression, resolve(expression, maximumSyntaxNodes));
        projections.add(projection);
        return projection;
    }

    private IdentityHashMap<Expr, ValueId> resolve(Expr expression, long maximumSyntaxNodes) {
        requireOpen();
        Objects.requireNonNull(expression, "expression");
        int startingSize = entries.size();
        try {
            var resolved = new IdentityHashMap<Expr, ValueId>();
            var visits = new ArrayDeque<Visit>();
            visits.push(new Visit(expression));
            while (!visits.isEmpty()) {
                var visit = visits.peek();
                if (visit.nextChild < visit.children.size()) {
                    Expr child = visit.children.get(visit.nextChild++);
                    if (!resolved.containsKey(child)) {
                        if ((long) resolved.size() + visits.size() >= maximumSyntaxNodes)
                            throw new IllegalStateException("syntax projection capacity exceeded");
                        visits.push(new Visit(child));
                    }
                } else {
                    resolved.put(visit.syntax, internNode(visit.syntax, resolved));
                    visits.pop();
                }
            }
            return resolved;
        } catch (RuntimeException failure) {
            while (entries.size() > startingSize) index.remove(entries.removeLast());
            throw failure;
        }
    }

    private ValueId internNode(Expr syntax, IdentityHashMap<Expr, ValueId> resolved) {
        Key key = switch (syntax) {
            case VariableExpr variable -> new Key(variable.symbol().isPresent() ? Kind.SCOPED : Kind.VARIABLE,
                variable.name(), NO_EDGES);
            case NumberExpr number -> new Key(Kind.NUMBER, number.value(), NO_EDGES);
            case FunctionExpr function -> new Key(Kind.FUNCTION, function.name().trim(),
                function.arguments().stream().mapToInt(arg -> resolved.get(arg).index).toArray());
            case BinaryExpr binary -> binaryKey(binary.operator(), resolved.get(binary.left()).index,
                resolved.get(binary.right()).index);
        };
        ValueId existing = index.get(key);
        if (existing != null) return existing;
        if (entries.size() == maximumEntries) throw new IllegalStateException("semantic value arena capacity exceeded");
        var id = new ValueId(owner, entries.size());
        entries.add(key);
        index.put(key, id);
        return id;
    }

    private Key binaryKey(BinaryOperator operator, int left, int right) {
        var a = entries.get(left);
        var b = entries.get(right);
        if (a.atom() instanceof ExactRational x && b.atom() instanceof ExactRational y) {
            var folded = ExprValueFactory.foldOrderedNumbers(operator, x, y);
            if (folded != null) return new Key(Kind.NUMBER, folded, NO_EDGES);
        }
        var kind = switch (operator) {
            case ADD -> Kind.ADD;
            case MUL -> Kind.MUL;
            case SUB -> Kind.SUB;
            case DIV -> Kind.DIV;
            case POW -> Kind.POW;
        };
        if (kind != Kind.ADD && kind != Kind.MUL) return new Key(kind, "", new int[]{left, right});
        var counts = new TreeMap<Integer, Integer>();
        addOperands(counts, kind, left);
        addOperands(counts, kind, right);
        var edges = new int[Math.multiplyExact(counts.size(), 2)];
        int position = 0;
        int total = 0;
        for (var term : counts.entrySet()) {
            edges[position++] = term.getKey();
            edges[position++] = term.getValue();
            total = Math.addExact(total, term.getValue()); // Match the existing AC operand-count bound.
        }
        return new Key(kind, "", edges);
    }

    private void addOperands(TreeMap<Integer, Integer> counts, Kind kind, int child) {
        Key key = entries.get(child);
        if (key.kind() != kind) {
            counts.merge(child, 1, Math::addExact);
        } else {
            for (int i = 0; i < key.edges().length; i += 2)
                counts.merge(key.edges()[i], key.edges()[i + 1], Math::addExact);
        }
    }

    public synchronized int size() {
        requireOpen();
        return entries.size();
    }

    /** Deterministic payload accounting, not an estimate of JVM heap or hash-map overhead. */
    public synchronized long structuralBytes() {
        requireOpen();
        long bytes = 0;
        for (var key : entries) bytes = Math.addExact(bytes, nodeStructuralBytes(key));
        return bytes;
    }

    private static long nodeStructuralBytes(Key key) {
        return 12L + 2L * atomText(key).length() + 4L * key.edges().length;
    }

    /** Raw canonical DAG payload, excluding unrelated or intermediate arena entries. */
    public record Footprint(int entryCount, long structuralBytes) { }

    /**
     * Count each node reachable from the supplied local root exactly once.
     * Edges always refer to earlier entries, so a descending sparse bit-set walk
     * needs neither recursion, expanded AC operands, nor digest computation.
     * The byte convention is identical to {@link #structuralBytes()}.
     */
    public synchronized Footprint reachableFootprint(ValueId root) {
        requireOpen();
        if (Objects.requireNonNull(root).owner != owner) throw new IllegalArgumentException("foreign value ID");
        var reachable = new BitSet();
        reachable.set(root.index);
        int count = 0;
        long bytes = 0;
        for (int i = root.index; i >= 0; i = reachable.previousSetBit(i - 1)) {
            Key key = entries.get(i);
            count++;
            bytes = Math.addExact(bytes, nodeStructuralBytes(key));
            int stride = key.unordered() ? 2 : 1;
            for (int j = 0; j < key.edges().length; j += stride) reachable.set(key.edges()[j]);
        }
        return new Footprint(count, bytes);
    }

    public synchronized int digestComputations() { requireOpen(); return digests.size(); }

    public record Operand(ValueId value, int multiplicity) { }
    public record NodeView(Kind kind, String atom, List<Operand> operands) {
        public NodeView { operands = List.copyOf(operands); }
    }

    /** Owner-local semantic children, retaining multiplicities without expanding or hashing a value. */
    public synchronized NodeView describe(ValueId id) {
        requireOpen();
        if (Objects.requireNonNull(id).owner != owner) throw new IllegalArgumentException("foreign value ID");
        Key node = entries.get(id.index);
        var children = new ArrayList<Operand>();
        int stride = node.unordered() ? 2 : 1;
        for (int i = 0; i < node.edges().length; i += stride) {
            ValueId child = index.get(entries.get(node.edges()[i]));
            children.add(new Operand(child, node.unordered() ? node.edges()[i + 1] : 1));
        }
        return new NodeView(node.kind(), atomText(node), children);
    }

    /** One suspended DFS frame per active ancestor, not per unresolved operand. */
    private static final class SnapshotVisit {
        final int id;
        final Key key;
        final int[] edges;
        int next;

        SnapshotVisit(int id, Key key, int[] edges) {
            this.id = id;
            this.key = key;
            this.edges = edges;
        }
    }

    private SnapshotVisit snapshotVisit(int id) {
        Key key = entries.get(id);
        return new SnapshotVisit(id, key, snapshotEdges(key));
    }

    /** Canonical reachable DAG with allocation-independent local numbering. */
    public synchronized ExprValueSnapshot.Snapshot snapshot(ValueId root) {
        String expected = digest(root); // Validate ownership and populate the bounded Merkle cache.
        var numbering = new HashMap<Integer, Integer>();
        var nodes = new ArrayList<ExprValueSnapshot.Node>();
        var pending = new ArrayDeque<SnapshotVisit>();
        pending.push(snapshotVisit(root.index));
        while (!pending.isEmpty()) {
            var visit = pending.peek();
            var key = visit.key;
            int[] edges = visit.edges;
            if (visit.next < edges.length) {
                int child = edges[visit.next];
                visit.next += key.unordered() ? 2 : 1;
                if (!numbering.containsKey(child)) pending.push(snapshotVisit(child));
                continue;
            }
            var mapped = new ArrayList<Integer>(edges.length);
            for (int i = 0; i < edges.length; i++)
                mapped.add(key.unordered() && i % 2 == 1 ? edges[i] : numbering.get(edges[i]));
            numbering.put(visit.id, nodes.size());
            nodes.add(new ExprValueSnapshot.Node(key.kind().name(), atomText(key), mapped));
            pending.pop();
        }
        return new ExprValueSnapshot.Snapshot(ExprValueSnapshot.VERSION, numbering.get(root.index), expected, nodes);
    }

    private int[] snapshotEdges(Key key) {
        if (!key.unordered()) return key.edges();
        var pairs = new ArrayList<int[]>();
        for (int i = 0; i < key.edges().length; i += 2) pairs.add(new int[]{key.edges()[i], key.edges()[i + 1]});
        pairs.sort((a, b) -> Arrays.compareUnsigned(digests.get(a[0]), digests.get(b[0])));
        int[] result = new int[key.edges().length];
        for (int i = 0; i < pairs.size(); i++) { result[2 * i] = pairs.get(i)[0]; result[2 * i + 1] = pairs.get(i)[1]; }
        return result;
    }

    private static String atomText(Key key) {
        return key.atom() instanceof ExactRational n ? n.canonicalText() : (String) key.atom();
    }

    /** Re-intern every node; require the digest supplied by the caller's source binding. Atomic on rejection. */
    public synchronized ValueId restore(ExprValueSnapshot.Snapshot snapshot, String expectedDigest, int maximumBytes) {
        requireOpen();
        if (!ExprValueSnapshot.VERSION.equals(snapshot.version()) || !snapshot.digest().equals(expectedDigest)
                || snapshot.nodes().isEmpty() || snapshot.nodes().size() > maximumEntries
                || snapshot.root() != snapshot.nodes().size() - 1 || maximumBytes < 1
                || ExprValueSnapshot.encodedSize(snapshot) > maximumBytes)
            throw new IllegalArgumentException("snapshot binding or limit");
        int start = entries.size(), digestStart = digests.size();
        try {
            var mapped = new ArrayList<ValueId>(snapshot.nodes().size());
            var distinct = new java.util.HashSet<ValueId>();
            for (var node : snapshot.nodes()) {
                ValueId id = restoreNode(node, mapped);
                if (!distinct.add(id)) throw new IllegalArgumentException("duplicate snapshot node");
                mapped.add(id);
            }
            var root = mapped.get(snapshot.root());
            requireReachableNodes(snapshot);
            if (!digest(root).equals(expectedDigest))
                throw new IllegalArgumentException("snapshot structure differs from binding");
            return root;
        } catch (RuntimeException rejected) {
            while (entries.size() > start) index.remove(entries.removeLast());
            while (digests.size() > digestStart) digests.removeLast();
            throw rejected;
        }
    }

    /**
     * All edges have already been validated as backward references by restoreNode.
     * A reverse pass therefore checks reachability without reconstructing a second snapshot.
     */
    private static void requireReachableNodes(ExprValueSnapshot.Snapshot snapshot) {
        boolean[] reachable = new boolean[snapshot.nodes().size()];
        reachable[snapshot.root()] = true;
        for (int i = snapshot.root(); i >= 0; i--) {
            if (!reachable[i]) throw new IllegalArgumentException("unreachable snapshot node");
            var node = snapshot.nodes().get(i);
            boolean ac = Kind.ADD.name().equals(node.kind()) || Kind.MUL.name().equals(node.kind());
            for (int j = 0; j < node.edges().size(); j += ac ? 2 : 1)
                reachable[node.edges().get(j)] = true;
        }
    }

    private ValueId restoreNode(ExprValueSnapshot.Node node, List<ValueId> mapped) {
        Kind kind = Kind.valueOf(node.kind());
        boolean ac = kind == Kind.ADD || kind == Kind.MUL;
        int[] edges = new int[node.edges().size()];
        for (int i = 0; i < edges.length; i++) {
            int value = node.edges().get(i);
            if (ac && i % 2 == 1) {
                if (value < 1) throw new IllegalArgumentException("nonpositive multiplicity");
                edges[i] = value;
            } else {
                if (value < 0 || value >= mapped.size()) throw new IllegalArgumentException("non-topological snapshot");
                edges[i] = mapped.get(value).index;
            }
        }
        Object atom = validateSnapshotNode(kind, node.atom(), edges);
        if (ac) edges = canonicalAcEdges(kind, edges);
        var key = new Key(kind, atom, edges);
        if (kind == Kind.SUB || kind == Kind.DIV) {
            var operator = kind == Kind.SUB ? BinaryOperator.SUB : BinaryOperator.DIV;
            if (!key.equals(binaryKey(operator, edges[0], edges[1])))
                throw new IllegalArgumentException("noncanonical numeric operator");
        }
        var existing = index.get(key);
        if (existing != null) return existing;
        if (entries.size() == maximumEntries) throw new IllegalArgumentException("snapshot arena capacity");
        var id = new ValueId(owner, entries.size());
        entries.add(key); index.put(key, id);
        return id;
    }

    private Object validateSnapshotNode(Kind kind, String atom, int[] edges) {
        switch (kind) {
            case NUMBER -> {
                var number = ExactRational.fromCanonicalText(atom);
                if (edges.length != 0 || !number.canonicalText().equals(atom)) throw new IllegalArgumentException("noncanonical number");
                return number;
            }
            case VARIABLE, SCOPED -> {
                var variable = new VariableExpr(atom);
                if (edges.length != 0 || variable.symbol().isPresent() != (kind == Kind.SCOPED))
                    throw new IllegalArgumentException("invalid variable node");
            }
            case FUNCTION -> {
                if (atom.isBlank() || !atom.trim().equals(atom)) throw new IllegalArgumentException("invalid function node");
            }
            default -> {
                if (!atom.isEmpty() || ((kind == Kind.ADD || kind == Kind.MUL)
                        ? edges.length < 2 || edges.length % 2 != 0 : edges.length != 2))
                    throw new IllegalArgumentException("invalid operator node");
            }
        }
        return atom;
    }

    private int[] canonicalAcEdges(Kind kind, int[] edges) {
        var sorted = new TreeMap<Integer, Integer>();
        int total = 0;
        for (int i = 0; i < edges.length; i += 2) {
            if (entries.get(edges[i]).kind() == kind || sorted.put(edges[i], edges[i + 1]) != null)
                throw new IllegalArgumentException("noncanonical AC node");
            total = Math.addExact(total, edges[i + 1]);
        }
        if (total < 2) throw new IllegalArgumentException("AC node arity");
        int at = 0;
        for (var term : sorted.entrySet()) { edges[at++] = term.getKey(); edges[at++] = term.getValue(); }
        return edges;
    }

    /**
     * Stable SHA-256 Merkle identity. Every field is versioned, length-framed and
     * ordered by semantic role. AC child digests sort independently of local IDs.
     * The digest is evidence for cross-process comparison, never an interning key.
     */
    public synchronized String digest(ValueId id) {
        requireOpen();
        if (Objects.requireNonNull(id, "id").owner != owner) throw new IllegalArgumentException("foreign value ID");
        if (digests.size() <= id.index) {
            MessageDigest hash;
            try {
                hash = MessageDigest.getInstance("SHA-256");
            } catch (NoSuchAlgorithmException impossible) {
                throw new IllegalStateException(impossible);
            }
            // Children are older than their parents. Each entry is hashed at most once.
            while (digests.size() <= id.index) digests.add(hashNode(hash, entries.get(digests.size())));
        }
        return DIGEST_VERSION + ":" + HexFormat.of().formatHex(digests.get(id.index));
    }

    private byte[] hashNode(MessageDigest hash, Key key) {
        text(hash, DIGEST_VERSION);
        text(hash, key.kind().name());
        text(hash, key.atom() instanceof ExactRational number ? number.canonicalText() : (String) key.atom());
        integer(hash, key.edges().length);
        if (key.unordered()) {
            var terms = new ArrayList<DigestCount>();
            for (int i = 0; i < key.edges().length; i += 2)
                terms.add(new DigestCount(digests.get(key.edges()[i]), key.edges()[i + 1]));
            terms.sort((a, b) -> {
                int order = Arrays.compareUnsigned(a.digest(), b.digest());
                return order != 0 ? order : Integer.compare(a.count(), b.count());
            });
            for (var term : terms) {
                hash.update(term.digest());
                integer(hash, term.count());
            }
        } else {
            for (int child : key.edges()) hash.update(digests.get(child));
        }
        return hash.digest();
    }

    // Preserve exact Java string identity, including unpaired UTF-16 code units.
    private static void text(MessageDigest hash, String value) {
        integer(hash, value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            hash.update((byte) (c >>> 8));
            hash.update((byte) c);
        }
    }

    private static void integer(MessageDigest hash, int value) {
        for (int shift = 24; shift >= 0; shift -= 8) hash.update((byte) (value >>> shift));
    }

    private void requireOpen() {
        if (closed) throw new IllegalStateException("semantic value arena is closed");
    }

    @Override public synchronized void close() {
        for (var projection : projections) {
            projection.source = null;
            projection.values.clear();
        }
        projections.clear();
        entries.clear();
        index.clear();
        digests.clear();
        closed = true;
    }
}
