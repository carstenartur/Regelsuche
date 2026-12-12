package de.regelsuche.discovery.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.scientific.BoundedAffineProjection;
import de.regelsuche.math.algorithms.scientific.BoxBounds;
import de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign;
import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificDerivatives;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/**
 * Bounded inverse construction followed by independent finite-grid trajectory acceptance.
 * Mathematics and RK4 remain in the shared math module; this class owns composition and decisions.
 * The affine control equation follows Paul et al., arXiv:2612.12898v1, equations (9), (10);
 * the scaled reference objective follows Appendix A, equation (14). Supplied forcing and box
 * bounds are this implementation's model; acoustic feedback, propagation and delays are omitted.
 */
public final class InverseControlDiscovery {
    public static final String MODEL = "forced-linear-oscillator/piecewise-linear-controls/v2";
    public static final String SOURCE = "https://arxiv.org/abs/2612.12898v1";
    public static final List<String> ASSUMPTIONS = List.of(
            "one prescribed scalar forcing formula is shared by construction and rollout",
            "trajectory derivatives and initial state are supplied by the caller",
            "controls interpolate linearly inside a constant finite box",
            "optional rate constraints couple all controls on the construction grid",
            "acceptance is displacement RMS on the declared independent finite grid",
            "no continuous-time error bound, global stability or acoustic feedback model");
    private InverseControlDiscovery() {}

    /** Supported portable trees over time (input column zero), never executable callback serialization. */
    public record Trajectory(ScientificFormula displacement, ScientificFormula velocity,
                             ScientificFormula acceleration, ScientificFormula forcing) {
        public Trajectory {
            displacement = portable(displacement);
            velocity = portable(velocity);
            acceleration = portable(acceleration);
            forcing = portable(forcing);
        }
        private static ScientificFormula portable(ScientificFormula formula) {
            return ScientificFormula.fromPortableTree(Objects.requireNonNull(formula).portableTree()
                    .orElseThrow(() -> new IllegalArgumentException("portable time formula required")), 1);
        }
    }

