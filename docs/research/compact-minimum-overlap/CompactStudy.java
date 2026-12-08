import de.regelsuche.sdk.optimization.signals.MinimumOverlapSdk;
import de.regelsuche.sdk.optimization.CancellationToken;
import java.math.BigDecimal;
import java.math.MathContext;

class CompactStudy {
    public static void main(String[] args) {
        System.out.println("knots\tgrid\tevaluations\trule\tshift\tnumerator\tdenominator\tapproximate");
        for (int count : new int[] {4, 6, 8, 12}) {
            var found = MinimumOverlapSdk.search(128, count, 20_000, 36, CancellationToken.NONE);
            for (int grid : new int[] {128, 250, 510, 1022}) {
                var cert = found.rule().certify(grid, 4_194_304);
                var bound = cert.maximum();
                var decimal = new BigDecimal(bound.numerator()).divide(new BigDecimal(bound.denominator()), MathContext.DECIMAL64);
                System.out.printf("%d\t%d\t%d\t%s\t%d\t%d\t%d\t%s%n", count, grid, found.evaluations(),
                        found.rule().knots(), cert.signedCellShift(), bound.numerator(), bound.denominator(), decimal);
            }
        }
    }
}
