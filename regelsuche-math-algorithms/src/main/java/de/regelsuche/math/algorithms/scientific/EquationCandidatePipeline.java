package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Common fit-only boundary immediately upstream of the existing holdout validator. */
final class EquationCandidatePipeline {
    static final int MAX_PROVIDERS = 16;

    private EquationCandidatePipeline() {}

    record Result(List<EquationModel> models, EquationSearchDiagnostics.Termination termination) {
        Result { models = List.copyOf(models); }
    }

    private record Provider(String id, EquationCandidateProvider callback) {}
    private record Fitted(EquationModel model, double nmse, String procedure) {}
    private static final Comparator<Fitted> ORDER = Comparator
            .comparingDouble((Fitted fitted) -> Math.max(1e-24, fitted.nmse))
            .thenComparingInt(fitted -> fitted.model.complexity())
            .thenComparing(fitted -> fitted.model.expression());

    static Result fit(List<EquationModel> generationEvidence, double[][] fitX, double[] fitY,
                      Optional<EquationCandidateBudget> recursiveBudget, List<EquationCandidateProvider> callbacks,
                      EquationCandidateBudget providerBudget, SearchDiagnostics diagnostics) {
        return fitWithWork(generationEvidence, fitX, fitY, recursiveBudget, callbacks,
                providerBudget == null ? null : EquationCandidateWorkBudget.from(providerBudget), diagnostics);
    }

    static Result fitWithWork(List<EquationModel> generationEvidence, double[][] fitX, double[] fitY,
                      Optional<EquationCandidateBudget> recursiveBudget, List<EquationCandidateProvider> callbacks,
                      EquationCandidateWorkBudget providerBudget, SearchDiagnostics diagnostics) {
        return fitWithWork(generationEvidence, fitX, fitY, recursiveBudget, callbacks, providerBudget, diagnostics,
                EquationSearchDeadline.unlimited());
    }

    static Result fitWithWork(List<EquationModel> generationEvidence, double[][] fitX, double[] fitY,
                      Optional<EquationCandidateBudget> recursiveBudget, List<EquationCandidateProvider> callbacks,
                      EquationCandidateWorkBudget providerBudget, SearchDiagnostics diagnostics, EquationSearchDeadline deadline) {
        if (recursiveBudget.isEmpty() && callbacks.isEmpty()) {
            return new Result(List.of(), EquationSearchDiagnostics.Termination.COMPLETED);
        }
        var providers = providers(callbacks);
        var assignment = providerBudget == null ? EquationCandidateWorkBudget.from(recursiveBudget.orElseThrow()) : providerBudget;
        var budget = assignment.fitting();
        var work = new FormulaSearchWork(assignment, deadline);
        if (work.stopped()) {
            diagnostics.optionalWork(assignment, work);
            return new Result(List.of(), work.termination());
        }
        var result = new Run(fitX, fitY, budget, work, diagnostics, seeds(generationEvidence, fitX[0].length, budget))
                .fit(providers, recursiveBudget.isPresent());
        diagnostics.optionalWork(assignment, work);
        return result;
    }

    private static List<ScientificFormula> seeds(List<EquationModel> evidence, int columns, EquationCandidateBudget budget) {
        var seen = new HashSet<Expr>();
        return evidence.stream().flatMap(model -> model.archiveFormula().stream())
                .filter(formula -> FormulaTreeOps.withinBounds(formula, columns, budget))
                .sorted(Comparator.comparingInt(ScientificFormula::operationCount))
                .filter(formula -> seen.add(formula.tree()))
                .limit(Math.min(256, 2L * budget.maxPopulation())).toList();
    }

    enum Admission { INVALID, DUPLICATE, ACCEPTED }

    /** One admission boundary shared by provider proposals and recursive mutations. */
    static Admission admit(String source, ScientificFormula f, int columns, EquationCandidateBudget budget,
                         Set<Expr> seen, SearchDiagnostics.Recorder stage) {
        stage.proposed();
        if (!FormulaTreeOps.withinBounds(f, columns, budget)) {
            stage.invalidFormula();
            // Never hash an unbounded rejected tree in the debugger.
            SearchTrace.record(source, "INVALID_TREE", f != null && f.depth() <= 128 && f.operationCount() <= 8192
                    ? f : null, Double.NaN);
        } else if (!SearchGrammar.current().allows(f)) {
            stage.invalidFormula();
            SearchTrace.record(source, "GRAMMAR", f, Double.NaN);
        } else if (!seen.add(f.tree())) {
            stage.duplicate();
            SearchTrace.record(source, "DUPLICATE", f, Double.NaN);
            return Admission.DUPLICATE;
        } else {
            stage.refit();
            return Admission.ACCEPTED;
        }
        return Admission.INVALID;
    }

