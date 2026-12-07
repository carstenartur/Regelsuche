import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.RadixValueLaws;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import de.regelsuche.sdk.discovery.SequenceDiscovery;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Collectors;

/** Freeze programs and certificate from an anonymous prefix only. */
public class SequenceExports {
    public static void main(String[] args) throws Exception {
        int first = Integer.parseInt(args[0]);
        var terms = Arrays.stream(args[1].split(",")).map(BigInteger::new).toList();
        var out = Path.of(args[2]); Files.createDirectories(out);
        var fit = SequenceDiscovery.discover(first, terms, new PolynomialRecurrences.Limits(2,2,0,100_000_000,32768),
                SequenceGenerators.Limits.standard().withStepDifferenceProducts().withSparseImplicitRecurrences().withRadixValues());
        var chosen = fit.forecast(10);
        if (chosen.values().isEmpty()) throw new IllegalStateException("no executable forecast");
        int number = 0;
        for (var attempt : fit.generators().attempts()) for (var model : attempt.models()) {
            if (!model.forecast(10).values().equals(chosen.values())) continue;
            if (model.radixRelation().isPresent()) {
                var rule = model.radixRelation().orElseThrow();
                for (var enc : RadixValueLaws.Encoding.values())
                    Files.writeString(out.resolve(number + "-" + enc.name() + ".asm"), rule.lodaProgram(first, enc));
                number++;
            }
            var proof = model.certifiedStride();
            if (proof.isPresent()) {
                var cert = proof.orElseThrow();
                var eq = model.sparseImplicitRecurrence().orElseThrow();
                var monomials = eq.monomials().stream().map(t -> "[" + t.left() + "," + t.right() + "]").collect(Collectors.joining(","));
                Files.writeString(out.resolve("certificate.json"), "{\"stride\":" + cert.stride() + ",\"weights\":" + cert.weights()
                        + ",\"initial\":" + cert.initial() + ",\"dimension\":" + cert.stateDimension() + ",\"checked\":" + cert.residualsChecked()
                        + ",\"lastRow\":" + cert.lastDifferenceRow() + ",\"monomials\":[" + monomials + "],\"factors\":" + eq.coefficients() + "}");
                Files.writeString(out.resolve("generic.asm"), model.genericLodaProgram().orElseThrow());
                Files.writeString(out.resolve("strided.asm"), fit.lodaProgramForForecast(10).orElseThrow());
            }
        }
    }
}
