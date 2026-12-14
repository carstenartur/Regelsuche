package de.regelsuche.math.algorithms.scientific;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Consumer representations of one executing predictor. Display text is not an executable
 * authority. A structured family formula, an archive-compatible scalar tree, a native
 * program and an ordered expression are distinct capabilities. The archive and transport
 * codecs still enforce their declared column, metadata and document-size limits.
 * No capability certifies an external symbolic consumer's simplification or numerics.
 */
public record EquationModelCapabilities(Optional<ScientificFormula> structuredFormula,
        Optional<ScientificFormula> archiveFormula, Optional<ScientificNativeProgram> nativeProgram,
        ScientificExpressionExport expressionExport) {
    public enum Capability { STRUCTURED_FORMULA, ARCHIVE_FORMULA, NATIVE_PROGRAM, ORDERED_EXPRESSION }

    public EquationModelCapabilities {
        Objects.requireNonNull(structuredFormula, "structuredFormula");
        Objects.requireNonNull(archiveFormula, "archiveFormula");
        Objects.requireNonNull(nativeProgram, "nativeProgram");
        Objects.requireNonNull(expressionExport, "expressionExport");
        if (archiveFormula.isPresent() && archiveFormula.orElseThrow().portableTree().isEmpty()) {
            throw new IllegalArgumentException("archive capability requires an executable scalar tree");
        }
        if (nativeProgram.isEmpty() && expressionExport.orderedFormula().isPresent()) {
            throw new IllegalArgumentException("ordered expression requires an executing native description");
        }
    }

    /** Inspects the selected model without parsing its display text or selecting a replacement. */
    public static EquationModelCapabilities inspect(EquationModel model) {
        Objects.requireNonNull(model, "model");
        var nativeProgram = model.nativeProgram();
        var projection = nativeProgram.map(ScientificNativeProgram::expressionExport)
                .orElseGet(() -> new ScientificExpressionExport(Optional.empty(),
                        Set.of(ScientificExpressionExport.Limitation.OPAQUE_PREDICTOR)));
        var archiveFormula = model.signalComponent().isEmpty()
                ? model.archiveFormula().filter(EquationModelCapabilities::archiveCompatible)
                : Optional.<ScientificFormula>empty();
        return new EquationModelCapabilities(model.formula(), archiveFormula, nativeProgram, projection);
    }

    private static boolean archiveCompatible(ScientificFormula formula) {
        return formula.portableTree().filter(tree -> {
            try {
                // Use the archive language's own validator. A native program can support
                // wider or deeper expressions than this independently bounded format.
                ScientificFormula.fromPortableTree(tree, 8);
                return true;
            } catch (IllegalArgumentException ex) { return false; }
        }).isPresent();
    }

    public Set<Capability> available() {
        var available = EnumSet.noneOf(Capability.class);
        if (structuredFormula.isPresent()) available.add(Capability.STRUCTURED_FORMULA);
        if (archiveFormula.isPresent()) available.add(Capability.ARCHIVE_FORMULA);
        if (nativeProgram.isPresent()) available.add(Capability.NATIVE_PROGRAM);
        if (expressionExport.orderedFormula().isPresent()) available.add(Capability.ORDERED_EXPRESSION);
        return Set.copyOf(available);
    }
}
