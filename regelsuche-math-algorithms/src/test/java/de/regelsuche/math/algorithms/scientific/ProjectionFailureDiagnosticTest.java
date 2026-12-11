package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Known expressions/coefficients deliberately used only here; never count these fits as discovery. */
@EnabledIfSystemProperty(named = "projection.diagnostics", matches = "true")
class ProjectionFailureDiagnosticTest {
    @Test void localizeTheNoisyCompositionAndScaledAxisFailure() {
        for (int family : new int[]{12, 14}) {
            int seed = family == 12 ? 19001 : 12011;
            var data = ProjectedResponseStudyTest.data(family, seed, 144, 1, family == 12);
            var inside = ProjectedResponseStudyTest.data(family, seed ^ 0x71a4d39L, 256, 1, false);
            var outside = ProjectedResponseStudyTest.data(family, seed ^ 0x72a4d39L, 256, 1.4, false);
            int[] indices = ValidationDesign.split(data.x())[0];
            double[][] x = Arrays.stream(indices).mapToObj(i -> data.x()[i]).toArray(double[][]::new);
            double[] y = Arrays.stream(indices).mapToDouble(i -> data.y()[i]).toArray();
            var argument = ScientificFormula.literal(family == 12 ? 0 : -7599.8);
            double[] weights = family == 12 ? new double[]{.5, -.4, .7, .6, -.3} : new double[]{.007, -4000, 30};
            for (int j = 0; j < weights.length; j++) argument = argument.add(ScientificFormula.literal(weights[j]).multiply(ScientificFormula.input(j)));
            var known = family == 12 ? argument.cos().add(ScientificFormula.literal(2)).log() : argument.sin();
            var fit = ScientificFormulaFit.fit(known, x, y, EquationCandidateBudget.standard());
            assertTrue(fit.evaluations() <= EquationCandidateBudget.standard().maxEvaluations());
            double interpolation = fit.model().map(model -> ProjectedResponseStudyTest.nmse(model, inside)).orElse(Double.POSITIVE_INFINITY);
            double extrapolation = fit.model().map(model -> ProjectedResponseStudyTest.nmse(model, outside)).orElse(Double.POSITIVE_INFINITY);
            System.out.printf(Locale.ROOT, "PROJECTION_DIAGNOSTIC\t%d\t%d\tKNOWN_STRUCTURE_AND_INITIALIZATION\t%s\t%.12g\t%.12g\t%d\t%d\t%s%n",
                    family, seed, fit.status(), interpolation, extrapolation, fit.parameterCount(), fit.evaluations(),
                    fit.model().map(EquationModel::expression).orElse("none"));
        }
    }
}
