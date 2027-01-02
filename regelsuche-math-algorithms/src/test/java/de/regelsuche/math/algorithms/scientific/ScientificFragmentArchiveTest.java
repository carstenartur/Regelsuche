package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScientificFragmentArchiveTest {
    @Test void learnsSharedParameterizedFragmentAcrossDifferentOuterLaws() {
        var x = ScientificFormula.input(0);
        var y = ScientificFormula.input(1);
        var a = x.multiply(ScientificFormula.literal(.7)).exp().sin();
        var b = x.multiply(ScientificFormula.literal(1.3)).exp().sin();
        var sources = new ScientificLawArchive(List.of(entry("source-a", a.add(y), 2),
                entry("source-b", b.multiply(y), 2)));
        var learned = ScientificFragmentArchive.learn(sources, ScientificFragmentArchive.Limits.standard());
        var fragment = learned.archive().fragments().stream()
                .filter(f -> f.formula().expression().startsWith("sin(exp("))
                .findFirst().orElseThrow();
        assertEquals(List.of("source-a", "source-b"), fragment.sourceIds());
        assertEquals(1, fragment.units().size());
        assertEquals(a.applyAsDouble(new double[]{.8}), fragment.formula().applyAsDouble(new double[]{.8}), 1e-14);
        assertFalse(learned.exhausted());
    }

    @Test void repeatedOccurrencesWithinOneTaskDoNotCountAsTransfer() {
        var part = ScientificFormula.input(0).sin().exp();
        var sources = new ScientificLawArchive(List.of(entry("one-task", part.add(part), 1)));
        assertTrue(ScientificFragmentArchive.learn(sources, ScientificFragmentArchive.Limits.standard())
                .archive().fragments().isEmpty());
    }

    @Test void bindingsRespectDimensionsAndCoordinateConversions() {
        var meters = new ScientificLawArchive.Unit("length", 1, 0);
        var centimeters = new ScientificLawArchive.Unit("length", .01, 0);
        var seconds = new ScientificLawArchive.Unit("time", 1, 0);
        var shape = ScientificFormula.input(0).multiply(ScientificFormula.input(0));
        var sources = new ScientificLawArchive(List.of(
                new ScientificLawArchive.Entry("a", List.of(meters), model(shape)),
                new ScientificLawArchive.Entry("b", List.of(meters), model(shape))));
        var archive = ScientificFragmentArchive.learn(sources, ScientificFragmentArchive.Limits.standard()).archive();
        var proposals = archive.propose(List.of(seconds, centimeters), 4, 20);
        assertFalse(proposals.isEmpty());
        for (var proposal : proposals) assertEquals(4, proposal.formula().applyAsDouble(new double[]{999, 200}), 1e-12);
        assertTrue(archive.propose(List.of(seconds), 4, 20).isEmpty());
    }

    @Test void workAndProposalCapsAreReportedWithoutUnboundedEnumeration() {
        var x = ScientificFormula.input(0).sin().exp();
        var sources = new ScientificLawArchive(List.of(entry("a", x, 1), entry("b", x, 1)));
        var small = new ScientificFragmentArchive.Limits(16, 32, 2, 1);
        var stopped = ScientificFragmentArchive.learn(sources, small);
        assertTrue(stopped.exhausted());
        assertTrue(stopped.work() <= 1);
        var archive = ScientificFragmentArchive.learn(sources, ScientificFragmentArchive.Limits.standard()).archive();
        var units = java.util.Collections.nCopies(8, ScientificLawArchive.Unit.ANONYMOUS);
        assertEquals(1, archive.propose(units, 1, 100).size());
        assertTrue(archive.propose(units, 0, 100).isEmpty());
    }

    private static ScientificLawArchive.Entry entry(String id, ScientificFormula formula, int axes) {
        return new ScientificLawArchive.Entry(id,
                java.util.Collections.nCopies(axes, ScientificLawArchive.Unit.ANONYMOUS), model(formula));
    }

    private static EquationModel model(ScientificFormula formula) {
        return new EquationModel("source", formula.expression(), formula.boundedOperationCount() + 1, 0, formula);
    }
}
