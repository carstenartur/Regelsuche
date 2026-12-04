package example;

import de.regelsuche.math.algorithms.information.FiniteInformation;
import de.regelsuche.math.algorithms.information.InformationSynthesis;
import de.regelsuche.math.algorithms.reactions.ChemicalJumpProcess;
import de.regelsuche.math.algorithms.reactions.ChemicalJumpProcess.Reaction;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.information.InformationSynthesisSdk;
import de.regelsuche.sdk.optimization.information.FiniteInformationSdk;
import de.regelsuche.sdk.optimization.reactions.JumpObservationSdk;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

/** Executable consumer: both searches construct observations from supplied source models. */
public final class ObservationDiscovery {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(100_000_000, 100_000, 128, 60_000);
    private ObservationDiscovery() {}

    public record Row(String source, String outcome, long candidates, long searchWork,
            long independentVerificationWork, long fullTruthTableAnalysisWork, String discovered) {}

    public static void main(String[] args) {
        System.out.println("source\toutcome\tcandidates\tsearchWork\tverificationWork\tfullTruthTableAnalysisWork\tdiscovered");
        for (var row : run()) {
            System.out.printf("%s\t%s\t%d\t%d\t%d\t%d\t%s%n", row.source(), row.outcome(), row.candidates(),
                row.searchWork(), row.independentVerificationWork(), row.fullTruthTableAnalysisWork(), row.discovered());
        }
    }

    public static List<Row> run() {
        var rows = new ArrayList<Row>();
        var forward = reaction(new int[]{2, 0}, new int[]{1, 1}, 1);
        var original = new ChemicalJumpProcess(List.of("A", "B"), List.of(forward,
            reaction(new int[]{1, 1}, new int[]{2, 0}, 3), reaction(new int[]{1, 1}, new int[]{0, 2}, 1)));
        var replacement = new ChemicalJumpProcess(original.species(), List.of(forward,
            reaction(new int[]{1, 1}, new int[]{2, 0}, 2)));
        rows.add(jump("three-reaction-pair-degree-1", original, replacement, 1));
        rows.add(jump("three-reaction-pair-degree-2", original, replacement, 2));
        var births = new ChemicalJumpProcess(List.of("population"), List.of(reaction(new int[]{0}, new int[]{1}, 2)));
        var batches = new ChemicalJumpProcess(births.species(), List.of(reaction(new int[]{0}, new int[]{2}, 1)));
        rows.add(jump("unit-versus-pair-births", births, batches, 2));
        rows.add(information("fair-independent-three-bits", noisySource(false)));
        rows.add(information("latent-three-bits", noisySource(true)));
        rows.add(information("asymmetric-three-state-channel", asymmetricSource()));
        return List.copyOf(rows);
    }

    private static Row jump(String name, ChemicalJumpProcess left, ChemicalJumpProcess right, int degree) {
        var request = new JumpObservationSearch.Request(left, right, new JumpObservationSearch.ObservationClass(degree));
        var result = JumpObservationSdk.search(request, BUDGET, CancellationToken.NONE);
        var certificate = result.certificate().orElseThrow(() -> new IllegalStateException(result.reason()));
        var checked = JumpObservationSdk.verify(request, certificate, BUDGET, CancellationToken.NONE);
        if (!checked.valid()) throw new IllegalStateException(checked.reason());
        String discovered = certificate.witness().map(witness -> "powers=" + witness.observable().exponents()
            + "; population=" + witness.population() + "; generators=" + witness.leftValue() + "," + witness.rightValue())
            .orElse("all monomials through total degree " + degree);
        return new Row(name, result.outcome().toString(), result.candidates(), result.work(), checked.work(), 0, discovered);
    }

    private static Row information(String name, FiniteInformation.Source source) {
        var request = new InformationSynthesis.Request(source, 8, q(1, 100000));
        var result = InformationSynthesisSdk.search(request, BUDGET, CancellationToken.NONE);
        var certificate = result.certificate().orElseThrow(() -> new IllegalStateException(result.reason()));
        var checked = InformationSynthesisSdk.verify(request, certificate, BUDGET, CancellationToken.NONE);
        if (!checked.valid() || !certificate.epsilonOptimal()) throw new IllegalStateException("UNVERIFIED_OPTIMUM");
        long referenceWork = fullTruthTableReference(source, certificate.optimum());
        String discovered = "table=" + certificate.best().observation().values() + "; optimum=["
            + decimal(certificate.optimum().lower(), RoundingMode.FLOOR) + ","
            + decimal(certificate.optimum().upper(), RoundingMode.CEILING) + "]; strictModuloComplement="
            + certificate.strictlyBestModuloComplement();
        return new Row(name, result.status().toString(), result.evaluatedCandidates(), result.work(), checked.work(),
            referenceWork, discovered);
    }

    /** Separate full enumeration, including complements, through the existing given-observation analyzer. */
    private static long fullTruthTableReference(FiniteInformation.Source source, FiniteInformation.Interval expected) {
        int size = source.probabilities().size();
        var lower = ExactRational.ZERO;
        var upper = ExactRational.ZERO;
        long totalWork = 0;
        for (int mask = 0; mask < 1 << size; mask++) {
            int code = mask;
            var observation = new FiniteInformation.Observation(IntStream.range(0, size)
                .mapToObj(index -> (code & 1 << index) != 0).toList());
            var result = FiniteInformationSdk.analyze(source, observation, 8, BUDGET, CancellationToken.NONE);
            var evidence = result.evidence().orElseThrow(() -> new IllegalStateException(result.reason()));
            totalWork += result.work();
            if (evidence.bits().lower().compareTo(lower) > 0) lower = evidence.bits().lower();
            if (evidence.bits().upper().compareTo(upper) > 0) upper = evidence.bits().upper();
        }
        if (upper.compareTo(ExactRational.ONE) > 0) upper = ExactRational.ONE;
        if (!expected.equals(new FiniteInformation.Interval(lower, upper))) {
            throw new IllegalStateException("FULL_TRUTH_TABLE_REFERENCE_DISAGREES");
        }
        return totalWork;
    }

    private static Reaction reaction(int[] reactants, int[] products, long rate) {
        return new Reaction(Monomial.of(reactants), Monomial.of(products), ExactRational.integer(rate));
    }

    private static FiniteInformation.Source noisySource(boolean latent) {
        var channel = IntStream.range(0, 8).mapToObj(x -> IntStream.range(0, 8).mapToObj(y -> {
            int different = Integer.bitCount(x ^ y);
            return q(9, 10).pow(3 - different).multiply(q(1, 10).pow(different));
        }).toList()).toList();
        var probabilities = latent ? IntStream.range(0, 8).mapToObj(x ->
            channel.get(0).get(x).add(channel.get(7).get(x)).multiply(q(1, 2))).toList()
            : Collections.nCopies(8, q(1, 8));
        return new FiniteInformation.Source(probabilities, channel);
    }

    private static FiniteInformation.Source asymmetricSource() {
        return new FiniteInformation.Source(List.of(q(1, 2), q(1, 3), q(1, 6)), List.of(
            List.of(q(4, 5), q(1, 5), q(0, 1)),
            List.of(q(1, 10), q(3, 5), q(3, 10)),
            List.of(q(1, 4), q(0, 1), q(3, 4))));
    }

    private static ExactRational q(long numerator, long denominator) {
        return new ExactRational(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator));
    }

    private static String decimal(ExactRational value, RoundingMode direction) {
        return new BigDecimal(value.numerator()).divide(new BigDecimal(value.denominator()), 8, direction).toPlainString();
    }
}
