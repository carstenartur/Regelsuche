package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class FrequencyModulationCandidatesTest {
    private static double wave(double t) {
        return .17 + 1.12 * Math.cos(2 * Math.PI * 5.3 * t + .3
                + 1.21 * Math.sin(2 * Math.PI * .92 * t - .8));
    }

    private static EquationCandidateContext context() {
        Random random = new Random(9281);
        var rows = new ArrayList<double[]>();
        for (int i = 0; i < 224; i++) {
            double t = (i + random.nextDouble(-.35, .35)) / 56;
            rows.add(new double[]{t, wave(t)});
        }
        Collections.shuffle(rows, random);
        var x = rows.stream().map(row -> new double[]{row[0]}).toArray(double[][]::new);
        var y = rows.stream().mapToDouble(row -> row[1]).toArray();
        return new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
    }

    @Test void extrapolatesAnIrregularShuffledGraphAndRecoversItsFrequency() {
        var candidate = new FrequencyModulationCandidates();
        var c = context();
        var result = candidate.generate(c, 4_000_000);
        assertFalse(result.proposals().isEmpty());
        assertTrue(result.evidence().orElseThrow().consumedUnits() <= 4_000_000);
        var f = result.proposals().getFirst();
        var components = candidate.reconstruct(c, 4_000_000, EquationSearchDeadline.unlimited()).orElseThrow();
        assertEquals(1, components.channels().size());
        var channel = components.channels().getFirst();
        for (int i = 0; i < 32; i++) {
            double t = 4 + i / 32.;
            assertEquals(wave(t), f.applyAsDouble(new double[]{t}), 1e-6);
            assertEquals(5.3 + 1.21 * .92 * Math.cos(2 * Math.PI * .92 * t - .8),
                    channel.frequency().applyAsDouble(new double[]{t}), 1e-6);
        }
        assertThrows(IllegalArgumentException.class, () -> channel.modulation(new double[]{4}, 5.3, 0));
    }

    @Test void honorsInsufficientBudgetAndCancellation() {
        var candidate = new FrequencyModulationCandidates();
        var c = context();
        var limited = candidate.generate(c, 1);
        assertTrue(limited.proposals().isEmpty());
        assertTrue(limited.evidence().orElseThrow().consumedUnits() <= 1);
        var deadline = EquationSearchDeadline.unlimited();
        deadline.cancel();
        assertTrue(candidate.generate(c, 4_000_000, deadline).proposals().isEmpty());
    }

    @Test void rejectsConstantTargets() {
        var c = context();
        var y = new double[c.observationCount()];
        java.util.Arrays.fill(y, 4);
        var constant = new EquationCandidateContext(c.measurements(), y, List.of(), c.budget());
        assertTrue(new FrequencyModulationCandidates().generate(constant, 4_000_000).proposals().isEmpty());
    }
}
