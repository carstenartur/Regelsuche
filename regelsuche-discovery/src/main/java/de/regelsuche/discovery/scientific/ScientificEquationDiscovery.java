package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.EquationSearchRun;
import de.regelsuche.math.algorithms.scientific.FrequencyLawResult;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.util.Optional;
import java.util.List;

/** Portable entry point for scientific equation discovery. */
public final class ScientificEquationDiscovery {

    private ScientificEquationDiscovery() {
    }

    public static EquationSearchResult discover(double[][] measurements, double[] targets) {
        return ScientificEquationSearch.discover(measurements, targets);
    }

    public static EquationSearchResult discover(double[][] measurements, double[] targets, long[] seriesIds) {
        return ScientificEquationSearch.discover(measurements, targets, seriesIds);
    }

    /**
     * Estimates angular frequency as a function of experiment settings. Each series varies
     * time along one coordinate and holds the other coordinates fixed. Independent settings
     * validate the law. The predicted frequency is in radians per input time unit.
     */
    public static Optional<FrequencyLawResult> discoverFrequencyLaw(double[][] measurements, double[] targets,
            long[] seriesIds) {
        return ScientificEquationSearch.discoverFrequencyLaw(measurements, targets, seriesIds);
    }

    /** Adds the candidate sources selected by the caller and validates them on target measurements. */
    public static EquationSearchResult discoverWithOptions(double[][] measurements, double[] targets,
            EquationSearchOptions options) {
        return ScientificEquationSearch.discoverWithOptions(measurements, targets, options);
    }

    /** Declarative opt-in provider selection; the same path is used by CLI and active experiments. */
    public static EquationSearchRun discoverConfigured(double[][] measurements, double[] targets,
            EquationSearchOptions options, EquationProviderConfiguration configuration) {
        return new ConfiguredEquationSearch.Session(configuration).discover(measurements, targets, options);
    }

    /** Declarative provider selection with complete-series holdouts. */
    public static EquationSearchRun discoverConfigured(double[][] measurements, double[] targets,
            long[] seriesIds, EquationSearchOptions options, EquationProviderConfiguration configuration) {
        return new ConfiguredEquationSearch.Session(configuration).discover(measurements, targets, seriesIds, options);
    }

    /** Typed portfolios retain local preprocessing limits and share one optional fitting allowance. */
    public static EquationSearchRun discoverConfigured(double[][] measurements, double[] targets,
            EquationSearchOptions options, EquationProviderPlan configuration) {
        return new ConfiguredEquationSearch.Session(configuration).discover(measurements, targets, options);
    }

    /** Scalar-graph providers reject grouped data before provider execution. */
    public static EquationSearchRun discoverConfigured(double[][] measurements, double[] targets,
            long[] seriesIds, EquationSearchOptions options, EquationProviderPlan configuration) {
        return new ConfiguredEquationSearch.Session(configuration).discover(measurements, targets, seriesIds, options);
    }

    /** Uses the selected candidate sources and holds out complete target measurement series. */
    public static EquationSearchResult discoverWithOptions(double[][] measurements, double[] targets,
            long[] seriesIds, EquationSearchOptions options) {
        return ScientificEquationSearch.discoverWithOptions(measurements, targets, seriesIds, options);
    }

    /** Fits additional typed proposals on fitting rows and uses the ordinary two holdouts. */
    public static EquationSearchResult discoverWithOptions(double[][] measurements, double[] targets,
            EquationSearchOptions options, List<EquationCandidateProvider> providers, EquationCandidateBudget budget) {
        return ScientificEquationSearch.discoverWithOptions(measurements, targets, options, providers, budget);
    }

    /** Supplies only complete fitting series to candidate providers; both validation groups remain downstream. */
    public static EquationSearchResult discoverWithOptions(double[][] measurements, double[] targets, long[] seriesIds,
            EquationSearchOptions options, List<EquationCandidateProvider> providers, EquationCandidateBudget budget) {
        return ScientificEquationSearch.discoverWithOptions(measurements, targets, seriesIds, options, providers, budget);
    }

    /** Competes a frozen model and its data-fitted residual corrections with fresh hypotheses. */
    public static EquationSearchResult refineEquation(EquationModel source, double[][] measurements,
            double[] targets, long[] seriesIds) {
        return ScientificEquationSearch.refineEquation(source, measurements, targets, seriesIds);
    }

    /** Includes signed roots and squares of additive models as competing hypotheses. */
    public static EquationSearchResult discoverWithOutputPowers(double[][] measurements, double[] targets) {
        return ScientificEquationSearch.discoverWithOutputPowers(measurements, targets);
    }

    /** Includes output powers while holding out complete measurement series. */
    public static EquationSearchResult discoverWithOutputPowers(double[][] measurements, double[] targets,
                                                               long[] seriesIds) {
        return ScientificEquationSearch.discoverWithOutputPowers(measurements, targets, seriesIds);
    }
}
