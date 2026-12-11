package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;

/** Review reproductions only; never supplied to production discovery. */
public final class ReviewFixProbe {
    private ReviewFixProbe() {}

    public static void main(String[] args) {
        System.out.println("case\tscale\toffset\tparameter_limit\tproposals\tpreprocessing_work\tqr_fits"
                + "\ttermination\tproposal_index\tstructural_status\tparameters\tdirect_max_error"
                + "\troundtrip_equal\tfit_status\tfitting_nmse\trefit_max_error\tnonfinite\texpression");
        run("normal", 1, 0, 12);
        run("two_parameter_budget", 1, 0, 2);
        run("four_parameter_budget", 1, 0, 4);
        run("six_parameter_budget", 1, 0, 6);
        run("small_axis", 1e-310, 0, 12);
        run("small_axis_six_parameters", 1e-310, 0, 6);
        run("large_offset", 1, 1e14, 12);
        run("huge_axis", 1e308, 0, 12);
        run("wide_finite_axis", 1.6e308, 0, 12);
    }

    private static void run(String name, double scale, double offset, int parameters) {
        var random = new SplittableRandom(411);
        var x = new double[128][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = offset + scale * random.nextDouble(-1, 1);
            double t = (x[i][0] - offset) / scale;
            y[i] = 1.3 + .2 * t + 1.8 * Math.abs(t - .37);
        }
        var budget = new EquationCandidateBudget(768, 127, 24, parameters, 30, 20_000_000, 32, 6, 4721);
        var result = new AdditiveKnotCandidates().analyze(new EquationCandidateContext(x, y, List.of(), budget));
        String prefix = String.format(Locale.ROOT, "%s\t%.17g\t%.17g\t%d\t%d\t%d\t%d\t%s", name, scale,
                offset, parameters, result.proposals().size(), result.preprocessingWork(), result.qrFits(),
                result.termination());
        if (result.proposals().isEmpty()) {
            System.out.println(prefix + "\t-1\tNOT_RUN\t0\tNaN\ttrue\tNOT_RUN\tNaN\tNaN\t0\tEMPTY");
        }
        for (int index = 0; index < result.proposals().size(); index++) {
            var proposal = result.proposals().get(index);
            var assessment = ScientificFormulaFit.assessStructure(proposal, 1, x.length, budget);
            var restored = ScientificFormula.fromPortableTree(proposal.portableTree().orElseThrow(), 1);
            var fit = ScientificFormulaFit.fit(proposal, x, y, budget);
            double directError = 0;
            double refitError = fit.model().isPresent() ? 0 : Double.POSITIVE_INFINITY;
            int nonfinite = 0;
            boolean roundtrip = true;
            for (int i = 0; i < x.length; i++) {
                double direct = proposal.applyAsDouble(x[i]);
                double portable = restored.applyAsDouble(x[i]);
                if (!Double.isFinite(direct)) nonfinite++;
                if (!Double.isFinite(portable)) nonfinite++;
                roundtrip &= Double.doubleToLongBits(direct) == Double.doubleToLongBits(portable);
                directError = Math.max(directError, Math.abs(direct - y[i]));
                if (fit.model().isPresent()) {
                    double refitted = fit.model().orElseThrow().predict(x[i]);
                    if (!Double.isFinite(refitted)) nonfinite++;
                    refitError = Math.max(refitError, Math.abs(refitted - y[i]));
                }
            }
            System.out.printf(Locale.ROOT, "%s\t%d\t%s\t%d\t%.17g\t%s\t%s\t%.17g\t%.17g\t%d\t%s%n",
                    prefix, index, assessment.status(), assessment.parameterCount(), directError, roundtrip,
                    fit.status(), fit.fittingNmse(), refitError, nonfinite, proposal.expression());
        }
    }
}
