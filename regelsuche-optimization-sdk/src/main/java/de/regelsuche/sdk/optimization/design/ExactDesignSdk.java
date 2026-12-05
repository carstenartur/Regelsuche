package de.regelsuche.sdk.optimization.design;

import de.regelsuche.math.algorithms.deletion.CoupledMarkerDesign;
import de.regelsuche.math.algorithms.deletion.DeletionChannelDesign;
import de.regelsuche.math.algorithms.deletion.DeletionChannelReplay;
import de.regelsuche.math.algorithms.deletion.SynchronizationMarkerSearch;
import de.regelsuche.math.algorithms.design.BalancedPairMasks;
import de.regelsuche.math.algorithms.design.MeasurementDesign;
import de.regelsuche.math.algorithms.design.MeasurementDesignVerifier;
import de.regelsuche.math.algorithms.design.MeasurementGreedyBaseline;
import de.regelsuche.math.algorithms.design.PhotometricDesign;
import de.regelsuche.math.algorithms.editmetric.EditMetricEmbedding;
import de.regelsuche.math.algorithms.editmetric.EditMetricIndex;
import de.regelsuche.math.algorithms.editmetric.EditMetricVerifier;
import de.regelsuche.math.algorithms.editmetric.EditObstructionSearch;
import de.regelsuche.math.algorithms.editmetric.EditObstructionVerifier;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign;
import de.regelsuche.math.algorithms.sensors.SensorCheckVerifier;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;

/** Typed access to exact finite design and replay under SDK work, storage and time limits. */
public final class ExactDesignSdk {
    private ExactDesignSdk() {}

    /** Optimal pair-flip-only plan for even-length balanced words on labeled positions. */
    public static BalancedPairMasks.Result<BalancedPairMasks.Plan> balancedPairPlan(int length,
            OptimizationBudget budget, CancellationToken cancellation) {
        return BalancedPairMasks.optimalStar(length, limits(budget), cancellation::isCancelled);
    }

    public static BalancedPairMasks.Result<BalancedPairMasks.Classification> classifyPairPlan(BalancedPairMasks.Plan plan,
            OptimizationBudget budget, CancellationToken cancellation) {
        return BalancedPairMasks.classify(plan, limits(budget), cancellation::isCancelled);
    }

    public static BalancedPairMasks.Result<BalancedPairMasks.Decoding> decodePairPlan(BalancedPairMasks.Plan plan,
            List<Integer> powers, OptimizationBudget budget, CancellationToken cancellation) {
        return BalancedPairMasks.decode(plan, powers, limits(budget), cancellation::isCancelled);
    }

