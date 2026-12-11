package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Exact necessary cofactor conditions; no floating-point singularity or eigenvalue decisions. */
final class DarbouxSupport {
    private DarbouxSupport() {}
    private record Vertex(int x, int y) {}
    record Spectrum(DarbouxPolynomials.Point point, ExactRational trace, ExactRational discriminant) {}

    /**
     * Shifted Newton support: Chèze (2014), Darboux theory of integrability in the sparse case,
     * JDE 257(2), 601–609, DOI 10.1016/j.jde.2014.04.012, Proposition 6, section 2.1
     * (primary preprint arXiv:1210.7780v1). SCoPe arXiv:2612.09890v1 restates it as Theorem 2.1.
     */
    static List<Monomial> cofactorSupport(DarbouxPolynomials.Field field, DarbouxPolynomials.Pruning pruning,
                                         CertificateWork work) {
        int degree = Math.max(field.dx().totalDegree(), field.dy().totalDegree()) - 1;
        var dense = DarbouxPolynomials.basis(Math.max(0, degree), work);
        if (pruning == DarbouxPolynomials.Pruning.NONE) return dense;
        var points = new ArrayList<Vertex>();
        for (var term : field.dx().terms().keySet()) {
            work.charge(1);
            points.add(new Vertex(term.exponent(0) - 1, term.exponent(1)));
        }
        for (var term : field.dy().terms().keySet()) {
            work.charge(1);
            points.add(new Vertex(term.exponent(0), term.exponent(1) - 1));
        }
        var hull = hull(points, work);
        var result = new ArrayList<Monomial>();
        for (var term : dense) {
            if (inside(new Vertex(term.exponent(0), term.exponent(1)), hull, work)) result.add(term);
        }
        return List.copyOf(result);
    }

    static List<Spectrum> spectra(DarbouxPolynomials.Search request, CertificateWork work) {
        var result = new ArrayList<Spectrum>();
        if (request.singularities().isEmpty()) return List.of();
        var xx = DarbouxArithmetic.derivative(request.field().dx(), 0, work);
        var xy = DarbouxArithmetic.derivative(request.field().dx(), 1, work);
        var yx = DarbouxArithmetic.derivative(request.field().dy(), 0, work);
        var yy = DarbouxArithmetic.derivative(request.field().dy(), 1, work);
        for (var point : request.singularities()) {
            if (!DarbouxArithmetic.evaluate(request.field().dx(), point, work).isZero()
                    || !DarbouxArithmetic.evaluate(request.field().dy(), point, work).isZero()) {
                throw new IllegalArgumentException("SUPPLIED_POINT_IS_NOT_A_SINGULARITY");
            }
            var a = DarbouxArithmetic.evaluate(xx, point, work);
            var b = DarbouxArithmetic.evaluate(xy, point, work);
            var c = DarbouxArithmetic.evaluate(yx, point, work);
            var d = DarbouxArithmetic.evaluate(yy, point, work);
            var trace = work.add(a, d);
            var determinant = work.sub(work.mul(a, d), work.mul(b, c));
            var discriminant = work.sub(work.mul(trace, trace), work.mul(ExactRational.integer(4), determinant));
            result.add(new Spectrum(point, trace, discriminant));
        }
        return List.copyOf(result);
    }

    static boolean spectralMatch(SparsePolynomial<ExactRational> cofactor, int degree,
                                  List<Spectrum> spectra, CertificateWork work) {
        for (var spectrum : spectra) {
            var value = DarbouxArithmetic.evaluate(cofactor, spectrum.point(), work);
            if (!possibleSpectralValue(value, degree, spectrum, work)) return false;
        }
        return true;
    }

    private static boolean possibleSpectralValue(ExactRational value, int degree, Spectrum spectrum,
                                                  CertificateWork work) {
        // Duarte et al., Prescribing the Cofactor (2026), arXiv:2612.09890v1, Theorem 4.1.
        // m = ord_s(p), r = k1-k2. Squaring is exact because both signs of r occur.
        // (2 q(s) - m trace(J))^2 = r^2 (trace(J)^2 - 4 det(J)).
        var twice = work.mul(ExactRational.integer(2), value);
        for (int m = 0; m <= degree; m++) {
            var difference = work.sub(twice, work.mul(ExactRational.integer(m), spectrum.trace()));
            var square = work.mul(difference, difference);
            for (int k = 0; k <= m / 2; k++) {
                int r = 2 * k - m;
                if (square.equals(work.mul(ExactRational.integer((long) r * r), spectrum.discriminant()))) return true;
            }
        }
        return false;
    }

    private static List<Vertex> hull(List<Vertex> points, CertificateWork work) {
        work.cells(points.size());
        var sorted = points.stream().distinct().sorted(Comparator.comparingInt(Vertex::x)
            .thenComparingInt(Vertex::y)).toList();
        work.charge((long) points.size() * Math.max(1, points.size()));
        if (sorted.size() < 3) return sorted;
        var lower = new ArrayList<Vertex>();
        for (var point : sorted) append(lower, point, work);
        var upper = new ArrayList<Vertex>();
        for (int i = sorted.size() - 1; i >= 0; i--) append(upper, sorted.get(i), work);
        lower.removeLast();
        upper.removeLast();
        lower.addAll(upper);
        return List.copyOf(lower);
    }

    private static void append(List<Vertex> side, Vertex point, CertificateWork work) {
        while (side.size() >= 2) {
            work.charge(1);
            if (cross(side.get(side.size() - 2), side.getLast(), point) > 0) break;
            side.removeLast();
        }
        side.add(point);
    }

    private static boolean inside(Vertex point, List<Vertex> hull, CertificateWork work) {
        work.charge(1);
        if (hull.isEmpty()) return false;
        if (hull.size() == 1) return hull.getFirst().equals(point);
        if (hull.size() == 2) {
            var a = hull.getFirst();
            var b = hull.getLast();
            return cross(a, b, point) == 0
                && point.x() >= Math.min(a.x(), b.x()) && point.x() <= Math.max(a.x(), b.x())
                && point.y() >= Math.min(a.y(), b.y()) && point.y() <= Math.max(a.y(), b.y());
        }
        for (int i = 0; i < hull.size(); i++) {
            work.charge(1);
            if (cross(hull.get(i), hull.get((i + 1) % hull.size()), point) < 0) return false;
        }
        return true;
    }

    private static long cross(Vertex a, Vertex b, Vertex c) {
        return (long) (b.x() - a.x()) * (c.y() - a.y()) - (long) (b.y() - a.y()) * (c.x() - a.x());
    }
}
