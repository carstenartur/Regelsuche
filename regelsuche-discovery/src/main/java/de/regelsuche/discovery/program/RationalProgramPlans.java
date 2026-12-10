package de.regelsuche.discovery.program;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearch;
import java.math.BigInteger;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import static de.regelsuche.discovery.program.ProgramPlan.*;

/** Original multioutput rational models adapted to the existing square/cube kernel. */
final class RationalProgramPlans {
    private RationalProgramPlans() { }

    static void integer(BigInteger value) {
        Objects.requireNonNull(value);
        if (value.getClass() != BigInteger.class) throw new IllegalArgumentException("UNSUPPORTED_INTEGER_TYPE");
        if (value.bitLength() > 4096) throw new IllegalArgumentException("RATIONAL_INTEGER_LIMIT");
    }
    static List<Coefficient> polynomial(List<Coefficient> values) {
        values = bounded(values, 257);
        if (values.isEmpty()) throw new IllegalArgumentException("EMPTY_RATIONAL_POLYNOMIAL");
        for (var value : values) { integer(value.real()); integer(value.imaginary()); }
        return values;
    }
    static void boundedPlan(RationalDenominatorPlan plan) {
        integer(plan.source().modulus());
        polynomial(plan.source().squareDenominator()); polynomial(plan.source().cubeDenominator());
        polynomial(plan.commonBase().denominator());
        bounded(plan.steps(), MAX_ITEMS); bounded(plan.outputs(), 2);
    }

    static long inspect(RationalOutputs source, CertificateWork work) {
        long cells = 12;
        work.charge(1L + source.variable().length());
        if (source.modulus() instanceof ExplicitModulus known) cells += scalar(known.value(), work);
        else work.charge(1L + ((RuntimeModulus) source.modulus()).variable().length());
        for (var output : source.outputs()) {
            work.charge(1L + output.id().length());
            cells += 4 + coefficients(output.numerator(), work) + coefficients(output.denominator(), work);
            work.cells(cells);
        }
        return cells;
    }
    static long targetCells(SharedDenominator target, CertificateWork work) {
        var plan = target.plan();
        long cells = 24 + scalar(plan.source().modulus(), work);
        cells += coefficients(plan.source().squareDenominator(), work) + coefficients(plan.source().cubeDenominator(), work)
            + coefficients(plan.commonBase().denominator(), work);
        work.charge(plan.steps().size() + (long) plan.outputs().size());
        return cells + 3L * plan.steps().size() + plan.outputs().size();
    }
    private static long coefficients(List<Coefficient> values, CertificateWork work) {
        long cells = 1;
        for (var value : values) {
            work.charge(1); cells += 2 + scalar(value.real(), work) + scalar(value.imaginary(), work);
            work.cells(cells);
        }
        return cells;
    }
    private static long scalar(BigInteger value, CertificateWork work) {
        integer(value);
        long words = 1L + value.bitLength() / Long.SIZE;
        work.charge(1 + words);
        return words;
    }

    static Optional<SharedDenominator> propose(RationalOutputs source, Weights weights,
            CertificateWork work, long retained) {
        SharedDenominator best = null;
        BigInteger bestScore = null;
        long bestCells = 0;
        RationalOperations original = operations(source, -1, -1, null, work);
        for (int square = 0; square < source.outputs().size(); square++) {
            for (int cube = 0; cube < source.outputs().size(); cube++) {
                work.charge(1);
                var a = source.outputs().get(square).denominator();
                var b = source.outputs().get(cube).denominator();
                // Only degrees of the original polynomials guide the bounded pair enumeration.
                if (square == cube || a.size() <= 1 || 3 * (a.size() - 1) != 2 * (b.size() - 1)) continue;
                var limits = work.remainingLimits(retained + bestCells);
                var result = source.modulus() instanceof ExplicitModulus known
                    ? RationalDenominatorSearch.search(new RationalDenominatorSearch.Request(a, b, known.value()), limits,
                        () -> Thread.currentThread().isInterrupted())
                    : RationalDenominatorSearch.inferAndSearch(a, b, limits, () -> Thread.currentThread().isInterrupted());
                completed(result, work);
                if (result.verified().isEmpty()) continue;
                var plan = result.verified().orElseThrow().certificate();
                var target = new SharedDenominator(square, cube, plan, original, operations(source, square, cube, plan, work));
                long cells = targetCells(target, work);
                work.cells(retained + bestCells + cells);
                work.charge(30);
                BigInteger score = cost(source, target.targetOperations()).score(weights);
                if (best == null || score.compareTo(bestScore) < 0) {
                    best = target; bestCells = cells; bestScore = score;
                }
            }
        }
        work.charge(0);
        return Optional.ofNullable(best);
    }

    /** Rebind the target to the original output pair, then run polynomial and schedule replay without search. */
    static String verify(RationalOutputs source, SharedDenominator target, CertificateWork work, long retained) {
        if (target.squareOutput() >= source.outputs().size() || target.cubeOutput() >= source.outputs().size())
            return "RATIONAL_OUTPUT_MAPPING";
        BigInteger modulus = source.modulus() instanceof ExplicitModulus known ? known.value() : target.plan().source().modulus();
        var expected = new RationalDenominatorSearch.Request(source.outputs().get(target.squareOutput()).denominator(),
            source.outputs().get(target.cubeOutput()).denominator(), modulus);
        var result = RationalDenominatorSearch.verify(expected, target.plan(), work.remainingLimits(retained),
            () -> Thread.currentThread().isInterrupted());
        completed(result, work);
        if (result.verified().isEmpty()) return result.reason();
        work.charge(8);
        if (!operations(source, -1, -1, null, work).equals(target.originalOperations())
                || !operations(source, target.squareOutput(), target.cubeOutput(), target.plan(), work).equals(target.targetOperations()))
            return "RATIONAL_OPERATION_COUNTS_CHANGED";
        return null;
    }

    private static void completed(RationalDenominatorSearch.Result result, CertificateWork work) {
        work.chargeCompleted(result.work());
        work.charge(0);
        if (result.verified().isEmpty() && (result.reason().endsWith("LIMIT") || result.reason().equals("CANCELLED")))
            throw new CertificateWork.Stop(result.reason());
    }

    static Cost cost(RationalOutputs source, SharedDenominator target, CertificateWork work) {
        var counts = target == null ? operations(source, -1, -1, null, work)
            : operations(source, target.squareOutput(), target.cubeOutput(), target.plan(), work);
        work.charge(8);
        return cost(source, counts);
    }
    private static Cost cost(RationalOutputs source, RationalOperations counts) {
        return new Cost(counts.weighted(source.arithmeticWeights()), 0, 0, 0, 0, 0, counts.total());
    }
    private static RationalOperations operations(RationalOutputs source, int square, int cube,
            RationalDenominatorPlan plan, CertificateWork work) {
        long hornerSteps = 0, multiplications = source.outputs().size(), squares = 0, inversions = 0;
        for (int i = 0; i < source.outputs().size(); i++) {
            work.charge(1);
            var output = source.outputs().get(i);
            hornerSteps += output.numerator().size() - 1L;
            if (i != square && i != cube) { hornerSteps += output.denominator().size() - 1L; inversions++; }
        }
        if (plan != null) {
            hornerSteps += plan.commonBase().denominator().size() - 1L;
            for (var step : plan.steps()) {
                work.charge(1);
                if (step instanceof RationalDenominatorPlan.Invert) inversions++;
                else if (step instanceof RationalDenominatorPlan.Square) squares++;
                else multiplications++;
            }
        }
        return new RationalOperations(hornerSteps, hornerSteps + multiplications, squares, inversions);
    }
}
