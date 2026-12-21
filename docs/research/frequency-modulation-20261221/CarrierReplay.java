import de.regelsuche.math.algorithms.scientific.*;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Fixed, calibrated, uniformly sampled observations. Only the simulator sees the modulation. */
public class CarrierReplay {
    static final double TAU=2*Math.PI;
    static final int N=512,FS=128;
    record Signal(String family,double carrier,double deviation,double phase,double frequency,double theta) {
        double modulation(double t) {
            double u=TAU*frequency*t+theta;
            return switch (family) {
                case "am" -> 0;
                case "chirp" -> t/4;
                case "exponential" -> Math.exp(.34*t)-1;
                case "complex" -> .65*Math.cos(u)+.35*Math.cos(1.71*u);
                default -> Math.cos(u);
            };
        }
        double wave(double t) {
            double w=TAU*frequency,u=w*t+theta;
            double m=switch (family) {
                case "am" -> 0;
                case "chirp" -> t*t/8;
                case "exponential" -> Math.expm1(.34*t)/.34-t;
                case "complex" -> .65*Math.sin(u)/w+.35*Math.sin(1.71*u)/(1.71*w);
                default -> Math.sin(u)/w;
            };
            double amplitude=switch (family) {
                case "am","am_fm" -> 1+.55*Math.cos(.83*w*t);
                default -> 1;
            };
            double extra=family.equals("mixture") ? .85*Math.sin(TAU*(carrier+4)*t) : 0;
            return amplitude*Math.cos(TAU*(carrier*t+deviation*m)+phase)+extra;
        }
    }
    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        var random=new Random(args.length==0?6751003:Long.parseLong(args[0]));
        System.out.println("family\trep\tprevious\tjoint\tcombined\tmodes\tunits\tfit_nmse\told_nmse");
        for (String family:new String[]{"am","chirp","exponential","sinusoidal","fast","am_fm","noisy","mixture","complex"}) {
            for (int rep=0;rep<12;rep++) {
                var s=new Signal(family,random.nextDouble(20,29),random.nextDouble(2,5),
                    random.nextDouble(0,TAU),family.equals("fast")?random.nextDouble(2.2,2.85):random.nextDouble(.53,1.52),
                    random.nextDouble(0,TAU));
                double[] y=new double[N];
                for (int i=0;i<N;i++) y[i]=s.wave((double)i/FS)+(family.equals("noisy")?.1*random.nextGaussian():0);
                var old=ModulationLawSearch.estimate(y,FS,ModulationLawSearch.Method.COMBINED);
                double[][] time=new double[N][1];
                for (int i=0;i<N;i++) time[i][0]=(double)i/FS;
                var c=new EquationCandidateContext(time,y,List.of(),EquationCandidateBudget.standard());
                var next=new FrequencyModulationCandidates().reconstruct(c,4000000,EquationSearchDeadline.unlimited());
                double a=0,b=0;
                for (int i=N;i<N+FS;i++) {
                    double t=(double)i/FS;
                    double v=old.law().modulation(t,s.carrier,s.deviation)-s.modulation(t);
                    double w=next.isEmpty()?Double.POSITIVE_INFINITY:
                        next.get().channels().getFirst().modulation(new double[]{t},s.carrier,s.deviation)-s.modulation(t);
                    a+=v*v;
                    b+=w*w;
                }
                double error=next.isPresent()?next.get().fittingNmse():Double.POSITIVE_INFINITY;
                boolean use=error<old.waveformNmse();
                System.out.printf("%s\t%d\t%.10g\t%.10g\t%.10g\t%d\t%d\t%.10g\t%.10g%n",
                        family,rep,Math.sqrt(a/FS),Math.sqrt(b/FS),Math.sqrt((use?b:a)/FS),
                        next.isPresent()?next.get().channels().size():0,next.isPresent()?next.get().work():0,error,old.waveformNmse());
            }
        }
        if (System.out.checkError()) throw new IllegalStateException("output");
    }
}
