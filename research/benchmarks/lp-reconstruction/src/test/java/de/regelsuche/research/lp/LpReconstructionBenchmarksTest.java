package de.regelsuche.research.lp;

import static de.regelsuche.sdk.optimization.CancellationToken.NONE;

import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Certificate;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Optimal;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Problem;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.linalg.LinearProgramSdk;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.apache.commons.math3.optim.MaxIter;
import org.apache.commons.math3.optim.linear.LinearConstraint;
import org.apache.commons.math3.optim.linear.LinearConstraintSet;
import org.apache.commons.math3.optim.linear.LinearObjectiveFunction;
import org.apache.commons.math3.optim.linear.NonNegativeConstraint;
import org.apache.commons.math3.optim.linear.Relationship;
import org.apache.commons.math3.optim.linear.SimplexSolver;
import org.apache.commons.math3.optim.nonlinear.scalar.GoalType;
import org.junit.jupiter.api.Test;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.OptionsBuilder;

/** Measured inputs start with the same exact LP. Only the prepared arm excludes proposal cost. */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 5, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Fork(2)
public class LpReconstructionBenchmarksTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(20_000_000, 100_000, 32, 10_000);
    private static final int MAX_DENOMINATOR = 1024;

    @Param({"scipy-scaled", "transport"})
    public String family;
    private Problem problem;
    private Proposal prepared;

    @Setup
    public void setUp() {
        long expected;
        switch (family) {
            case "scipy-scaled" -> {
                // https://docs.scipy.org/doc/scipy/reference/generated/scipy.optimize.linprog.html#examples
                // Convert to maximization and scale the second and third inequalities by 3 and 7.
                problem = problem(new int[][]{{-3, 1}, {3, 6}, {0, -7}},
                    new int[]{6, 12, 21}, new int[]{1, -4});
                expected = 22;
            }
            case "transport" -> {
                // Supplies (4,6)/3, demands (2,3,5)/3. All routes are nonnegative.
                problem = problem(new int[][]{
                    {3,3,3,0,0,0}, {0,0,0,3,3,3},
                    {-3,0,0,-3,0,0}, {0,-3,0,0,-3,0}, {0,0,-3,0,0,-3},
                    {-1,0,0,0,0,0}, {0,-1,0,0,0,0}, {0,0,-1,0,0,0},
                    {0,0,0,-1,0,0}, {0,0,0,0,-1,0}, {0,0,0,0,0,-1}},
                    new int[]{4,6,-2,-3,-5,0,0,0,0,0,0}, new int[]{-1,-4,-6,-5,-2,-3});
                expected = -9;
            }
            default -> throw new IllegalArgumentException(family);
        }
        prepared = solveNumerically();
        checkObjective(exactSimplex(), expected);
        checkObjective(reconstruct(prepared), expected);
    }

    @Benchmark
    public Certificate exactSimplex() {
        return LinearProgramSdk.search(problem, BUDGET, NONE).certificate().orElseThrow();
    }

    @Benchmark
    public Certificate twoNumericalSolvesAndReconstruction() {
        return reconstruct(solveNumerically());
    }

    @Benchmark
    public Certificate reconstructionFromPreparedProposal() {
        return reconstruct(prepared);
    }

    private Certificate reconstruct(Proposal hints) {
        return LinearProgramSdk.reconstructOptimal(problem, hints.primal(), hints.dual(),
            MAX_DENOMINATOR, BUDGET, NONE).certificate().orElseThrow();
    }

    private Proposal solveNumerically() {
        var primal = new ArrayList<LinearConstraint>();
        var dual = new ArrayList<LinearConstraint>();
        var a = new double[problem.constraints()][];
        double[] b = doubles(problem.b());
        double[] c = doubles(problem.c());
        for (int i = 0; i < b.length; i++) {
            a[i] = doubles(problem.a().get(i));
            primal.add(new LinearConstraint(a[i], Relationship.LEQ, b[i]));
        }
        for (int j = 0; j < c.length; j++) {
            double[] column = new double[b.length];
            for (int i = 0; i < b.length; i++) column[i] = a[i][j];
            dual.add(new LinearConstraint(column, Relationship.EQ, c[j]));
        }
        return new Proposal(solve(c, primal, GoalType.MAXIMIZE, false), solve(b, dual, GoalType.MINIMIZE, true));
    }

    private static List<Double> solve(double[] objective, List<LinearConstraint> constraints,
            GoalType goal, boolean nonnegative) {
        double[] point = new SimplexSolver().optimize(new MaxIter(1_000), new LinearConstraintSet(constraints),
            new LinearObjectiveFunction(objective, 0), goal, new NonNegativeConstraint(nonnegative)).getPoint();
        return Arrays.stream(point).boxed().toList();
    }

    private record Proposal(List<Double> primal, List<Double> dual) {}

    private static Problem problem(int[][] rows, int[] bounds, int[] objective) {
        return new Problem(Arrays.stream(rows).map(LpReconstructionBenchmarksTest::exact).toList(),
            exact(bounds), exact(objective));
    }

    private static List<ExactRational> exact(int[] values) {
        return Arrays.stream(values).mapToObj(ExactRational::integer).toList();
    }

    private static double[] doubles(List<ExactRational> values) {
        return values.stream().mapToDouble(r -> r.numerator().doubleValue() / r.denominator().doubleValue()).toArray();
    }

    private void checkObjective(Certificate certificate, long expected) {
        if (!(certificate instanceof Optimal optimal)) throw new IllegalStateException("Expected an optimality certificate");
        var objective = ExactRational.ZERO;
        for (int j = 0; j < problem.variables(); j++) {
            objective = objective.add(problem.c().get(j).multiply(optimal.x().get(j)));
        }
        if (!objective.equals(ExactRational.integer(expected))) throw new IllegalStateException("Incorrect objective: " + objective);
    }

    @Test
    void measure() throws RunnerException {
        var options = new OptionsBuilder().include(Pattern.quote(getClass().getName()) + "\\.")
            .shouldFailOnError(true).jvmArgs("-Xms32m", "-Xmx96m", "-XX:+UseSerialGC", "-XX:ActiveProcessorCount=2")
            .resultFormat(ResultFormatType.JSON).result(Path.of("target", "lp-reconstruction-jmh.json").toString());
        new Runner(options.build()).run();
    }
}
