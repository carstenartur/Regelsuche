package de.regelsuche.sdk.optimization;

import de.regelsuche.ast.Expr;
import de.regelsuche.math.algorithms.iteration.BinaryFieldArithmetic;
import de.regelsuche.math.algorithms.iteration.BinaryFieldPacking;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Independent field-monomial replay of actual typed operations. No plan/search label is trusted. */
final class BinaryFieldProof {
    private static final class Outside extends RuntimeException { private static final long serialVersionUID = 1L; }
    private record Square(BinaryFieldExpressions.Field field, long columns) { }
    private record Packed(BinaryFieldExpressions.Field field, int lanes, long selector) { }
    private record Term(int coefficient, Map<Expr, BigInteger> powers) { }
    private final VerificationWork work;
    private final Map<BinaryFieldExpressions.Field, BinaryFieldArithmetic.Domain> fields = new HashMap<>();
    private final Map<Square, Boolean> squares = new HashMap<>();
    private final Map<Packed, Boolean> packing = new HashMap<>();

    BinaryFieldProof(VerificationWork work) { this.work = work; }

    void require(Expr expression) {
        if (BinaryFieldExpressions.isField(expression)) domain(BinaryFieldExpressions.decode(expression).field());
    }

    private BinaryFieldArithmetic.Domain domain(BinaryFieldExpressions.Field field) {
        work.charge(1);
        var known = fields.get(field);
        if (known != null) return known;
        var result = BinaryFieldArithmetic.verifyDomain(field.polynomial(), field.degree(), work.remaining(8), work::stopped);
        work.chargeCompleted(result.work());
        var verified = result.verified().orElseThrow(() -> new IllegalArgumentException(result.reason()));
        fields.put(field, verified);
        return verified;
    }

    boolean equivalent(Expr left, Expr right) {
        if (!BinaryFieldExpressions.isField(left) && !BinaryFieldExpressions.isField(right)) return false;
        var field = BinaryFieldExpressions.decode(BinaryFieldExpressions.isField(left) ? left : right).field();
        if (!root(left, field) || !root(right, field)) return false;
        try {
            var verified = domain(field);
            var memo = new IdentityHashMap<Expr, Term>();
            Term a = normalize(left, field, verified, memo), b = normalize(right, field, verified, memo);
            for (var entry : a.powers().entrySet()) {
                BinaryFieldWork.inspect(entry.getKey(), work, 2L + b.powers().size()); bounded(entry.getValue());
            }
            for (var entry : b.powers().entrySet()) {
                BinaryFieldWork.inspect(entry.getKey(), work, 2); bounded(entry.getValue());
            }
            return a.equals(b);
        } catch (Outside unsupported) { return false; }
    }

    private static boolean root(Expr expression, BinaryFieldExpressions.Field field) {
        if (BinaryFieldExpressions.isField(expression)) return JavaExpressions.resultKind(expression) == NumericKind.INT
            && BinaryFieldExpressions.decode(expression).field().equals(field);
        if (!JavaExpressions.isLiteral(expression) || JavaExpressions.resultKind(expression) != NumericKind.INT) return false;
        int value = BinaryFieldExpressions.intLiteral(expression);
        return value >= 0 && value <= field.mask();
    }

    private Term normalize(Expr expression, BinaryFieldExpressions.Field field, BinaryFieldArithmetic.Domain domain,
            Map<Expr, Term> memo) {
        work.charge(1);
        var known = memo.get(expression); if (known != null) return known;
        Term result;
        if (JavaExpressions.isLiteral(expression)) result = constant(BinaryFieldExpressions.intLiteral(expression) & field.mask());
        else if (BinaryFieldExpressions.isField(expression) && BinaryFieldExpressions.decode(expression).field().equals(field))
            result = operation(expression, BinaryFieldExpressions.decode(expression), domain, memo);
        else {
            BinaryFieldWork.inspect(expression, work, 2);
            result = new Term(1, Map.of(expression, BigInteger.ONE));
        }
        memo.put(expression, result); return result;
    }

    private Term operation(Expr expression, BinaryFieldExpressions.Decoded decoded, BinaryFieldArithmetic.Domain domain,
            Map<Expr, Term> memo) {
        var field = decoded.field(); var values = decoded.values();
        if (decoded.operation() == NumericOperation.FIELD_LANE) return projection(expression, decoded, domain, memo);
        Term left = normalize(values.getFirst(), field, domain, memo);
        return switch (decoded.operation()) {
            case FIELD_NORMALIZE -> left;
            case FIELD_MULTIPLY -> multiply(left, normalize(values.get(1), field, domain, memo), domain);
            case FIELD_SQUARE -> power(left, 2, domain);
            case FIELD_POWER -> power(left, decoded.integer(1), domain);
            case FIELD_INVERSE_OR_ZERO -> power(left, (1 << field.degree()) - 2, domain);
            case FIELD_LINEAR_MAP -> {
                checkSquare(decoded, domain);
                yield power(left, 2, domain);
            }
            default -> throw new Outside();
        };
    }

