package transfer;

import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.discovery.representation.SemanticDescriptionMeasurer;
import de.regelsuche.math.algorithms.algebra.BilinearIntegerSchedule;
import de.regelsuche.math.algorithms.algebra.BilinearProgram;
import java.util.ArrayList;
import java.util.List;

/** Apply the same root-reachable-size comparison to the four previously timed Java kernels. */
public final class FootprintSelection {
    private FootprintSelection() {}

    public static void main(String[] args) {
        System.out.println("kernel\tdirect_nodes\tdirect_bytes\tselected_nodes\tselected_bytes\tsmaller_plan");
        for (int bits : List.of(256, 2048, 8192)) {
            compare("CONVOLUTION_" + bits, bits, GenerateSelection.convolution());
        }
        compare("FP2_381", 381, GenerateSelection.complex());
    }

    private static void compare(String name, int bits, BilinearProgram.Tensor tensor) {
        var selection = GenerateSelection.search(bits, tensor).value().orElseThrow();
        var measurer = new SemanticDescriptionMeasurer();
        var direct = measurer.measureCanonicalFootprint(outputs(selection.direct().orElseThrow().schedule()));
        var selected = measurer.measureCanonicalFootprint(outputs(selection.selected().schedule()));
        long delta = selected.structuralBytes() - direct.structuralBytes();
        String choice = delta < 0 ? "selected" : delta > 0 ? "direct" : "tie";
        System.out.printf("%s\t%d\t%d\t%d\t%d\t%s%n", name, direct.entryCount(), direct.structuralBytes(),
            selected.entryCount(), selected.structuralBytes(), choice);
    }

    private static Expr outputs(BilinearIntegerSchedule.Plan schedule) {
        var slots = new ArrayList<Expr>();
        for (int i = 0; i < schedule.zeroSlot(); i++) slots.add(new VariableExpr("x" + i));
        slots.add(new NumberExpr(0));
        for (var step : schedule.steps()) {
            Expr left = slots.get(step.left());
            Expr next = switch (step.op()) {
                case ADD -> new BinaryExpr(left, BinaryOperator.ADD, slots.get(step.right()));
                case SUBTRACT -> new BinaryExpr(left, BinaryOperator.SUB, slots.get(step.right()));
                case MULTIPLY -> new BinaryExpr(left, BinaryOperator.MUL, slots.get(step.right()));
                case NEGATE -> new BinaryExpr(new NumberExpr(0), BinaryOperator.SUB, left);
                case SCALE -> new BinaryExpr(left, BinaryOperator.MUL, NumberExpr.exact(step.coefficient().toString()));
            };
            slots.add(next);
        }
        return new FunctionExpr("outputs", schedule.outputs().stream().map(slots::get).toList());
    }
}
