package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import java.io.PrintStream;
import java.util.TreeMap;
import java.util.TreeSet;

/** Shared text projection of the retained evidence; contains no fitting or holdout observations. */
public final class ScientificSearchReport {
    private ScientificSearchReport() {}

    public static void print(EquationSearchEvidence diagnostics, PrintStream out) {
        diagnostics.configuration().ifPresent(value -> out.println("PROVIDER_CONFIGURATION\t" + value));
        for (var generation : diagnostics.generations()) {
            out.println("PROVIDER_GENERATION\t" + generation.provider() + "\t" + generation.implementation()
                    + "\tstatus=" + generation.status() + "\tunit=" + generation.unit()
                    + "\tassigned=" + generation.assignedUnits() + "\tconsumed=" + generation.consumedUnits()
                    + "\tlimits=" + new TreeMap<>(generation.limits()) + "\tcounters=" + new TreeMap<>(generation.counters())
                    + "\tlimitReasons=" + new TreeSet<>(generation.limitReasons()));
        }
        diagnostics.optionalWork().ifPresent(work -> out.println("OPTIONAL_WORK\tcandidates=" + work.candidates()
                + "\tfittingNodeEvaluations=" + work.fittingEvaluations()
                + "\tgenerationOperations=" + work.generationEvaluations()));
        out.println("RANKING_VALIDATION_PREDICTIONS\t"
                + diagnostics.stages().stream().mapToLong(EquationSearchEvidence.Stage::validationPredictions).sum());
    }
}
