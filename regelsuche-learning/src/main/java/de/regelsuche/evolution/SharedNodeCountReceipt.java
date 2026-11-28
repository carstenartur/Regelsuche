package de.regelsuche.evolution;

import de.regelsuche.ast.Expr;
import de.regelsuche.search.moves.NativeNodeCountObjective;
import de.regelsuche.search.moves.TypedMoveSearch;
import de.regelsuche.search.moves.TypedSourceOnlySearch;

/** A scheduler assessment can pass its exact native count straight to the goal inspection. */
final class SharedNodeCountReceipt implements TypedSourceOnlySearch.Objective {
    private Expr root;
    private long size;

    TypedSourceOnlySearch.Score assess(TypedMoveSearch.State state) {
        var count = NativeNodeCountObjective.INSTANCE.evaluate(state);
        // One unit to create this receipt on first use and one to store each assessed expression/count pair.
        long work = count.work() + (root == null ? 2 : 1);
        root = state.expression();
        size = count.value();
        return new TypedSourceOnlySearch.Score(size, work);
    }

    @Override public TypedSourceOnlySearch.Score evaluate(TypedMoveSearch.State state) {
        if (root == state.expression()) return new TypedSourceOnlySearch.Score(size, 1);
        var measured = assess(state);
        return new TypedSourceOnlySearch.Score(measured.value(), measured.work() + 1);
    }
}
