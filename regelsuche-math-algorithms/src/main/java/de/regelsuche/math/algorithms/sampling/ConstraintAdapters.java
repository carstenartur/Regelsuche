package de.regelsuche.math.algorithms.sampling;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter.Factor;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter.Problem;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler.Law;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler.Weighting;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Checked Boolean encodings for prescribed-degree simple graphs and explicitly bounded integer margin tables. */
public final class ConstraintAdapters {
    private ConstraintAdapters() {}

    public record Edge(int u, int v) {
        public Edge { if (u < 0 || u >= v) throw new IllegalArgumentException("EDGE_REQUIRES_U_LESS_THAN_V"); }
    }

    public record DegreeSource(int vertices, List<Edge> permittedEdges, List<Integer> degrees) {
        public DegreeSource {
            permittedEdges = List.copyOf(permittedEdges); degrees = List.copyOf(degrees);
            if (vertices < 1 || degrees.size() != vertices) throw new IllegalArgumentException("DEGREE_SOURCE_SHAPE");
            for (int degree : degrees) if (degree < 0 || degree >= vertices) throw new IllegalArgumentException("DEGREE_DOMAIN");
            var seen = new HashSet<Edge>();
            for (var edge : permittedEdges)
                if (edge.v() >= vertices || !seen.add(edge)) throw new IllegalArgumentException("INVALID_PERMITTED_EDGES");
        }
    }

    public record DegreeEncoding(DegreeSource source, Law law) {
        public DegreeEncoding { Objects.requireNonNull(source); Objects.requireNonNull(law); }
    }

    /** A structural zero is explicitly [0,0]; upper bounds are part of the null law. */
    public record CellBounds(int lower, int upper) {
        public CellBounds { if (lower < 0 || upper < lower) throw new IllegalArgumentException("CELL_BOUNDS"); }
    }

    public record TableSource(List<Integer> rowTotals, List<Integer> columnTotals, List<List<CellBounds>> bounds) {
        public TableSource {
            rowTotals = List.copyOf(rowTotals); columnTotals = List.copyOf(columnTotals);
            if (rowTotals.isEmpty() || columnTotals.isEmpty() || bounds.size() != rowTotals.size())
                throw new IllegalArgumentException("TABLE_SHAPE");
            for (int total : rowTotals) if (total < 0) throw new IllegalArgumentException("NEGATIVE_MARGIN");
            for (int total : columnTotals) if (total < 0) throw new IllegalArgumentException("NEGATIVE_MARGIN");
            var rows = new ArrayList<List<CellBounds>>();
            for (var row : bounds) {
                if (row.size() != columnTotals.size()) throw new IllegalArgumentException("TABLE_SHAPE");
                rows.add(List.copyOf(row));
            }
            bounds = List.copyOf(rows);
        }
    }

    /** Binary value is sum(2^k x[firstVariable+k]); cells are ordered by row, then column. */
    public record BitCell(int firstVariable, int width) {}
    public record TableEncoding(TableSource source, Law law, List<BitCell> cells) {
        public TableEncoding { Objects.requireNonNull(source); Objects.requireNonNull(law); cells = List.copyOf(cells); }
    }

    public record Result<T>(boolean verified, String reason, long work, Optional<T> encoding) {}

