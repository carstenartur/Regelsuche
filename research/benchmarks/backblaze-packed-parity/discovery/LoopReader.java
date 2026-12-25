import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import de.regelsuche.ast.iteration.TableXorReduction;
import de.regelsuche.ast.iteration.TableXorReduction.Axis;
import de.regelsuche.ast.iteration.TableXorReduction.Storage;

import java.io.IOException;
import java.net.URI;
import java.util.*;
import javax.tools.*;

/** Recognizes a restricted loop language under the seven-argument CodingLoop contract.
 * No source execution, name-based loop classification or general Java equivalence claim. */
final class LoopReader {
    record Match(TableXorReduction source, boolean transposed) {}
    private record Write(List<Axis> axes, String target, String op, String value) {}
    private final List<Write> writes = new ArrayList<>();
    private final List<Axis> axes = new ArrayList<>();
    private static final List<String> ROLES = List.of("C", "X", "N", "Y", "K", "L", "B");
    private static final String COEFFICIENT = "[u(C[o][i])]";
    private static final String SHARED_INDEX = "[u(X[i][p])]"; // no output dependence
    private static final String PRODUCT = "T" + COEFFICIENT + SHARED_INDEX;
    private static final String REVERSED = "T" + SHARED_INDEX + COEFFICIENT;

