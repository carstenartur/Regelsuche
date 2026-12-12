package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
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
    public static Run fit(double[][] x, double[] y, EquationSearchConfiguration configuration,
                          RepeatedEquationValidation.Mode mode) {
        Objects.requireNonNull(configuration, "configuration");
        var history = new ArrayList<EquationSearchEvidence>();
        var validation = RepeatedEquationValidation.fitDetailed(x, y, mode, (a, b) -> {
            var run = new ConfiguredEquationSearch.Session(configuration).discover(a, b);
            history.add(run.evidence());
            return run.result();
        });
        return new Run(validation, history);
    }
}
