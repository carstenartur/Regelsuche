package de.regelsuche.math.algorithms.editmetric;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.editmetric.EditMetricEmbedding.Certificate;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class EditMetricEmbeddingTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000_000, 100_000, 60_000);
    private static final List<String> PENTAGON = List.of("0", "11", "010", "01", "10");
    private static final ExactRational THIRD = ONE.divide(ExactRational.integer(3));
    private static final ExactRational FOUR_THIRDS = ExactRational.integer(4).multiply(THIRD);

    @Test
    void findsOptimalPentagonalObstructionAndSeparatelyResolvesAnIsometricCatalog() {
        var optimum = solve(PENTAGON);
        assertEquals(FOUR_THIRDS, optimum.distortion());
        assertEquals(Status.VERIFIED, EditMetricVerifier.verify(PENTAGON, optimum, LIMITS, () -> false).status());
        assertEquals(ONE, solve(List.of("", "a", "aa", "aaa")).distortion());
        assertEquals(ONE, solve(List.of("🙂", "x")).distortion());
    }

    @Test
    void checksAnExplicitEmbeddingAndPentagonalLowerBoundWithoutSearch() {
        var proof = explicitPentagon();
        var verification = EditMetricVerifier.verify(PENTAGON, proof, LIMITS, () -> false);
        assertEquals(Status.VERIFIED, verification.status(), verification.reason());
        var index = verification.index().orElseThrow();
        for (String source : PENTAGON) {
            for (int radius = 0; radius <= 3; radius++) {
                var hits = index.within(source, radius, LIMITS, () -> false).matches().orElseThrow();
                assertEquals(editBall(source, radius), hits.words());
                assertEquals(0, hits.exactComparisons());
                assertEquals(PENTAGON.size(), hits.acceptedByBound() + hits.rejectedByBound());
            }
        }
        for (String source : List.of("", "1", "10010", "🙂")) {
            var hits = index.within(source, 2, LIMITS, () -> false).matches().orElseThrow();
            assertEquals(editBall(source, 2), hits.words());
            assertEquals(PENTAGON.size(), hits.exactComparisons());
        }
    }

    @Test
    void rejectsFalseWitnessesWrongCatalogAndViolatedDualCutsWithEqualObjectives() {
        var proof = explicitPentagon();
        assertEquals(Status.INVALID, EditMetricVerifier.verify(PENTAGON.reversed(), proof, LIMITS, () -> false).status());
        var lostCut = new ArrayList<>(proof.cutWeights());
        lostCut.replaceAll(ignored -> ZERO);
        assertInvalid(new Certificate(PENTAGON, lostCut, FOUR_THIRDS, proof.lowerWeights(), proof.upperWeights()));
        assertInvalid(new Certificate(PENTAGON, proof.cutWeights(), ONE, proof.lowerWeights(), proof.upperWeights()));
        assertInvalid(new Certificate(PENTAGON, proof.cutWeights(), FOUR_THIRDS, proof.lowerWeights(), proof.lowerWeights()));
        var line = List.of("", "x", "xx");
        var isometry = solve(line);
        // Distances (1,2,1). Both weighted objectives equal one, but some cuts cross only the first pair.
        var invalid = new Certificate(line, isometry.cutWeights(), ONE, List.of(ONE, ZERO, ZERO), List.of(ZERO, ZERO, ONE));
        assertEquals("DUAL_CUT", EditMetricVerifier.verify(line, invalid, LIMITS, () -> false).reason());
    }

    @Test
    void treatsSupplementaryCharactersAsOneSymbolAndPreservesClosedRadiusBoundaries() {
        var words = List.of("", "𐐷", "𐐷𐐷", "𐐷𐐷𐐷");
        var index = EditMetricVerifier.verify(words, solve(words), LIMITS, () -> false).index().orElseThrow();
        assertEquals(words.subList(0, 3), index.within("𐐷", 1, LIMITS, () -> false).matches().orElseThrow().words());
        assertEquals(words.subList(0, 2), index.within("🙂", 1, LIMITS, () -> false).matches().orElseThrow().words());
    }

    @Test
    void refusesPartialResultsAndMalformedInputs() {
        var tiny = new IterationLimits(1, 100_000, 60_000);
        assertEquals("WORK_LIMIT", EditMetricEmbedding.search(PENTAGON, tiny, () -> false).reason());
        assertEquals("TERM_LIMIT", EditMetricEmbedding.search(PENTAGON, new IterationLimits(1_000, 10, 60_000), () -> false).reason());
        assertEquals(Status.UNAVAILABLE, EditMetricVerifier.verify(PENTAGON, explicitPentagon(), tiny, () -> false).status());
        var index = EditMetricVerifier.verify(PENTAGON, explicitPentagon(), LIMITS, () -> false).index().orElseThrow();
        var stopped = index.within("unseen", 1, tiny, () -> true);
        assertEquals("CANCELLED", stopped.reason());
        assertTrue(stopped.matches().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> EditMetricEmbedding.search(List.of("x", "x"), LIMITS, () -> false));
        assertThrows(IllegalArgumentException.class, () -> index.within("x", -1, LIMITS, () -> false));
    }

    @Test
    void isolatesSmallestObstructionAndChecksEverySmallerCatalogWithoutSolvingAgain() {
        var words = new ArrayList<>(PENTAGON);
        words.add("abc");
        var result = EditObstructionSearch.smallest(words, ONE, 100, LIMITS, () -> false);
        assertEquals(EditObstructionSearch.Status.FOUND, result.status(), result.reason());
        var proof = result.evidence().orElseThrow();
        assertEquals(PENTAGON, proof.obstruction().orElseThrow().words());
        assertEquals(15, proof.passing().size());
        assertEquals(Status.VERIFIED, EditObstructionVerifier.verify(words, ONE, proof, LIMITS, () -> false).status());
        var missing = new EditObstructionSearch.Evidence(proof.obstruction(), proof.passing().subList(1, 15));
        assertEquals(Status.INVALID, EditObstructionVerifier.verify(words, ONE, missing, LIMITS, () -> false).status());
        var valid = proof.obstruction().orElseThrow();
        var duplicate = new Certificate(Collections.nCopies(5, "0"), valid.cutWeights(), valid.distortion(),
            valid.lowerWeights(), valid.upperWeights());
        var repeating = new EditObstructionSearch.Evidence(java.util.Optional.of(duplicate), proof.passing());
        assertEquals(Status.INVALID, EditObstructionVerifier.verify(words, ONE, repeating, LIMITS, () -> false).status());
        var absent = EditObstructionSearch.smallest(PENTAGON, FOUR_THIRDS, 100, LIMITS, () -> false);
        assertEquals(EditObstructionSearch.Status.ABSENT, absent.status(), absent.reason());
        assertEquals(Status.VERIFIED, EditObstructionVerifier.verify(PENTAGON, FOUR_THIRDS,
            absent.evidence().orElseThrow(), LIMITS, () -> false).status());
        var stopped = EditObstructionSearch.smallest(words, ONE, 100, LIMITS.withMaximumWork(1), () -> false);
        assertTrue(stopped.evidence().isEmpty());
        var capped = EditObstructionSearch.smallest(words, ONE, 1, LIMITS, () -> false);
        assertEquals("CANDIDATE_LIMIT", capped.reason());
        assertEquals(1, capped.subsetsSolved());
        assertTrue(capped.evidence().isEmpty());
    }

    private static void assertInvalid(Certificate proof) {
        assertEquals(Status.INVALID, EditMetricVerifier.verify(PENTAGON, proof, LIMITS, () -> false).status());
    }

    private static Certificate solve(List<String> words) {
        var result = EditMetricEmbedding.search(words, LIMITS, () -> false);
        assertEquals(Status.VERIFIED, result.status(), result.reason());
        return result.certificate().orElseThrow();
    }

    private static Certificate explicitPentagon() {
        var weights = new ArrayList<>(Collections.nCopies(15, ZERO));
        for (int a = 0; a < 3; a++) {
            weights.set((1 << a) - 1, THIRD);
            weights.set(((1 << a) | 8) - 1, THIRD);
            weights.set((31 ^ ((1 << a) | 16)) - 1, THIRD);
        }
        var lower = new ArrayList<ExactRational>();
        var upper = new ArrayList<ExactRational>();
        var sixth = ONE.divide(ExactRational.integer(6));
        for (int i = 0; i < 5; i++) {
            for (int j = i + 1; j < 5; j++) {
                boolean internal = (i < 3) == (j < 3);
                lower.add(internal ? sixth : ZERO);
                upper.add(internal ? ZERO : sixth);
            }
        }
        return new Certificate(PENTAGON, weights, FOUR_THIRDS, lower, upper);
    }

    private static List<String> editBall(String source, int radius) {
        return PENTAGON.stream().filter(word -> brute(source.codePoints().toArray(), word.codePoints().toArray(),
            0, 0) <= radius).toList();
    }

    private static int brute(int[] a, int[] b, int i, int j) {
        if (i == a.length) return b.length - j;
        if (j == b.length) return a.length - i;
        int change = brute(a, b, i + 1, j + 1) + (a[i] == b[j] ? 0 : 1);
        return Math.min(change, 1 + Math.min(brute(a, b, i + 1, j), brute(a, b, i, j + 1)));
    }
}