    /** Preserve failed fit results for callback feedback while recording the actual disposition. */
    static boolean accepted(String source, ScientificFormula proposal, ScientificFormulaFit.Result result,
                            SearchDiagnostics.Recorder stage) {
        stage.evaluations(result.evaluations());
        var model = result.model().filter(SearchGrammar::accepts);
        if (model.isPresent() && Double.isFinite(result.fittingNmse())) {
            stage.accepted();
            SearchTrace.record(source, "FITTED_NMSE", model.get().formula().orElseThrow(), result.fittingNmse(), proposal);
            FormulaHistory.fitted(source, model.get());
            return true;
        }
        if (result.status() == ScientificFormulaFit.Status.NONFINITE_DOMAIN) stage.nonfiniteRejected();
        else stage.fitFailed();
        String reason = result.model().isEmpty() ? result.status().name()
                : model.isEmpty() ? "FITTED_GRAMMAR" : "NONFINITE_SCORE";
        SearchTrace.record(source, reason, proposal, result.fittingNmse());
        return false;
    }

    private static final class Run {
        private final double[][] x;
        private final double[] y;
        private final EquationCandidateBudget budget;
        private final FormulaSearchWork work;
        private final SearchDiagnostics diagnostics;
        private final List<ScientificFormula> seeds;
        private final List<ScientificFormula> initialSeeds;
        private final List<Fitted> fitted = new ArrayList<>();
        private final List<EquationModel> direct = new ArrayList<>();
        private EquationSearchDiagnostics.Termination termination = EquationSearchDiagnostics.Termination.COMPLETED;

        private Run(double[][] x, double[] y, EquationCandidateBudget budget, FormulaSearchWork work,
                SearchDiagnostics diagnostics, List<ScientificFormula> seeds) {
            this.x = x;
            this.y = y;
            this.budget = budget;
            this.work = work;
            this.diagnostics = diagnostics;
            this.seeds = new ArrayList<>(seeds);
            this.initialSeeds = List.copyOf(seeds);
        }

        private boolean validateAll;

        private Result fit(List<Provider> providers, boolean recursive) {
            validateAll = providers.size() == 1 && providers.getFirst().callback instanceof AdaptivePortfolio
                    && budget.maxCandidates() <= 768;
            if (budget.allocation() == EquationCandidateBudget.Allocation.FAIR) return fitFair(providers, recursive);
            if (budget.allocation() == EquationCandidateBudget.Allocation.INTERACTIVE) return fitInteractive(providers, recursive);
            for (var provider : providers) {
                if (work.stopped()) break;
                if (provider.callback instanceof RecursiveFormulaSearch) evolve(work);
                else fitProvider(provider, work);
            }
            appendFits();
            if (recursive && !work.stopped()) evolve(work);
            if (work.termination() != EquationSearchDiagnostics.Termination.COMPLETED) termination = work.termination();
            return new Result(direct, termination);
        }

        private Result fitInteractive(List<Provider> providers, boolean recursive) {
            int remainingStages = providers.size() + (recursive ? 1 : 0);
            for (var provider : providers) {
                if (work.stopped()) break;
                var share = work.interactiveShare(remainingStages--);
                if (!share.stopped()) {
                    if (provider.callback instanceof RecursiveFormulaSearch) evolve(share);
                    else fitProvider(provider, share);
                }
                refreshInteractiveSeeds();
            }
            appendFits();
            if (recursive && !work.stopped()) evolve(work.interactiveShare(1));
            return new Result(direct, work.termination());
        }

        private void refreshInteractiveSeeds() {
            var available = new ArrayList<>(initialSeeds);
            direct.stream().flatMap(model -> model.archiveFormula().stream())
                    .filter(formula -> FormulaTreeOps.withinBounds(formula, x[0].length, budget))
                    .forEach(available::add);
            var retained = FittingFormulaArchive.seeds(archiveEntries(), available,
                    Math.min(256, 2 * budget.maxPopulation()));
            seeds.clear();
            seeds.addAll(retained);
        }

