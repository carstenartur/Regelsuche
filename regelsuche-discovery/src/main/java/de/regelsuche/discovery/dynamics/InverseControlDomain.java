package de.regelsuche.discovery.dynamics;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/** Ordinary domain composition for numerical control acceptance; confirmed evidence has finite-grid scope. */
public final class InverseControlDomain implements DiscoveryDomain<InverseControlDomain.State,
        InverseControlDomain.Candidate, InverseControlDiscovery.Result> {
    public static final String ID = "inverse-control";
    public static final String REVISION = "v1";
    private final BooleanSupplier cancellation;
    public InverseControlDomain() { this(() -> false); }
    public InverseControlDomain(BooleanSupplier cancellation) { this.cancellation = Objects.requireNonNull(cancellation); }

    /** One request, one ledger and one execution even if a host revisits this state. */
    private static final class Session {
        final InverseControlDiscovery.Request request;
        final BooleanSupplier cancellation;
        InverseControlDiscovery.Result result;
        Session(InverseControlDiscovery.Request request, BooleanSupplier cancellation) {
            this.request = request; this.cancellation = cancellation;
        }
        InverseControlDiscovery.Result execute() {
            if (result == null) result = InverseControlDiscovery.execute(request, cancellation);
            return result;
        }
    }
    public static final class State {
        private final Session session;
        private final boolean complete;
        private State(Session session, boolean complete) { this.session = session; this.complete = complete; }
        public InverseControlDiscovery.Request request() { return session.request; }
        public Optional<InverseControlDiscovery.Result> result() { return complete ? Optional.of(session.result) : Optional.empty(); }
    }
    public static final class Candidate {
        private final InverseControlDiscovery.Result result;
        private Candidate(InverseControlDiscovery.Result result) { this.result = result; }
        public InverseControlDiscovery.Result result() { return result; }
    }

    @Override public String domainId() { return ID; }
    @Override public String revision() { return REVISION; }
    @Override public String stateType() { return "inverse-control-state/v1"; }
    @Override public String candidateType() { return "inverse-control-evaluated-plan/v1"; }
    @Override public String certificateType() { return "finite-grid-control-evidence/v1"; }
    @Override public StateGenerator<State> generator() { return new StateGenerator<>() {
        @Override public String id() { return "portable-inverse-request/v1"; }
        @Override public List<State> generate(DiscoverySeed seed) {
            return List.of(new State(new Session(InverseControlJson.decodeRequest(seed.payload()), cancellation), false));
        }
    }; }
    @Override public CanonicalCodec<State> stateCodec() {
        return codec("inverse-control-state-json/v1", state -> state.result().map(InverseControlJson::encodeResult)
                .orElseGet(() -> InverseControlJson.encodeRequest(state.request())));
    }
    @Override public List<Invariant<State>> invariants() { return List.of(new Invariant<>() {
        @Override public String id() { return "bound-inverse-request/v1"; }
        @Override public InvariantResult check(State state) {
            return state.result().isEmpty() || state.result().orElseThrow().requestHash().equals(InverseControlJson.requestHash(state.request()))
                    ? InvariantResult.pass() : InvariantResult.fail("INVERSE_REQUEST_MISMATCH");
        }
    }); }
    @Override public List<TransitionOperator<State>> operators() { return List.of(new TransitionOperator<>() {
        @Override public String id() { return "design-and-validate-once/v1"; }
        @Override public List<Successor<State>> apply(State state) {
            if (state.complete) return List.of();
            var result = state.session.execute();
            return List.of(new Successor<>(id(), new State(state.session, true), 1, false,
                    InverseControlDiscovery.ASSUMPTIONS, metrics(result)));
        }
    }); }
    @Override public Objective<State> objective() { return new Objective<>() {
        @Override public String id() { return "declared-trajectory-accuracy/v1"; }
        @Override public ObjectiveAssessment assess(State state) {
            return new ObjectiveAssessment(state.complete && state.session.result.accepted() ? 1 : 0,
                    state.complete, state.result().map(InverseControlDomain::metrics).orElse(Map.of("workflowStatus", "PENDING")));
        }
    }; }
    @Override public CandidateExtractor<State, Candidate> candidateExtractor() { return new CandidateExtractor<>() {
        @Override public String id() { return "bound-control-result/v1"; }
        @Override public Candidate extract(CandidateContext<State> context) {
            return new Candidate(context.currentState().result().orElseThrow());
        }
    }; }
    @Override public CanonicalCodec<Candidate> candidateCodec() { return codec("inverse-control-candidate-json/v1", c -> InverseControlJson.encodeResult(c.result)); }
    @Override public CounterexampleGenerator<Candidate> counterexampleGenerator() { return new CounterexampleGenerator<>() {
        @Override public String id() { return "retained-independent-grid-check/v1"; }
        @Override public CounterexampleResult search(Candidate candidate, int attemptBudget) {
            return CounterexampleResult.noneFound(0, Map.of("scope", "no additional sampling; the bound workflow already includes independent rollout"));
        }
    }; }
    @Override public CandidateEvaluator<Candidate, InverseControlDiscovery.Result> evaluator() { return new CandidateEvaluator<>() {
        @Override public String id() { return "finite-grid-control-acceptance/v1"; }
        @Override public Evaluation<InverseControlDiscovery.Result> evaluate(Candidate candidate) {
            var result = candidate.result;
            return switch (result.decision()) {
                case ACCEPTED -> Evaluation.confirmed(result, "FINITE_GRID_NUMERICAL_ACCEPTANCE", metrics(result));
                case ACCURACY_REJECTED, INITIAL_STATE_MISMATCH, INFEASIBLE -> Evaluation.refuted(result.reason(), metrics(result));
                case NUMERICAL_FAILURE, RESOURCE_LIMIT, CANCELLED -> Evaluation.inconclusive(result.reason(), metrics(result));
            };
        }
    }; }
    @Override public CanonicalCodec<InverseControlDiscovery.Result> certificateCodec() { return codec("inverse-control-evidence-json/v1", InverseControlJson::encodeResult); }
    @Override public CertificateRenderer<InverseControlDiscovery.Result> certificateRenderer() { return new CertificateRenderer<>() {
        @Override public String id() { return "finite-grid-control-json/v1"; }
        @Override public CertificateRendering render(InverseControlDiscovery.Result result) {
            return new CertificateRendering("finite-grid-control-acceptance", "json", InverseControlJson.encodeResult(result));
        }
    }; }
    @Override public EvidenceAdapter<State, Candidate, InverseControlDiscovery.Result> evidenceAdapter() { return new EvidenceAdapter<>() {
        @Override public String id() { return "complete-inverse-workflow-evidence/v1"; }
        @Override public DomainPayload adapt(Optional<State> initial, Optional<Candidate> candidate,
                Optional<InverseControlDiscovery.Result> certificate) {
            var properties = new TreeMap<String, String>();
            properties.put("scope", "finite-grid numerical trajectory accuracy; no exact identity or stability proof");
            initial.ifPresent(state -> {
                properties.put("request", InverseControlJson.encodeRequest(state.request()));
                var result = state.session.result;
                if (result == null) properties.put("workflowStatus", "NOT_EXECUTED");
                else {
                    properties.putAll(metrics(result));
                    properties.put("workflowResult", InverseControlJson.encodeResult(result));
                }
            });
            return new DomainPayload("inverse-control-workflow-evidence/v1", properties);
        }
    }; }
    private static Map<String, String> metrics(InverseControlDiscovery.Result r) {
        return Map.of("workflowStatus", r.decision().name(), "stage", r.stage().name(), "requestHash", r.requestHash(),
                "forcingHash", r.forcingHash(), "designStatus", r.design().map(d -> d.status().name()).orElse("INCOMPLETE"),
                "forwardStatus", r.forward().map(f -> f.status().name()).orElse("INCOMPLETE"),
                "projectionEvaluations", Long.toString(r.work().projectionEvaluations()),
                "forwardEvaluations", Long.toString(r.work().forwardEvaluations()),
                "integrationSteps", Long.toString(r.work().integrationSteps()), "totalMathematicalWork", Long.toString(r.work().total()));
    }
    private static <T> CanonicalCodec<T> codec(String id, Function<T, String> encode) { return new CanonicalCodec<>() {
        @Override public String id() { return id; }
        @Override public String canonicalForm(T value) { return encode.apply(value); }
    }; }
}