    static Optional<Match> read(String java, String entry) throws IOException {
        var file = new SimpleJavaFileObject(URI.create("string:///Loop.java"), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignore) { return java; }
        };
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var manager = compiler.getStandardFileManager(diagnostics, null, null)) {
            var task = (JavacTask) compiler.getTask(null, manager, diagnostics,
                    List.of("-proc:none"), null, List.of(file));
            var unit = task.parse().iterator().next();
            if (!diagnostics.getDiagnostics().isEmpty()) return Optional.empty();
            var methods = unit.getTypeDecls().stream().filter(ClassTree.class::isInstance)
                    .map(ClassTree.class::cast).flatMap(c -> c.getMembers().stream())
                    .filter(MethodTree.class::isInstance).map(MethodTree.class::cast)
                    .filter(m -> m.getName().contentEquals(entry)).toList();
            if (methods.size() != 1) return Optional.empty();
            try {
                return Optional.of(new LoopReader().extract(methods.getFirst()));
            } catch (IllegalArgumentException ex) {
                return Optional.empty();
            }
        }
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("outside supported reduction language");
    }

    private Match extract(MethodTree method) {
        var args = method.getParameters();
        require(args.size() == ROLES.size() && method.getBody() != null);
        var names = new HashMap<String, String>();
        for (int i = 0; i < args.size(); i++) {
            require(args.get(i).getType().toString().equals(i == 0 || i == 1 || i == 3 ? "byte[][]" : "int"));
            names.put(args.get(i).getName().toString(), ROLES.get(i));
        }
        visit(method.getBody(), names);
        require(writes.size() == 2 || writes.size() == 3);
        Write first = writes.getFirst(), update = writes.get(1);
        require(update.op.equals("^=") && update.axes.size() == 3);
        boolean reversed = update.value.equals(REVERSED);
        require(reversed || update.value.equals(PRODUCT));
        Storage storage;
        if (writes.size() == 2) {
            require(first.axes.equals(update.axes.stream().filter(a -> a != Axis.INPUT).toList()));
            require(first.target.equals("Y[o][p]") && update.target.equals(first.target));
            require(first.op.equals("=") && first.value.equals(update.value.replace("[i]", "[0]")));
            storage = Storage.FIRST_STORE_THEN_XOR;
        } else {
            var last = writes.getLast();
            require(first.axes.equals(update.axes.subList(0, 2)) && last.axes.equals(first.axes));
            require(first.target.equals("acc") && update.target.equals("acc") && first.value.equals("0"));
            require(last.target.equals("Y[o][p]") && last.op.equals("=") && last.value.equals("byte(acc)"));
            storage = Storage.ZERO_XOR_REDUCE_THEN_STORE;
        }
        return new Match(new TableXorReduction(update.axes, storage), reversed);
    }

    private static String expr(ExpressionTree node, Map<String, String> env) {
        if (node instanceof ParenthesizedTree p) return expr(p.getExpression(), env);
        if (node instanceof IdentifierTree id && env.containsKey(id.getName().toString()))
            return env.get(id.getName().toString());
        if (node instanceof LiteralTree l && l.getValue() instanceof Integer i) return i.toString();
        if (node instanceof MemberSelectTree m && m.toString().equals("Galois.MULTIPLICATION_TABLE")
                && !env.containsKey("Galois")) return "T";
        if (node instanceof ArrayAccessTree a)
            return expr(a.getExpression(), env) + "[" + expr(a.getIndex(), env) + "]";
        if (node instanceof BinaryTree b) {
            String left = expr(b.getLeftOperand(), env), right = expr(b.getRightOperand(), env);
            if (b.getKind() == Tree.Kind.AND && right.equals("255")) return "u(" + left + ")";
            if (b.getKind() == Tree.Kind.PLUS && left.equals("L") && right.equals("B")) return "end";
        }
        if (node instanceof TypeCastTree c && c.getType().toString().equals("byte"))
            return "byte(" + expr(c.getExpression(), env) + ")";
        throw new IllegalArgumentException("unsupported expression");
    }

    private void visit(StatementTree statement, Map<String, String> env) {
        if (statement instanceof BlockTree block) {
            var local = new HashMap<>(env);
            for (var item : block.getStatements()) visit(item, local);
        } else if (statement instanceof ForLoopTree loop) {
            loop(loop, new HashMap<>(env));
        } else if (statement instanceof VariableTree v) {
            String val = expr(v.getInitializer(), env);
            if (v.getType().toString().equals("int") && val.equals("0")
                    && !v.getModifiers().getFlags().contains(javax.lang.model.element.Modifier.FINAL)) {
                writes.add(new Write(List.copyOf(axes), "acc", "=", val));
                val = "acc";
            } else {
                require(!val.contains("acc") && (!val.startsWith("Y[") || val.equals("Y[o]")));
            }
            require(env.putIfAbsent(v.getName().toString(), val) == null);
        } else if (statement instanceof ExpressionStatementTree s) {
            ExpressionTree e = s.getExpression();
            if (e instanceof AssignmentTree a && a.getVariable() instanceof ArrayAccessTree)
                writes.add(new Write(List.copyOf(axes), expr(a.getVariable(), env), "=", expr(a.getExpression(), env)));
            else if (e instanceof CompoundAssignmentTree a && e.getKind() == Tree.Kind.XOR_ASSIGNMENT)
                writes.add(new Write(List.copyOf(axes), expr(a.getVariable(), env), "^=", expr(a.getExpression(), env)));
            else throw new IllegalArgumentException("unsupported write");
        } else throw new IllegalArgumentException("unsupported statement");
    }

    private void loop(ForLoopTree loop, Map<String, String> env) {
        require(loop.getInitializer().size() == 1 && loop.getInitializer().getFirst() instanceof VariableTree);
        var init = (VariableTree) loop.getInitializer().getFirst();
        String id = init.getName().toString();
        require(init.getType().toString().equals("int") && loop.getCondition() instanceof BinaryTree);
        var cond = (BinaryTree) loop.getCondition();
        require(cond.getKind() == Tree.Kind.LESS_THAN && cond.getLeftOperand().toString().equals(id));
        require(loop.getUpdate().size() == 1 && loop.getUpdate().getFirst().getExpression() instanceof UnaryTree);
        var step = (UnaryTree) loop.getUpdate().getFirst().getExpression();
        require((step.getKind() == Tree.Kind.POSTFIX_INCREMENT || step.getKind() == Tree.Kind.PREFIX_INCREMENT)
                && step.getExpression().toString().equals(id));
        String start = expr(init.getInitializer(), env);
        Axis axis = switch (expr(cond.getRightOperand(), env)) {
            case "K" -> Axis.OUTPUT;
            case "end" -> Axis.POSITION;
            case "N" -> Axis.INPUT;
            default -> throw new IllegalArgumentException("unknown bound");
        };
        boolean scalar = !writes.isEmpty() && writes.getFirst().target.equals("acc");
        require(start.equals(axis == Axis.POSITION ? "L" : axis == Axis.INPUT && !scalar ? "1" : "0"));
        require(!axes.contains(axis) && env.putIfAbsent(id, switch (axis) {
            case INPUT -> "i"; case OUTPUT -> "o"; case POSITION -> "p";
        }) == null);
        axes.add(axis);
        visit(loop.getStatement(), env);
        axes.removeLast();
    }
}