        private List<FittingFormulaArchive.Entry> archiveEntries() {
            return fitted.stream().map(entry -> new FittingFormulaArchive.Entry(
                    entry.model.formula().orElseThrow(), entry.nmse)).toList();
        }

        private void trimFits() {
            if (validateAll) {
                fitted.sort(ORDER);
                return;
            }
            if (budget.allocation() != EquationCandidateBudget.Allocation.INTERACTIVE) {
                trim(fitted, budget.maxPopulation());
                return;
            }
            var keep = new HashSet<Expr>();
            FittingFormulaArchive.select(archiveEntries(), budget.maxPopulation())
                    .forEach(entry -> keep.add(entry.formula().tree()));
            var seen = new HashSet<Expr>();
            fitted.removeIf(entry -> {
                var formula = entry.model.formula().orElseThrow();
                boolean kept = keep.contains(formula.tree());
                if (kept && seen.add(formula.tree())) return false;
                SearchTrace.record(entry.procedure, kept ? "DUPLICATE" : "POPULATION_LIMIT", formula, entry.nmse);
                return true;
            });
            fitted.sort(ORDER);
        }

        private Result fitFair(List<Provider> providers, boolean recursive) {
            var reservations = reservations(providers, recursive);
            for (var provider : providers) {
                var share = reservations.get("provider:" + provider.id);
                if (share.stopped()) continue;
                if (provider.callback instanceof RecursiveFormulaSearch) evolve(share);
                else fitProvider(provider, share);
            }
            appendFits();
            var recursiveShare = reservations.get("option:recursive_formula");
            if (recursiveShare != null && !recursiveShare.stopped()) evolve(recursiveShare);
            // A locally exhausted reservation does not exhaust another stage's allowance.
            // In fair mode global termination reports only the shared invocation ledger.
            return new Result(direct, work.termination());
        }

        private Map<String, FormulaSearchWork> reservations(List<Provider> providers, boolean recursive) {
            var ids = new ArrayList<String>();
            for (var provider : providers) ids.add("provider:" + provider.id);
            if (recursive) ids.add("option:recursive_formula");
            ids.sort(String::compareTo);
            var reservations = new LinkedHashMap<String, FormulaSearchWork>();
            for (int i = 0; i < ids.size(); i++) {
                int candidates = budget.maxCandidates() / ids.size() + (i < budget.maxCandidates() % ids.size() ? 1 : 0);
                long evaluations = budget.maxEvaluations() / ids.size() + (i < budget.maxEvaluations() % ids.size() ? 1 : 0);
                long generation = work.generationLimit() / ids.size()
                        + (i < work.generationLimit() % ids.size() ? 1 : 0);
                reservations.put(ids.get(i), work.reserve(candidates, evaluations, generation));
            }
            return reservations;
        }

        private EquationCandidateContext context(FormulaSearchWork share) {
            return new EquationCandidateContext(x, y, seeds, share.remaining());
        }

        private void evolve(FormulaSearchWork share) {
            var result = SearchCosts.measure(SearchCapability.RECURSIVE_SEARCH, () ->
                    RecursiveFormulaSearch.search(context(share), share, diagnostics));
            SearchCosts.emitted(SearchCapability.RECURSIVE_SEARCH.name(), result.models());
            direct.addAll(result.models());
            termination = result.termination();
        }

        private void fitProvider(Provider provider, FormulaSearchWork share) {
            var procedure = SearchCosts.provider(provider.callback, provider.id);
            SearchCosts.measure(procedure, () -> {
                fitProvider(provider, share, procedure);
                return null;
            });
        }

