package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Evaluate only fingerprints while growing the dictionary. Build a full
 * expression exactly once when a matching bucket requires replay. */
final class SampledTerm {
    final int nodes;
    final double a,b,c;
    private final Op op;
    private final SampledTerm left,right;
    private ScientificFormula formula;

    SampledTerm(ScientificFormula f,double[][] x) {
        formula=f;
        nodes=FormulaTreeOps.nodes(f.tree());
        op=null;
        left=right=null;
        a=f.applyAsDouble(x[0]);
        b=f.applyAsDouble(x[1]);
        c=f.applyAsDouble(x[2]);
    }

    SampledTerm(SampledTerm l,Op operation,SampledTerm r) {
        left=l;
        right=r;
        op=operation;
        nodes=1+l.nodes+(r==null ? 0 : r.nodes);
        a=op.evaluate(l.a,r==null ? 0 : r.a);
        b=op.evaluate(l.b,r==null ? 0 : r.b);
        c=op.evaluate(l.c,r==null ? 0 : r.c);
    }

    ScientificFormula build() {
        if (formula==null) formula=right==null ? left.build().unary(op) : left.build().binary(op,right.build());
        return formula;
    }
}
