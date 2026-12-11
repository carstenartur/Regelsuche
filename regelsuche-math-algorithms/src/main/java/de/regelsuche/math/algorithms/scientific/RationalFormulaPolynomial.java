package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.positivity.SparsePolynomial;
import de.regelsuche.math.algorithms.positivity.SparsePolynomial.Exponent;
import de.regelsuche.scalar.ExactRational;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Bounded conversion retaining every original division condition, including cancelled factors. */
final class RationalFormulaPolynomial {
    record Fraction(SparsePolynomial numerator, SparsePolynomial denominator) {}
    record Conversion(Fraction value, List<SparsePolynomial> nonzero) {}
    private static final Exponent CONSTANT = new Exponent(0, 0);
    private final int dimensions;
    private final CertificateWork work;
    private final List<SparsePolynomial> nonzero = new ArrayList<>();
    private long allocatedTerms;

    RationalFormulaPolynomial(int dimensions, CertificateWork work) {
        this.dimensions = dimensions;
        this.work = work;
    }

    Conversion convert(ScientificFormula formula) {
        if (dimensions < 1 || dimensions > 2 || formula.portableTree().isEmpty()) {
            throw new Unsupported("RATIONAL_FORMULA_REQUIRES_ONE_OR_TWO_AXES");
        }
        return new Conversion(convert(formula.tree(), 0), List.copyOf(nonzero));
    }

    long retainedCells() { return allocatedTerms; }

    private Fraction convert(Expr expression, int depth) {
        work.charge(1);
        if (depth > 64) throw new CertificateWork.Stop("EXPRESSION_DEPTH");
        if (expression instanceof VariableExpr variable) {
            int axis = Integer.parseInt(variable.name().substring(1));
            if (axis < 0 || axis >= dimensions) throw new Unsupported("UNKNOWN_AXIS");
            return new Fraction(polynomial(Map.of(new Exponent(axis == 0 ? 1 : 0, axis == 1 ? 1 : 0),
                    ExactRational.ONE)), constant(ExactRational.ONE));
        }
        if (!(expression instanceof FunctionExpr function)) throw new Unsupported("UNSUPPORTED_EXPRESSION");
        if (ScientificFormula.isLiteral(function)) {
            double value = ScientificFormula.literalValue(function);
            if (!Double.isFinite(value)) throw new Unsupported("NONFINITE_LITERAL");
            // BigDecimal(double), unlike valueOf(double), preserves the exact binary64 value.
            return new Fraction(constant(ExactRational.fromDecimal(new BigDecimal(value))),
                    constant(ExactRational.ONE));
        }
        var op = ScientificFormula.operation(function);
        if (function.arguments().size() != 2) throw new Unsupported("NONRATIONAL_OPERATOR");
        var left = convert(function.argument(), depth + 1);
        if (op == ScientificFormula.Op.POWER) {
            var exponent = function.arguments().get(1);
            if (!(exponent instanceof FunctionExpr literal) || !ScientificFormula.isLiteral(literal)) {
                throw new Unsupported("NONINTEGER_EXPONENT");
            }
            double value = ScientificFormula.literalValue(literal);
            if (!Double.isFinite(value) || value != Math.rint(value) || Math.abs(value) > 16) {
                throw new Unsupported("EXPONENT_OUTSIDE_SUPPORTED_RANGE");
            }
            int power = (int) value;
            if (power < 0) requireNonzero(left.numerator());
            return power < 0 ? new Fraction(power(left.denominator(), -power), power(left.numerator(), -power))
                    : new Fraction(power(left.numerator(), power), power(left.denominator(), power));
        }
        var right = convert(function.arguments().get(1), depth + 1);
        return switch (op) {
            case ADD -> new Fraction(add(multiply(left.numerator(), right.denominator()),
                    multiply(right.numerator(), left.denominator())), multiply(left.denominator(), right.denominator()));
            case SUBTRACT -> new Fraction(add(multiply(left.numerator(), right.denominator()),
                    negate(multiply(right.numerator(), left.denominator()))), multiply(left.denominator(), right.denominator()));
            case MULTIPLY -> new Fraction(multiply(left.numerator(), right.numerator()),
                    multiply(left.denominator(), right.denominator()));
            case DIVIDE -> {
                requireNonzero(right.numerator());
                yield new Fraction(multiply(left.numerator(), right.denominator()),
                        multiply(left.denominator(), right.numerator()));
            }
            default -> throw new Unsupported("NONRATIONAL_OPERATOR");
        };
    }

