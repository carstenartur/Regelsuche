package de.regelsuche.discovery.darboux;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** One ordinary domain candidate carries a whole exact bounded run, including empty and partial output. */
public final class DarbouxDiscoveryDomain implements DiscoveryDomain<DarbouxDiscoveryDomain.State,
        DarbouxDiscoveryDomain.Candidate, DarbouxRunEvidence> {
    public static final String ID = "darboux-planar";
    public static final String REVISION = "v1";
    private final BooleanSupplier cancellation;

    public DarbouxDiscoveryDomain() { this(() -> false); }
    public DarbouxDiscoveryDomain(BooleanSupplier cancellation) { this.cancellation = Objects.requireNonNull(cancellation); }

    /** Only this domain can mint a state after the bounded solver and independent verifier have run. */
    public static final class State {
        private final DarbouxRunEvidence evidence;
        private State(DarbouxRunEvidence evidence) { this.evidence = evidence; }
        public DarbouxRunEvidence evidence() { return evidence; }
    }
    /** Imported evidence is deliberately not a domain candidate. */
    public static final class Candidate {
        private final DarbouxRunEvidence evidence;
        private Candidate(State state) { evidence = state.evidence; }
        public DarbouxRunEvidence evidence() { return evidence; }
    }

    @Override public String domainId() { return ID; }
    @Override public String revision() { return REVISION; }
    @Override public String stateType() { return "darboux-bounded-run/v1"; }
    @Override public String candidateType() { return "darboux-bounded-run/v1"; }
    @Override public String certificateType() { return "darboux-original-field-identities/v1"; }
    @Override public StateGenerator<State> generator() { return new StateGenerator<>() {
        @Override public String id() { return "exact-darboux-kernel/v1"; }
        @Override public List<State> generate(DiscoverySeed seed) {
            return List.of(new State(DarbouxWorkflow.discover(DarbouxJson.decodeRequest(seed.payload()), cancellation)));
        }
    }; }
    @Override public CanonicalCodec<State> stateCodec() { return codec(State::evidence); }
    @Override public List<Invariant<State>> invariants() { return List.of(new Invariant<>() {
        @Override public String id() { return "declared-exact-darboux-domain/v1"; }
        @Override public InvariantResult check(State state) { return InvariantResult.pass(); }
    }); }
    @Override public List<TransitionOperator<State>> operators() { return List.of(new TransitionOperator<>() {
        @Override public String id() { return "bounded-kernel-already-enumerated/v1"; }
        @Override public List<Successor<State>> apply(State state) { return List.of(); }
    }); }
    @Override public Objective<State> objective() { return new Objective<>() {
        @Override public String id() { return "whole-darboux-run/v1"; }
        @Override public ObjectiveAssessment assess(State state) {
            return new ObjectiveAssessment(state.evidence.certificates().size(), true, metrics(state.evidence));
        }
    }; }
    @Override public CandidateExtractor<State, Candidate> candidateExtractor() { return new CandidateExtractor<>() {
        @Override public String id() { return "retain-whole-darboux-run/v1"; }
        @Override public Candidate extract(CandidateContext<State> context) { return new Candidate(context.currentState()); }
    }; }
    @Override public CanonicalCodec<Candidate> candidateCodec() { return codec(Candidate::evidence); }
    @Override public CounterexampleGenerator<Candidate> counterexampleGenerator() { return new CounterexampleGenerator<>() {
        @Override public String id() { return "exact-residual-no-sampling/v1"; }
        @Override public CounterexampleResult search(Candidate candidate, int attemptBudget) {
            return attemptBudget < 1 ? CounterexampleResult.inconclusive(0, "COUNTEREXAMPLE_BUDGET", Map.of())
                : CounterexampleResult.noneFound(0, Map.of("scope", "no sampling; exact residual verifier ran in kernel"));
        }
    }; }
    @Override public CandidateEvaluator<Candidate, DarbouxRunEvidence> evaluator() { return new CandidateEvaluator<>() {
        @Override public String id() { return "separate-identity-validity-and-completeness/v1"; }
        @Override public Evaluation<DarbouxRunEvidence> evaluate(Candidate candidate) {
            var run = candidate.evidence;
            if (!run.complete()) return Evaluation.inconclusive(run.result().reason(), metrics(run));
            if (run.certificates().isEmpty())
                return Evaluation.inconclusive("COMPLETE_DECLARED_DOMAIN_WITHOUT_CERTIFICATES", metrics(run));
            return Evaluation.confirmed(run, "EXACT_IDENTITIES_IN_COMPLETE_DECLARED_DOMAIN", metrics(run));
        }
    }; }
    @Override public CanonicalCodec<DarbouxRunEvidence> certificateCodec() { return codec(java.util.function.Function.identity()); }
    @Override public CertificateRenderer<DarbouxRunEvidence> certificateRenderer() { return new CertificateRenderer<>() {
        @Override public String id() { return "darboux-whole-run-renderer/v1"; }
        @Override public CertificateRendering render(DarbouxRunEvidence certificate) {
            return new CertificateRendering("darboux-original-field-identities", "json", DarbouxJson.encodeEvidence(certificate));
        }
    }; }
    @Override public EvidenceAdapter<State, Candidate, DarbouxRunEvidence> evidenceAdapter() {
        return new EvidenceAdapter<>() {
            @Override public String id() { return "darboux-complete-empty-and-partial-evidence/v1"; }
            @Override public DomainPayload adapt(Optional<State> initial, Optional<Candidate> candidate,
                    Optional<DarbouxRunEvidence> certificate) {
                var properties = new java.util.TreeMap<String, String>();
                initial.ifPresent(state -> { properties.putAll(metrics(state.evidence));
                    properties.put("darbouxRun", DarbouxJson.encodeEvidence(state.evidence)); });
                properties.put("identityScope", DarbouxRunEvidence.IDENTITY_SCOPE);
                properties.put("verification", DarbouxRunEvidence.VERIFICATION);
                properties.put("budgetScope", "request mathematical limits include solving and verification; graph counts are separate");
                return new DomainPayload(DarbouxRunEvidence.SCHEMA, properties);
            }
        };
    }

    private static Map<String, String> metrics(DarbouxRunEvidence run) {
        return Map.of("mathematicalWork", Long.toString(run.result().work()), "searchComplete", Boolean.toString(run.complete()),
            "termination", run.result().reason(), "verifiedCertificates", Integer.toString(run.certificates().size()),
            "searchStatus", run.result().status().name(), "requestHash", DarbouxJson.requestHash(run.request()));
    }
    private static <T> CanonicalCodec<T> codec(java.util.function.Function<T, DarbouxRunEvidence> projection) { return new CanonicalCodec<>() {
        @Override public String id() { return DarbouxRunEvidence.SCHEMA; }
        @Override public String canonicalForm(T value) { return DarbouxJson.encodeEvidence(projection.apply(value)); }
    }; }
}
