package de.regelsuche.discovery.program;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import static de.regelsuche.discovery.program.ProgramPlan.*;

/** Ordinary bounded discovery over program regions; conditional model evidence is never Java rewrite authority. */
public final class ProgramPlanDiscoveryDomain implements DiscoveryDomain<ProgramPlanDiscoveryDomain.State,
        ProgramPlanDiscoveryDomain.Candidate, ProgramPlanDiscoveryDomain.Certificate> {
    public static final String ID = "program-plan";
    public static final String REVISION = "v1";

    /** Per-run resources deliberately do not participate in persistent state identity. */
    public static final class State {
        private final ProgramPlanPlanner.Session session;
        private final ProgramPlanPlanner.Analysis analysis;
        private final int selected;
        private State(ProgramPlanPlanner.Session session, ProgramPlanPlanner.Analysis analysis, int selected) {
            this.session = session; this.analysis = analysis; this.selected = selected;
        }
        public ProgramPlan source() { return session.source; }
        public ProgramPlanPlanner.Analysis analysis() { return analysis; }
        public int selected() { return selected; }
    }
    public static final class Candidate {
        private final State state;
        private Candidate(State state) { this.state = state; }
        public ProgramPlan source() { return state.source(); }
        public Alternative alternative() { return state.analysis.alternatives().get(state.selected); }
    }
    /** A replayed identity of the typed model, optionally under the listed caller assumptions. */
    public record Certificate(String sourceHash, Alternative alternative, Admission admission, String scope) {
        public boolean authorizesJavaRewrite() { return false; }
    }

    @Override public String domainId() { return ID; }
    @Override public String revision() { return REVISION; }
    @Override public String stateType() { return "program-region-state/v1"; }
    @Override public String candidateType() { return "program-region-alternative/v1"; }
    @Override public String certificateType() { return "conditional-program-identity/v1"; }

    @Override public StateGenerator<State> generator() { return new StateGenerator<>() {
        @Override public String id() { return "original-program-regions/v1"; }
        @Override public List<State> generate(DiscoverySeed seed) {
            ProgramPlan source = ProgramPlanJson.decode(seed.payload());
            var session = new ProgramPlanPlanner.Session(source, source.limits());
            return List.of(new State(session, session.discover(), -1));
        }
    }; }
    @Override public CanonicalCodec<State> stateCodec() {
        return codec("program-state-json/v1", state -> Map.of("source", state.source(), "analysis", state.analysis,
            "selected", state.selected));
    }
    @Override public List<Invariant<State>> invariants() { return List.of(new Invariant<>() {
        @Override public String id() { return "closed-program-state/v1"; }
        @Override public InvariantResult check(State state) {
            return state.selected >= -1 && state.selected < state.analysis.alternatives().size()
                ? InvariantResult.pass() : InvariantResult.fail("INVALID_PROGRAM_SELECTION");
        }
    }); }
    @Override public List<TransitionOperator<State>> operators() { return List.of(new TransitionOperator<>() {
        @Override public String id() { return "checked-program-kernel-proposals/v1"; }
        @Override public List<Successor<State>> apply(State state) {
            if (state.selected != -1) return List.of();
            var result = new ArrayList<Successor<State>>();
            for (int i = 0; i < state.analysis.alternatives().size(); i++) {
                Alternative alternative = state.analysis.alternatives().get(i);
                result.add(new Successor<>(alternative.rule() + "/region-" + alternative.region(),
                    new State(state.session, state.analysis, i), 1,
                    alternative.admission() == Admission.MODEL_IDENTITY,
                    alternative.requirements().stream().map(r -> r.obligation() + ":" + r.status()).toList(),
                    metrics(state.source(), alternative)));
            }
            return List.copyOf(result);
        }
    }); }
    @Override public Objective<State> objective() { return new Objective<>() {
        @Override public String id() { return "structural-cost-improvement/v1"; }
        @Override public ObjectiveAssessment assess(State state) {
            if (state.selected < 0) return new ObjectiveAssessment(0, false, Map.of("stage", "original"));
            Alternative alternative = state.analysis.alternatives().get(state.selected);
            return new ObjectiveAssessment(state.analysis.alternatives().size() - state.selected,
                true, metrics(state.source(), alternative));
        }
    }; }
    @Override public CandidateExtractor<State, Candidate> candidateExtractor() { return new CandidateExtractor<>() {
        @Override public String id() { return "program-alternative-extraction/v1"; }
        @Override public Candidate extract(CandidateContext<State> context) { return new Candidate(context.currentState()); }
    }; }
    @Override public CanonicalCodec<Candidate> candidateCodec() {
        return codec("program-alternative-json/v1", candidate -> Map.of("source", candidate.source(), "alternative", candidate.alternative()));
    }
    @Override public CounterexampleGenerator<Candidate> counterexampleGenerator() { return new CounterexampleGenerator<>() {
        @Override public String id() { return "explicit-contract-conflicts/v1"; }
        @Override public CounterexampleResult search(Candidate candidate, int attemptBudget) {
            if (attemptBudget < 1) return CounterexampleResult.inconclusive(0, "COUNTEREXAMPLE_BUDGET", Map.of());
            var violated = candidate.alternative().requirements().stream().filter(r -> r.status() == Status.VIOLATED).findFirst();
            return violated.isPresent() ? CounterexampleResult.found(1, ProgramPlanJson.canonical(violated.orElseThrow()), Map.of())
                : CounterexampleResult.noneFound(1, Map.of("scope", "no sampling; independent model replay follows"));
        }
    }; }
    @Override public CandidateEvaluator<Candidate, Certificate> evaluator() { return new CandidateEvaluator<>() {
        @Override public String id() { return "independent-program-kernel-replay/v1"; }
        @Override public Evaluation<Certificate> evaluate(Candidate candidate) {
            var alternative = candidate.alternative();
            var proof = candidate.state.session.verify(alternative);
            var properties = new TreeMap<>(metrics(candidate.source(), alternative));
            properties.put("verificationWork", Long.toString(proof.work()));
            properties.put("verification", proof.reason());
            if (!proof.accepted()) return Evaluation.inconclusive(proof.reason(), properties);
            if (alternative.admission() == Admission.OPEN) return Evaluation.inconclusive("OPEN_CALLER_OBLIGATIONS", properties);
            if (alternative.admission() == Admission.REFUTED) return Evaluation.refuted("VIOLATED_CALLER_OBLIGATIONS", properties);
            if (alternative.targetCost().score(candidate.source().weights()).compareTo(alternative.originalCost().score(candidate.source().weights())) >= 0)
                return Evaluation.unsupported("ORIGINAL_STRUCTURAL_COST_IS_NOT_WORSE", properties);
            var certificate = new Certificate(codec("program-source-json/v1", Function.identity()).contentHash(candidate.source()),
                alternative, alternative.admission(), "typed-model-only; no Java source authorization");
            return Evaluation.confirmed(certificate, alternative.admission() == Admission.MODEL_IDENTITY
                ? "EXACT_TYPED_MODEL_IDENTITY" : "CONDITIONAL_ON_EXPLICIT_CALLER_CONTRACT", properties);
        }
    }; }
    @Override public CanonicalCodec<Certificate> certificateCodec() { return codec("program-certificate-json/v1", Function.identity()); }
    @Override public CertificateRenderer<Certificate> certificateRenderer() { return new CertificateRenderer<>() {
        @Override public String id() { return "conditional-program-certificate-renderer/v1"; }
        @Override public CertificateRendering render(Certificate certificate) {
            return new CertificateRendering("conditional-program-identity", "json", ProgramPlanJson.canonical(certificate));
        }
    }; }
    @Override public EvidenceAdapter<State, Candidate, Certificate> evidenceAdapter() { return new EvidenceAdapter<>() {
        @Override public String id() { return "program-conditions-and-costs/v1"; }
        @Override public DomainPayload adapt(Optional<State> initial, Optional<Candidate> candidate, Optional<Certificate> certificate) {
            var properties = new TreeMap<String, String>();
            initial.ifPresent(state -> {
                properties.put("analysis", ProgramPlanJson.canonical(state.analysis));
                properties.put("original", ProgramPlanJson.encode(state.source()));
                properties.put("mathematicalWork", Long.toString(state.session.work.used()));
            });
            properties.put("costScope", "structural model; no measured speedup");
            properties.put("javaRewriteAuthorized", "false");
            properties.put("selectionAdmission", candidate.map(c -> c.alternative().admission().name()).orElse("NONE"));
            return new DomainPayload("program-plan-evidence/v1", properties);
        }
    }; }
    private static Map<String, String> metrics(ProgramPlan source, Alternative alternative) {
        return Map.of("originalCost", alternative.originalCost().score(source.weights()).toString(),
            "targetCost", alternative.targetCost().score(source.weights()).toString(),
            "admission", alternative.admission().name(), "requirements", ProgramPlanJson.canonical(alternative.requirements()),
            "costScope", "structural");
    }
    private static <T> CanonicalCodec<T> codec(String id, Function<T, ?> projection) { return new CanonicalCodec<>() {
        @Override public String id() { return id; }
        @Override public String canonicalForm(T value) { return ProgramPlanJson.canonical(projection.apply(value)); }
    }; }
}
