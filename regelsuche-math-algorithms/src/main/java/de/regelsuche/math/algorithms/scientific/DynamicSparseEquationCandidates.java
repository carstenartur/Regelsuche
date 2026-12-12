package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Objects;

/**
 * Optional fitting-only sparse sums and log-space products over a growing portable dictionary.
 * Inspired by HybridSR, Voigt et al., arXiv:2612.12051v1, section 3.1. This bounded
 * implementation uses the existing QR and ordinary common fitter; it is not the complete
 * HybridSR portfolio. The downstream validation boundary and default profiles are unchanged.
 */
public final class DynamicSparseEquationCandidates implements EquationCandidateProvider {
    /** Zero growth rounds supplies the fixed-dictionary ablation with identical other ceilings. */
    public record Limits(int maxRows, int maxColumns, int maxTerms, int maxRounds, int maxProposals,
                         long maxNodeEvaluations, long maxLinearWork, int beamWidth, int maxShortlist) {
        /** Preserves the original single greedy path and its canonical configuration. */
        public Limits(int maxRows, int maxColumns, int maxTerms, int maxRounds, int maxProposals,
                      long maxNodeEvaluations, long maxLinearWork) {
            this(maxRows, maxColumns, maxTerms, maxRounds, maxProposals, maxNodeEvaluations, maxLinearWork, 1, 1);
        }
        public Limits {
            if (maxRows < 8 || maxRows > 256 || maxColumns < 16 || maxColumns > 512
                    || maxTerms < 1 || maxTerms > 8 || maxRounds < 0 || maxRounds > 8
                    || maxProposals < 0 || maxProposals > 128
                    || maxNodeEvaluations < 0 || maxNodeEvaluations > 100_000_000L
                    || maxLinearWork < 0 || maxLinearWork > 1_000_000_000L
                    || beamWidth < 1 || beamWidth > 16 || maxShortlist < 1 || maxShortlist > 32) {
                throw new IllegalArgumentException("invalid dynamic sparse limits");
            }
        }
        public static Limits standard() { return new Limits(96, 256, 4, 2, 24, 5_000_000, 20_000_000); }
        /** Explicit bounded support search; every trial QR shares the same local algebra allowance. */
        public Limits withBeam(int width, int shortlist) {
            return new Limits(maxRows, maxColumns, maxTerms, maxRounds, maxProposals,
                    maxNodeEvaluations, maxLinearWork, width, shortlist);
        }
        boolean greedy() { return beamWidth == 1 && maxShortlist == 1; }
    }

    private final Limits limits;

    public DynamicSparseEquationCandidates() { this(Limits.standard()); }
    public DynamicSparseEquationCandidates(Limits limits) { this.limits = Objects.requireNonNull(limits, "limits"); }
    @Override public String id() { return "dynamic_sparse"; }
    public Limits limits() { return limits; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return generate(context).proposals(); }
    @Override public Generation generate(EquationCandidateContext context) {
        return generate(context, Objects.requireNonNull(context, "context").budget().maxEvaluations());
    }
    @Override public Generation generate(EquationCandidateContext context, long assignedGeneration) {
        new EquationCandidateWorkBudget(Objects.requireNonNull(context, "context").budget(), assignedGeneration);
        return new DynamicSparseEquationRun(context, limits, assignedGeneration).generate();
    }
}
