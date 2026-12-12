package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RepeatedEquationValidation;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Composes independent configured searches with the unchanged mathematical cross-validation procedure. */
public final class ConfiguredEquationValidation {
    private ConfiguredEquationValidation() {}

    public record Run(RepeatedEquationValidation.DetailedResult validation, List<EquationSearchEvidence> searches) {
        public Run {
            Objects.requireNonNull(validation, "validation");
            searches = List.copyOf(searches);
        }
    }

    /** The allowance is per search: six folds plus one final search, with fresh providers every time. */
    public static Run fit(double[][] x, double[] y, EquationSearchOptions options, EquationProviderPlan providers,
                          RepeatedEquationValidation.Mode mode) {
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(providers, "providers");
        var history = new ArrayList<EquationSearchEvidence>();
        var validation = RepeatedEquationValidation.fitDetailed(x, y, mode, (a, b) -> {
            var run = new ConfiguredEquationSearch.Session(providers).discover(a, b, options);
            history.add(run.evidence());
            return run.result();
        });
        return new Run(validation, history);
    }
}
