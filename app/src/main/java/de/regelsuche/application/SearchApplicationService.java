package de.regelsuche.application;

import de.regelsuche.app.transform.SymPyTransformationEngine;
import de.regelsuche.equivalence.SymPyEquivalenceService;
import de.regelsuche.example.AlgebraicExampleGenerator;
import de.regelsuche.graph.ExpressionGraphStore;
import de.regelsuche.input.InputRequest;
import de.regelsuche.mining.DiscoverySettings;
import de.regelsuche.mining.KnownRuleRepository;
import de.regelsuche.mining.RuleCandidateListener;
import de.regelsuche.mining.RuleCandidateMiner;
import de.regelsuche.mining.RuleDiscoveryService;
import de.regelsuche.notify.NoOpNotifier;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.scoring.cost.TransformationGoal;
import de.regelsuche.search.SearchProfile;
import de.regelsuche.search.SimplificationSuccess;
import de.regelsuche.search.TransformationSearchService;
import de.regelsuche.search.strategy.BestFirstSearchStrategy;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import java.util.Optional;

/** Owns per-request search/discovery execution and releases its workers before returning. */
public final class SearchApplicationService {
    private final ExpressionGraphStore graphStore;

    public SearchApplicationService(ExpressionGraphStore graphStore) {
        this.graphStore = graphStore;
    }

    public SearchResult search(InputRequest input, SearchProfile profile, TransformationGoal goal) {
        var search = new TransformationSearchService(new SymPyTransformationEngine(), graphStore,
            profile.heuristic(), new NoOpNotifier(), profile.newStrategy());
        try {
            search.submit(input, goal).join();
            return new SearchResult(search.getSuccesses().size(), search.getBestSolution());
        } finally {
            search.shutdown();
        }
    }

    public DiscoveryResult discover(int min, int max) {
        var discovery = new RuleDiscoveryService(new AlgebraicExampleGenerator(),
            new AstRewriteTransformationEngine(), new SymPyEquivalenceService(), new ExpressionScorer(),
            graphStore, new RuleCandidateMiner(new KnownRuleRepository()), RuleCandidateListener.NOOP,
            new BestFirstSearchStrategy(), DiscoverySettings.collectingEquivalentPaths());
        try {
            int candidates = discovery.discover(min, max).size();
            return new DiscoveryResult(candidates, graphStore.discoveredTransformations().size());
        } finally {
            discovery.shutdown();
        }
    }

    public record SearchResult(int successes, Optional<SimplificationSuccess> bestSolution) {}
    public record DiscoveryResult(int ruleCandidates, int transformations) {}
}
