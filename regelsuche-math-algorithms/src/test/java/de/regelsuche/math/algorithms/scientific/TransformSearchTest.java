package de.regelsuche.math.algorithms.scientific;
import de.regelsuche.math.algorithms.scientific.RecoveryComparison.RecoveryDiagnosis;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.stream.IntStream;

class TransformSearchTest {
    private final ScientificFormula a=input(0), b=input(1);
    private final TransformSearch search=new TransformSearch(List.of(a.sin(),b.add(a).sin()));
    private final double[][] x=IntStream.range(0,40).mapToObj(i->new double[]{.05+i*.02,Math.cos(i)}).toArray(double[][]::new);
    private TransformSearch.Result find(ScientificFormula f) {
        return search.refine(x,Arrays.stream(x).mapToDouble(f).toArray(),null,EquationSearchDeadline.unlimited());
    }
    @Test void acrossZero() {
        var f=TransformSearch.normalize(a.multiply(a).sqrt(),1);
        assertEquals(2,f.applyAsDouble(new double[]{-2}));
        assertEquals(0,f.applyAsDouble(new double[]{0}));
    }
    @Test void inverseBranch() {
        var y=Math.sin(2.4);
        assertEquals(2.4,TransformSearch.Link.REFLECTED_SINE.inverse(y),1e-14);
        assertTrue(Double.isNaN(TransformSearch.Link.ROOT.inverse(-1)));
    }
    @Test void combined() {assertTrue(find(a.add(b).tanh()).proposal().isPresent());}
    @Test void learned() {assertTrue(find(a.sin().add(literal(3)).log()).proposal().isPresent());}
    @Test void active() {
        assertEquals(1,TransformSearch.query(List.of(a,a.abs()),new double[][]{{1},{-3},{0}}));
        assertEquals(-1,TransformSearch.query(List.of(a,a.abs()),new double[][]{{1},{3},{0}}));
    }
    @Test void sparse() {
        assertEquals(RecoveryDiagnosis.Category.SPARSE_SUPPORT,
            RecoveryDiagnosis.classify(new double[][]{{0},{0},{1}},false,false,true,"-","x_0","1").category());
    }
    @Test void cancelled() {
        var timer=EquationSearchDeadline.unlimited();
        timer.cancel();
        assertTrue(search.refine(x,new double[x.length],null,timer).proposal().isEmpty());
    }
    @Test void powers() {
        double[][] data={{0},{1},{2},{3},{0},{1},{2},{3}};
        double[] y=Arrays.stream(data).mapToDouble(row->Math.pow(9,row[0])+4).toArray();
        var result=search.refine(data,y,null,EquationSearchDeadline.unlimited());
        assertEquals(6565,result.proposal().orElseThrow().applyAsDouble(new double[]{4}));
    }
}
