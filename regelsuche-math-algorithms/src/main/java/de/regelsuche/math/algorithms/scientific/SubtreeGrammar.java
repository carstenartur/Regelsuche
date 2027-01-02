package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.*;

/** Retain recurring whole subtrees with ordered operands and repeated variables.
 * Variables are renamed by first occurrence, constants retain exact values. */
public final class SubtreeGrammar {
    private record Rule(Expr tree,int arity) {}
    private final List<Rule> rules;

    public SubtreeGrammar(List<ScientificFormula> solved,int minimumSupport) {
        if(minimumSupport<2)throw new IllegalArgumentException("minimumSupport");
        var counts=new LinkedHashMap<Rule,Integer>();
        var seen=new HashSet<Expr>();
        for(var f:solved) {
            var root=f.portableTree().orElseThrow();
            if(!seen.add(root))continue;
            var found=new LinkedHashSet<Rule>();
            collect(root,found);
            for(var key:found)counts.merge(key,1,Integer::sum);
        }
        rules=counts.keySet().stream().filter(k->counts.get(k)>=minimumSupport)
                .sorted(Comparator.comparingInt(k->-counts.get(k))).limit(64).toList();
    }
    private static Expr rename(Expr e,Map<String,Integer> ids) {
        if(e instanceof VariableExpr v)return new VariableExpr("x"+ids.computeIfAbsent(v.name(),k->ids.size()));
        var f=(FunctionExpr)e;
        if(isLiteral(f))return f;
        return new FunctionExpr(f.name(),f.arguments().stream().map(a->rename(a,ids)).toList());
    }
    private static void collect(Expr node,Set<Rule> found) {
        if(!(node instanceof FunctionExpr f)||isLiteral(f))return;
        for(var child:f.arguments())collect(child,found);
        var ids=new HashMap<String,Integer>();
        var tree=rename(f,ids);
        if(!ids.isEmpty() && ids.size()<=2 && fromPortableTree(tree,ids.size()).boundedOperationCount()<=6)
            found.add(new Rule(tree,ids.size()));
    }
    public List<ScientificFormula> instantiate(int dimensions,int limit) {
        if(dimensions<1||dimensions>MAX_INPUTS||limit<0)throw new IllegalArgumentException();
        var result=new ArrayList<ScientificFormula>();
        for(var rule:rules) {
            if(rule.arity()>dimensions)continue;
            var f=fromPortableTree(rule.tree(),rule.arity());
            for(int i=0;i<dimensions;i++)for(int j=0;j<(rule.arity()==1?1:dimensions);j++) {
                if(rule.arity()==2 && i==j)continue;
                if(result.size()==limit)return List.copyOf(result);
                result.add(f.withInputs(new ScientificFormula[]{input(i),input(j)}));
            }
        }
        return List.copyOf(result);
    }
}
