import de.regelsuche.math.algorithms.design.PowerSearch;
import de.regelsuche.math.algorithms.design.PowerSearch.Method;
import java.io.*;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;

final class Replay {
    private static final ThreadMXBean CLOCK = ManagementFactory.getThreadMXBean();
    private static final long LIMIT = 1_500_000_000;
    private static final int N = 10;

    private static double[] read(DataInputStream in,int length) throws IOException {
        double[] a=new double[length];
        for (int j=0;j<length;j++) a[j]=in.readDouble();
        return a;
    }

    private static int run(Method method,double[] v,double[] i,int[] trace) {
        PowerSearch search=new PowerSearch(v,N,method);
        for (int t=0;t<N;t++) {
            int k=search.next();
            trace[t]=k;
            search.observe(i[k]);
        }
        if (search.next()!=-1) throw new AssertionError();
        return search.bestIndex();
    }

    public static void main(String[] args) throws IOException {
        if (!CLOCK.isCurrentThreadCpuTimeSupported()) throw new UnsupportedOperationException();
        CLOCK.setThreadCpuTimeEnabled(true);
        Method[] methods=Method.values();
        int[] trace=new int[N];
        double[] dummy=new double[160];
        Arrays.setAll(dummy,k->k*.01);
        for(int t=0;t<400;t++) for(Method m:methods) run(m,dummy,dummy,trace);
        int count=0;
        try (var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(Path.of("curves.bin"))));
             var out=Files.newBufferedWriter(Path.of("results.csv"))) {
            out.write("case,method,points,peak_W,found_W,cpu_ns,indices\n");
            while(in.available()>0) {
                String name=in.readUTF();
                int length=in.readInt();
                double[] v=read(in,length), i=read(in,length);
                double max=0;
                for(int j=0;j<length;j++) max=Math.max(max,v[j]*i[j]);
                if (!(max>0)) throw new AssertionError(name);
                for(int j=0;j<methods.length;j++) {
                    Method m=methods[(count+j)%methods.length];
                    long start=CLOCK.getCurrentThreadCpuTime();
                    int k=run(m,v,i,trace);
                    long ns=CLOCK.getCurrentThreadCpuTime()-start;
                    if(ns>LIMIT || ns<0) throw new AssertionError(name+" "+m+" "+ns);
                    double best=Double.NEGATIVE_INFINITY;
                    StringJoiner row=new StringJoiner(" ");
                    Set<Integer> distinct=new HashSet<>();
                    for(int t:trace) {
                        if (!distinct.add(t)) throw new AssertionError();
                        best=Math.max(best,v[t]*i[t]);
                        row.add(Integer.toString(t));
                    }
                    if (best!=v[k]*i[k]) throw new AssertionError();
                    out.write(name+","+m+","+length+","+max+","+best+","+ns+","+row+"\n");
                }
                count++;
            }
        }
        System.out.println(count+" curves, "+count*methods.length+" trials");
    }
}
