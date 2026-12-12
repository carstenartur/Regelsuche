package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RepeatedEquationValidation;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ConfiguredEquationValidationTest {
    @Test void allSixFoldsAndFinalSearchReceiveFreshIdenticalProviderBudgets() {
        var x = new double[48][1];
        for (int i = 0; i < x.length; i++) x[i][0] = .25 + 2.0 * i / x.length;
        var y = Arrays.stream(x).mapToDouble(row -> 3 + 2 * row[0]).toArray();
        var budget = new EquationCandidateBudget(24, 95, 16, 20, 0, 100_000, 16, 0, 17,
                EquationCandidateBudget.Allocation.FAIR).withGenerationEvaluations(10_000);
        var configuration = EquationProviderPortfolio.named("bidirectional,projected-response").withBudget(budget);
        var run = ConfiguredEquationValidation.fit(x, y, new EquationSearchConfiguration(EquationSearchOptions.standard(), configuration),
                RepeatedEquationValidation.Mode.LINEAR);
        assertEquals(7, run.searches().size());
        for (var search : run.searches()) {
            assertEquals(configuration.canonical(), search.configuration().orElseThrow());
            var work = search.optionalWork().orElseThrow();
            assertEquals(budget, work.assigned(), "fold work must not deplete the next search");
            assertTrue(work.fittingEvaluations() > 0);
            assertTrue(work.generationEvaluations() > 0 && work.generationEvaluations() <= 5_000);
        }
        assertEquals(96, run.validation().result().predictions());
        assertEquals("linear", run.validation().result().winner());
        assertThrows(UnsupportedOperationException.class, () -> run.searches().clear());
        var session = new ConfiguredEquationSearch.Session(new EquationSearchConfiguration(EquationSearchOptions.standard(), configuration));
        session.discover(x, y);
        session.discover(x, y);
        assertTrue(session.history().get(1).optionalWork().orElseThrow().assigned().fitting().maxEvaluations()
                < budget.fitting().maxEvaluations(), "active-experiment sessions must retain their cumulative contract");
    }
}
