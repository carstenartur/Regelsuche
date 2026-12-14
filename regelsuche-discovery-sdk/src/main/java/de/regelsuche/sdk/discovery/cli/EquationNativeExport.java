package de.regelsuche.sdk.discovery.cli;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.PrintStream;
import java.util.Base64;
import java.util.stream.Collectors;

/** Data-only export of the selected predictor; it neither fits nor chooses another model. */
final class EquationNativeExport {
    private EquationNativeExport() {}

    static void print(EquationModel model, int columns, PrintStream out) {
        var capabilities = model.capabilities();
        var program = capabilities.nativeProgram();
        var projection = capabilities.expressionExport();
        out.println("MODEL_CAPABILITIES\t" + capabilities.available().stream().map(Enum::name)
                .sorted().collect(Collectors.joining(",")));
        out.println("NATIVE_STATUS\t" + (program.isPresent() ? "available" : "unavailable"));
        out.println("NATIVE_LIMITATIONS\t" + projection.limitations().stream().map(Enum::name)
                .sorted().collect(Collectors.joining(",")));
        if (program.isEmpty()) return;
        out.println("NATIVE_SEMANTICS\t" + ScientificNativeProgram.SEMANTICS);
        out.println("NATIVE_PROGRAM\t" + Base64.getEncoder().encodeToString(
                RegelsucheDiscovery.encodeNativeProgram(program.orElseThrow(), columns)));
        projection.orderedFormula().ifPresent(formula -> out.println("ORDERED_FORMULA\t" + formula.expression()));
    }
}