    /**
     * Immutable complete input. Design and validation grids cover the same interval; validation must
     * contain at least one interior point absent from the construction grid. The operation ledger
     * joins projection attempts, the single forward attempt and RK4 steps without resetting.
     */
    public record Request(String sourceId, Trajectory trajectory, double[] designTimes, double[] initialState,
                          BoxBounds bounds, InverseOscillatorDesign.Control reference,
                          InverseOscillatorDesign.Control scales, InverseOscillatorDesign.Options designLimits,
                          double[] validationTimes, MultipleShooting.EvaluationOptions forwardLimits,
                          IterationLimits operationLimits, double maximumRms,
                          Optional<InverseOscillatorDesign.RateConstraints> rateConstraints) {
        public Request(String sourceId, Trajectory trajectory, double[] designTimes, double[] initialState,
                       BoxBounds bounds, InverseOscillatorDesign.Control reference,
                       InverseOscillatorDesign.Control scales, InverseOscillatorDesign.Options designLimits,
                       double[] validationTimes, MultipleShooting.EvaluationOptions forwardLimits,
                       IterationLimits operationLimits, double maximumRms) {
            this(sourceId, trajectory, designTimes, initialState, bounds, reference, scales, designLimits,
                    validationTimes, forwardLimits, operationLimits, maximumRms, Optional.empty());
        }
        public Request {
            if (sourceId == null || sourceId.isBlank() || sourceId.length() > 4096)
                throw new IllegalArgumentException("bounded source identity required");
            Objects.requireNonNull(trajectory);
            Objects.requireNonNull(bounds);
            Objects.requireNonNull(reference);
            Objects.requireNonNull(scales);
            Objects.requireNonNull(designLimits);
            Objects.requireNonNull(forwardLimits);
            Objects.requireNonNull(operationLimits);
            Objects.requireNonNull(rateConstraints);
            designTimes = times(designTimes, 16384);
            validationTimes = times(validationTimes, 1024);
            initialState = initialState.clone();
            if (initialState.length != 2 || !Double.isFinite(initialState[0]) || !Double.isFinite(initialState[1])
                    || bounds.lower().length != 2 || !(maximumRms >= 0) || !Double.isFinite(maximumRms)
                    || !(scales.damping() > 0) || !(scales.stiffness() > 0))
                throw new IllegalArgumentException("finite oscillator state, controls and accuracy contract required");
            double[] lo = bounds.lower(), hi = bounds.upper();
            if (reference.damping() < lo[0] || reference.damping() > hi[0]
                    || reference.stiffness() < lo[1] || reference.stiffness() > hi[1])
                throw new IllegalArgumentException("reference must satisfy control bounds");
            if (designTimes[0] != validationTimes[0]
                    || designTimes[designTimes.length - 1] != validationTimes[validationTimes.length - 1])
                throw new IllegalArgumentException("construction and validation intervals must agree");
            boolean independent = false;
            for (double time : validationTimes) independent |= Arrays.binarySearch(designTimes, time) < 0;
            if (!independent) throw new IllegalArgumentException("independent interior validation points required");
        }
        @Override public double[] designTimes() { return designTimes.clone(); }
        @Override public double[] validationTimes() { return validationTimes.clone(); }
        @Override public double[] initialState() { return initialState.clone(); }
        public Request withRateConstraints(InverseOscillatorDesign.RateConstraints rates) {
            return new Request(sourceId, trajectory, designTimes, initialState, bounds, reference, scales,
                    designLimits, validationTimes, forwardLimits, operationLimits, maximumRms, Optional.of(rates));
        }
        /** Use derivatives of one checked analytic source, keeping the declared physical initial state. */
        public Request withPreparedTrajectory(ScientificDerivatives.Jet jet, ScientificFormula forcing) {
            Objects.requireNonNull(jet);
            if (designTimes[0] < jet.lowerTime() || designTimes[designTimes.length - 1] > jet.upperTime())
                throw new IllegalArgumentException("request interval exceeds the prepared derivative interval");
            var prepared = new Trajectory(jet.displacement(), jet.velocity(), jet.acceleration(), forcing);
            return new Request(sourceId, prepared, designTimes, initialState, bounds, reference, scales,
                    designLimits, validationTimes, forwardLimits, operationLimits, maximumRms, rateConstraints);
        }
        /**
         * A separate, denser validation request using the same target, controls contract and total
         * operation budget. Subdivision also reduces the RK4 maximum step. Finite refinement can
         * reveal missed deviations; it is not a continuous error certificate or a stability proof.
         * The existing single-segment evaluator caps the refined grid at 1024 points.
         */
        public Request withValidationRefinement(int subdivisions) {
            if (subdivisions < 2 || subdivisions > 8
                    || (long) (validationTimes.length - 1) * subdivisions + 1 > 1024)
                throw new IllegalArgumentException("bounded validation refinement required");
            double[] refined = new double[(validationTimes.length - 1) * subdivisions + 1];
            for (int i = 0; i < validationTimes.length - 1; i++) for (int j = 0; j < subdivisions; j++)
                refined[i * subdivisions + j] = j == 0 ? validationTimes[i]
                        : (1 - j / (double) subdivisions) * validationTimes[i] + j / (double) subdivisions * validationTimes[i + 1];
            refined[refined.length - 1] = validationTimes[validationTimes.length - 1];
            var smallerSteps = new MultipleShooting.EvaluationOptions(forwardLimits.maximumVariables(),
                    forwardLimits.maximumResiduals(), forwardLimits.maximumIntegrationSteps(),
                    forwardLimits.maximumStep() / subdivisions, forwardLimits.continuityWeight(), forwardLimits.continuityTolerance());
            return new Request(sourceId, trajectory, designTimes, initialState, bounds, reference, scales,
                    designLimits, refined, smallerSteps, operationLimits, maximumRms, rateConstraints);
        }
    }

    public enum Decision { ACCEPTED, ACCURACY_REJECTED, INITIAL_STATE_MISMATCH, INFEASIBLE,
                           NUMERICAL_FAILURE, RESOURCE_LIMIT, CANCELLED }
    public enum Stage { PREPARATION, DESIGN, FORWARD, COMPLETE }

    /** Counters count attempted numerical work, including failed or cancelled stages. */
    public record Work(long projectionEvaluations, long forwardEvaluations, long integrationSteps) {
        public Work {
            if (projectionEvaluations < 0 || forwardEvaluations < 0 || forwardEvaluations > 1 || integrationSteps < 0)
                throw new IllegalArgumentException("nonnegative bounded work required");
            Math.addExact(Math.addExact(projectionEvaluations, forwardEvaluations), integrationSteps);
        }
        public long total() { return projectionEvaluations + forwardEvaluations + integrationSteps; }
    }

