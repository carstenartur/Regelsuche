package de.regelsuche.discovery.darboux;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** One ordinary domain candidate carries a whole exact bounded run, including empty and partial output. */
public final class DarbouxAnalysisDomain implements DiscoveryDomain<DarbouxAnalysisDomain.State,
        DarbouxAnalysisDomain.Candidate, DarbouxAnalysisRunEvidence> {
    public static final String ID = "darboux-analysis";
    public static final String REVISION = "v1";
    private final BooleanSupplier cancellation;

    public DarbouxAnalysisDomain() { this(() -> false); }
    public DarbouxAnalysisDomain(BooleanSupplier cancellation) { this.cancellation = Objects.requireNonNull(cancellation); }

    /** Only this domain can mint a state after the bounded solver and independent verifier have run. */
    public static final class State {
        private final DarbouxAnalysisRunEvidence evidence;
        private State(DarbouxAnalysisRunEvidence evidence) { this.evidence = evidence; }
        public DarbouxAnalysisRunEvidence evidence() { return evidence; }
    }
    /** Imported evidence is deliberately not a domain candidate. */
    public static final class Candidate {
        private final DarbouxAnalysisRunEvidence evidence;
        private Candidate(State state) { evidence = state.evidence; }
        public DarbouxAnalysisRunEvidence evidence() { return evidence; }
    }

    @Override public String domainId() { return ID; }
    @Override public String revision() { return REVISION; }
    @Override public String stateType() { return "darboux-analysis-run/v1"; }
    @Override public String candidateType() { return "darboux-analysis-run/v1"; }
    @Override public String certificateType() { return "darboux-analysis-identities/v1"; }
    @Override public StateGenerator<State> generator() { return new StateGenerator<>() {
        @Override public String id() { return "exact-darboux-kernel/v1"; }
        @Override public List<State> generate(DiscoverySeed seed) {
            return List.of(new State(DarbouxAnalysisWorkflow.run(DarbouxAnalysisJson.decodeRequest(seed.payload()), cancellation)));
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
            return new ObjectiveAssessment(state.evidence.verifiedIdentityCount(), true, metrics(state.evidence));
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
    @Override public CandidateEvaluator<Candidate, DarbouxAnalysisRunEvidence> evaluator() { return new CandidateEvaluator<>() {
        @Override public String id() { return "separate-identity-validity-and-completeness/v1"; }
        @Override public Evaluation<DarbouxAnalysisRunEvidence> evaluate(Candidate candidate) {
            var run = candidate.evidence;
            if (!run.complete()) return Evaluation.inconclusive(run.reason(), metrics(run));
            if (goalCount(run) == 0)
                return Evaluation.inconclusive("COMPLETE_DECLARED_DOMAIN_WITHOUT_CERTIFICATES", metrics(run));
            return Evaluation.confirmed(run, "EXACT_IDENTITIES_IN_COMPLETE_DECLARED_DOMAIN", metrics(run));
        }
    }; }
    @Override public CanonicalCodec<DarbouxAnalysisRunEvidence> certificateCodec() { return codec(java.util.function.Function.identity()); }
    @Override public CertificateRenderer<DarbouxAnalysisRunEvidence> certificateRenderer() { return new CertificateRenderer<>() {
        @Override public String id() { return "darboux-whole-run-renderer/v1"; }
        @Override public CertificateRendering render(DarbouxAnalysisRunEvidence certificate) {
            return new CertificateRendering("darboux-original-field-identities", "json", DarbouxAnalysisJson.encodeEvidence(certificate));
        }
    }; }
    @Override public EvidenceAdapter<State, Candidate, DarbouxAnalysisRunEvidence> evidenceAdapter() {
        return new EvidenceAdapter<>() {
            @Override public String id() { return "darboux-complete-empty-and-partial-evidence/v1"; }
            @Override public DomainPayload adapt(Optional<State> initial, Optional<Candidate> candidate,
                    Optional<DarbouxAnalysisRunEvidence> certificate) {
                var properties = new java.util.TreeMap<String, String>();
                initial.ifPresent(state -> { properties.putAll(metrics(state.evidence));
                    properties.put("darbouxAnalysisRun", DarbouxAnalysisJson.encodeEvidence(state.evidence)); });
                properties.put("identityScope", DarbouxRunEvidence.IDENTITY_SCOPE);
                properties.put("verification", "independent original-field polynomial and cleared-integral derivatives");
                properties.put("budgetScope", "request mathematical limits include solving and verification; graph counts are separate");
                return new DomainPayload(DarbouxAnalysisRunEvidence.SCHEMA, properties);
            }
        };
    }

    private static int goalCount(DarbouxAnalysisRunEvidence run) {
        return !run.request().operation().constructsIntegrals()
            ? run.spectral() == null ? 0 : run.spectral().certificates().size()
            : run.integrals() == null ? 0 : run.integrals().certificates().size();
    }
    private static Map<String, String> metrics(DarbouxAnalysisRunEvidence run) {
        return Map.of("mathematicalWork", Long.toString(run.work()), "searchComplete", Boolean.toString(run.complete()),
            "termination", run.reason(), "verifiedIdentities", Integer.toString(run.verifiedIdentityCount()),
            "goalIdentities", Integer.toString(goalCount(run)), "requestHash", DarbouxAnalysisJson.requestHash(run.request()));
    }
    private static <T> CanonicalCodec<T> codec(java.util.function.Function<T, DarbouxAnalysisRunEvidence> projection) { return new CanonicalCodec<>() {
        @Override public String id() { return DarbouxAnalysisRunEvidence.SCHEMA; }
        @Override public String canonicalForm(T value) { return DarbouxAnalysisJson.encodeEvidence(projection.apply(value)); }
    }; }
}