    public static Result<DegreeEncoding> degrees(DegreeSource source, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancellation);
        try {
            long retained = 5L * source.permittedEdges().size() + 4L * source.vertices() + 8;
            work.cells(retained); work.charge(retained);
            var factors = new ArrayList<Factor>();
            for (int vertex = 0; vertex < source.vertices(); vertex++) {
                var scope = new ArrayList<Integer>();
                var coefficients = new ArrayList<Long>();
                for (int edge = 0; edge < source.permittedEdges().size(); edge++) {
                    work.charge(1); var endpoints = source.permittedEdges().get(edge);
                    if (endpoints.u() == vertex || endpoints.v() == vertex) {
                        work.cells(retained + 2L * scope.size() + 2); scope.add(edge); coefficients.add(1L);
                    }
                }
                var factor = factor(scope, coefficients, source.degrees().get(vertex), source.degrees().get(vertex), retained, work);
                factors.add(factor); retained += 2L * factor.values().size() + 3L * scope.size() + 2;
                work.cells(retained);
            }
            work.charge(factors.size());
            var encoding = new DegreeEncoding(source, new Law(new Problem(source.permittedEdges().size(), factors, Map.of()), Weighting.UNIFORM_FEASIBLE));
            var checked = ConstraintAdapterVerifier.verifyDegrees(source, encoding, work.remainingLimits(retained), cancellation);
            work.chargeCompleted(checked.work());
            require(checked);
            work.charge(0);
            return new Result<>(true, "VERIFIED_DEGREE_ENCODING", work.used(), Optional.of(encoding));
        } catch (CertificateWork.Stop stop) {
            return new Result<>(false, stop.getMessage(), work.used(), Optional.empty());
        }
    }

    public static Result<TableEncoding> fixedMargins(TableSource source, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancellation);
        try {
            int rows = source.rowTotals().size(), columns = source.columnTotals().size();
            long retained = 12L * rows * columns + 4L * (rows + columns) + 8;
            work.cells(retained); work.charge(retained);
            var cells = new ArrayList<BitCell>();
            int variables = 0;
            for (var row : source.bounds()) for (var bounds : row) {
                int width = Integer.SIZE - Integer.numberOfLeadingZeros(bounds.upper());
                work.cells(retained + variables + width);
                cells.add(new BitCell(variables, width)); variables += width;
            }
            retained += 4L * variables;
            work.cells(retained);
            var factors = new ArrayList<Factor>();
            for (int cell = 0; cell < cells.size(); cell++) {
                var scope = new ArrayList<Integer>(); var coefficients = new ArrayList<Long>();
                append(cells.get(cell), scope, coefficients, work);
                var bounds = source.bounds().get(cell / columns).get(cell % columns);
                var factor = factor(scope, coefficients, bounds.lower(), bounds.upper(), retained, work);
                factors.add(factor); retained += 2L * factor.values().size() + 3L * scope.size() + 2; work.cells(retained);
            }
            for (int row = 0; row < rows; row++) {
                var scope = new ArrayList<Integer>(); var coefficients = new ArrayList<Long>();
                for (int column = 0; column < columns; column++) append(cells.get(row * columns + column), scope, coefficients, work);
                var factor = factor(scope, coefficients, source.rowTotals().get(row), source.rowTotals().get(row), retained, work);
                factors.add(factor); retained += 2L * factor.values().size() + 3L * scope.size() + 2; work.cells(retained);
            }
            for (int column = 0; column < columns; column++) {
                var scope = new ArrayList<Integer>(); var coefficients = new ArrayList<Long>();
                for (int row = 0; row < rows; row++) append(cells.get(row * columns + column), scope, coefficients, work);
                var factor = factor(scope, coefficients, source.columnTotals().get(column), source.columnTotals().get(column), retained, work);
                factors.add(factor); retained += 2L * factor.values().size() + 3L * scope.size() + 2; work.cells(retained);
            }
            work.charge(factors.size() + cells.size());
            var encoding = new TableEncoding(source, new Law(new Problem(variables, factors, Map.of()), Weighting.UNIFORM_FEASIBLE), cells);
            var checked = ConstraintAdapterVerifier.verifyTable(source, encoding, work.remainingLimits(retained), cancellation);
            work.chargeCompleted(checked.work()); require(checked); work.charge(0);
            return new Result<>(true, "VERIFIED_BOUNDED_MARGIN_ENCODING", work.used(), Optional.of(encoding));
        } catch (CertificateWork.Stop stop) {
            return new Result<>(false, stop.getMessage(), work.used(), Optional.empty());
        }
    }

    /** Bounded representation conversion, after independent source-to-factor and sample verification. */
    public static Result<List<List<Integer>>> decodeTable(TableEncoding encoding, ConditionalCountSampler.Certificate sample,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            long retained = SamplingSupport.inspect(encoding.law(), work) + 8L * encoding.cells().size() + 8
                + SamplingSupport.sampleCells(sample, work);
            work.cells(retained);
            var adapter = ConstraintAdapterVerifier.verifyTable(encoding.source(), encoding, work.remainingLimits(retained), cancellation);
            work.chargeCompleted(adapter.work());
            if (!adapter.valid()) return new Result<>(false, adapter.reason(), work.used(), Optional.empty());
            var checked = ConditionalCountVerifier.verify(encoding.law(), sample, work.remainingLimits(retained), cancellation);
            work.chargeCompleted(checked.work());
            if (!checked.valid()) return new Result<>(false, checked.reason(), work.used(), Optional.empty());
            var decoded = decodeCells(encoding, sample.assignment(), retained, work);
            return new Result<>(true, "VERIFIED_DECODED_TABLE", work.used(), Optional.of(decoded));
        } catch (SamplingSupport.Invalid | CertificateWork.Stop stop) {
            return new Result<>(false, stop.getMessage(), work.used(), Optional.empty());
        }
    }

    private static List<List<Integer>> decodeCells(TableEncoding encoding, List<Boolean> assignment,
            long retained, CertificateWork work) {
        int rows = encoding.source().rowTotals().size(), columns = encoding.source().columnTotals().size();
        var decoded = new ArrayList<List<Integer>>(rows);
        var totals = new long[columns];
        work.cells(retained + columns + 2L * rows * columns);
        for (int row = 0; row < rows; row++) decoded.add(decodeRow(encoding, assignment, row, totals, work));
        for (int column = 0; column < columns; column++) {
            work.charge(1);
            if (totals[column] != encoding.source().columnTotals().get(column)) throw new IllegalStateException("DECODED_COLUMN_MARGIN");
        }
        work.charge(rows);
        return List.copyOf(decoded);
    }

    private static List<Integer> decodeRow(TableEncoding encoding, List<Boolean> assignment, int row,
            long[] totals, CertificateWork work) {
        int columns = totals.length;
        var values = new ArrayList<Integer>(columns);
        long total = 0;
        for (int column = 0; column < columns; column++) {
            var cell = encoding.cells().get(row * columns + column);
            int value = 0;
            for (int bit = 0; bit < cell.width(); bit++) {
                work.charge(1); if (assignment.get(cell.firstVariable() + bit)) value |= 1 << bit;
            }
            var bounds = encoding.source().bounds().get(row).get(column);
            if (value < bounds.lower() || value > bounds.upper()) throw new IllegalStateException("DECODED_CELL_BOUNDS");
            values.add(value); total += value; totals[column] += value;
        }
        if (total != encoding.source().rowTotals().get(row)) throw new IllegalStateException("DECODED_ROW_MARGIN");
        work.charge(columns);
        return List.copyOf(values);
    }

    private static void append(BitCell cell, List<Integer> scope, List<Long> coefficients, CertificateWork work) {
        if (scope.size() + cell.width() > 20) throw new CertificateWork.Stop("WIDTH_LIMIT");
        for (int bit = 0; bit < cell.width(); bit++) { work.charge(1); scope.add(cell.firstVariable() + bit); coefficients.add(1L << bit); }
    }

    private static Factor factor(List<Integer> scope, List<Long> coefficients, long lower, long upper,
            long retained, CertificateWork work) {
        if (scope.size() > 20) throw new CertificateWork.Stop("WIDTH_LIMIT");
        int size = 1 << scope.size();
        work.cells(retained + 2L * size + 4L * scope.size() + 2);
        var values = new ArrayList<BigInteger>(size);
        for (int mask = 0; mask < size; mask++) {
            long value = 0;
            for (int bit = 0; bit < scope.size(); bit++) {
                work.charge(1); if ((mask & (1 << bit)) != 0) value += coefficients.get(bit);
            }
            work.charge(1); values.add(value >= lower && value <= upper ? BigInteger.ONE : BigInteger.ZERO);
        }
        work.charge(2L * size + scope.size());
        return new Factor(scope, values);
    }

    private static void require(ConstraintAdapterVerifier.Verification checked) {
        if (checked.status() == ConstraintAdapterVerifier.Status.UNAVAILABLE) throw new CertificateWork.Stop(checked.reason());
        if (!checked.valid()) throw new IllegalStateException("ADAPTER_REJECTED: " + checked.reason());
    }
}
