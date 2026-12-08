package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import java.io.File;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ScientificArchivePersistenceTest {
    @TempDir Path temp;

    @Test
    void learnedWinnerSurvivesFreshJvmWithoutSourceObservations() throws Exception {
        var random = new SplittableRandom(5231);
        var x = new double[64][1];
        for (var r : x) r[0] = random.nextDouble(-2, 2);
        var y = Arrays.stream(x).mapToDouble(r -> r[0] * r[0]).toArray();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EquationSearchOptions.standard());
        var units = List.of(new ScientificLawArchive.Unit("length", .01, 3));
        var entry = ScientificLawArchive.Entry.from("sensor-ä", units, result).orElseThrow();
        var negativeZero = new EquationModel("literal", "-0.0", 1, 0, ScientificFormula.literal(-0.0));
        var archive = new ScientificLawArchive(List.of(entry, new ScientificLawArchive.Entry("signed-zero", units, negativeZero)));
        var bytes = RegelsucheDiscovery.encodeLawArchive(archive);
        var archiveStudy = ScientificArchiveStudy.acquire(7187, "mixed", true).archiveQuery().orElseThrow().archive();
        Files.write(temp.resolve("mixed.rsl"), RegelsucheDiscovery.encodeLawArchive(archiveStudy));
        var document = temp.resolve("saved.rsl");
        Files.write(document, bytes);
        var log = temp.resolve("child.log");
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-XX:-UsePerfData", "-cp", classpath(), ScientificArchivePersistenceTest.class.getName(), document.toString())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(45, TimeUnit.SECONDS));
            assertEquals(0, process.exitValue(), () -> read(log));
        } finally {
            process.destroyForcibly();
        }
        assertArrayEquals(bytes, Files.readAllBytes(temp.resolve("round-trip.rsl")));
        assertEquals(units, RegelsucheDiscovery.decodeLawArchive(bytes).entries().getFirst().units());
        for (int badLength : List.of(0, 7, bytes.length - 1, bytes.length + 1)) {
            assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.decodeLawArchive(Arrays.copyOf(bytes, badLength)));
        }
        bytes[3]++;
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.decodeLawArchive(bytes));
    }

    private static String read(Path log) {
        try {
            return Files.readString(log);
        } catch (java.io.IOException e) {
            return e.toString();
        }
    }

    private static String classpath() throws Exception {
        var entries = new LinkedHashSet<String>();
        entries.add(System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")));
        for (var loader = ScientificArchivePersistenceTest.class.getClassLoader(); loader != null; loader = loader.getParent()) {
            if (loader instanceof URLClassLoader urls) for (var url : urls.getURLs()) {
                if (url.getProtocol().equals("file")) entries.add(Path.of(url.toURI()).toString());
            }
        }
        return String.join(File.pathSeparator, entries);
    }

    /** The new JVM receives just the snapshot file; its expected outputs use a separate reference. */
    public static void main(String[] args) throws Exception {
        Path input = Path.of(args[0]);
        var archive = RegelsucheDiscovery.decodeLawArchive(Files.readAllBytes(input));
        if (!archive.entries().getFirst().id().equals("sensor-ä")) throw new AssertionError("missing source");
        for (double v : new double[]{-5, -.375, 0, Double.MIN_NORMAL, 3.125}) {
            if (Double.doubleToRawLongBits(archive.entries().getFirst().model().predict(new double[]{v}))
                    != Double.doubleToRawLongBits(v * v)) throw new AssertionError("source prediction drift");
        }
        if (Double.doubleToRawLongBits(archive.entries().getLast().model().predict(new double[]{1})) != Long.MIN_VALUE) {
            throw new AssertionError("lost negative zero");
        }
        Files.write(input.resolveSibling("round-trip.rsl"), RegelsucheDiscovery.encodeLawArchive(archive));
        verifyLearnedSources(input.resolveSibling("mixed.rsl"));
    }

    private static void verifyLearnedSources(Path document) throws Exception {
        var archive = RegelsucheDiscovery.decodeLawArchive(Files.readAllBytes(document));
        if (archive.entries().size() != 3) throw new AssertionError("missing source");
        var units = List.of(new ScientificLawArchive.Unit("measurement", 2, 1),
                new ScientificLawArchive.Unit("measurement", .2, -3), ScientificLawArchive.Unit.ANONYMOUS,
                new ScientificLawArchive.Unit("measurement", 4, .25));
        var options = EquationSearchOptions.standard().withTransferArchive(new ScientificLawArchive.Query(archive, units, 24, 4));
        var points = new SplittableRandom(18491);
        var x = new double[128][4];
        for (var row : x) for (int j = 0; j < row.length; j++) row[j] = points.nextDouble(-1, 1);
        var y = Arrays.stream(x).mapToDouble(ScientificArchivePersistenceTest::response).toArray();
        var winner = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options).best().orElseThrow().model();
        if (!winner.family().startsWith("archive/run-0/")) throw new AssertionError("wrong source: " + winner.family());
        for (int i = 0; i < 256; i++) {
            double[] fresh = points.doubles(4, -2.4, 2.4).toArray();
            if (!(Math.abs(winner.predict(fresh) - response(fresh)) <= 1e-9)) throw new AssertionError("transfer failed");
        }
    }

    private static double response(double[] row) {
        double law = ScientificArchiveStudy.source(7187, 0, 4 * row[3] + .25, 2 * row[0] + 1, .2 * row[1] - 3);
        return Math.sin(law);
    }

    @Test
    void refusesOpaqueProgramsAndInvalidOperationsOrCoordinates() {
        var opaque = new EquationModel("external", "x0", 1, 0, row -> row[0]);
        var entry = new ScientificLawArchive.Entry("external", List.of(ScientificLawArchive.Unit.ANONYMOUS), opaque);
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.encodeLawArchive(new ScientificLawArchive(List.of(entry))));
        var x = new VariableExpr("x0");
        assertThrows(IllegalArgumentException.class, () -> ScientificFormula.fromPortableTree(new VariableExpr("x1"), 1));
        assertThrows(IllegalArgumentException.class, () -> ScientificFormula.fromPortableTree(new FunctionExpr("add", List.of(x)), 1));
        assertThrows(IllegalArgumentException.class, () -> ScientificFormula.fromPortableTree(new FunctionExpr("file", List.of(x)), 1));
        assertThrows(IllegalArgumentException.class, () -> ScientificFormula.fromPortableTree(new FunctionExpr("binary64_0", List.of(x)), 1));
    }
}
