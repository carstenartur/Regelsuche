import com.sun.source.tree.CaseTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;

/** Structural decision count, computed on parsed source with no type resolution. */
public final class Complexity extends TreeScanner<Void, Void> {
    private final CompilationUnitTree unit;
    private final SourcePositions positions;
    private final Path file;
    private int decisions;

    private Complexity(CompilationUnitTree unit, SourcePositions positions, Path file) {
        this.unit = unit;
        this.positions = positions;
        this.file = file;
    }

    @Override public Void scan(Tree t, Void unused) {
        if (t != null) {
            decisions += switch (t.getKind()) {
                case IF, FOR_LOOP, ENHANCED_FOR_LOOP, WHILE_LOOP, DO_WHILE_LOOP, CATCH,
                     CONDITIONAL_AND, CONDITIONAL_OR, CONDITIONAL_EXPRESSION -> 1;
                case CASE -> (int) ((CaseTree) t).getLabels().stream()
                        .filter(label -> label.getKind() != Tree.Kind.DEFAULT_CASE_LABEL).count();
                default -> 0;
            };
        }
        return super.scan(t, unused);
    }

    @Override public Void visitMethod(MethodTree method, Void unused) {
        if (method.getBody() == null) return null;
        int enclosing = decisions;
        decisions = 0;
        scan(method.getBody(), null);
        long line = unit.getLineMap().getLineNumber(positions.getStartPosition(unit, method));
        System.out.printf("%s\t%s\t%d\t%d%n", file, method.getName(), line, 1 + decisions);
        decisions = enclosing;
        return null;
    }

    public static void main(String[] args) throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var errors = new DiagnosticCollector<JavaFileObject>();
        var root = Path.of(args[0]);
        try (var files = compiler.getStandardFileManager(errors, Locale.ROOT, StandardCharsets.UTF_8);
             var paths = Files.walk(root)) {
            var sources = paths.filter(p -> p.toString().endsWith(".java")).sorted().toList();
            var task = (JavacTask) compiler.getTask(null, files, errors, List.of("-proc:none"), null,
                    files.getJavaFileObjectsFromPaths(sources));
            var positions = Trees.instance(task).getSourcePositions();
            for (var unit : task.parse()) {
                var file = root.relativize(Path.of(unit.getSourceFile().toUri()));
                var visitor = new Complexity(unit, positions, file);
                visitor.scan(unit, null);
                System.out.printf("%s\t<initializers>\t0\t%d%n", file, visitor.decisions);
            }
            errors.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                    .findFirst().ifPresent(error -> { throw new IllegalStateException(error.toString()); });
        }
    }
}
