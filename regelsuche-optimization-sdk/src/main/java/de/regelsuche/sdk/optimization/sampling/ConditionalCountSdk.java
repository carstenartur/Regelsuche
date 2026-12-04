package de.regelsuche.sdk.optimization.sampling;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler;
import de.regelsuche.math.algorithms.sampling.ConditionalCountVerifier;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapterVerifier;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.math.BigInteger;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Typed finite-law rank, sample, and checked adapter entry points. Candidate budget counts conditional-counter invocations. */
public final class ConditionalCountSdk {
    private ConditionalCountSdk() {}

    public static ConditionalCountSampler.Result sample(ConditionalCountSampler.Law law, BooleanSupplier randomBit,
            OptimizationBudget budget, CancellationToken cancellation) {
        return ConditionalCountSampler.sample(law, randomBit, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static ConditionalCountSampler.Result unrank(ConditionalCountSampler.Law law, BigInteger rank,
            OptimizationBudget budget, CancellationToken cancellation) {
        return ConditionalCountSampler.unrank(law, rank, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static ConditionalCountSampler.Result rank(ConditionalCountSampler.Law law, List<Boolean> assignment,
            OptimizationBudget budget, CancellationToken cancellation) {
        return ConditionalCountSampler.rank(law, assignment, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static ConditionalCountVerifier.Verification verify(ConditionalCountSampler.Law law,
            ConditionalCountSampler.Certificate certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return ConditionalCountVerifier.verify(law, certificate, limits(budget), cancellation::isCancelled);
    }

    public static ConstraintAdapters.Result<ConstraintAdapters.DegreeEncoding> degrees(ConstraintAdapters.DegreeSource source,
            OptimizationBudget budget, CancellationToken cancellation) {
        return ConstraintAdapters.degrees(source, limits(budget), cancellation::isCancelled);
    }

    public static ConstraintAdapters.Result<ConstraintAdapters.TableEncoding> fixedMargins(ConstraintAdapters.TableSource source,
            OptimizationBudget budget, CancellationToken cancellation) {
        return ConstraintAdapters.fixedMargins(source, limits(budget), cancellation::isCancelled);
    }

    public static ConstraintAdapterVerifier.Verification verifyDegrees(ConstraintAdapters.DegreeSource source,
            ConstraintAdapters.DegreeEncoding encoding, OptimizationBudget budget, CancellationToken cancellation) {
        return ConstraintAdapterVerifier.verifyDegrees(source, encoding, limits(budget), cancellation::isCancelled);
    }

    public static ConstraintAdapterVerifier.Verification verifyTable(ConstraintAdapters.TableSource source,
            ConstraintAdapters.TableEncoding encoding, OptimizationBudget budget, CancellationToken cancellation) {
        return ConstraintAdapterVerifier.verifyTable(source, encoding, limits(budget), cancellation::isCancelled);
    }

    public static ConstraintAdapters.Result<List<List<Integer>>> decodeTable(ConstraintAdapters.TableEncoding encoding,
            ConditionalCountSampler.Certificate sample, OptimizationBudget budget, CancellationToken cancellation) {
        return ConstraintAdapters.decodeTable(encoding, sample, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
