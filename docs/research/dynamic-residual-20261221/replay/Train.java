import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;

public class Train {
    static EquationCandidateContext data(long seed,int family) {
        var random=new Random(seed);
        double[][] x=new double[64][2];
        double[] y=new double[x.length];
        for (int i=0;i<y.length;i++) {
            double u=x[i][0]=random.nextDouble(-2,2);
            double v=x[i][1]=random.nextDouble(-2,2);
            y[i]=1.7+.3*switch (family) {
                case 0 -> Math.cos(u)+Math.sin(v);
                case 1 -> Math.exp(v)-Math.sin(u);
                default -> Math.atan(v)+Math.tanh(u);
            };
        }
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }
    public static void main(String[] args) {
        for (int i=0;i<9;i++) {
            var rule=ResidualBlocks.learn(data(321+i,i%3),data(721+i,i%3)).orElseThrow();
            System.out.println("source"+i+"\t"+rule.first()+"\t"+rule.second());
        }
    }
    static Map<String,ResidualBlocks.Rule> load() throws java.io.IOException {
        var map=new HashMap<String,ResidualBlocks.Rule>();
        for (var line:java.nio.file.Files.readAllLines(java.nio.file.Path.of("prior.tsv"))) {
            var r=line.split("\t");
            map.put(r[0],new ResidualBlocks.Rule(ResidualBlocks.Op.valueOf(r[1]),ResidualBlocks.Op.valueOf(r[2])));
        }
        return Map.copyOf(map);
    }
}
