import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

public class Replay {
    public static void main(String[] args) throws Exception {
        Scanner lines = new Scanner(System.in,StandardCharsets.UTF_8);
        while (lines.hasNextLine()) {
            String[] row=lines.nextLine().split("\t");
            var train=Matrix.read(row[1]);
            long start=System.nanoTime();
            var result=ScientificEquationSearch.discoverWithOptions(train.x(),train.y(),
                EquationSearchOptions.broadSearch().withJointCoordinatePairs());
            var model=result.parsimonious().or(result::best).orElseThrow().model();
            long nanos=System.nanoTime()-start;
            var test=Matrix.read(row[2]);
            int miss=0,invalid=0;
            double error=0,norm=0;
            for (int i=0;i<test.y().length;i++) {
                double y=test.y()[i],v=model.predict(test.x()[i]);
                if (!Double.isFinite(v)) invalid++;
                if (!(Math.abs(y-v)<=1e-8+1e-6*Math.abs(y))) miss++;
                error=Math.hypot(error,v-y);
                norm=Math.hypot(norm,y);
            }
            System.out.println(String.join("\t",row[0],""+miss,""+invalid,""+(error/norm),""+nanos,model.expression()));
        }
    }
}
