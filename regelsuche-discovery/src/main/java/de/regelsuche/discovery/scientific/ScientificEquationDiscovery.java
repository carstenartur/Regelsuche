package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;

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
}
