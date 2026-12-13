package de.regelsuche.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.export.DefaultTransformationExportService;
import de.regelsuche.graph.InMemoryExpressionGraphStore;
import de.regelsuche.inventory.InMemoryRuleInventoryRepository;
import de.regelsuche.plugin.RuleFileParser;
import de.regelsuche.solver.ir.SolverIr;
import de.regelsuche.solver.portfolio.LeanSolverBackend;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LeanRuleCliRouterTest {
    @TempDir
    Path directory;

    @Test
    void executesTheDocumentedImportedPackageAndItsExactOpenBoundary() {
        Path rules = Path.of(System.getProperty("regelsuche.repositoryRoot", ".."),
            "examples", "lean-real-rules.regelsuche");

        Result concrete = run("rules", "calc", "2/2 + 0", "--file", rules.toString(),
            "--steps", "Algebra.cancel_self,Algebra.remove_zero");
        Result symbolic = run("rules", "calc", "x/x + 0", "--file", rules.toString(),
            "--steps", "Algebra.cancel_self,Algebra.remove_zero");
        Result inside = run("rules", "calc", "1/4 + 0", "--file", rules.toString(),
            "--steps", "Algebra.bounded_add_zero");
        Result boundary = run("rules", "calc", "1/3 + 0", "--file", rules.toString(),
            "--steps", "Algebra.bounded_add_zero");

        assertEquals(0, concrete.exit(), concrete.output());
        assertTrue(concrete.output().contains("\n    = 1\n"), concrete.output());
        assertTrue(concrete.output().endsWith("-- accumulated conditions: []\n"), concrete.output());
        assertEquals(0, symbolic.exit(), symbolic.output());
        assertTrue(symbolic.output().contains("\"x != 0\""), symbolic.output());
        assertTrue(symbolic.output().contains("\"x ∈ R\""), symbolic.output());
        assertEquals(0, inside.exit(), inside.output());
        assertTrue(inside.output().contains("\n    = 1 / 4\n"), inside.output());
        assertEquals(2, boundary.exit(), boundary.output());
        assertTrue(boundary.output().contains("no applicable transformation"), boundary.output());
    }

    @Test
    void calculatesAnOrderedTypedRuleChainAndKeepsEarlierConditions() throws Exception {
        Path rules = writeRules("algebra.regelsuche", algebra());

        Result result = run("rules", "calc", "(x / x) + 0", "--file", rules.toString(),
            "--steps", "Algebra.cancel_self,Algebra.remove_zero");

        assertEquals(0, result.exit(), result.output());
        assertTrue(result.output().contains("Regelsuche derivation"), result.output());
        assertTrue(result.output().contains("\n    = 1 + 0\n"), result.output());
        assertTrue(result.output().contains("\n    = 1\n"), result.output());
        assertTrue(result.output().contains("rule: \"Algebra.cancel_self\""), result.output());
        assertTrue(result.output().contains("primitives: [\"Algebra.remove_zero\"]"), result.output());
        assertTrue(result.output().contains("status: declared/unverified"), result.output());
        assertTrue(result.output().endsWith("-- accumulated conditions: [\"x != 0\", \"x ∈ R\"]\n"), result.output());
    }

    @Test
    void rejectsAConcreteZeroDenominatorInsteadOfProducingACalculation() throws Exception {
        Path rules = writeRules("algebra.regelsuche", algebra());

        Result result = run("rules", "calc", "0 / 0", "--file", rules.toString(),
            "--steps", "Algebra.cancel_self");

        assertEquals(2, result.exit(), result.output());
        assertTrue(result.output().contains("no applicable transformation"), result.output());
        assertFalse(result.output().contains("\ncalc\n"), result.output());
    }

    @Test
    void rejectsANegativeArgumentWhenTheDeclaredGuardRequiresNonnegative() throws Exception {
        Path rules = writeRules("positive.regelsuche", """
            rule positive_cleanup (x : Real) (hx : x >= 0) :
              x + 0 = x
            """);

        Result result = run("rules", "calc", "(0 - 1) + 0", "--file", rules.toString(),
            "--steps", "positive_cleanup");

        assertEquals(2, result.exit(), result.output());
        assertTrue(result.output().contains("no applicable transformation"), result.output());
    }

    @Test
    void rejectsUnknownRuleIds() throws Exception {
        Path rules = writeRules("algebra.regelsuche", algebra());

        Result result = run("rules", "calc", "x + 0", "--file", rules.toString(),
            "--steps", "missing");

        assertEquals(2, result.exit(), result.output());
        assertTrue(result.output().contains("Unknown rule id: missing"), result.output());
    }

    @Test
    void rejectsAmbiguousRuleApplications() throws Exception {
        Path rules = writeRules("algebra.regelsuche", algebra());

        Result result = run("rules", "calc", "(a + 0) + (b + 0)", "--file", rules.toString(),
            "--steps", "Algebra.remove_zero");

        assertEquals(2, result.exit(), result.output());
        assertTrue(result.output().contains("ambiguous"), result.output());
        assertFalse(result.output().contains("\ncalc\n"), result.output());
    }

    @Test
    void rejectsMalformedExpressionsAndMissingOrEmptyStepLists() throws Exception {
        Path rules = writeRules("algebra.regelsuche", algebra());

        Result malformed = run("rules", "calc", "x +", "--file", rules.toString(),
            "--steps", "Algebra.remove_zero");
        Result missing = run("rules", "calc", "x + 0", "--file", rules.toString());
        Result empty = run("rules", "calc", "x + 0", "--file", rules.toString(), "--steps", "");
        Result gap = run("rules", "calc", "x + 0", "--file", rules.toString(),
            "--steps", "Algebra.remove_zero,,Algebra.remove_zero");

        assertEquals(2, malformed.exit(), malformed.output());
        assertEquals(1, missing.exit(), missing.output());
        assertTrue(missing.output().contains("Usage: rules calc"), missing.output());
        assertEquals(1, empty.exit(), empty.output());
        assertEquals(1, gap.exit(), gap.output());
    }

    @Test
    void generatesAnUnverifiedLeanArtifactWithTheActualHypothesis() throws Exception {
        Path rules = writeRules("algebra.regelsuche", algebra());
        Path artifact = directory.resolve("lean/cancel.lean");

        Result result = run("rules", "lean-export", rules.toString(),
            "--rule", "Algebra.cancel_self", "--out", artifact.toString());

        assertEquals(0, result.exit(), result.output());
        assertTrue(result.output().contains("generated/unverified"), result.output());
        assertFalse(result.output().contains("FORMALLY_PROVED"), result.output());
        SolverIr.Obligation obligation = LeanSolverBackend.readArtifact(Files.readString(artifact, StandardCharsets.UTF_8));
        assertEquals(SolverIr.Relation.EQUALS, obligation.goal().relation());
        assertEquals(new SolverIr.Literal("1"), obligation.goal().right());
        assertEquals(List.of(new SolverIr.SymbolDeclaration("x", SolverIr.Sort.REAL)), obligation.declarations());
        assertTrue(obligation.assumptions().stream().anyMatch(assumption ->
            assumption.relation() == SolverIr.Relation.NOT_EQUALS
                && assumption.left().equals(new SolverIr.Symbol("x"))
                && assumption.right().equals(new SolverIr.Literal("0"))), obligation.toCanonicalJson());
        assertTrue(Files.readString(artifact, StandardCharsets.UTF_8).contains("Lean.collectAxioms"));
    }

    @Test
    void leanExportUsesTheSelectedBackwardRegistration() throws Exception {
        Path rules = writeRules("both.regelsuche", """
            rule zero (x : Real) : x + 0 = x
              direction: both
            """);
        Path artifact = directory.resolve("backward.lean");

        Result result = run("rules", "lean-export", rules.toString(),
            "--rule", "zero.backward", "--out", artifact.toString());

        assertEquals(0, result.exit(), result.output());
        SolverIr.Obligation obligation = LeanSolverBackend.readArtifact(Files.readString(artifact, StandardCharsets.UTF_8));
        assertEquals(new SolverIr.Symbol("x"), obligation.goal().left());
        assertEquals(new SolverIr.Binary(SolverIr.BinaryOperator.ADD,
            new SolverIr.Symbol("x"), new SolverIr.Literal("0")), obligation.goal().right());
    }

    @Test
    void rejectsUnsupportedLeanSemanticsWithoutOverwritingTheDestination() throws Exception {
        Path rules = writeRules("trig.regelsuche", """
            rule trig_identity (x : Real) : sin(x)^2 + cos(x)^2 = 1
            """);
        Path artifact = directory.resolve("unchanged.lean");
        Files.writeString(artifact, "keep this existing file\n", StandardCharsets.UTF_8);

        Result result = run("rules", "lean-export", rules.toString(),
            "--rule", "trig_identity", "--out", artifact.toString());

        assertEquals(2, result.exit(), result.output());
        assertTrue(result.output().contains("Unsupported Lean obligation"), result.output());
        assertTrue(result.output().contains("UNSUPPORTED_CALL"), result.output());
        assertEquals("keep this existing file\n", Files.readString(artifact, StandardCharsets.UTF_8));
    }

    @Test
    void leanExportRejectsUnknownRulesAndMissingOptions() throws Exception {
        Path rules = writeRules("algebra.regelsuche", algebra());
        Path artifact = directory.resolve("unknown.lean");

        Result unknown = run("rules", "lean-export", rules.toString(),
            "--rule", "missing", "--out", artifact.toString());
        Result missing = run("rules", "lean-export", rules.toString(), "--rule", "Algebra.cancel_self");

        assertEquals(2, unknown.exit(), unknown.output());
        assertTrue(unknown.output().contains("Unknown rule id: missing"), unknown.output());
        assertFalse(Files.exists(artifact));
        assertEquals(1, missing.exit(), missing.output());
        assertTrue(missing.output().contains("Usage: rules lean-export"), missing.output());
    }

    @Test
    void ruleExportPreservesTypedParametersHypothesesAndExecutableGuards() throws Exception {
        Path rules = Files.createDirectories(directory.resolve("rules"));
        Files.writeString(rules.resolve("algebra.regelsuche"), algebra() + """

            profile typed_only:
              whitelist:
                - Algebra.cancel_self
            """, StandardCharsets.UTF_8);
        Path exports = directory.resolve("exports");

        Result exported = run("rules", "export", "--dir", rules.toString(),
            "--profile", "typed_only", "--out", exports.toString());

        assertEquals(0, exported.exit(), exported.output());
        Path file = exports.resolve("exported-rules-typed_only.regelsuche");
        RuleFileParser.RulePackage parsed = new RuleFileParser().parse(file);
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        RuleFileParser.RuleDefinition declaration = (RuleFileParser.RuleDefinition) parsed.entries().stream()
            .filter(entry -> entry.id().equals("Algebra.cancel_self")).findFirst().orElseThrow();
        assertTrue(declaration.typed());
        assertEquals(List.of(new RuleFileParser.RuleParameter("x", RuleFileParser.RuleValueType.REAL)),
            declaration.parameters());
        assertEquals(List.of(new RuleFileParser.RuleHypothesis("hx", "x != 0")), declaration.hypotheses());
        assertEquals(2, run("rules", "calc", "0 / 0", "--file", file.toString(),
            "--steps", "Algebra.cancel_self").exit());
        Result symbolic = run("rules", "calc", "x / x", "--file", file.toString(),
            "--steps", "Algebra.cancel_self");
        assertEquals(0, symbolic.exit(), symbolic.output());
        assertTrue(symbolic.output().contains("\"x != 0\""), symbolic.output());
    }

    @Test
    void singleFileAndDirectoryImportsPreserveTheValidatedDependencyClosure() throws Exception {
        Path source = Files.createDirectories(directory.resolve("source"));
        Path nested = Files.createDirectories(source.resolve("nested"));
        Files.writeString(source.resolve("root.regelsuche"), "import \"nested/intermediate.rules\"\n", StandardCharsets.UTF_8);
        Files.writeString(nested.resolve("intermediate.rules"), "import \"leaf.regelsuche\"\n", StandardCharsets.UTF_8);
        Files.writeString(nested.resolve("leaf.regelsuche"), "rule cleanup (x : Real) : x + 0 = x\n", StandardCharsets.UTF_8);
        Files.writeString(source.resolve("unrelated.txt"), "unrelated content\n", StandardCharsets.UTF_8);

        for (String mode : List.of("file", "directory")) {
            Path target = directory.resolve("imported-" + mode);
            Path input = mode.equals("file") ? source.resolve("root.regelsuche") : source;
            Result imported = run("rules", "import", input.toString(), "--into", target.toString());

            assertEquals(0, imported.exit(), imported.output());
            for (String name : List.of("root.regelsuche", "nested/intermediate.rules", "nested/leaf.regelsuche")) {
                assertEquals(Files.readString(source.resolve(name), StandardCharsets.UTF_8), Files.readString(target.resolve(name), StandardCharsets.UTF_8));
            }
            assertFalse(Files.exists(target.resolve("unrelated.txt")));
            Result calculation = run("rules", "calc", "x + 0", "--file", target.resolve("root.regelsuche").toString(),
                "--steps", "cleanup");
            assertEquals(0, calculation.exit(), calculation.output());
        }
    }

    @Test
    void importPreflightsEveryPackageBeforeCopyingAnyFiles() throws Exception {
        Path source = Files.createDirectories(directory.resolve("source"));
        Files.writeString(source.resolve("a-good.regelsuche"), "rule cleanup (x : Real) : x + 0 = x\n", StandardCharsets.UTF_8);
        Files.writeString(source.resolve("z-bad.regelsuche"), "rule invalid (x : Real) : x = undeclared\n", StandardCharsets.UTF_8);
        Path target = directory.resolve("target");

        Result result = run("rules", "import", source.toString(), "--into", target.toString());

        assertEquals(2, result.exit(), result.output());
        assertFalse(Files.exists(target.resolve("a-good.regelsuche")));
        assertFalse(Files.exists(target.resolve("z-bad.regelsuche")));
    }

    @Test
    void importRejectsADestinationDirectoryLinkBeforeCopying() throws Exception {
        Path source = Files.createDirectories(directory.resolve("source"));
        Path nested = Files.createDirectories(source.resolve("nested"));
        Files.writeString(source.resolve("root.regelsuche"), "import \"nested/leaf.rules\"\n", StandardCharsets.UTF_8);
        Files.writeString(nested.resolve("leaf.rules"), "rule cleanup (x : Real) : x + 0 = x\n", StandardCharsets.UTF_8);
        Path target = Files.createDirectories(directory.resolve("target"));
        Path outside = Files.createDirectories(directory.resolve("outside"));
        Files.writeString(outside.resolve("leaf.rules"), "existing destination\n", StandardCharsets.UTF_8);
        Files.createSymbolicLink(target.resolve("nested"), outside);

        Result result = run("rules", "import", source.resolve("root.regelsuche").toString(),
            "--into", target.toString());

        assertEquals(2, result.exit(), result.output());
        assertTrue(result.output().contains("symbolic link"), result.output());
        assertFalse(Files.exists(target.resolve("root.regelsuche")));
        assertEquals("existing destination\n", Files.readString(outside.resolve("leaf.rules"), StandardCharsets.UTF_8));
    }

    private Path writeRules(String name, String content) throws Exception {
        Path file = directory.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    private static String algebra() {
        return """
            namespace Algebra
            @[simp]
            rule cancel_self (x : Real) (hx : x != 0) :
              x / x = 1
            rule remove_zero (x : Real) :
              x + 0 = x
            end Algebra
            """;
    }

    private static Result run(String... arguments) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        CliRouter router = new CliRouter(new PrintStream(output, true, StandardCharsets.UTF_8),
            new InMemoryExpressionGraphStore(), new InMemoryRuleInventoryRepository(),
            new DefaultTransformationExportService(), true);
        return new Result(router.run(arguments), output.toString(StandardCharsets.UTF_8));
    }

    private record Result(int exit, String output) { }
}
