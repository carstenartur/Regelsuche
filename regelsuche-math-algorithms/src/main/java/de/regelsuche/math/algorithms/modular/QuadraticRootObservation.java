package de.regelsuche.math.algorithms.modular;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** A source-bound runtime guard for a deterministic observer of a quadratic root with unknown joint sign. */
public final class QuadraticRootObservation {
    private QuadraticRootObservation() {}

    public record Certificate(QuadraticRootSearch.Certificate root, String observerIdentity) {
        public Certificate {
            Objects.requireNonNull(root);
            if (observerIdentity == null || observerIdentity.length() > 1024 || observerIdentity.isBlank()) {
                throw new IllegalArgumentException("INVALID_OBSERVER_ID");
            }
        }
    }

    public record Preparation(Optional<Plan> plan, String reason, long work) {}
    public record Evaluation(Optional<Representatives> representatives, String reason, long work) {}

    /**
     * Replay the producer proof against the independently extracted source and observation site.
     * The resulting plan requires a fresh guard at every execution. It cannot justify
     * replacing the exact producer or removing the guard after a successful sample.
     */
    public static Preparation prepare(QuadraticRootContract expected, String expectedObserver, Certificate supplied,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(1);
            if (supplied == null || expectedObserver == null || expectedObserver.length() > 1024) {
                throw new IllegalArgumentException("MISSING_OBSERVER_BINDING");
            }
            work.charge(expectedObserver.length());
            if (!expectedObserver.equals(supplied.observerIdentity())) throw new IllegalArgumentException("OBSERVER_MISMATCH");
            if (expected == null || expected.observation() != QuadraticRootContract.Observation.UP_TO_JOINT_SIGN) {
                throw new IllegalArgumentException("JOINT_SIGN_CONTRACT_REQUIRED");
            }
            QuadraticRootVerifier.checkField(expected, work, cancellation);
            QuadraticRootVerifier.verifyProgram(expected, supplied.root(), work, cancellation);
            work.charge(0);
            return new Preparation(Optional.of(new Plan(supplied)), "GUARDED_OBSERVATION", work.used());
        } catch (CertificateWork.Stop | IllegalArgumentException ex) {
            return new Preparation(Optional.empty(), ex.getMessage(), work.used());
        }
    }

    public static final class Plan {
        private final Certificate source;

        private Plan(Certificate source) { this.source = source; }

        public String observerIdentity() { return source.observerIdentity(); }
        public QuadraticRootProgram program() { return source.root().program(); }

        /** Compute both (possibly equal) representatives of the orbit under simultaneous negation, charging the input guard and both signs. */
        public Evaluation evaluate(BigInteger a, BigInteger b, BigInteger g, IterationLimits limits, BooleanSupplier cancellation) {
            var work = new CertificateWork(limits, cancellation);
            try {
                BigInteger p = source.root().contract().modulus();
                var result = QuadraticRootEvaluation.execute(p, program(), a, b, g, work);
                if (result.pair().isEmpty()) return new Evaluation(Optional.empty(), result.reason(), work.used());
                var pair = result.pair().orElseThrow();
                work.charge(1L + 2 * SharedPowerVerifier.words(p));
                var opposite = new QuadraticRootEvaluation.Pair(negative(pair.real(), p), negative(pair.imaginary(), p));
                work.charge(0);
                return new Evaluation(Optional.of(new Representatives(pair, opposite)), "EVALUATED", work.used());
            } catch (CertificateWork.Stop ex) {
                return new Evaluation(Optional.empty(), ex.getMessage(), work.used());
            }
        }
    }

    private static BigInteger negative(BigInteger value, BigInteger p) {
        return value.signum() == 0 ? BigInteger.ZERO : p.subtract(value);
    }

    /** Both representatives use canonical field coordinates in the source order. */
    public static final class Representatives {
        private final QuadraticRootEvaluation.Pair candidate;
        private final QuadraticRootEvaluation.Pair opposite;

        private Representatives(QuadraticRootEvaluation.Pair candidate, QuadraticRootEvaluation.Pair opposite) {
            this.candidate = candidate;
            this.opposite = opposite;
        }

        public QuadraticRootEvaluation.Pair candidate() { return candidate; }
        public QuadraticRootEvaluation.Pair opposite() { return opposite; }

        /**
         * Decide whether the observer's result at this input is independent of the producer's orientation.
         * The frontend must evaluate the same total, effect-free continuation from the same stable state,
         * once per representative. It must supply independent, stable, lossless encodings of the whole observable result
         * (including branch, coordinates and observable writes). Hashes and projections do not suffice.
         * On missing observations, disagreement or exhaustion, execute the exact source from its original state.
         */
        public boolean agree(byte[] candidateObservation, byte[] oppositeObservation, IterationLimits limits,
                BooleanSupplier cancellation) {
            var work = new CertificateWork(limits, cancellation);
            try {
                work.charge(1);
                if (candidateObservation == null || oppositeObservation == null
                        || candidateObservation == oppositeObservation || candidateObservation.length != oppositeObservation.length) return false;
                work.charge(candidateObservation.length);
                boolean equal = Arrays.equals(candidateObservation, oppositeObservation);
                work.charge(0);
                return equal;
            } catch (CertificateWork.Stop ex) {
                return false;
            }
        }
    }
}
