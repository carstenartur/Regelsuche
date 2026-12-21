import de.regelsuche.math.algorithms.scientific.ModulationLawSearch;
import java.util.Locale;
import java.util.Random;

/** Fixed, calibrated, uniformly sampled observations. Only the simulator sees the modulation. */
public class FmRun {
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
        var random=new Random(args.length==0?13661771:args[0].equals("blind")?6751003:901246312);
        System.out.println("family\trep\tmethod\tfit_hz\texternal_hz\texternal_modulation\tmodel\tleaves\tfft\twave_nmse\tcarrier\tdeviation\tfm\ttheta\tformula");
        for (String family:new String[]{"am","chirp","exponential","sinusoidal","fast","am_fm","noisy","mixture","complex"}) {
            for (int rep=0;rep<12;rep++) {
                var s=new Signal(family,random.nextDouble(20,29),random.nextDouble(2,5),
                    random.nextDouble(0,TAU),family.equals("fast")?random.nextDouble(2.2,2.85):random.nextDouble(.53,1.52),
                    random.nextDouble(0,TAU));
                double[] y=new double[N];
                for (int i=0;i<N;i++) y[i]=s.wave((double)i/FS)+(family.equals("noisy")?.1*random.nextGaussian():0);
                for (var method:ModulationLawSearch.Method.values()) {
                    try {
                        var r=ModulationLawSearch.estimate(y,FS,method);
                        double inside=0,outside=0;
                        for (int i=0;i<N+FS;i++) {
                            double t=(double)i/FS;
                            double delta=r.law().modulation(t,s.carrier,s.deviation)-s.modulation(t);
                            if (i<N) inside+=delta*delta;
                            else outside+=delta*delta;
                        }
                        System.out.printf("%s\t%d\t%s\t%.10g\t%.10g\t%.10g\t%s\t%d\t%d\t%.10g\t%.10g\t%.10g\t%.10g\t%.10g\t%s%n",
                            family,rep,method,Math.sqrt(inside/N)*s.deviation,Math.sqrt(outside/FS)*s.deviation,
                            Math.sqrt(outside/FS),r.law().family(),r.trace().size(),r.transforms(),r.waveformNmse(),
                            s.carrier,s.deviation,s.frequency,s.theta,r.law().formula().expression());
                    } catch (IllegalArgumentException ex) {
                        System.out.printf("%s\t%d\t%s\tInfinity\tInfinity\tInfinity\tREJECTED\t0\t0\tInfinity\t%s\t%s\t%s\t%s\t%s%n",
                            family,rep,method,s.carrier,s.deviation,s.frequency,s.theta,ex.getMessage());
                    }
                }
            }
        }
        if (System.out.checkError()) throw new IllegalStateException("output");
    }
}
