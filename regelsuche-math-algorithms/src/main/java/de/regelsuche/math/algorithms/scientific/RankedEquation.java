package de.regelsuche.math.algorithms.scientific;

/** Validation errors are expressed in units of squared target variation. Lower scores rank first. */
public record RankedEquation(EquationModel model, double interiorNmse, double edgeNmse, double selectionScore) {}
