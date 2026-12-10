package de.regelsuche.sdk.discovery.computation;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import de.regelsuche.sdk.optimization.RuntimeObligations;
import de.regelsuche.sdk.optimization.SemanticAssumption;
import de.regelsuche.sdk.optimization.VerificationResult;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;

/** Ordinary discovery over explicit Java numeric expressions, including declared binary fields. */
public final class JavaComputationDiscoveryDomain implements DiscoveryDomain<JavaComputationDiscoveryDomain.State,
        JavaComputationDiscoveryDomain.Candidate, JavaComputationDiscoveryDomain.Certificate> {
    public static final String ID = "java-computation";
    public static final String REVISION = "v1";
    public static final class State {
        private final JavaComputationSession session;
        private final boolean selected;
        private final String canonical;
        private State(JavaComputationSession session, boolean selected) {
            this.session = session; this.selected = selected;
            canonical = JavaComputationJson.canonical(Map.of("source", session.sourceCanonical,
                "status", session.status(), "selected", selected));
        }
    }
    public static final class Candidate {
        private final State state;
        private Candidate(State state) { this.state = state; }
        public JavaComputationInput source() { return state.session.source; }
        public Optional<JavaComputationInput> replacement() { return Optional.ofNullable(state.session.replacement()); }
    }
    public record Certificate(String sourceHash, String sourcePlanHash, String replacementPlanHash,
            JavaComputationInput replacement, String semanticsRevision, String checkerRevision,
            List<String> proofMethods, List<SemanticAssumption> assumptions, long originalScore, long replacementScore,
            String scope) {
        public Certificate { proofMethods = List.copyOf(proofMethods); assumptions = List.copyOf(assumptions); }
        public boolean authorizesJavaRewrite() { return false; }
    }
    @Override public String domainId() { return ID; }
    @Override public String revision() { return REVISION; }
    @Override public String stateType() { return "typed-java-computation-state/v1"; }
    @Override public String candidateType() { return "typed-java-computation-candidate/v1"; }
    @Override public String certificateType() { return "typed-java-value-identity/v1"; }
    @Override public StateGenerator<State> generator() { return new StateGenerator<>() {
        @Override public String id() { return "ordinary-computation-optimizer/v1"; }
        @Override public List<State> generate(DiscoverySeed seed) { return List.of(new State(new JavaComputationSession(seed.payload()), false)); }
    }; }
    @Override public CanonicalCodec<State> stateCodec() { return codec("computation-state/v1", state -> state.canonical); }
    @Override public List<Invariant<State>> invariants() { return List.of(new Invariant<>() {
        @Override public String id() { return "private-source-bound-computation-state/v1"; }
        @Override public InvariantResult check(State state) { return !state.selected || state.session.hasCandidate()
            ? InvariantResult.pass() : InvariantResult.fail("MISSING_COMPUTATION_CANDIDATE"); }
    }); }
    @Override public List<TransitionOperator<State>> operators() { return List.of(new TransitionOperator<>() {
        @Override public String id() { return "joint-plan-search-selection/v1"; }
        @Override public List<Successor<State>> apply(State state) {
            if (state.selected || !state.session.hasCandidate()) return List.of();
            return List.of(new Successor<>("selected-typed-computation", new State(state.session, true), 1, true,
                state.session.source.assumptions().stream().map(JavaComputationJson::canonical).toList(), metrics(state.session)));
        }
    }); }
    @Override public Objective<State> objective() { return new Objective<>() {
        @Override public String id() { return "optimizer-model-improvement/v1"; }
        @Override public ObjectiveAssessment assess(State state) {
            return new ObjectiveAssessment(state.selected ? 1 : 0, state.selected || !state.session.hasCandidate(), metrics(state.session));
        }
    }; }
    @Override public CandidateExtractor<State, Candidate> candidateExtractor() { return new CandidateExtractor<>() {
        @Override public String id() { return "source-bound-computation-selection/v1"; }
        @Override public Candidate extract(CandidateContext<State> context) { return new Candidate(context.currentState()); }
    }; }
    @Override public CanonicalCodec<Candidate> candidateCodec() { return codec("computation-candidate/v1", candidate ->
        candidate.state.selected ? candidate.state.session.candidateCanonical() : candidate.state.canonical); }
    @Override public CounterexampleGenerator<Candidate> counterexampleGenerator() { return new CounterexampleGenerator<>() {
        @Override public String id() { return "defer-to-independent-exact-checker/v1"; }
        @Override public CounterexampleResult search(Candidate candidate, int attemptBudget) {
            return CounterexampleResult.noneFound(0, Map.of("scope", "no sampling; exact independent replay follows"));
        }
    }; }
    @Override public CandidateEvaluator<Candidate, Certificate> evaluator() { return new CandidateEvaluator<>() {
        @Override public String id() { return "independent-computation-reverify/v1"; }
        @Override public Evaluation<Certificate> evaluate(Candidate candidate) { return verify(candidate.state); }
    }; }
    private static Evaluation<Certificate> verify(State state) {
        var session = state.session;
        String boundary = session.boundaryReason();
        if (!boundary.isEmpty()) return Evaluation.inconclusive(boundary, metrics(session));
        if (!state.selected || !session.hasCandidate()) return session.status().startsWith("UNSUPPORTED:")
            ? Evaluation.unsupported(session.status(), metrics(session)) : Evaluation.inconclusive(session.status(), metrics(session));
        try {
            var replay = session.replay();
            if (!(replay.verification() instanceof VerificationResult.Verified verified))
                return Evaluation.inconclusive(replay.verification().toString(), metrics(session));
            if (verified.obligations().guard() != RuntimeObligations.GuardKind.NONE || replay.explanation().isEmpty())
                return Evaluation.inconclusive("UNSUPPORTED_RUNTIME_OBLIGATION", metrics(session));
            var proof = verified.evidence(); var cost = session.candidate().cost();
            if (cost.candidateScore() >= cost.sourceScore()) return Evaluation.inconclusive("ORIGINAL_RETAINED", metrics(session));
            return Evaluation.confirmed(new Certificate(session.sourceHash, proof.sourceHash(), proof.candidateHash(),
                session.replacement(), proof.semanticsRevision(), proof.checkerRevision(), proof.proofMethods(),
                session.source.assumptions(), cost.sourceScore(), cost.candidateScore(),
                "pure typed values under the explicit assumptions; no Java source authorization; no measured speedup"),
                "INDEPENDENT_TYPED_VALUE_REPLAY", metrics(session));
        } catch (JavaComputationSession.Stopped stop) { return Evaluation.inconclusive(stop.getMessage(), metrics(session)); }
    }
    @Override public CanonicalCodec<Certificate> certificateCodec() { return codec("computation-certificate/v1", JavaComputationJson::canonical); }
    @Override public CertificateRenderer<Certificate> certificateRenderer() { return new CertificateRenderer<>() {
        @Override public String id() { return "typed-value-certificate-json/v1"; }
        @Override public CertificateRendering render(Certificate certificate) {
            return new CertificateRendering("typed-java-value-identity", "json", JavaComputationJson.canonical(certificate));
        }
    }; }
    @Override public EvidenceAdapter<State, Candidate, Certificate> evidenceAdapter() { return new EvidenceAdapter<>() {
        @Override public String id() { return "computation-work-cost-and-scope/v1"; }
        @Override public DomainPayload adapt(Optional<State> initial, Optional<Candidate> candidate, Optional<Certificate> certificate) {
            var properties = new TreeMap<String, String>();
            initial.ifPresent(state -> {
                properties.putAll(metrics(state.session)); properties.put("original", state.session.sourceCanonical);
                properties.put("mathematicalWork", Long.toString(state.session.used()));
                properties.put("searchWork", Long.toString(state.session.searchWork()));
                properties.put("independentReplayWork", Long.toString(state.session.replayWork()));
                properties.put("maximumWork", Long.toString(state.session.source.budget().maximumWork()));
            });
            properties.put("javaRewriteAuthorized", "false");
            properties.put("costScope", "Java backend model; no measured speedup");
            return new DomainPayload("typed-java-computation-evidence/v1", properties);
        }
    }; }
    private static Map<String, String> metrics(JavaComputationSession session) {
        var result = new TreeMap<String, String>(); result.put("optimization", session.status());
        result.put("goal", session.source.goal().name());
        if (session.hasCandidate()) {
            result.put("originalScore", Long.toString(session.candidate().cost().sourceScore()));
            result.put("replacementScore", Long.toString(session.candidate().cost().candidateScore()));
        }
        return result;
    }
    private static <T> CanonicalCodec<T> codec(String id, Function<T, String> encode) { return new CanonicalCodec<>() {
        @Override public String id() { return id; }
        @Override public String canonicalForm(T value) { return encode.apply(value); }
    }; }
}
