package de.regelsuche.discovery.dynamics;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.scientific.BoundedAffineProjection;
import de.regelsuche.math.algorithms.scientific.BoxBounds;
import de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign;
import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.search.program.CompiledAstReplayCodec;
import de.regelsuche.solver.ir.SolverIr;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Versioned data transport using Jackson and the existing canonical typed AST codec. No callbacks are serialized. */
public final class InverseControlJson {
    public static final String REQUEST_SCHEMA = "regelsuche.inverse-control/request/v2";
    public static final String RESULT_SCHEMA = "regelsuche.inverse-control/result/v2";
    public static final int MAX_INPUT_CHARACTERS = 4_194_304;
    private static final CompiledAstReplayCodec TREES = new CompiledAstReplayCodec();
    private static final JsonMapper JSON = JsonMapper.builder(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(32)
                    .maxNumberLength(128).maxStringLength(MAX_INPUT_CHARACTERS).build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
            .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES).build();
    private InverseControlJson() {}

    public static String encodeRequest(InverseControlDiscovery.Request request) {
        return write(RequestData.of(Objects.requireNonNull(request)));
    }
    public static InverseControlDiscovery.Request decodeRequest(String source) {
        var request = read(source, RequestData.class).request();
        canonical(source, encodeRequest(request));
        return request;
    }
    public static String requestHash(InverseControlDiscovery.Request request) { return SolverIr.sha256(encodeRequest(request)); }
    public static String forcingHash(InverseControlDiscovery.Request request) { return SolverIr.sha256(tree(request.trajectory().forcing())); }

    public static String encodeResult(InverseControlDiscovery.Result result) {
        return write(ResultData.of(Objects.requireNonNull(result)));
    }

    /** Decoding validates structure and bindings; only independent replay verifies the retained execution claim. */
    public static InverseControlDiscovery.Result decodeResult(String source) {
        var result = read(source, ResultData.class).result();
        canonical(source, encodeResult(result));
        return result;
    }

    private record RequestData(String schema, String model, String sourceReference, List<String> assumptions,
                               String sourceId, String displacement, String velocity, String acceleration, String forcing,
                               double[] designTimes, double[] initialState, BoxBounds bounds,
                               InverseOscillatorDesign.Control reference, InverseOscillatorDesign.Control scales,
                               InverseOscillatorDesign.Options designLimits, double[] validationTimes,
                               MultipleShooting.EvaluationOptions forwardLimits, IterationLimits operationLimits, double maximumRms,
                               InverseOscillatorDesign.RateConstraints rateConstraints) {
        static RequestData of(InverseControlDiscovery.Request r) {
            var t = r.trajectory();
            return new RequestData(REQUEST_SCHEMA, InverseControlDiscovery.MODEL, InverseControlDiscovery.SOURCE,
                    InverseControlDiscovery.ASSUMPTIONS, r.sourceId(), tree(t.displacement()), tree(t.velocity()),
                    tree(t.acceleration()), tree(t.forcing()), r.designTimes(), r.initialState(), r.bounds(), r.reference(),
                    r.scales(), r.designLimits(), r.validationTimes(), r.forwardLimits(), r.operationLimits(), r.maximumRms(),
                    r.rateConstraints().orElse(null));
        }
        InverseControlDiscovery.Request request() {
            if (!REQUEST_SCHEMA.equals(schema) || !InverseControlDiscovery.MODEL.equals(model)
                    || !InverseControlDiscovery.SOURCE.equals(sourceReference)
                    || !InverseControlDiscovery.ASSUMPTIONS.equals(assumptions))
                throw new IllegalArgumentException("unsupported inverse request model, source or assumptions");
            var trajectory = new InverseControlDiscovery.Trajectory(formula(displacement), formula(velocity),
                    formula(acceleration), formula(forcing));
            return new InverseControlDiscovery.Request(sourceId, trajectory, designTimes, initialState, bounds,
                    reference, scales, designLimits, validationTimes, forwardLimits, operationLimits, maximumRms,
                    Optional.ofNullable(rateConstraints));
        }
    }

