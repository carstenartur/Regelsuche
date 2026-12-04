package de.regelsuche.math.algorithms.networks;

import de.regelsuche.math.algorithms.certificates.CertificateWork;

/** Shared accounting and immutable-source comparison; no enumeration or positivity decisions. */
final class GraphSupport {
    private GraphSupport() {}

    static long inspect(RegularGraphSearch.Problem source, CertificateWork work) {
        work.cells(source.vertexCount());
        long cells = source.vertexCount() + 4L * source.permittedEdges().size() + 4;
        work.cells(cells); work.check(source.squaredBound());
        for (var edge : source.permittedEdges()) { work.charge(2); work.check(edge.cost()); }
        return cells;
    }

    static boolean sameSource(RegularGraphSearch.Problem expected, RegularGraphSearch.Problem supplied, CertificateWork work) {
        long cells = inspect(expected, work) + inspect(supplied, work);
        work.cells(cells); work.charge(cells);
        boolean matches = expected.equals(supplied);
        work.charge(0);
        return matches;
    }

    static long matrixCells(int n) { return (long) n * (n + 1L); }

    static final class Invalid extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Invalid(String reason) { super(reason, null, false, false); }
    }
}
