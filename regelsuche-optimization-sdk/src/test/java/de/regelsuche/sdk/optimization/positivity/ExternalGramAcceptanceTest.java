package de.regelsuche.sdk.optimization.positivity;

import de.regelsuche.math.algorithms.equivalence.Monomial;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.positivity.GramPositivity;
import de.regelsuche.math.algorithms.positivity.SosSynthesis;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExternalGramAcceptanceTest {
    private static final OptimizationBudget REPLAY = new OptimizationBudget(100_000_000, 1_000_000, 1, 60_000);
    private static final OptimizationBudget SEARCH = new OptimizationBudget(1_000_000, 1_000_000, 1, 60_000);
    private static final List<ExactRational> GRID = List.of(ExactRational.ZERO, ExactRational.ONE,
            ExactRational.integer(-1));

    @Test void replaysHeatonShankarAndSeparatelyAttemptsSynthesis() throws IOException, NoSuchAlgorithmException {
        Polynomial source = normalizedComplete(4).pow(2).subtract(
                normalizedComplete(5).multiply(normalizedComplete(2)).multiply(normalizedComplete(1)));
        // No source witness or its permutation participates in this search.
        var plainBasis = basis(8, 1);
        var searchRequest = request(source, plainBasis);
        var found = SosSynthesisSdk.search(searchRequest, SEARCH, CancellationToken.NONE);
        if (found.certificate().isPresent()) {
            assertTrue(SosSynthesisSdk.verify(searchRequest, found.certificate().orElseThrow(),
                    REPLAY, CancellationToken.NONE).valid());
        }

        byte[] bytes;
        try (var input = Objects.requireNonNull(getClass().getResourceAsStream("/mathrepo-sos/gram.tsv"))) {
            bytes = input.readAllBytes();
        }
        assertEquals("8ca399c081d7099c0b4b9128cb11ffc9e0c24c3acea6a336c32ff0c26fa53099",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
        List<Monomial> orderedBasis = new ArrayList<>();
        List<List<ExactRational>> matrix = new ArrayList<>();
        for (String line : new String(bytes, StandardCharsets.US_ASCII).lines().toList()) {
            String[] cells = line.split("\t");
            assertEquals(48, cells.length);
            orderedBasis.add(monomial(Integer.parseInt(cells[0]), Integer.parseInt(cells[1]), Integer.parseInt(cells[2])));
            matrix.add(Arrays.stream(cells, 3, cells.length).map(ExactRational::parse).toList());
        }
        assertEquals(45, orderedBasis.size());
        assertTrue(orderedBasis.containsAll(plainBasis));

        var supplied = request(source, orderedBasis);
        var classification = PolynomialPositivitySdk.checkMatrix(matrix, REPLAY, CancellationToken.NONE);
        var verified = verify(supplied, matrix);
        assertEquals(GramPositivity.Classification.POSITIVE_SEMIDEFINITE, classification.classification(), classification.reason());
        assertTrue(verified.valid(), verified.reason());
        var modifiedRow = new ArrayList<>(matrix.getFirst());
        modifiedRow.set(0, modifiedRow.getFirst().add(ExactRational.ONE));
        matrix.set(0, modifiedRow);
        var modifiedMatrix = PolynomialPositivitySdk.checkMatrix(matrix, REPLAY, CancellationToken.NONE);
        var corrupted = verify(supplied, matrix);
        assertEquals(GramPositivity.Classification.POSITIVE_SEMIDEFINITE, modifiedMatrix.classification());
        assertEquals("COEFFICIENT_IDENTITY", corrupted.reason());
        assertFalse(corrupted.valid(), "Changing a diagonal must invalidate the full coefficient identity");
        assertEquals(SosSynthesis.Status.INVALID_CERTIFICATE, corrupted.status());
        var output = Path.of("target", "mathrepo-sos", "results.tsv");
        Files.createDirectories(output.getParent());
        Files.writeString(output, "check\tstatus\treason\twork\n"
                + "matrix\t" + classification.classification() + "\t" + classification.reason() + "\t" + classification.work() + "\n"
                + "identity\t" + verified.status() + "\t" + verified.reason() + "\t" + verified.work() + "\n"
                + "modified_matrix\t" + modifiedMatrix.classification() + "\t" + modifiedMatrix.reason() + "\t" + modifiedMatrix.work() + "\n"
                + "modified_identity\t" + corrupted.status() + "\t" + corrupted.reason() + "\t" + corrupted.work() + "\n"
                + "synthesis\t" + found.status() + "\t" + found.reason() + "\t" + found.work() + "\n",
                StandardCharsets.UTF_8);
    }

    private static SosSynthesis.Request request(Polynomial source, List<Monomial> basis) {
        return new SosSynthesis.Request(source, new SosSynthesis.Template(basis, List.of(), GRID));
    }

    private static SosSynthesis.Verification verify(SosSynthesis.Request request, List<List<ExactRational>> matrix) {
        var witness = new SosSynthesis.Certificate(request, List.of(new SosSynthesis.Gram(matrix)), List.of());
        return SosSynthesisSdk.verify(request, witness, REPLAY, CancellationToken.NONE);
    }

    /** h_k(x²,y²,z²) divided by its value at (1,1,1); independent of the supplied Gram matrix. */
    private static Polynomial normalizedComplete(int degree) {
        List<Monomial> monomials = basis(degree, 2);
        Rational coefficient = Rational.ONE.divide(Rational.of(monomials.size()));
        Polynomial result = Polynomial.zero();
        for (Monomial monomial : monomials) result = result.add(Polynomial.term(monomial, coefficient));
        return result;
    }

    private static List<Monomial> basis(int degree, int scale) {
        var terms = new ArrayList<Monomial>();
        for (int x = degree; x >= 0; x--) {
            for (int y = degree - x; y >= 0; y--) {
                terms.add(monomial(scale * x, scale * y, scale * (degree - x - y)));
            }
        }
        return terms;
    }

    private static Monomial monomial(int x, int y, int z) {
        return new Monomial(Map.of("x", x, "y", y, "z", z));
    }
}