    private record DesignData(InverseOscillatorDesign.Schedule schedule, BoundedAffineProjection.Status status,
                              int samplesSolved, int failedSample, int projectionEvaluations, double maximumResidual) {
        static DesignData of(InverseOscillatorDesign.Result r) {
            return new DesignData(r.schedule().orElse(null), r.status(), r.samplesSolved(), r.failedSample(),
                    r.projectionEvaluations(), r.maximumResidual());
        }
        InverseOscillatorDesign.Result result() {
            Objects.requireNonNull(status);
            if (samplesSolved < 0 || failedSample < -1 || projectionEvaluations < 0
                    || !Double.isFinite(maximumResidual) || maximumResidual < 0
                    || (status == BoundedAffineProjection.Status.FEASIBLE) != (schedule != null)
                    || schedule != null && (failedSample != -1 || samplesSolved != schedule.controls().size()))
                throw new IllegalArgumentException("invalid retained inverse construction");
            return new InverseOscillatorDesign.Result(Optional.ofNullable(schedule), status, samplesSolved,
                    failedSample, projectionEvaluations, maximumResidual);
        }
    }

    private record ForwardData(MultipleShooting.Estimate estimate, MultipleShooting.EvaluationStatus status,
                               int evaluations, long integrationSteps, MultipleShooting.EvaluationOptions limits) {
        static ForwardData of(MultipleShooting.EvaluationResult r) {
            return new ForwardData(r.estimate().orElse(null), r.status(), r.evaluations(), r.integrationSteps(), r.limits());
        }
        MultipleShooting.EvaluationResult result() {
            Objects.requireNonNull(status);
            Objects.requireNonNull(limits);
            if (evaluations < 0 || evaluations > 1 || integrationSteps < 0 || integrationSteps > limits.maximumIntegrationSteps()
                    || status == MultipleShooting.EvaluationStatus.EVALUATED && estimate == null
                    || estimate != null && (!Double.isFinite(estimate.observationRms()) || estimate.observationRms() < 0
                        || !Double.isFinite(estimate.maximumContinuityError()) || estimate.maximumContinuityError() < 0
                        || !Double.isFinite(estimate.objective()) || estimate.objective() < 0))
                throw new IllegalArgumentException("invalid retained forward evaluation");
            return new MultipleShooting.EvaluationResult(Optional.ofNullable(estimate), status, evaluations, integrationSteps, limits);
        }
    }

    private record ResultData(String schema, RequestData request, String requestHash, String forcingHash,
                              InverseControlDiscovery.Decision decision, InverseControlDiscovery.Stage stage,
                              DesignData design, ForwardData forward, InverseControlDiscovery.Work work, String reason) {
        static ResultData of(InverseControlDiscovery.Result r) {
            return new ResultData(RESULT_SCHEMA, RequestData.of(r.request()), r.requestHash(), r.forcingHash(),
                    r.decision(), r.stage(), r.design().map(DesignData::of).orElse(null),
                    r.forward().map(ForwardData::of).orElse(null), r.work(), r.reason());
        }
        InverseControlDiscovery.Result result() {
            if (!RESULT_SCHEMA.equals(schema)) throw new IllegalArgumentException("unsupported inverse evidence schema");
            return new InverseControlDiscovery.Result(request.request(), requestHash, forcingHash, decision, stage,
                    Optional.ofNullable(design).map(DesignData::result), Optional.ofNullable(forward).map(ForwardData::result), work, reason);
        }
    }

    private static String tree(ScientificFormula formula) {
        return TREES.encodeExpression(formula.portableTree().orElseThrow());
    }
    private static ScientificFormula formula(String source) { return ScientificFormula.fromPortableTree(TREES.decodeExpression(source), 1); }
    private static void canonical(String source, String encoded) {
        if (!encoded.equals(source)) throw new IllegalArgumentException("noncanonical inverse control data");
    }
    private static String write(Object value) {
        try {
            String encoded = JSON.writeValueAsString(value);
            requireSize(encoded);
            return encoded;
        } catch (IOException invalid) { throw new IllegalArgumentException("invalid inverse control data", invalid); }
    }
    private static <T> T read(String source, Class<T> type) {
        requireSize(source);
        try { return Objects.requireNonNull(JSON.readValue(source, type)); }
        catch (IOException | NullPointerException invalid) { throw new IllegalArgumentException("invalid inverse control data", invalid); }
    }
    private static void requireSize(String source) {
        if (source == null || source.length() > MAX_INPUT_CHARACTERS)
            throw new IllegalArgumentException("inverse control payload exceeds transport limit");
    }
}
