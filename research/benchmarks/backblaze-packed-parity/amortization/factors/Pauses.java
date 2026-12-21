package qualification;

import java.util.*;

public final class Pauses {
    public static void main(String[] args) throws Exception {
        int fork = Integer.parseInt(args[0])+200;
        var test = new Factors(fork,"tiered");
        for (int i=0;i<80;i++) test.pair(i%2==0?"sham":"flush",-1,24,i%2);
        test.log.setLength(0);
        Random rng = new Random(2718+fork);
        List<Integer> grid = Arrays.asList(8,16,24,28,32,40,48,80);
        for (int trial=0;trial<8;trial++) {
            Collections.shuffle(grid,rng);
            boolean pauseFirst = (trial/2+fork)%2==0;
            for (int i=0;i<2;i++) {
                boolean pause = pauseFirst == (i==0);
                if (pause) Thread.sleep(25);
                for (int n:grid) test.pair(pause?"pause":"continuous",trial,n,trial%2);
            }
        }
        System.out.print(test.log);
    }
}
