package de.regelsuche.math.algorithms.reactions;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Request;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.PolynomialVariable;
import de.regelsuche.polynomial.PolynomialWorkSink;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

/** Charged sparse expansion over the existing exact polynomial representation. */
final class JumpPolynomials {
    private JumpPolynomials() {}

    static SparsePolynomial<ExactRational> difference(Request request, Monomial observable,
            long sourceCells, CertificateWork work) {
        int dimension = observable.arity();
        long base = sourceCells + 8L * dimension + 16;
        work.cells(base);
        work.charge(dimension);
        var variables = request.left().species().stream().map(PolynomialVariable::new).toList();
        // Lexicographic order does not need to sum possibly large individual exponents.
        var ring = new PolynomialRing<>(ExactRationalField.INSTANCE, variables,
            PolynomialRing.MonomialOrder.LEXICOGRAPHIC);
        var result = new LinkedHashMap<Monomial, ExactRational>();
        expand(request.left(), observable, ONE, result, base, work);
        expand(request.right(), observable, ExactRational.integer(-1), result, base, work);
        work.cells(base + 2 * mapCells(result, dimension));
        work.charge((dimension + 1L) * result.size());
        var checkpoints = new PolynomialWorkSink() {
            @Override public void consume(String stage, long units) { work.charge(units); }
            @Override public void checkpoint(String stage) { work.charge(0); }
        };
        return new SparsePolynomial<>(ring, result, checkpoints, "jump.generator.canonicalize");
    }

    private static void expand(ChemicalJumpProcess process, Monomial observable, ExactRational sign,
            Map<Monomial, ExactRational> result, long base, CertificateWork work) {
        int dimension = observable.arity();
        for (var reaction : process.reactions()) {
            work.charge(1L + dimension);
            if (reaction.rate().isZero() || reaction.reactants().equals(reaction.products())) continue;
            work.cells(base + mapCells(result, dimension) + dimension + 1L);
            Map<Monomial, ExactRational> term = Map.of(Monomial.one(dimension), ONE);
            for (int species = 0; species < dimension; species++) {
                long displacement = (long) reaction.products().exponent(species) - reaction.reactants().exponent(species);
                for (int exponent = 0; exponent < observable.exponent(species); exponent++) {
                    term = multiplyLinear(term, species, ExactRational.integer(displacement),
                        base + mapCells(result, dimension), work);
                }
            }
            work.cells(base + mapCells(result, dimension) + 2 * mapCells(term, dimension) + dimension + 1L);
            work.charge((dimension + 1L) * term.size());
            var change = new LinkedHashMap<>(term);
            merge(change, observable, ExactRational.integer(-1),
                base + mapCells(result, dimension) + mapCells(term, dimension), work);
            term = change;
            if (term.isEmpty()) continue;
            for (int species = 0; species < dimension; species++) {
                for (int factor = 0; factor < reaction.reactants().exponent(species); factor++) {
                    term = multiplyLinear(term, species, ExactRational.integer(-(long) factor),
                        base + mapCells(result, dimension), work);
                }
            }
            var scale = work.mul(sign, reaction.rate());
            for (var entry : term.entrySet()) {
                merge(result, entry.getKey(), work.mul(scale, entry.getValue()),
                    base + mapCells(term, dimension), work);
            }
        }
    }

    /** Multiply by x_axis + offset while reserving both the old and new sparse maps. */
    private static Map<Monomial, ExactRational> multiplyLinear(Map<Monomial, ExactRational> polynomial,
            int axis, ExactRational offset, long retained, CertificateWork work) {
        work.charge(1);
        var result = new LinkedHashMap<Monomial, ExactRational>();
        for (var term : polynomial.entrySet()) {
            int dimension = term.getKey().arity();
            long base = retained + mapCells(polynomial, dimension);
            work.cells(base + mapCells(result, dimension) + 2L * dimension + 2);
            work.charge(dimension + 1L);
            if (term.getKey().exponent(axis) == Integer.MAX_VALUE) {
                throw new CertificateWork.Stop("EXPONENT_LIMIT");
            }
            var powers = new ArrayList<>(term.getKey().exponents());
            powers.set(axis, powers.get(axis) + 1);
            merge(result, new Monomial(powers), term.getValue(), base, work);
            if (!offset.isZero()) merge(result, term.getKey(), work.mul(offset, term.getValue()), base, work);
        }
        return result;
    }

    private static void merge(Map<Monomial, ExactRational> target, Monomial monomial,
            ExactRational value, long retained, CertificateWork work) {
        work.charge(1L + monomial.arity());
        var previous = target.get(monomial);
        var sum = work.add(previous == null ? ZERO : previous, value);
        if (sum.isZero()) target.remove(monomial);
        else {
            work.cells(retained + (target.size() + (previous == null ? 1L : 0)) * (monomial.arity() + 1L));
            target.put(monomial, sum);
        }
    }

    static long cells(SparsePolynomial<ExactRational> polynomial) {
        return (polynomial.ring().variableCount() + 1L) * polynomial.termCount()
            + 2L * polynomial.ring().variableCount() + 2;
    }

    private static long mapCells(Map<Monomial, ExactRational> polynomial, int dimension) {
        return (dimension + 1L) * polynomial.size();
    }

    /** A nonzero polynomial cannot vanish on every point of the coordinate degree grid. */
    static List<BigInteger> nonzeroPoint(SparsePolynomial<ExactRational> polynomial,
            long sourceCells, CertificateWork work) {
        int dimension = polynomial.ring().variableCount();
        work.cells(sourceCells + cells(polynomial) + 8L * dimension + 16);
        var degrees = new int[dimension];
        var point = new int[dimension];
        for (var term : polynomial.terms().keySet()) {
            for (int index = 0; index < dimension; index++) {
                work.charge(1);
                degrees[index] = Math.max(degrees[index], term.exponent(index));
            }
        }
        do {
            var value = ZERO;
            for (var term : polynomial.terms().entrySet()) {
                var summand = term.getValue();
                for (int index = 0; index < dimension; index++) {
                    summand = work.mul(summand, JumpObservationSupport.power(BigInteger.valueOf(point[index]),
                        term.getKey().exponent(index), work));
                }
                value = work.add(value, summand);
            }
            if (!value.isZero()) return JumpObservationSupport.population(point, work);
        } while (JumpObservationSupport.advanceGrid(point, degrees, work));
        throw new IllegalStateException("NONZERO_POLYNOMIAL_VANISHED_ON_DEGREE_GRID");
    }
}
