package example;

import de.regelsuche.ast.VariableExpr;
import de.regelsuche.search.program.JointComputationPlan;
import de.regelsuche.sdk.discovery.*;
import de.regelsuche.sdk.discovery.cli.DiscoveryCli;
import de.regelsuche.sdk.discovery.computation.JavaComputationInput;
import de.regelsuche.sdk.optimization.*;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Only the published Discovery SDK is declared; the optimizer must arrive through its real runtime dependency. */
public final class JavaComputationDiscovery {
    private JavaComputationDiscovery() { }
    public static void main(String[] args) throws Exception {
        for (Class<?> type : List.of(JavaComputationDomainProvider.class, ComputationOptimizer.class))
            if (!type.getProtectionDomain().getCodeSource().getLocation().getPath().endsWith(".jar"))
                throw new AssertionError("Qualification requires packaged artifacts: " + type.getName());
        String provider = JavaComputationDomainProvider.class.getName();
        var loader = JavaComputationDiscovery.class.getClassLoader();
        if (DiscoveryDomainCatalog.load(loader, Set.of(provider)).find("java-computation", "v1").isEmpty())
            throw new AssertionError("packaged ServiceLoader provider unavailable");
        var field = new BinaryFieldExpressions.Field(4, 0x13, BinaryFieldExpressions.Representation.POLYNOMIAL_LOW_BITS_INT);
        var plan = new JointComputationPlan(Map.of("x", NumericKind.INT.type()), Map.of(), List.of(
            new JointComputationPlan.Output("inverse", NumericKind.INT.type(), BinaryFieldExpressions.inverseOrZero(field, new VariableExpr("x")))));
        var input = JavaComputationInput.fromPlan(plan, Set.of(NumericKind.INT), Set.of(),
            OptimizationGoal.LOWER_ESTIMATED_RUNTIME, OptimizationBudget.DEFAULT);
        var run = RegelsucheDiscovery.forDomain(JavaComputationDomainProvider.typed()).campaign("packaged-field")
            .seed("source", input, "standalone SDK consumer").budget(DiscoveryBudgets.small()).run();
        if (!run.isConfirmed() || run.selectedCertificate().orElseThrow().authorizesJavaRewrite())
            throw new AssertionError(run.canonicalEvidence());
        var prepared = ComputationOptimizer.prepare(run.selectedCertificate().orElseThrow().replacement().toPlan());
        var original = ComputationOptimizer.prepare(plan);
        for (int value = 0; value < 256; value++)
            if (!prepared.execute(Map.of("x", value)).equals(original.execute(Map.of("x", value)))) throw new AssertionError("changed field value");
        var directory = Files.createTempDirectory("java-computation-cli-");
        var seed = directory.resolve("seed.json"); var evidence = directory.resolve("evidence.json");
        try {
            Files.writeString(seed, JavaComputationDomainProvider.inputCodec().encode(input));
            if (DiscoveryCli.execute(new String[] {"run", provider, "java-computation@v1", "packaged-cli",
                    seed.toString(), evidence.toString(), "small"}, System.out, loader) != 0)
                throw new AssertionError("packaged CLI failed");
            if (!Files.readString(evidence).contains("INDEPENDENT_TYPED_VALUE_REPLAY")) throw new AssertionError("missing independent replay");
        } finally { Files.deleteIfExists(evidence); Files.deleteIfExists(seed); Files.deleteIfExists(directory); }
        System.out.println("packaged-provider=VERIFIED");
        System.out.println("computation=CONFIRMED");
    }
}