        private void fitProvider(Provider provider, FormulaSearchWork share, String procedure) {
            var stage = diagnostics.stage("provider_" + provider.id, 0);
            List<ScientificFormula> proposals;
            try {
                var generation = Objects.requireNonNull(provider.callback.generate(context(share),
                        share.generationRemaining(), share.deadline()), "provider generation");
                generation.evidence().ifPresent(evidence -> {
                    if (!provider.id.equals(evidence.provider())
                            || !EquationCandidateWorkBudget.GENERATION_UNIT.equals(evidence.unit())
                            || evidence.assignedUnits() > share.generationRemaining()) {
                        throw new IllegalArgumentException("provider generation identity or assignment differs");
                    }
                    share.generated(evidence.consumedUnits());
                    diagnostics.generation(evidence);
                });
                proposals = generation.proposals();
                SearchCosts.generated(procedure, proposals.size());
            } catch (RuntimeException ex) {
                // Caller-owned messages may contain secrets. Only retain a diagnostic category.
                stage.providerFailed();
                SearchTrace.record(procedure, "PROVIDER_FAILURE", null, Double.NaN);
                stage.finish();
                return;
            }
            var seen = new HashSet<Expr>();
            String source = "provider/" + provider.id;
            int i = 0;
            for (; i < proposals.size() && !share.stopped(); i++) {
                if (!share.candidate()) break;
                var proposal = proposals.get(i);
                var decision = admit(source, proposal, x[0].length, budget, seen, stage);
                if (decision == Admission.ACCEPTED) {
                    fitProposal(provider, proposal, share, stage, procedure);
                } else if (provider.callback instanceof AdaptivePortfolio portfolio
                        && decision == Admission.INVALID) {
                    portfolio.skipped(i, "INVALID_TREE");
                }
            }
            if (i < proposals.size() && SearchTrace.active())
                SearchTrace.record(source, share.termination().name(), null, Double.NaN);
            stage.finish();
        }

        private void fitProposal(Provider provider, ScientificFormula proposal, FormulaSearchWork share,
                                 SearchDiagnostics.Recorder stage, String procedure) {
            var result = ScientificFormulaFit.fit("provider_" + provider.id, proposal, x, y, budget, share);
            if (accepted("provider/" + provider.id, proposal, result, stage)) {
                fitted.add(new Fitted(result.model().orElseThrow(), result.fittingNmse(), procedure));
                if (!validateAll && fitted.size() > 2 * budget.maxPopulation()) trimFits();
            }
            if (provider.callback instanceof AdaptivePortfolio portfolio) {
                portfolio.observe(new EquationCandidateFeedback(proposal,result));
                long prior=share.evaluations();
                portfolio.original(proposal,x,y,budget,share).filter(SearchGrammar::accepts).ifPresent(model -> {
                    SearchCosts.emitted(procedure, List.of(model));
                    direct.add(model);
                });
                stage.evaluations(share.evaluations()-prior);
            } else if (!share.deadline().stopRequested()) observe(provider, proposal, result, stage, share.deadline());
        }

        private static void observe(Provider provider, ScientificFormula proposal, ScientificFormulaFit.Result result,
                SearchDiagnostics.Recorder stage, EquationSearchDeadline deadline) {
            try {
                provider.callback.observe(new EquationCandidateFeedback(proposal, result), deadline);
            } catch (RuntimeException ex) {
                stage.providerFailed();
            }
        }

        private void appendFits() {
            trimFits();
            var known = new HashSet<Expr>();
            seeds.forEach(formula -> known.add(formula.tree()));
            for (var entry : fitted) {
                SearchCosts.associate(entry.procedure, entry.model);
                direct.add(entry.model);
                var formula = entry.model.formula().orElseThrow();
                if (seeds.size() < 256 && known.add(formula.tree())) seeds.add(formula);
            }
        }
    }

    static void validateProviders(List<EquationCandidateProvider> callbacks) { providers(callbacks); }

    private static List<Provider> providers(List<EquationCandidateProvider> callbacks) {
        Objects.requireNonNull(callbacks, "providers");
        if (callbacks.size() > MAX_PROVIDERS) throw new IllegalArgumentException("at most sixteen candidate providers");
        var result = new ArrayList<Provider>();
        var names = new HashSet<String>();
        for (var callback : callbacks) {
            Objects.requireNonNull(callback, "provider");
            String id = Objects.requireNonNull(callback.id(), "provider id");
            if (!id.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,63}") || !names.add(id)) {
                throw new IllegalArgumentException("provider IDs must be unique short identifiers");
            }
            result.add(new Provider(id, callback));
        }
        return result;
    }

    private static void trim(List<Fitted> fitted, int keep) {
        fitted.sort(ORDER);
        if (fitted.size() <= keep) return;
        var discarded = fitted.subList(keep, fitted.size());
        if (SearchTrace.active()) discarded.forEach(e -> SearchTrace.record(e.procedure, "POPULATION_LIMIT",
                e.model.formula().orElseThrow(), e.nmse));
        discarded.clear();
    }
}
