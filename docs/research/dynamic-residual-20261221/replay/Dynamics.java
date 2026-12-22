import de.regelsuche.math.algorithms.scientific.*;
import de.regelsuche.math.algorithms.scientific.DynamicResidualSearch.*;
import java.util.*;
import java.io.*;

public class Dynamics {
    static List<Series> read(DataInputStream in) throws IOException {
        var list=new ArrayList<Series>();
        for(int i=in.readInt();i>0;i--) {
            int n=in.readInt();
            double[] u=new double[n], y=new double[n];
            for(int j=0;j<n;j++){u[j]=in.readDouble(); y[j]=in.readDouble();}
            list.add(new Series(u,y));
        }
        return list;
    }
    static double[] concat(double[] a,double[] b) {
        double[] x=Arrays.copyOf(a,a.length+b.length);
        System.arraycopy(b,0,x,a.length,b.length);
        return x;
    }
    static double rmse(Predictor model, Series s) {
        double[] y=s.output(), p=model.simulate(s.input(),Arrays.copyOf(y,50));
        double ss=0;
        for(int i=50;i<y.length;i++) ss+=Math.pow(y[i]-p[i],2);
        return Math.sqrt(ss/(y.length-50));
    }
    public static void main(String[] args) throws Exception {
        String name=args[0];
        try(var in=new DataInputStream(new BufferedInputStream(new FileInputStream("data/"+name+".bin")))) {
            var tr=read(in);
            var val=read(in);
            var all=new ArrayList<>(tr);
            all.addAll(val);
            Predictor fit=(u,y)->new double[u.length];
            Predictor full=fit;
            if(name.equals("silver")) {
                var t=tr.getFirst();
                var v=val.getFirst();
                var both=new Series(concat(t.input(),v.input()),concat(t.output(),v.output()));
                all.clear(); all.add(both);
                var menu=new ArrayList<PolynomialFeedback.Shape>();
                for(int[] pair:new int[][]{{2,2},{2,4},{3,4},{3,8},{4,4},{6,8},{12,8}})
                    for(int d=1;d<=3;d++) for(boolean cubic:new boolean[]{false,true})
                        menu.add(new PolynomialFeedback.Shape(pair[0],pair[1],d,cubic));
                var r=PolynomialFeedbackSelection.select(both.input(),both.output(),48000,50,menu,.05,
                    PolynomialFeedbackRefinement.Options.defaults()).orElseThrow();
                fit=(r.refinementSelected()?r.fittingRefinement().model():r.initialSelection().fitted())::simulate;
                full=r.refitted()::simulate;
                System.out.println("V2 "+r.refitted().shape()+" "+r.validationRmse()+" "+Arrays.toString(r.refitted().coefficients()));
            }
            var budget=new Budget(50,65062,24,12);
            var models=new LinkedHashMap<String,Predictor>();
            if(name.equals("silver")) models.put("v2",full);
            for(var arm:Library.values()){
                long start=System.nanoTime();
                var r=DynamicResidualSearch.select(fit,tr,val,budget,arm).orElseThrow();
                var selected=DynamicResidualSearch.refit(full,all,budget,r.model()).orElseThrow();
                System.out.println("FREEZE "+arm+" "+r+" variant="+selected.variant()+" weights="+Arrays.toString(selected.weights())+
                  " filter="+Arrays.toString(selected.filter())+" seconds="+(System.nanoTime()-start)*1e-9);
                models.put(arm.name(),selected);
            }
            var tests=read(in);
            for(var entry:models.entrySet()) for(int i=0;i<tests.size();i++)
                System.out.println("TEST "+name+" "+entry.getKey()+" "+i+" "+rmse(entry.getValue(),tests.get(i)));
        }
    }
}
