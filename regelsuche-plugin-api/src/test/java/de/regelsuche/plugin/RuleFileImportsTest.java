package de.regelsuche.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RuleFileImportsTest {
    @TempDir Path temp;
    private final RuleFileParser parser = new RuleFileParser();

    @Test
    void expandsAtImportPositionsAndDeduplicatesDiamondsWithCompleteProvenance() throws Exception {
        Path root = write("main.rules", rule("before") + """
            import "parts/left.rules"
            import "parts/right.rules"
            import "./parts/left.rules"
            """ + rule("after"));
        Path left = write("parts/left.rules", "import \"../bridge.rules\"\n" + rule("left"));
        Path bridge = write("bridge.rules", "import \"shared.rules\"\n");
        Path shared = write("shared.rules", rule("shared"));
        Path right = write("parts/right.rules", "import \"../shared.rules\"\n" + rule("right"));

        var parsed = parser.parse(root);

        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        assertEquals(List.of("before", "shared", "left", "right", "after"),
            parsed.entries().stream().map(RuleFileParser.Entry::id).toList());
        assertEquals(List.of(root, left, bridge, shared, right), parsed.files());
        assertEquals(List.of(root, shared, left, right, root),
            parsed.entries().stream().map(parsed::sourceOf).toList());
        assertEquals(parsed.entries(), parser.parse(root).entries());
        assertEquals(parsed.files(), parser.parse(root).files());
        assertEquals(parsed, parser.parse(root));
        assertEquals(parsed.hashCode(), parser.parse(root).hashCode());
        assertThrows(UnsupportedOperationException.class, () -> parsed.files().clear());
    }

    @Test
    void diagnosticsKeepTheImportedSourceAndOriginalLine() throws Exception {
        Path root = write("main.rules", "import \"broken.rules\"\n" + rule("good"));
        Path broken = write("broken.rules", "# comment\nrule broken:\n  replace: x\n");

        var parsed = parser.parse(root);

        assertTrue(parsed.hasErrors());
        assertTrue(parsed.diagnostics().stream().anyMatch(diagnostic ->
            diagnostic.path().equals(broken) && diagnostic.line() == 2
                && diagnostic.message().contains("pattern")), parsed.diagnostics().toString());
        assertEquals(List.of(root, broken), parsed.files());
    }

    @Test
    void missingImportIsAnErrorAtTheImportSiteAndMissingEntrypointStillThrows() throws Exception {
        Path root = write("main.rules", "# comment\nimport \"missing.rules\"\n" + rule("good"));

        var parsed = parser.parse(root);

        assertTrue(parsed.hasErrors());
        assertTrue(parsed.diagnostics().stream().anyMatch(diagnostic ->
            diagnostic.path().equals(root) && diagnostic.line() == 2
                && diagnostic.message().contains("missing.rules")), parsed.diagnostics().toString());
        assertThrows(IllegalArgumentException.class, () -> parser.parse(temp.resolve("absent.rules")));
    }

    @Test
    void rejectsCyclesBeforeRepeatedImportDeduplication() throws Exception {
        Path root = write("main.rules", "import \"nested/child.rules\"\n" + rule("root"));
        Path child = write("nested/child.rules", "import \"../main.rules\"\n" + rule("child"));

        var parsed = parser.parse(root);

        assertTrue(parsed.hasErrors());
        assertTrue(parsed.diagnostics().stream().anyMatch(diagnostic ->
            diagnostic.path().equals(child) && diagnostic.line() == 1
                && diagnostic.message().toLowerCase().contains("cycle")), parsed.diagnostics().toString());
        assertEquals(List.of(root, child), parsed.files());
    }

    @Test
    void duplicateIdsAcrossFilesAreErrorsAndRetainBothOrigins() throws Exception {
        Path root = write("main.rules", "import \"first.rules\"\nimport \"second.rules\"\n");
        Path first = write("first.rules", rule("same"));
        Path second = write("second.rules", rule("same"));

        var parsed = parser.parse(root);

        assertTrue(parsed.hasErrors());
        assertEquals(List.of(first, second), parsed.entries().stream().map(parsed::sourceOf).toList());
        assertTrue(parsed.diagnostics().stream().anyMatch(diagnostic ->
            diagnostic.path().equals(second) && diagnostic.line() == 1
                && diagnostic.message().contains("Duplicate entry id 'same'")
                && diagnostic.message().contains("first.rules")), parsed.diagnostics().toString());
    }

    @Test
    void importsPreserveIndependentNamespacesAndUnicodeContent() throws Exception {
        Path root = write("main.rules", """
            namespace Outer
            import "größen.rules"
            rule local (x : Real) : x + 0 = x
            end Outer
            """);
        Path imported = write("größen.rules", """
            namespace Inner
            rule bounded (x : ℝ) (lower : 0 ≤ x) : x * 1 = x
              explanation: "Größen über ℝ"
            end Inner
            """);

        var parsed = parser.parse(root);

        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        assertEquals(List.of("Inner.bounded", "Outer.local"),
            parsed.entries().stream().map(RuleFileParser.Entry::id).toList());
        assertEquals(imported, parsed.sourceOf(parsed.entries().getFirst()));
        assertEquals("Größen über ℝ", ((RuleFileParser.RuleDefinition) parsed.entries().getFirst()).explanation());
    }

    @Test
    void rejectsAbsoluteAndParentEscapesWithoutReadingOutsideTheEntryDirectory() throws Exception {
        Path outside = write("outside.rules", rule("outside"));
        for (String importPath : List.of(outside.toString(), "../outside.rules", "C:/outside.rules")) {
            Path root = write("package/main.rules", "import \"" + importPath + "\"\n");
            var parsed = parser.parse(root);
            assertTrue(parsed.hasErrors(), importPath);
            assertTrue(parsed.entries().isEmpty(), importPath);
            assertEquals(List.of(root), parsed.files());
        }
    }

    @Test
    void rejectsSymlinkedFilesAndDirectoriesInsideAndOutsideTheRoot() throws Exception {
        Path outside = write("outside.rules", rule("outside"));
        Path inside = write("package/real/inside.rules", rule("inside"));
        Files.createSymbolicLink(temp.resolve("package/escape.rules"), outside);
        Files.createSymbolicLink(temp.resolve("package/alias.rules"), inside);
        Files.createSymbolicLink(temp.resolve("package/directory-alias"), inside.getParent());
        Path root = write("package/main.rules", """
            import "real/inside.rules"
            import "alias.rules"
            import "directory-alias/inside.rules"
            import "escape.rules"
            """);

        var parsed = parser.parse(root);

        assertTrue(parsed.hasErrors());
        assertEquals(List.of("inside"), parsed.entries().stream().map(RuleFileParser.Entry::id).toList());
        assertEquals(List.of(root, inside), parsed.files());
        assertEquals(List.of(2, 3, 4), parsed.diagnostics().stream()
            .filter(diagnostic -> diagnostic.message().contains("Symlinked import"))
            .map(RuleFileParser.RuleFileDiagnostic::line).toList());
    }

    @Test
    void malformedImportsAndDirectoriesAreExplicitErrors() throws Exception {
        for (String declaration : List.of("import", "import unquoted.rules", "import \"\"",
                "import \"file.rules\" trailing", "import \".\"")) {
            Path root = write("main.rules", declaration + "\n" + rule("local"));
            assertTrue(parser.parse(root).hasErrors(), declaration);
        }
    }

    @Test
    void rawParserDoesNotPerformImplicitFileIo() {
        var parsed = parser.parse(Path.of("memory.rules"), List.of("import \"other.rules\""));
        assertTrue(parsed.hasErrors());
        assertTrue(parsed.entries().isEmpty());
    }

    @Test
    void boundsImportDepthAndUniqueFileCount() throws Exception {
        for (int index = 0; index < 34; index++) {
            write("depth/" + index + ".rules", index < 33
                ? "import \"" + (index + 1) + ".rules\"\n" : rule("last"));
        }
        var deep = parser.parse(temp.resolve("depth/0.rules"));
        assertTrue(deep.hasErrors());
        assertTrue(deep.diagnostics().stream().anyMatch(diagnostic ->
            diagnostic.message().toLowerCase().contains("depth")), deep.diagnostics().toString());

        StringBuilder imports = new StringBuilder();
        for (int index = 0; index < 257; index++) {
            write("wide/" + index + ".rules", "# empty\n");
            imports.append("import \"").append(index).append(".rules\"\n");
        }
        var wide = parser.parse(write("wide/main.rules", imports.toString()));
        assertTrue(wide.hasErrors());
        assertTrue(wide.diagnostics().stream().anyMatch(diagnostic ->
            diagnostic.message().contains("file count")), wide.diagnostics().toString());
    }

    @Test
    void boundsIndividualAndAggregateUtf8Bytes() throws Exception {
        Path oversized = write("large.rules", "#" + "x".repeat(1_048_576));
        var single = parser.parse(oversized);
        assertTrue(single.hasErrors());
        assertTrue(single.diagnostics().stream().anyMatch(diagnostic ->
            diagnostic.message().contains("byte")));

        StringBuilder imports = new StringBuilder();
        for (int index = 0; index < 9; index++) {
            write("aggregate/" + index + ".rules", "#" + "x".repeat(1_000_000));
            imports.append("import \"").append(index).append(".rules\"\n");
        }
        var aggregate = parser.parse(write("aggregate/main.rules", imports.toString()));
        assertTrue(aggregate.hasErrors());
        assertTrue(aggregate.diagnostics().stream().anyMatch(diagnostic ->
            diagnostic.message().contains("package byte")), aggregate.diagnostics().toString());
    }

    @Test
    void legacyPackageConstructorSuppliesLocalProvenance() {
        Path path = Path.of("memory.rules");
        var entry = parser.parse(path, rule("local").lines().toList()).entries().getFirst();
        var parsed = new RuleFileParser.RulePackage(path, List.of(entry), List.of());

        assertEquals(path, parsed.sourceOf(entry));
        assertEquals(List.of(path), parsed.files());
        assertThrows(NullPointerException.class, () -> parsed.sourceOf(null));
        var unrelated = parser.parse(path, rule("other").lines().toList()).entries().getFirst();
        assertThrows(IllegalArgumentException.class, () -> parsed.sourceOf(unrelated));
    }

    private Path write(String relative, String content) throws IOException {
        Path file = temp.resolve(relative);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, StandardCharsets.UTF_8).toRealPath();
    }

    private static String rule(String id) {
        return "rule " + id + ":\n  pattern: " + id + " + 0\n  replace: " + id + "\n";
    }
}
