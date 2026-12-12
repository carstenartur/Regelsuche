package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import java.io.PrintStream;
import java.util.TreeMap;
import java.util.TreeSet;

/** Shared text projection of the retained evidence; contains no fitting or holdout observations. */
public final class ScientificSearchReport {
    private ScientificSearchReport() {}

    public static void print(EquationSearchEvidence diagnostics, PrintStream out) {
        print(diagnostics, out, "", false);
    }

    /** Unique wire keys for portfolios or multiple fold reports; the legacy text projection stays unchanged. */
    public static void printIndexed(EquationSearchEvidence diagnostics, PrintStream out, String prefix) {
        if (!prefix.matches("[A-Z0-9_]*")) throw new IllegalArgumentException("invalid diagnostics prefix");
        print(diagnostics, out, prefix, true);
    }

    private static void print(EquationSearchEvidence diagnostics, PrintStream out, String prefix, boolean indexed) {
        diagnostics.configuration().ifPresent(value -> out.println(prefix + "PROVIDER_CONFIGURATION\t" + value));
        int index = 0;
        for (var generation : diagnostics.generations()) {
            String key = "PROVIDER_GENERATION" + (indexed ? "_" + ++index : "");
            out.println(prefix + key + "\t" + generation.provider() + "\t" + generation.implementation()
                    + "\tstatus=" + generation.status() + "\tunit=" + generation.unit()
                    + "\tassigned=" + generation.assignedUnits() + "\tconsumed=" + generation.consumedUnits()
                    + "\tlimits=" + new TreeMap<>(generation.limits()) + "\tcounters=" + new TreeMap<>(generation.counters())
                    + "\tlimitReasons=" + new TreeSet<>(generation.limitReasons()));
        }
        diagnostics.optionalWork().ifPresent(work -> out.println(prefix + "OPTIONAL_WORK\tcandidates=" + work.candidates()
                + "\tfittingNodeEvaluations=" + work.fittingEvaluations()
                + "\tgenerationOperations=" + work.generationEvaluations()));
        out.println(prefix + "RANKING_VALIDATION_PREDICTIONS\t"
                + diagnostics.stages().stream().mapToLong(EquationSearchEvidence.Stage::validationPredictions).sum());
    }
}
