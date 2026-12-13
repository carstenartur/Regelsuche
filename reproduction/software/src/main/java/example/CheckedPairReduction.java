package example;

import de.regelsuche.ast.iteration.PairReduction;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.iteration.PairReductionSdk;
import de.regelsuche.symbol.SymbolScope;
import de.regelsuche.symbol.SymbolicExpression;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Check a synthesized exact-integer plan and compare it with a direct pair loop. */
public final class CheckedPairReduction {
    private CheckedPairReduction() {}

    public static void main(String[] args) {
        var scope = new SymbolScope();
        var columns = List.of(new PairReduction.Column(scope.declare("left"), scope.declare("right")));
        var source = new PairReduction(columns,
                SymbolicExpression.parse("(left-right)^2", scope).expression());
        var budget = OptimizationBudget.DEFAULT;
        var token = CancellationToken.NONE;
        var search = PairReductionSdk.search(source, budget, token);
        var checked = search.verified().orElseThrow(() -> new AssertionError(search.reason()));
        if (search.witness().isEmpty()) throw new AssertionError("missing search witness");
        if (PairReductionSdk.verify(source, checked.plan(), budget, token).verified().isEmpty())
            throw new AssertionError("independent checker rejected the returned plan");
        var wrongSource = new PairReduction(columns,
                SymbolicExpression.parse("(left-right)^2+1", scope).expression());
        if (PairReductionSdk.verify(wrongSource, checked.plan(), budget, token).verified().isPresent())
            throw new AssertionError("a plan for a different source was accepted");

        var example = List.of(List.of(BigInteger.TWO), List.of(BigInteger.ONE.negate()),
                List.of(BigInteger.valueOf(5)));
        var value = PairReductionSdk.evaluate(checked, example, budget, token).value();
        if (!value.equals(BigInteger.valueOf(54))) throw new AssertionError("expected 54");

        // All 364 sequences of length 0..5 over {-2,0,3}, including duplicates.
        var alphabet = List.of(BigInteger.valueOf(-2), BigInteger.ZERO, BigInteger.valueOf(3));
        int cases = 0;
        int combinations = 1;
        for (int length = 0; length <= 5; length++, combinations *= 3) {
            for (int encoding = 0; encoding < combinations; encoding++) {
                var rows = new ArrayList<List<BigInteger>>();
                int remaining = encoding;
                for (int row = 0; row < length; row++, remaining /= 3)
                    rows.add(List.of(alphabet.get(remaining % 3)));
                var observed = PairReductionSdk.evaluate(checked, rows, budget, token).value();
                if (!observed.equals(direct(rows))) throw new AssertionError("direct loop mismatch: " + rows);
                cases++;
            }
        }
        var huge = BigInteger.ONE.shiftLeft(80);
        var largeRows = List.of(List.of(huge), List.of(huge.negate()));
        if (!PairReductionSdk.evaluate(checked, largeRows, budget, token).value().equals(direct(largeRows)))
            throw new AssertionError("exact values beyond primitive integer range changed");
        System.out.println("pair=VERIFIED_ONE_PASS_" + value);
        System.out.println("pair-counterexample=REJECTED");
        System.out.println("pair-direct-comparisons=" + cases);
        System.out.println("pair-large-integers=EXACT");
    }

    private static BigInteger direct(List<List<BigInteger>> rows) {
        BigInteger sum = BigInteger.ZERO;
        for (int i = 0; i < rows.size(); i++) {
            for (int j = i + 1; j < rows.size(); j++) {
                var difference = rows.get(i).getFirst().subtract(rows.get(j).getFirst());
                sum = sum.add(difference.multiply(difference));
            }
        }
        return sum;
    }
}
