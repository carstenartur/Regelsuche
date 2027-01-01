package de.regelsuche.math.algorithms.scientific;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.lang.management.ManagementFactory;

public class Full {
    static final com.sun.management.OperatingSystemMXBean os=(com.sun.management.OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean();
    static double[][] x;
    static double[] y;
    static PrintWriter out;
    static ScientificFormula best;
    static double loss=Double.POSITIVE_INFINITY;
    static void offer(String stage,ScientificFormula f){
        double err=0;
        for(int i=0;i<y.length;i++){
            double r=f.applyAsDouble(x[i])-y[i];
            err+=r*r;
        }
        double rmse=Math.sqrt(err/y.length);
        if(!Double.isFinite(rmse)) return;
        out.println(stage+"\t"+rmse+"\t"+f.operationCount()+"\t"+f.expression().replaceAll("\\s+"," "));
        if(rmse<loss || rmse==loss && f.operationCount()<best.operationCount()){best=f;loss=rmse;}
    }
    static EquationSearchDeadline slice(long ms,EquationSearchDeadline parent){
        return new EquationSearchDeadline(ms*1000000,os::getProcessCpuTime,parent);
    }
    public static void main(String[] args) throws Exception {
        String d=args[0];
        var rows=Files.readAllLines(Path.of("data/"+d+".csv")).stream().map(line -> Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
        int p=rows[0].length-1;
        x=Arrays.stream(rows).map(r->Arrays.copyOf(r,p)).toArray(double[][]::new);
        y=Arrays.stream(rows).mapToDouble(r->r[p]).toArray();
        double[] lo=x[0].clone(),hi=lo.clone();
        for(var row:x)for(int j=0;j<p;j++){lo[j]=Math.min(lo[j],row[j]);hi[j]=Math.max(hi[j],row[j]);}
        var domain=new GroupedFormulaSearch.Domain(lo,hi);
        var groups=java.util.stream.LongStream.range(0,y.length).toArray();
        var limit=new EquationSearchDeadline(args.length>1?Long.parseLong(args[1]):37000,os::getProcessCpuTime);
        try(var writer=new PrintWriter("rs/"+d+".tsv",StandardCharsets.UTF_8)){
            out=writer;
            offer("mean",ScientificFormula.literal(Arrays.stream(y).average().orElseThrow()));
            var study=new GroupedFormulaSearch.Study(x,y,groups,domain,20270101L,slice(12500,limit));
            AdaptiveFormulaSearch.populate(study,y,3);
            for(var trial:study.ranked()){
                if(limit.stopRequested())break;
                try{offer(trial.recipe().name(),domain.certify(trial.recipe().fit().apply(study.data)));}
                catch(ArithmeticException ignored){}
            }
            if(!limit.stopRequested())ApproximateStructure.fit(study.data,slice(5500,limit),f->offer("structure",f));
            if(!limit.stopRequested())LearnedStructureSearch.discover(x,y,groups,domain,20270101L,
                LearnedStructureSearch.Routing.VALIDATED,slice(7000,limit),Full::offer);
            if(!limit.stopRequested()){
                var result=ScientificSearch.builder().profile(SearchProfile.SYMBOLIC_REGRESSION)
                    .cpuBudget(Duration.ofSeconds(10)).cpuScope(SearchBudget.CpuScope.PROCESS).build().discover(x,y,null,limit);
                for(var entry:result.leaders().entries()){
                    if(limit.stopRequested())break;
                    offer("symbolic/"+entry.stage(),entry.formula());
                }
            }
            if(writer.checkError())throw new IOException();
        }
        Files.writeString(Path.of("rs/"+d+".pred"),Arrays.toString(Arrays.stream(x).mapToDouble(best::applyAsDouble).toArray()));
        System.out.println(d+" "+loss+" "+best.operationCount()+" "+os.getProcessCpuTime()/1e9);
    }
}
