package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Additional staged work receives fitting rows and unvalidated hypotheses only. */
final class AdaptiveCoordinateSearch {
    record Outcome(List<EquationModel> models, EquationSearchDiagnostics.Termination termination) {
        Outcome { models = List.copyOf(models); }
    }

    private AdaptiveCoordinateSearch() {}

    static Outcome fit(List<EquationModel> prior, double[][] x, double[] y, boolean adaptive,
                       SearchControl control, SearchDiagnostics diagnostics) {
        var evidence = new ArrayList<>(prior);
        var additions = new ArrayList<EquationModel>();
        var known = new HashSet<String>();
        for (var model : prior) known.add(model.expression());
        for (int level = 0; level < control.maxLevels(); level++) {
            if (control.stopped()) break;
            if (adaptive && !AdaptiveSearchDecision.needsMore(evidence, x, y)) {
                return new Outcome(additions, EquationSearchDiagnostics.Termination.SUFFICIENT_FIT);
            }
            var stage = diagnostics.stage("multi_coordinate", level);
            var found = MultiCoordinateSearch.fit(x, y, level, control, stage);
            for (var model : found) {
                if (known.add(model.expression())) {
                    additions.add(model);
                    evidence.add(model);
                } else stage.duplicate();
            }
            stage.finish();
        }
        return new Outcome(additions, control.termination());
    }
}
