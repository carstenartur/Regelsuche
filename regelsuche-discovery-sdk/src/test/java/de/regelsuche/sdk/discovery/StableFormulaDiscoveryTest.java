package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StableFormulaDiscoveryTest {
    @Test void sdkValidatesStableAlternativesAndRetainsEveryOriginalCandidate() {
        var u = ScientificFormula.input(0);
        var v = ScientificFormula.input(1);
        var formula = v.exp().multiply(u.sin()).log().divide(v);
        var source = new EquationModel("independent_source", formula.expression(), formula.boundedOperationCount() + 1,
                0, formula);
        var prior = new EquationSearchResult(2, 0, 0, 0,
                List.of(new RankedEquation(source, 0, 0, 0)), Optional.empty(), Optional.empty());
        var x = new double[48][2];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = .3 + (i % 8) * .13;
            x[i][1] = .5 + (i / 8) * .7;
            y[i] = (x[i][1] + Math.log(Math.sin(x[i][0]))) / x[i][1];
        }
        var options = EquationSearchOptions.standard().withPrior(prior).withSearchDiagnostics();
        var ordinary = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        var stable = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options.withStableFormulaCandidates());

        assertFalse(options.structures().contains(EquationSearchOptions.Structure.STABLE_FORMULA_CANDIDATES));
        assertTrue(ordinary.diagnostics().stages().stream().noneMatch(s -> s.generator().equals("stable_formula")));
        var generation = stable.diagnostics().stages().stream()
                .filter(s -> s.generator().equals("stable_formula")).findFirst().orElseThrow();
        assertTrue(generation.proposed() > 0);
        assertTrue(generation.accepted() > 0);
        var validation = stable.diagnostics().stages().stream()
                .filter(s -> s.generator().equals("additional_validation")).findFirst().orElseThrow();
        assertTrue(validation.accepted() > 0);
        assertEquals(ordinary.fitRows(), stable.fitRows());
        assertEquals(ordinary.interiorValidationRows(), stable.interiorValidationRows());
        assertEquals(ordinary.edgeValidationRows(), stable.edgeValidationRows());
        assertTrue(stable.interiorValidationRows() > 0 && stable.edgeValidationRows() > 0);
        for (var original : ordinary.ranked()) {
            var retained = stable.ranked().stream()
                    .filter(r -> r.model().family().equals(original.model().family())
                            && r.model().expression().equals(original.model().expression()))
                    .findFirst().orElseThrow();
            assertEquals(original.interiorNmse(), retained.interiorNmse());
            assertEquals(original.edgeNmse(), retained.edgeNmse());
        }
        var alternative = stable.ranked().stream()
                .filter(r -> r.model().family().equals("stable_transferred_equation"))
                .findFirst().orElseThrow();
        assertTrue(alternative.interiorNmse() < 1e-24);
        assertTrue(alternative.edgeNmse() < 1e-24);
        double[] overflow = {1, 800};
        assertFalse(Double.isFinite(source.predict(overflow)));
        double expected = (800 + Math.log(Math.sin(1))) / 800;
        assertEquals(expected, alternative.model().predict(overflow));
        assertEquals(expected, RegelsucheDiscovery.prepareEquation(alternative.model()).newEvaluator()
                .applyAsDouble(overflow));
    }
}
