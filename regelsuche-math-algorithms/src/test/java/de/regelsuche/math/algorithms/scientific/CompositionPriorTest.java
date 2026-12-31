package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompositionPriorTest {
    @Test void leavesAndOpaquePredictorsContributeNoEvidence() {
        var opaque = input(0).sin().withDirectEvaluator(row -> { throw new AssertionError(); }, 1);
        var prior = CompositionPrior.learn(List.of(input(0), literal(7), opaque));
        assertTrue(prior.isEmpty());
        assertEquals(0, prior.score(input(0).sin()));
        assertEquals(0, CompositionPrior.empty().weight(LOG, SIN));
        var learned = CompositionPrior.learn(List.of(input(0).sin()));
        assertEquals(0, learned.score(opaque));
        assertEquals(0, learned.score(literal(3)));
    }

    @Test void directedEdgesResolveTiesInOperatorCounts() {
        var x = input(0);
        var prior = CompositionPrior.learn(List.of(x.log().sin()));
        assertFalse(prior.isEmpty());
        assertTrue(prior.weight(SIN, LOG) > prior.weight(LOG, SIN));
        assertTrue(prior.score(x.log().sin()) > prior.score(x.sin().log()));
        assertTrue(prior.score(x.sin()) > prior.score(x.cos()));
        for (var parent : FormulaOperator.values()) {
            double sum = 0;
            for (var child : FormulaOperator.values()) {
                double probability = prior.weight(parent, child);
                assertTrue(probability > 0 && probability <= 1);
                sum += probability;
            }
            assertEquals(1, sum, 1e-12);
        }
    }

    @Test void bothBranchesCountAndChangingLeavesOrCorpusCannotAffectScores() {
        var formula = input(0).sin().add(input(1).cos().multiply(literal(17)));
        var corpus = new ArrayList<>(List.of(formula));
        var prior = CompositionPrior.learn(corpus);
        corpus.clear();
        assertTrue(prior.weight(ADD, SIN) > prior.weight(ADD, LOG));
        assertTrue(prior.weight(ADD, MULTIPLY) > prior.weight(ADD, LOG));
        assertTrue(prior.weight(MULTIPLY, COS) > prior.weight(MULTIPLY, LOG));
        assertTrue(prior.score(formula) > 0);
        var changed = input(9).sin().add(input(3).cos().multiply(literal(-0.25)));
        assertEquals(prior.score(formula), prior.score(changed));
        assertEquals(prior.score(formula), CompositionPrior.learn(List.of(changed)).score(formula));
    }

    @Test void traversalIsStackSafeAndWorkIsBounded() {
        var deep = input(0);
        for (int i = 0; i < 8192; i++) deep = deep.sin();
        var prior = CompositionPrior.learn(List.of(deep));
        assertTrue(prior.score(deep) > 0);
        assertEquals(0, prior.score(deep.sin()));
        assertTrue(CompositionPrior.learn(List.of(deep.sin())).isEmpty());
        var many = Collections.nCopies(65_537, input(0));
        assertThrows(IllegalArgumentException.class, () -> CompositionPrior.learn(many));
    }
}