    private void requireNonzero(SparsePolynomial polynomial) {
        if (nonzero.size() >= 64) throw new CertificateWork.Stop("DENOMINATOR_LIMIT");
        work.cells(nonzero.size() + 1L);
        nonzero.add(polynomial);
    }

    SparsePolynomial constant(ExactRational value) {
        return polynomial(value.isZero() ? Map.of() : Map.of(CONSTANT, work.check(value)));
    }

    SparsePolynomial negate(SparsePolynomial source) {
        var terms = new TreeMap<Exponent, ExactRational>();
        for (var entry : source.terms().entrySet()) {
            terms.put(entry.getKey(), work.sub(ExactRational.ZERO, entry.getValue()));
        }
        return polynomial(terms);
    }

    SparsePolynomial add(SparsePolynomial left, SparsePolynomial right) {
        work.cells((long) left.terms().size() + right.terms().size());
        work.charge(left.terms().size());
        var terms = new TreeMap<>(left.terms());
        for (var entry : right.terms().entrySet()) {
            var value = work.add(terms.getOrDefault(entry.getKey(), ExactRational.ZERO), entry.getValue());
            if (value.isZero()) terms.remove(entry.getKey()); else terms.put(entry.getKey(), value);
        }
        return polynomial(terms);
    }

    SparsePolynomial multiply(SparsePolynomial left, SparsePolynomial right) {
        work.charge(1);
        var terms = new TreeMap<Exponent, ExactRational>();
        for (var a : left.terms().entrySet()) {
            for (var b : right.terms().entrySet()) {
                int x = a.getKey().x() + b.getKey().x();
                int y = a.getKey().y() + b.getKey().y();
                if (x > 32 || y > 32) throw new CertificateWork.Stop("POLYNOMIAL_DEGREE_LIMIT");
                var exponent = new Exponent(x, y);
                var value = work.add(terms.getOrDefault(exponent, ExactRational.ZERO), work.mul(a.getValue(), b.getValue()));
                if (value.isZero()) terms.remove(exponent); else {
                    work.cells(terms.size() + 1L);
                    if (terms.size() >= 256 && !terms.containsKey(exponent)) throw new CertificateWork.Stop("POLYNOMIAL_TERM_LIMIT");
                    terms.put(exponent, value);
                }
            }
        }
        return polynomial(terms);
    }

    SparsePolynomial derivative(SparsePolynomial source, int axis) {
        var terms = new TreeMap<Exponent, ExactRational>();
        for (var entry : source.terms().entrySet()) {
            work.charge(1);
            var exponent = entry.getKey();
            int degree = axis == 0 ? exponent.x() : exponent.y();
            if (degree > 0) terms.put(new Exponent(exponent.x() - (axis == 0 ? 1 : 0),
                    exponent.y() - (axis == 1 ? 1 : 0)), work.mul(entry.getValue(), ExactRational.integer(degree)));
        }
        return polynomial(terms);
    }

    private SparsePolynomial power(SparsePolynomial source, int exponent) {
        var result = constant(ExactRational.ONE);
        var factor = source;
        for (int n = exponent; n > 0; n >>>= 1) {
            if ((n & 1) != 0) result = multiply(result, factor);
            if (n > 1) factor = multiply(factor, factor);
        }
        return result;
    }

    private SparsePolynomial polynomial(Map<Exponent, ExactRational> terms) {
        allocatedTerms += 1L + terms.size();
        work.cells(allocatedTerms);
        work.charge(1L + terms.size());
        int x = 0;
        int y = 0;
        for (var term : terms.entrySet()) {
            work.check(term.getValue());
            x = Math.max(x, term.getKey().x());
            y = Math.max(y, term.getKey().y());
        }
        return new SparsePolynomial(dimensions == 1 ? List.of(x) : List.of(x, y), terms);
    }

    static final class Unsupported extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Unsupported(String reason) { super(reason, null, false, false); }
    }
}