    /** Accepts optical masks, resistor networks or another finite measurement source. */
    public static MeasurementDesign.Report measurements(MeasurementDesign.Source source, MeasurementDesign.Request goal,
            OptimizationBudget budget, CancellationToken cancellation) {
        return MeasurementDesign.search(source, goal, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    /** Greedy coverage per cost on the same physical pairs and closed error intervals. */
    public static MeasurementGreedyBaseline.Result greedyMeasurements(MeasurementDesign.Source source,
            int maximumCost, ExactRational error, OptimizationBudget budget, CancellationToken cancellation) {
        return MeasurementGreedyBaseline.search(source, maximumCost, error, limits(budget), cancellation::isCancelled);
    }

    public static MeasurementDesignVerifier.Verification verifyMeasurements(MeasurementDesign.Source source,
            MeasurementDesign.Request goal, MeasurementDesign.Report report,
            OptimizationBudget budget, CancellationToken cancellation) {
        return MeasurementDesignVerifier.verify(source, goal, report, budget.maximumCandidates(),
            limits(budget), cancellation::isCancelled);
    }

    /** Counts one candidate per codebook. Distance ties use the strongest MAP success. */
    public static DeletionChannelDesign.Result<DeletionChannelDesign.Comparison> codebooks(List<String> words,
            int size, ExactRational deletion, OptimizationBudget budget, CancellationToken cancellation) {
        return DeletionChannelDesign.searchCodebooks(words, size, deletion, budget.maximumCandidates(),
            limits(budget), cancellation::isCancelled);
    }

    /** Counts one candidate per marker position, in addition to the unmarked control. */
    public static DeletionChannelDesign.Result<SynchronizationMarkerSearch.Plan> marker(List<String> words,
            char symbol, ExactRational deletion, OptimizationBudget budget, CancellationToken cancellation) {
        return SynchronizationMarkerSearch.search(words, symbol, deletion, budget.maximumCandidates(),
            limits(budget), cancellation::isCancelled);
    }

    /** Independently recomputes both MAP success and worst-pair total variation of the supplied codebook. */
    public static DeletionChannelDesign.Result<DeletionChannelReplay.Scores> replay(List<String> words,
            ExactRational deletion, OptimizationBudget budget, CancellationToken cancellation) {
        return DeletionChannelReplay.evaluate(words, deletion, limits(budget), cancellation::isCancelled);
    }

    public static EditMetricEmbedding.Result embedding(List<String> words, OptimizationBudget budget,
            CancellationToken cancellation) {
        return EditMetricEmbedding.search(words, limits(budget), cancellation::isCancelled);
    }

    /** Returns a queryable index only after checking both primal and dual metric certificates. */
    public static EditMetricVerifier.Verification verifyEmbedding(List<String> words, EditMetricEmbedding.Certificate proof,
            OptimizationBudget budget, CancellationToken cancellation) {
        return EditMetricVerifier.verify(words, proof, limits(budget), cancellation::isCancelled);
    }

    /** Counts one candidate per exact subcatalog LP solved in the search for a smallest obstruction. */
    public static EditObstructionSearch.Result smallestObstruction(List<String> words, ExactRational maximumDistortion,
            OptimizationBudget budget, CancellationToken cancellation) {
        return EditObstructionSearch.smallest(words, maximumDistortion, budget.maximumCandidates(),
            limits(budget), cancellation::isCancelled);
    }

    public static EditObstructionVerifier.Verification verifyObstruction(List<String> words, ExactRational maximumDistortion,
            EditObstructionSearch.Evidence proof, OptimizationBudget budget, CancellationToken cancellation) {
        return EditObstructionVerifier.verify(words, maximumDistortion, proof, limits(budget), cancellation::isCancelled);
    }

    public static EditMetricIndex.Query within(EditMetricIndex index, String query, int radius,
            OptimizationBudget budget, CancellationToken cancellation) {
        return index.within(query, radius, limits(budget), cancellation::isCancelled);
    }

    public static SensorCheckDesign.Result sensorChecks(SensorCheckDesign.Problem source,
            OptimizationBudget budget, CancellationToken cancellation) {
        return SensorCheckDesign.search(source, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static SensorCheckVerifier.Verification verifySensorChecks(SensorCheckDesign.Problem source,
            SensorCheckDesign.Certificate proof, OptimizationBudget budget, CancellationToken cancellation) {
        return SensorCheckVerifier.verify(source, proof, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static DeletionChannelDesign.Result<CoupledMarkerDesign.Comparison> pairedMarkers(List<String> words,
            int size, ExactRational audioLoss, ExactRational lightLoss, OptimizationBudget budget, CancellationToken cancel) {
        return CoupledMarkerDesign.search(words, size, audioLoss, lightLoss, budget.maximumCandidates(), limits(budget), cancel::isCancelled);
    }

    public static DeletionChannelDesign.Result<CoupledMarkerDesign.Decoding> decodeMarkers(List<CoupledMarkerDesign.Assignment> events,
            String audio, String light, ExactRational audioLoss, ExactRational lightLoss, OptimizationBudget budget, CancellationToken cancel) {
        return CoupledMarkerDesign.decode(events, audio, light, audioLoss, lightLoss, limits(budget), cancel::isCancelled);
    }

    public static PhotometricDesign.Result<PhotometricDesign.Search> lightPlans(List<PhotometricDesign.Light> lights,
            OptimizationBudget budget, CancellationToken cancel) {
        return PhotometricDesign.search(lights, budget.maximumCandidates(), limits(budget), cancel::isCancelled);
    }

    public static PhotometricDesign.Result<java.util.Optional<PhotometricDesign.Bounds>> reconstructPhotometry(
            List<PhotometricDesign.Light> selected, List<ExactRational> observed, ExactRational error,
            OptimizationBudget budget, CancellationToken cancel) {
        return PhotometricDesign.reconstruct(selected, observed, error, limits(budget), cancel::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