    /** Data and measured evidence; transporting this object is not independent verification. Use {@link #replay}. */
    public record Result(Request request, String requestHash, String forcingHash, Decision decision, Stage stage,
                         Optional<InverseOscillatorDesign.Result> design,
                         Optional<MultipleShooting.EvaluationResult> forward, Work work, String reason) {
        public Result {
            Objects.requireNonNull(request);
            Objects.requireNonNull(decision);
            Objects.requireNonNull(stage);
            Objects.requireNonNull(design);
            Objects.requireNonNull(forward);
            Objects.requireNonNull(work);
            Objects.requireNonNull(reason);
            if (!InverseControlJson.requestHash(request).equals(requestHash)
                    || !InverseControlJson.forcingHash(request).equals(forcingHash))
                throw new IllegalArgumentException("inverse evidence source binding mismatch");
            if (work.total() > request.operationLimits.maximumWork()
                    || design.isPresent() && work.projectionEvaluations != design.orElseThrow().projectionEvaluations()
                    || forward.isPresent() && (work.forwardEvaluations != forward.orElseThrow().evaluations()
                        || work.integrationSteps != forward.orElseThrow().integrationSteps()
                        || !request.forwardLimits.equals(forward.orElseThrow().limits())))
                throw new IllegalArgumentException("inverse evidence work or limit mismatch");
            if (decision == Decision.ACCEPTED && (stage != Stage.COMPLETE
                    || design.isEmpty() || design.orElseThrow().status() != BoundedAffineProjection.Status.FEASIBLE
                    || design.orElseThrow().schedule().isEmpty() || forward.isEmpty()
                    || forward.orElseThrow().status() != MultipleShooting.EvaluationStatus.EVALUATED
                    || forward.orElseThrow().estimate().isEmpty()
                    || !(forward.orElseThrow().estimate().orElseThrow().observationRms() >= 0)
                    || !(forward.orElseThrow().estimate().orElseThrow().observationRms() <= request.maximumRms)))
                throw new IllegalArgumentException("acceptance requires complete feasible and accuracy-qualified evidence");
        }
        public boolean accepted() { return decision == Decision.ACCEPTED; }
    }

    public record Replay(boolean matches, String reason, Optional<Result> actual) {}

    public static Result execute(Request request) { return execute(request, () -> false); }

    /** Cancellation is checked by one ledger during preparation, projection, rollout and final acceptance. */
    public static Result execute(Request request, BooleanSupplier cancellation) {
        return new Session(Objects.requireNonNull(request), Objects.requireNonNull(cancellation)).run();
    }

    /** Explicit audit starts a new operation with the original limits; normal validation never resets them. */
    public static Replay replay(Request expected, Result retained) { return replay(expected, retained, () -> false); }

    public static Replay replay(Request expected, Result retained, BooleanSupplier cancellation) {
        Objects.requireNonNull(retained);
        if (!InverseControlJson.requestHash(expected).equals(retained.requestHash))
            return new Replay(false, "REQUEST_MISMATCH", Optional.empty());
        Result actual = execute(expected, cancellation);
        boolean matches = InverseControlJson.encodeResult(actual).equals(InverseControlJson.encodeResult(retained));
        return new Replay(matches, matches ? "REPLAY_MATCH" : "EVIDENCE_MISMATCH", Optional.of(actual));
    }

