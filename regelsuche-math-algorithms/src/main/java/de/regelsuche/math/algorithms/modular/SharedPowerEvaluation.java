package de.regelsuche.math.algorithms.modular;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.power.CompiledPower;
import de.regelsuche.math.algorithms.power.FixedPowerOptimizer;
import de.regelsuche.math.algorithms.power.FixedPowerPlan;
import de.regelsuche.math.algorithms.power.UnitInverseReuseOptimizer;
import de.regelsuche.math.algorithms.power.UnitInverseReusePlan;
import de.regelsuche.math.algorithms.power.UnitInverseReuseVerifier;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import static de.regelsuche.math.algorithms.modular.SharedPowerPlan.*;

/** Checked modular execution, returning raw power-equivalent values without canonicalization. */
public final class SharedPowerEvaluation {
    private SharedPowerEvaluation() {}

    public record Result(Optional<List<BigInteger>> values, String reason, long work) {
        public Result { values = values.map(List::copyOf); }
    }

    /**
     * Checks the expected source, certificate and x^n=1 mod m before execution.
     * m may be composite: equal squares then need not mean equality up to sign.
     * Verification and the group-assumption exponentiation are included in work.
     */
    public static Result evaluate(Request expected, Certificate certificate, BigInteger modulus,
            BigInteger base, IterationLimits limits, BooleanSupplier cancellation) {
        return evaluate(expected, certificate, modulus, base, 0, limits, cancellation);
    }

    /** Execute POWER via verified windows. A later inverse of x may reuse a retained successful inverse of x^k. */
    public static Result evaluateWithFixedPowers(Request expected, Certificate certificate, BigInteger modulus,
            BigInteger base, int windowWidth, IterationLimits limits, BooleanSupplier cancellation) {
        if (windowWidth < 1 || windowWidth > 6) throw new IllegalArgumentException("window width must be 1..6");
        return evaluate(expected, certificate, modulus, base, windowWidth, limits, cancellation);
    }

