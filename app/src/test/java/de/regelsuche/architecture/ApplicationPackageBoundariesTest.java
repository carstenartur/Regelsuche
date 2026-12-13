package de.regelsuche.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;

/** Checks dependencies on actual app types, including qualified uses outside imports. */
class ApplicationPackageBoundariesTest {
    @Test
    void allApplicationPackagesHaveNoCycles() throws IOException {
        var sources = new LinkedHashMap<String, String>();
        Path root = repositoryRoot().resolve("app/src/main/java");
        try (var files = Files.walk(root)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                sources.put(root.relativize(file).toString().replace('\\', '/'), Files.readString(file));
            }
        }
        Map<String, Set<String>> edges = dependencies(sources);
        var failures = packageCycles(edges);
        assertTrue(failures.isEmpty(), () -> "Application package cycles: " + failures);
    }

    @Test
    void wildcardImportsOfInnerModuleTypesDoNotCreateAnAppBackedge() throws IOException {
        var edges = dependencies(Map.of(
            "example/a/Owned.java", "package example.a; public class Owned { example.b.Consumer consumer; }",
            "example/b/Consumer.java", """
                package example.b;
                import example.a.*;
                public class Consumer { InnerModuleType value; }
                """), Map.of(
            "example/a/InnerModuleType.java", "package example.a; public class InnerModuleType {}"));
        assertEquals(Set.of("example.b"), edges.get("example.a"));
        assertTrue(edges.get("example.b").isEmpty(), "an unused app type in a split package is not a dependency");
        assertTrue(packageCycles(edges).isEmpty());
    }

    @Test
    void wildcardImportsStillResolveAppOwnedTypesThatAreActuallyUsed() throws IOException {
        var edges = dependencies(Map.of(
            "example/a/Owned.java", "package example.a; public class Owned { example.b.Consumer consumer; }",
            "example/b/Consumer.java", """
                package example.b;
                import example.a.*;
                public class Consumer { Owned value; }
                """));
        assertEquals(Set.of("example.a"), edges.get("example.b"));
        assertFalse(packageCycles(edges).isEmpty(), "a used wildcard type must retain the real cycle");
    }

    @Test
    void wildcardResolutionUsesSymbolsRatherThanMatchingIdentifierNames() throws IOException {
        var edges = dependencies(Map.of(
            "example/a/Owned.java", "package example.a; public class Owned {}",
            "example/b/Consumer.java", """
                package example.b;
                import example.a.*;
                class Consumer { int echo(int Owned) { return Owned; } }
                """,
            "example/c/Consumer.java", """
                package example.c;
                import example.a.*;
                import inner.Owned;
                class Consumer { Owned value; }
                """), Map.of("inner/Owned.java", "package inner; public class Owned {}"));
        assertTrue(edges.get("example.b").isEmpty(), "a parameter name is not a type reference");
        assertTrue(edges.get("example.c").isEmpty(), "an explicit inner-module type wins over a wildcard");
    }

    @Test
    void staticAndNestedTypeWildcardsOnlyAddOwnersOfUsedSymbols() throws IOException {
        var edges = dependencies(Map.of(
            "example/a/Owned.java", """
                package example.a;
                public class Owned {
                    public static int value() { return 1; }
                    public static class Nested {}
                }
                """,
            "example/b/Consumer.java", """
                package example.b;
                import static example.a.Owned.*;
                class Consumer { int result = value(); Nested nested; }
                """,
            "example/c/Consumer.java", """
                package example.c;
                import example.a.Owned.*;
                class Consumer { Nested nested; }
                """,
            "example/d/Consumer.java", """
                package example.d;
                import static example.a.Owned.*;
                class Consumer { int value; }
                """));
        assertEquals(Set.of("example.a"), edges.get("example.b"));
        assertEquals(Set.of("example.a"), edges.get("example.c"));
        assertTrue(edges.get("example.d").isEmpty());
    }

    @Test
    void dependenciesIncludeNestedImportsAndQualifiedUsesWithoutConflatingSplitPackages() throws IOException {
        var edges = dependencies(Map.of(
            "example/a/Owner.java", "package example.a; public class Owner { public static class Nested {} }",
            "example/b/Consumer.java", """
                package example.b;
                import example.a.Owner.Nested;
                import example.b.InnerModuleType;
                class Consumer { example.c.Other value; }
                """,
            "example/c/Other.java", "package example.c; public class Other {}",
            "example/d/Consumer.java", """
                package example.d;
                import example.a.TypeOwnedByAnInnerModule;
                // example.c.Other in a comment must not become a dependency.
                class Consumer {}
                """), Map.of(
            "example/b/InnerModuleType.java", "package example.b; public class InnerModuleType {}",
            "example/a/TypeOwnedByAnInnerModule.java", "package example.a; public class TypeOwnedByAnInnerModule {}"));
        assertEquals(Set.of("example.a", "example.c"), edges.get("example.b"));
        assertTrue(edges.get("example.d").isEmpty());
    }

    @Test
    void cycleDetectionIncludesCyclesThroughPackagesOutsideTheEntryBoundary() {
        var edges = Map.of("a", Set.of("b"), "b", Set.of("c"), "c", Set.of("a"));
        assertEquals(List.of("a", "b", "c", "a"), cycleFrom("a", "a", edges, new LinkedHashSet<>()));
        assertTrue(cycleFrom("a", "a", Map.of("a", Set.of("b")), new LinkedHashSet<>()).isEmpty());
    }

    @Test
    void cycleDetectionIncludesReachableAndDisconnectedNewPackages() {
        var edges = Map.of(
            "existing", Set.of("new.left"),
            "new.left", Set.of("new.right"), "new.right", Set.of("new.left"),
            "isolated.left", Set.of("isolated.right"), "isolated.right", Set.of("isolated.left"));
        var starts = packageCycles(edges).stream().map(List::getFirst).collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("new.left", "new.right", "isolated.left", "isolated.right"), starts);
    }

    @Test
    void serverComposesRoutesInsteadOfImplementingHttpUseCases() throws IOException {
        String server = Files.readString(repositoryRoot().resolve(
            "app/src/main/java/de/regelsuche/web/WebWorkbenchServer.java"));
        assertFalse(server.contains("HttpExchange"), "HTTP request handling belongs to route adapters");
        assertFalse(server.contains("new TransformationSearchService("));
        assertFalse(server.contains("new RuleDiscoveryService("));
        assertFalse(server.contains("new JsonWriter("));
    }

    private static Map<String, Set<String>> dependencies(Map<String, String> sources) throws IOException {
        return dependencies(sources, Map.of());
    }

    private static Map<String, Set<String>> dependencies(Map<String, String> sources,
                                                        Map<String, String> innerModuleSources) throws IOException {
        var compiler = ToolProvider.getSystemJavaCompiler();
        try (var manager = compiler.getStandardFileManager(null, null, null)) {
            var files = new ArrayList<Source>();
            sources.forEach((path, content) -> files.add(new Source(path, content)));
            innerModuleSources.forEach((path, content) -> files.add(new Source(path, content)));
            var ownedUris = sources.keySet().stream().map(Source::uri).collect(java.util.stream.Collectors.toSet());
            var diagnostics = new DiagnosticCollector<JavaFileObject>();
            var task = (JavacTask) compiler.getTask(null, manager, diagnostics, List.of("-proc:none", "-classpath",
                System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"))), null, files);
            var units = new ArrayList<CompilationUnitTree>();
            task.parse().forEach(units::add);
            units.removeIf(unit -> !ownedUris.contains(unit.getSourceFile().toUri()));
            var packagesByType = new LinkedHashMap<String, String>();
            var edges = new LinkedHashMap<String, Set<String>>();
            for (var unit : units) {
                String owner = unit.getPackageName().toString();
                edges.computeIfAbsent(owner, unused -> new LinkedHashSet<>());
                for (var declaration : unit.getTypeDecls()) {
                    if (declaration instanceof com.sun.source.tree.ClassTree type) {
                        packagesByType.put(owner + "." + type.getSimpleName(), owner);
                    }
                }
            }
            task.analyze();
            var errors = diagnostics.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR).toList();
            assertTrue(errors.isEmpty(), () -> "Cannot resolve application references: " + errors.stream().limit(5).toList());
            var trees = Trees.instance(task);
            for (var unit : units) {
                String owner = unit.getPackageName().toString();
                new TreePathScanner<Void, Void>() {
                    private void reference() {
                        // javac selects the actual symbol, including explicit-import precedence,
                        // shadowing, nested classes and static members from wildcard imports.
                        String topLevelType = null;
                        for (Element element = trees.getElement(getCurrentPath()); element != null;
                                element = element.getEnclosingElement()) {
                            if (element instanceof TypeElement type) topLevelType = type.getQualifiedName().toString();
                        }
                        String target = packagesByType.get(topLevelType);
                        if (target != null && !target.equals(owner)) edges.get(owner).add(target);
                    }
                    @Override public Void visitImport(ImportTree node, Void unused) {
                        // A wildcard makes names available; its actual uses below determine ownership.
                        if (node.getQualifiedIdentifier().toString().endsWith(".*")) return null;
                        return super.visitImport(node, unused);
                    }
                    @Override public Void visitIdentifier(IdentifierTree node, Void unused) {
                        reference();
                        return super.visitIdentifier(node, unused);
                    }
                    @Override public Void visitMemberSelect(MemberSelectTree node, Void unused) {
                        reference();
                        return super.visitMemberSelect(node, unused);
                    }
                }.scan(unit, null);
            }
            return edges;
        }
    }

    private static List<String> cycleFrom(String start, String current, Map<String, Set<String>> edges,
                                          LinkedHashSet<String> visited) {
        if (!visited.add(current)) return List.of();
        for (String next : edges.getOrDefault(current, Set.of())) {
            if (next.equals(start)) {
                var cycle = new ArrayList<>(visited);
                cycle.add(start);
                return cycle;
            }
            var found = cycleFrom(start, next, edges, visited);
            if (!found.isEmpty()) return found;
        }
        visited.remove(current);
        return List.of();
    }

    private static List<List<String>> packageCycles(Map<String, Set<String>> edges) {
        var failures = new ArrayList<List<String>>();
        for (String source : edges.keySet()) {
            List<String> cycle = cycleFrom(source, source, edges, new LinkedHashSet<>());
            if (!cycle.isEmpty()) failures.add(cycle);
        }
        return failures;
    }

    private static Path repositoryRoot() {
        Path current = Path.of(System.getProperty("regelsuche.repositoryRoot", "")).toAbsolutePath();
        while (current != null) {
            if (Files.exists(current.resolve("app/src/main/java"))) return current;
            current = current.getParent();
        }
        throw new IllegalStateException("Repository root not found");
    }

    private static final class Source extends SimpleJavaFileObject {
        private final String content;
        Source(String path, String content) {
            super(uri(path), Kind.SOURCE);
            this.content = content;
        }
        private static URI uri(String path) { return URI.create("string:///" + path); }
        @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) { return content; }
    }
}