    private static final class Session {
        private final Request request;
        private final CertificateWork ledger;
        private InverseOscillatorDesign.Result design;
        private MultipleShooting.EvaluationResult forward;
        private Stage stage = Stage.PREPARATION;
        private long projectionWork;
        Session(Request request, BooleanSupplier cancellation) {
            this.request = request;
            ledger = new CertificateWork(request.operationLimits, cancellation);
        }
        Result run() {
            try {
                ledger.cells(5L * request.designTimes.length + 2L * request.validationTimes.length + 8);
                var samples = new ArrayList<InverseOscillatorDesign.Sample>();
                for (double time : request.designTimes) {
                    ledger.charge(0);
                    var target = request.trajectory;
                    double acceleration = value(target.acceleration, time), forcing = value(target.forcing, time);
                    if (!Double.isFinite(forcing - acceleration)) throw new ArithmeticException("nonfinite affine target");
                    samples.add(new InverseOscillatorDesign.Sample(time, value(target.displacement, time),
                            value(target.velocity, time), acceleration, forcing));
                }
                var first = samples.getFirst();
                if (request.initialState[0] != first.displacement() || request.initialState[1] != first.velocity())
                    return result(Decision.INITIAL_STATE_MISMATCH, "INITIAL_STATE_DIFFERS_FROM_DECLARED_TARGET");
                stage = Stage.DESIGN;
                var problem = new InverseOscillatorDesign.Problem(samples, MultipleShooting.Bounds.fromBoxBounds(request.bounds),
                        request.reference, request.scales);
                design = request.rateConstraints.isPresent()
                        ? InverseOscillatorDesign.designWithRates(problem, request.designLimits, request.rateConstraints.orElseThrow(), ledger)
                        : InverseOscillatorDesign.design(problem, request.designLimits, ledger);
                projectionWork = ledger.used();
                if (design.status() != BoundedAffineProjection.Status.FEASIBLE) return result(switch (design.status()) {
                    case INFEASIBLE -> Decision.INFEASIBLE;
                    case RESOURCE_LIMIT -> Decision.RESOURCE_LIMIT;
                    case NUMERICAL_FAILURE -> Decision.NUMERICAL_FAILURE;
                    case FEASIBLE -> throw new IllegalStateException("unexpected feasible branch");
                }, "DESIGN_" + design.status());
                stage = Stage.FORWARD;
                double[][] observations = new double[request.validationTimes.length][1];
                for (int i = 0; i < observations.length; i++) {
                    ledger.charge(0);
                    observations[i][0] = value(request.trajectory.displacement, request.validationTimes[i]);
                }
                var segment = new MultipleShooting.Segment(request.validationTimes, observations, request.initialState);
                var schedule = design.schedule().orElseThrow();
                var model = schedule.model(time -> value(request.trajectory.forcing, time));
                var rollout = new MultipleShooting.Problem(model, List.of(new MultipleShooting.Series(List.of(segment))),
                        new double[0], MultipleShooting.Bounds.uniform(0, 0, 0),
                        new MultipleShooting.Bounds(request.initialState, request.initialState));
                forward = MultipleShooting.evaluate(rollout, request.forwardLimits, ledger);
                ledger.charge(0);
                if (forward.status() == MultipleShooting.EvaluationStatus.RESOURCE_LIMIT)
                    return result(Decision.RESOURCE_LIMIT, "FORWARD_RESOURCE_LIMIT");
                if (forward.status() == MultipleShooting.EvaluationStatus.NUMERICAL_FAILURE)
                    return result(Decision.NUMERICAL_FAILURE, "FORWARD_NUMERICAL_FAILURE");
                stage = Stage.COMPLETE;
                boolean accepted = forward.status() == MultipleShooting.EvaluationStatus.EVALUATED
                        && forward.estimate().orElseThrow().observationRms() <= request.maximumRms;
                return result(accepted ? Decision.ACCEPTED : Decision.ACCURACY_REJECTED,
                        accepted ? "INDEPENDENT_GRID_RMS_ACCEPTED" : "INDEPENDENT_GRID_RMS_REJECTED");
            } catch (CertificateWork.Stop stop) {
                return result("CANCELLED".equals(stop.getMessage()) ? Decision.CANCELLED : Decision.RESOURCE_LIMIT, stop.getMessage());
            } catch (CancellationException cancelled) {
                return result(Decision.CANCELLED, "CANCELLED");
            } catch (ArithmeticException numerical) {
                return result(Decision.NUMERICAL_FAILURE, "NONFINITE_MODEL_ARITHMETIC");
            }
        }
        private Result result(Decision decision, String reason) {
            long projection = stage == Stage.DESIGN ? ledger.used() : projectionWork;
            long forwardWork = ledger.used() - projection;
            var work = new Work(projection, forwardWork > 0 ? 1 : 0, Math.max(0, forwardWork - 1));
            return new Result(request, InverseControlJson.requestHash(request), InverseControlJson.forcingHash(request),
                    decision, stage, Optional.ofNullable(design), Optional.ofNullable(forward), work, reason);
        }
    }

    private static double value(ScientificFormula formula, double time) {
        double result = formula.applyAsDouble(new double[]{time});
        if (!Double.isFinite(result)) throw new ArithmeticException("nonfinite time formula");
        return result;
    }

    private static double[] times(double[] values, int maximum) {
        double[] result = values.clone();
        if (result.length < 2 || result.length > maximum) throw new IllegalArgumentException("bounded time grid required");
        for (int i = 0; i < result.length; i++) if (!Double.isFinite(result[i])
                || i > 0 && (!(result[i] > result[i - 1]) || !Double.isFinite(result[i] - result[i - 1])))
            throw new IllegalArgumentException("finite increasing times required");
        return result;
    }
}