    private void checkSquare(BinaryFieldExpressions.Decoded decoded, BinaryFieldArithmetic.Domain domain) {
        var key = new Square(decoded.field(), decoded.word(1)); work.charge(1);
        Boolean known = squares.get(key);
        if (known == null) {
            var checked = BinaryFieldArithmetic.verifySquareMap(domain, decoded.columns(), work.remaining(8), work::stopped);
            work.chargeCompleted(checked.work()); known = checked.verified(); squares.put(key, known);
        }
        if (!known) throw new Outside();
    }

    private Term projection(Expr expression, BinaryFieldExpressions.Decoded lane, BinaryFieldArithmetic.Domain domain,
            Map<Expr, Term> memo) {
        Expr word = lane.values().getFirst(); int index = lane.integer(1); var field = lane.field();
        if (JavaExpressions.isLiteral(word)) return constant((int) ((BinaryFieldExpressions.longLiteral(word) >>> (8 * index)) & field.mask()));
        if (BinaryFieldExpressions.isField(word)) {
            var decoded = BinaryFieldExpressions.decode(word);
            if (decoded.field().equals(field)) {
                if (decoded.operation() == NumericOperation.FIELD_PACK)
                    return index < decoded.values().size() ? normalize(decoded.values().get(index), field, domain, memo) : constant(0);
                if (decoded.operation() == NumericOperation.FIELD_PACKED_MULTIPLY) {
                    checkPacking(decoded, domain);
                    if (index >= decoded.integer(2)) return constant(0);
                    Expr value = BinaryFieldExpressions.lane(field, decoded.values().get(1), index);
                    return multiply(normalize(decoded.values().getFirst(), field, domain, memo), normalize(value, field, domain, memo), domain);
                }
            }
        }
        BinaryFieldWork.inspect(expression, work, 2);
        return new Term(1, Map.of(expression, BigInteger.ONE));
    }

    private void checkPacking(BinaryFieldExpressions.Decoded decoded, BinaryFieldArithmetic.Domain domain) {
        var key = new Packed(decoded.field(), decoded.integer(2), decoded.word(3)); work.charge(1);
        Boolean known = packing.get(key);
        if (known == null) {
            List<Integer> shifts = new ArrayList<>();
            for (int lane = 0; lane < key.lanes(); lane++) { work.charge(1); shifts.add(8 * lane); }
            var checked = BinaryFieldPacking.verify(domain, new BinaryFieldPacking.Plan(domain.modulus(), shifts, key.selector()),
                work.remaining(8), work::stopped);
            work.chargeCompleted(checked.work()); known = checked.verified().isPresent(); packing.put(key, known);
        }
        if (!known) throw new Outside();
    }

    private static Term constant(int value) { return new Term(value, Map.of()); }

    private Term multiply(Term left, Term right, BinaryFieldArithmetic.Domain domain) {
        work.charge(domain.degree()); int coefficient = domain.multiply(left.coefficient(), right.coefficient());
        if (coefficient == 0) return constant(0);
        var result = new HashMap<Expr, BigInteger>();
        append(result, left.powers()); append(result, right.powers());
        return new Term(coefficient, result);
    }

    private void append(Map<Expr, BigInteger> target, Map<Expr, BigInteger> source) {
        for (var entry : source.entrySet()) {
            BinaryFieldWork.inspect(entry.getKey(), work, 2L + target.size());
            BigInteger exponent = target.getOrDefault(entry.getKey(), BigInteger.ZERO).add(entry.getValue());
            bounded(exponent); target.put(entry.getKey(), exponent);
        }
    }

    private Term power(Term input, int exponent, BinaryFieldArithmetic.Domain domain) {
        if (exponent == 0) return constant(1);
        int coefficient = 1, factor = input.coefficient();
        for (int remaining = exponent; remaining != 0; remaining >>>= 1) {
            work.charge(2L * domain.degree());
            if ((remaining & 1) != 0) coefficient = domain.multiply(coefficient, factor);
            factor = domain.multiply(factor, factor);
        }
        if (coefficient == 0) return constant(0);
        var result = new HashMap<Expr, BigInteger>();
        for (var entry : input.powers().entrySet()) {
            BinaryFieldWork.inspect(entry.getKey(), work, 1L + input.powers().size());
            BigInteger raised = entry.getValue().multiply(BigInteger.valueOf(exponent));
            bounded(raised); result.put(entry.getKey(), raised);
        }
        return new Term(coefficient, result);
    }

    private void bounded(BigInteger exponent) {
        work.charge(1L + exponent.bitLength() / 64L);
        if (exponent.bitLength() > 4096) throw new Outside();
    }
}