    private static Result evaluate(Request expected, Certificate certificate, BigInteger modulus,
            BigInteger base, int windowWidth, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(expected);
        Objects.requireNonNull(certificate);
        bounded(modulus);
        bounded(base);
        if (modulus.compareTo(BigInteger.TWO) < 0) throw new IllegalArgumentException("INVALID_MODULUS");
        var work = new CertificateWork(limits, cancellation);
        try {
            var verification = SharedPowerVerifier.verify(expected, certificate, new Weights(1, 1, 1), work, 0);
            if (!verification.valid()) return new Result(Optional.empty(), verification.reason(), work.used());
            work.check(modulus);
            work.check(base);
            var x = base.mod(modulus);
            chargePower(expected.orderMultiple(), modulus, work);
            if (!x.modPow(expected.orderMultiple(), modulus).equals(BigInteger.ONE)) {
                return new Result(Optional.empty(), "GROUP_ASSUMPTION_FAILED", work.used());
            }
            var schedule = certificate.schedule();
            long retained = 3L * (schedule.steps().size() + 2) + 4L * expected.outputs().size();
            work.cells(retained);
            var values = new ArrayList<BigInteger>();
            values.add(BigInteger.ONE);
            values.add(x);
            RetainedInverse retainedInverse = null;
            for (var step : schedule.steps()) {
                BigInteger value;
                switch (step.operation()) {
                    case POWER -> {
                        if (windowWidth == 0) {
                            chargePower(step.exponent(), modulus, work);
                            value = x.modPow(step.exponent(), modulus);
                        } else {
                            value = plannedPower(step.exponent(), modulus, x, windowWidth, work, retained, cancellation);
                        }
                    }
                    case MULTIPLY -> {
                        work.charge(1L + SharedPowerVerifier.words(modulus) * SharedPowerVerifier.words(modulus));
                        value = values.get(step.left()).multiply(values.get(step.right())).mod(modulus);
                    }
                    case INVERSE -> {
                        if (windowWidth > 0 && step.left() == 1 && retainedInverse != null) {
                            value = retainedInverse.inverseOfBase(x, modulus, work, retained, cancellation);
                        } else {
                            chargePower(modulus, modulus, work);
                            value = values.get(step.left()).modInverse(modulus);
                            if (windowWidth > 0 && step.left() >= 2) {
                                var operand = schedule.steps().get(step.left() - 2);
                                if (operand.operation() == Operation.POWER && operand.exponent().signum() > 0) {
                                    // Only capture after the original inverse has actually succeeded.
                                    retainedInverse = new RetainedInverse(operand.exponent(), step.left(), values.size(), value);
                                }
                            }
                        }
                    }
                    default -> throw new IllegalStateException("UNKNOWN_OPERATION");
                }
                work.check(value);
                values.add(value);
            }
            var outputs = new ArrayList<BigInteger>();
            for (int output : schedule.outputs()) {
                work.charge(1);
                outputs.add(values.get(output));
            }
            work.charge(1L + outputs.size());
            return new Result(Optional.of(outputs), "VERIFIED", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static BigInteger plannedPower(BigInteger exponent, BigInteger modulus, BigInteger x, int width,
            CertificateWork work, long retained, BooleanSupplier cancellation) {
        work.cells(retained + FixedPowerOptimizer.maximumSynthesisCells(exponent, width));
        var search = new FixedPowerOptimizer().searchWindowed(exponent, width, work.remainingLimits(retained), cancellation);
        work.chargeCompleted(search.work());
        var plan = search.plan().orElseThrow(() -> new CertificateWork.Stop(search.reason()));
        return executePlan(exponent, plan, modulus, x, work, retained, cancellation);
    }

    /** Node identities refer only to this checked schedule and this evaluation's modulus and base. */
    private record RetainedInverse(BigInteger power, int poweredNode, int inverseNode, BigInteger value) {
        BigInteger inverseOfBase(BigInteger x, BigInteger modulus, CertificateWork work, long retained, BooleanSupplier cancellation) {
            var source = new UnitInverseReusePlan.Premises(power, "modular multiplication", "current modulus", "node 1",
                    "node " + poweredNode, "node " + inverseNode, true, true);
            // The predecessor exponent is smaller than power; its binary plan fits the same upper bound.
            work.cells(retained + FixedPowerOptimizer.maximumSynthesisCells(power, 1));
            var search = new UnitInverseReuseOptimizer().search(source, work.remainingLimits(retained), cancellation);
            work.chargeCompleted(search.work());
            var plan = search.plan().orElseThrow(() -> new CertificateWork.Stop(search.reason()));
            int steps = plan.predecessorPower().multiplications().size();
            work.cells(retained + steps + (steps + 2L)); // predecessor plan and exponent replay array
            var proof = new UnitInverseReuseVerifier().verify(source, plan,
                    work.remainingLimits(retained + steps), cancellation);
            work.chargeCompleted(proof.work());
            if (!proof.verified()) throw new CertificateWork.Stop(proof.reason());
            var predecessor = executePlan(power.subtract(BigInteger.ONE), plan.predecessorPower(), modulus, x, work,
                    retained, cancellation);
            long words = SharedPowerVerifier.words(modulus);
            work.charge(1L + words * words);
            return predecessor.multiply(value).mod(modulus);
        }
    }

    private static BigInteger executePlan(BigInteger exponent, FixedPowerPlan plan, BigInteger modulus, BigInteger x,
            CertificateWork work, long retained, BooleanSupplier cancellation) {
        int steps = plan.multiplications().size();
        // Keep the plan and all index arrays within the surrounding evaluator's cell budget.
        work.cells(retained + 7L * steps + 6);
        var compilation = CompiledPower.compile(exponent, plan, true, work.remainingLimits(retained + steps), cancellation);
        work.chargeCompleted(compilation.work());
        var compiled = compilation.schedule().orElseThrow(() -> new CertificateWork.Stop(compilation.reason()));
        long words = SharedPowerVerifier.words(modulus);
        work.charge(steps * words * words);
        var execution = compiled.execute(BigInteger.ONE, x, (a, b) -> a.multiply(b).mod(modulus),
                a -> a.multiply(a).mod(modulus), work.remainingLimits(retained + 4L * steps), cancellation);
        work.chargeCompleted(execution.work());
        work.charge(0);
        return execution.value().orElseThrow(() -> new CertificateWork.Stop(execution.reason()));
    }

    private static void chargePower(BigInteger exponent, BigInteger modulus, CertificateWork work) {
        work.charge(1L + (1L + 2L * exponent.bitLength())
                * SharedPowerVerifier.words(modulus) * SharedPowerVerifier.words(modulus));
    }
}
