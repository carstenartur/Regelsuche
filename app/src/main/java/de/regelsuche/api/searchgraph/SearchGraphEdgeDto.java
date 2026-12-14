package de.regelsuche.api.searchgraph;

import de.regelsuche.transform.RewriteKind;
import de.regelsuche.transform.RecordedExecution;
import de.regelsuche.graph.replay.MacroMoveExpansion;
import java.util.List;

/**
 * Edge DTO for the Visual Search Graph.
 *
 * <p>Represents a single rewrite step from a source expression node to a target
 * expression node. The {@code pathIds} list records which discovered paths
 * traverse this edge, enabling best-path highlighting and replay overlays.
 */
public record SearchGraphEdgeDto(
    String from,
    String to,
    String ruleId,
    String ruleLatex,
    RewriteKind ruleKind,
    int scoreDelta,
    List<String> assumptions,
    List<String> pathIds,
    boolean equivalencePreserving,
    MacroMoveExpansion macroMoveExpansion,
    RecordedExecution execution
) {
    public SearchGraphEdgeDto {
        if (from == null || to == null) {
            throw new IllegalArgumentException("from and to are required");
        }
        ruleId = ruleId == null ? "" : ruleId;
        ruleLatex = ruleLatex == null ? "" : ruleLatex;
        ruleKind = ruleKind == null ? RewriteKind.NORMALIZE : ruleKind;
        assumptions = assumptions == null ? List.of() : List.copyOf(assumptions);
        pathIds = pathIds == null ? List.of() : List.copyOf(pathIds);
        if (execution != null) execution.requireStep(from, to, ruleId, ruleKind, equivalencePreserving, assumptions);
    }

    public SearchGraphEdgeDto(String from, String to, String ruleId, String ruleLatex, RewriteKind ruleKind,
            int scoreDelta, List<String> assumptions, List<String> pathIds, boolean equivalencePreserving,
            MacroMoveExpansion macroMoveExpansion) {
        this(from, to, ruleId, ruleLatex, ruleKind, scoreDelta, assumptions, pathIds,
            equivalencePreserving, macroMoveExpansion, null);
    }

    public String sourceEdgeId() {
        return sourceEdgeId(from, to, ruleId, execution);
    }

    public static String sourceEdgeId(String from, String to, String rule, RecordedExecution execution) {
        return from + "->" + to + ":" + rule + (execution == null ? "" : "#" + execution.contentHash());
    }

    public SearchGraphEdgeDto(
        String from,
        String to,
        String ruleId,
        String ruleLatex,
        RewriteKind ruleKind,
        int scoreDelta,
        List<String> assumptions,
        List<String> pathIds,
        boolean equivalencePreserving
    ) {
        this(from, to, ruleId, ruleLatex, ruleKind, scoreDelta, assumptions, pathIds, equivalencePreserving, null);
    }

    /**
     * Backwards-compatible constructor for callers that pre-date the
     * {@link #ruleLatex()} field. The LaTeX rule label is derived from
     * {@code ruleId} via the central
     * {@link de.regelsuche.presentation.MathPresentation#ruleLatex(String)} helper.
     */
    public SearchGraphEdgeDto(
        String from,
        String to,
        String ruleId,
        RewriteKind ruleKind,
        int scoreDelta,
        List<String> assumptions,
        List<String> pathIds,
        boolean equivalencePreserving
    ) {
        this(from, to, ruleId,
            de.regelsuche.presentation.MathPresentation.DEFAULT.ruleLatex(ruleId),
            ruleKind, scoreDelta, assumptions, pathIds, equivalencePreserving, null);
    }

    public SearchGraphEdgeDto(
        String from,
        String to,
        String ruleId,
        RewriteKind ruleKind,
        int scoreDelta,
        List<String> assumptions,
        List<String> pathIds,
        boolean equivalencePreserving,
        MacroMoveExpansion macroMoveExpansion
    ) {
        this(from, to, ruleId,
            de.regelsuche.presentation.MathPresentation.DEFAULT.ruleLatex(ruleId),
            ruleKind, scoreDelta, assumptions, pathIds, equivalencePreserving, macroMoveExpansion);
    }

    /**
     * Stage 5 — structured {@link de.regelsuche.presentation.MathLayout MathLayout}
     * for the edge's rule caption. Derived on demand from {@link #ruleLatex()}
     * via {@link de.regelsuche.presentation.MathPresentation#layout(String)} so the
     * record stays codec-compatible while still surfacing the layout pipeline
     * to layout-aware front-ends and exports.
     */
    public de.regelsuche.presentation.MathLayout layout() {
        return de.regelsuche.presentation.MathLayout.fromLatexFragment(
            ruleLatex,
            de.regelsuche.presentation.AstAriaRenderer.ariaLabel(ruleId)
        );
    }
}
