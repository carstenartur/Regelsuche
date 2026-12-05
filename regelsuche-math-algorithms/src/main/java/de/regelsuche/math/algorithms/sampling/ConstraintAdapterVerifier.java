package de.regelsuche.math.algorithms.sampling;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter.Factor;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters.DegreeEncoding;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters.DegreeSource;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters.TableEncoding;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters.TableSource;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Checks original graph incidences, integer cells, all margins, and every encoded truth-table entry. */
public final class ConstraintAdapterVerifier {
    private ConstraintAdapterVerifier() {}
    public enum Status { VERIFIED, INVALID, UNAVAILABLE }
    public record Verification(Status status, String reason, long work) {
        public boolean valid() { return status == Status.VERIFIED; }
    }

    public static Verification verifyDegrees(DegreeSource source, DegreeEncoding encoding,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source); Objects.requireNonNull(encoding);
        var work = new CertificateWork(limits, cancellation);
        try {
            long cells = 5L * (source.permittedEdges().size() + encoding.source().permittedEdges().size())
                + 4L * (source.vertices() + encoding.source().vertices()) + SamplingSupport.inspect(encoding.law(), work) + 8;
            work.cells(cells); work.charge(cells);
            if (!source.equals(encoding.source())) throw new SamplingSupport.Invalid("SOURCE_MISMATCH");
            var law = encoding.law(); var problem = law.problem();
            if (law.weighting() != ConditionalCountSampler.Weighting.UNIFORM_FEASIBLE || !problem.fixed().isEmpty()
                    || problem.variableCount() != source.permittedEdges().size() || problem.factors().size() != source.vertices())
                throw new SamplingSupport.Invalid("ENCODING_SHAPE");
            for (int vertex = 0; vertex < source.vertices(); vertex++) {
                checkDegree(source, problem.factors().get(vertex), vertex, work);
            }
            work.charge(0);
            return new Verification(Status.VERIFIED, "VERIFIED_DEGREE_ENCODING", work.used());
        } catch (SamplingSupport.Invalid invalid) {
            return new Verification(Status.INVALID, invalid.getMessage(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    private static void checkDegree(DegreeSource source, Factor factor, int vertex, CertificateWork work) {
        int index = 0;
        for (int e = 0; e < source.permittedEdges().size(); e++) {
            work.charge(1); var edge = source.permittedEdges().get(e);
            if (edge.u() == vertex || edge.v() == vertex) {
                if (index >= factor.variables().size() || factor.variables().get(index++) != e)
                    throw new SamplingSupport.Invalid("INCIDENCE_SCOPE");
            }
        }
        if (index != factor.variables().size()) throw new SamplingSupport.Invalid("INCIDENCE_SCOPE");
        for (int mask = 0; mask < factor.values().size(); mask++) {
            work.charge(1);
            var expected = Integer.bitCount(mask) == source.degrees().get(vertex) ? BigInteger.ONE : BigInteger.ZERO;
            if (!work.check(factor.values().get(mask)).equals(expected)) throw new SamplingSupport.Invalid("DEGREE_TABLE");
        }
    }

    public static Verification verifyTable(TableSource source, TableEncoding encoding,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source); Objects.requireNonNull(encoding);
        var work = new CertificateWork(limits, cancellation);
        try {
            int rows = source.rowTotals().size(), columns = source.columnTotals().size();
            long cells = 12L * rows * columns + 4L * (rows + columns) + 8
                + 4L * encoding.source().rowTotals().size() * encoding.source().columnTotals().size()
                + SamplingSupport.inspect(encoding.law(), work);
            work.cells(cells); work.charge(cells);
            if (!source.equals(encoding.source())) throw new SamplingSupport.Invalid("SOURCE_MISMATCH");
            var problem = encoding.law().problem();
            if (encoding.law().weighting() != ConditionalCountSampler.Weighting.UNIFORM_FEASIBLE || !problem.fixed().isEmpty()
                    || encoding.cells().size() != (long) rows * columns
                    || problem.factors().size() != (long) rows * columns + rows + columns)
                throw new SamplingSupport.Invalid("ENCODING_SHAPE");
            checkCells(source, encoding, work);
            checkMargins(source, encoding, work);
            work.charge(0);
            return new Verification(Status.VERIFIED, "VERIFIED_BOUNDED_MARGIN_ENCODING", work.used());
        } catch (SamplingSupport.Invalid invalid) {
            return new Verification(Status.INVALID, invalid.getMessage(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    private static void checkCells(TableSource source, TableEncoding encoding, CertificateWork work) {
        int next = 0, columns = source.columnTotals().size();
        for (int cell = 0; cell < encoding.cells().size(); cell++) {
            work.charge(1);
            int upper = source.bounds().get(cell / columns).get(cell % columns).upper();
            int width = 0;
            for (long span = 1; span <= upper; span *= 2) { work.charge(1); width++; }
            var recorded = encoding.cells().get(cell);
            if (recorded.firstVariable() != next || recorded.width() != width) throw new SamplingSupport.Invalid("CELL_BIT_ENCODING");
            next += width;
        }
        if (next != encoding.law().problem().variableCount()) throw new SamplingSupport.Invalid("VARIABLE_COUNT");
    }

    private static void checkMargins(TableSource source, TableEncoding encoding, CertificateWork work) {
        int rows = source.rowTotals().size(), columns = source.columnTotals().size();
        var factors = encoding.law().problem().factors();
        int factorIndex = 0;
        for (int cell = 0; cell < encoding.cells().size(); cell++) {
            var bounds = source.bounds().get(cell / columns).get(cell % columns);
            checkTable(factors.get(factorIndex++), List.of(cell), encoding, bounds.lower(), bounds.upper(), work);
        }
        for (int row = 0; row < rows; row++) {
            var members = new ArrayList<Integer>();
            for (int column = 0; column < columns; column++) { work.charge(1); members.add(row * columns + column); }
            checkTable(factors.get(factorIndex++), members, encoding, source.rowTotals().get(row), source.rowTotals().get(row), work);
        }
        for (int column = 0; column < columns; column++) {
            var members = new ArrayList<Integer>();
            for (int row = 0; row < rows; row++) { work.charge(1); members.add(row * columns + column); }
            checkTable(factors.get(factorIndex++), members, encoding, source.columnTotals().get(column), source.columnTotals().get(column), work);
        }
    }

    private static void checkTable(Factor factor, List<Integer> cells, TableEncoding encoding,
            long lower, long upper, CertificateWork work) {
        int position = 0;
        for (int cell : cells) {
            var bits = encoding.cells().get(cell);
            for (int bit = 0; bit < bits.width(); bit++) {
                work.charge(1);
                if (position >= factor.variables().size() || factor.variables().get(position++) != bits.firstVariable() + bit)
                    throw new SamplingSupport.Invalid("MARGIN_SCOPE");
            }
        }
        if (position != factor.variables().size()) throw new SamplingSupport.Invalid("MARGIN_SCOPE");
        for (int mask = 0; mask < factor.values().size(); mask++) {
            int cursor = 0;
            long total = 0;
            for (int cell : cells) {
                var bits = encoding.cells().get(cell);
                long value = 0;
                for (int bit = 0; bit < bits.width(); bit++) {
                    work.charge(1); value += ((mask >>> cursor++) & 1) * (1L << bit);
                }
                total += value;
            }
            var expected = total >= lower && total <= upper ? BigInteger.ONE : BigInteger.ZERO;
            if (!work.check(factor.values().get(mask)).equals(expected)) throw new SamplingSupport.Invalid("MARGIN_OR_BOUND_TABLE");
        }
    }
}
