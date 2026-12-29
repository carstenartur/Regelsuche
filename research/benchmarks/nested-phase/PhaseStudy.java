import de.regelsuche.math.algorithms.scientific.*;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Paired external prediction study. Scoring data are read after both methods return. */
public class PhaseStudy {
    record Data(double[][] x, double[] y) {}

    static Data read(String path) throws IOException {
        var file = Path.of(path);
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            int n = in.readInt(), d = in.readInt();
            if (n < 1 || n > 1024 || d < 1 || d > 8 || Files.size(file) != 8L + n * (d + 1) * 8L) {
                throw new IOException("Unexpected matrix shape");
            }
            double[][] x = new double[n][d];
            double[] y = new double[n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < d; j++) x[i][j] = in.readDouble();
                y[i] = in.readDouble();
                if (!Double.isFinite(y[i])) throw new IOException("Non-finite reference");
            }
            return new Data(x, y);
        }
    }

    static boolean passes(Data data, ToDoubleFunction<double[]> f) {
        for (int i = 0; i < data.y.length; i++) {
            double v = f.applyAsDouble(data.x[i]);
            if (!Double.isFinite(v) || Math.abs(v - data.y[i]) > 1e-8 + 1e-6 * Math.abs(data.y[i])) return false;
        }
        return true;
    }

    static final java.lang.management.ThreadMXBean CPU=java.lang.management.ManagementFactory.getThreadMXBean();
    record Fit(ToDoubleFunction<double[]> f,long work,long fitting,long cpu,String status) {}

    static Fit fit(Data train,int method,boolean full) {
        var inverse=switch(method) {
            case 0 -> new AdaptiveInverseCandidates();
            case 1 -> AdaptiveInverseCandidates.dualAnchors();
            default -> AdaptiveInverseCandidates.nestedPhase();
        };
        var budget=EquationCandidateBudget.standard();
        if (!full) {
            long start=CPU.getCurrentThreadCpuTime();
            var c=new EquationCandidateContext(train.x,train.y,List.of(),budget);
            var g=inverse.generate(c,3_000_000);
            var e=g.evidence().orElseThrow();
            var proposals=g.proposals();
            return new Fit(proposals.isEmpty()?null:proposals.getFirst()::applyAsDouble,
                    e.consumedUnits(),0,CPU.getCurrentThreadCpuTime()-start,e.status());
        }
        AdaptivePortfolio p;
        try {
            p=method==0 ? AdaptivePortfolio.reversible(Learn.load(),Train.load())
                        : AdaptivePortfolio.reversible(Learn.load(),Train.load(),inverse);
        } catch(IOException ex) { throw new java.io.UncheckedIOException(ex); }
        List<EquationCandidateProvider> providers=List.of(p);
        long start=CPU.getCurrentThreadCpuTime();
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withTranslatedResponses().withStableFormulaCandidates();
        var run = ScientificEquationSearch.discoverWithEvidence(train.x, train.y, options, providers,
                EquationCandidateBudget.standard().withGenerationEvaluations(20000000),
                EquationSearchDeadline.afterMillis(30000));
        var result=run.result();
        var work=run.evidence().optionalWork().orElseThrow();
        if (result.diagnostics().stages().stream().anyMatch(stage ->
                stage.rejections().containsKey(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE)))
            throw new IllegalStateException("provider failure");
        var chosen=IntervalSelection.select(result,train.x,train.y).selected();
        return new Fit(chosen::predict,work.generationEvaluations(),work.fittingEvaluations(),
                CPU.getCurrentThreadCpuTime()-start,result.diagnostics().termination().name());
    }

    static double rmse(Data data,ToDoubleFunction<double[]> f) {
        if(f==null) return Double.POSITIVE_INFINITY;
        double norm=0;
        for(int i=0;i<data.y.length;i++) {
            double e=f.applyAsDouble(data.x[i])-data.y[i];
            if(!Double.isFinite(e)) return Double.POSITIVE_INFINITY;
            norm=Math.hypot(norm,e);
        }
        return norm/Math.sqrt(data.y.length);
    }

    static void pair(String id,Data train,java.util.function.Supplier<Data> external,boolean full,int index) {
        Fit[] fits=new Fit[3];
        for (int i=0;i<3;i++) {
            int method=(index+i)%3;
            fits[method]=fit(train,method,full);
        }
        Data test=external.get();
        System.out.print(id+"\t"+(full?"portfolio":"provider"));
        for (Fit f:fits) {
            if(f.work<0 || f.work>(full?20_000_000:3_000_000) || f.fitting<0 || f.fitting>20_000_000 || f.cpu<0)
                throw new AssertionError();
            System.out.print("\t"+(f.f!=null && passes(test,f.f))+"\t"+f.work+"\t"+f.fitting+"\t"+f.cpu+
                    "\t"+f.status+"\t"+rmse(test,f.f));
        }
        System.out.println();
    }

    static Data sample(int n,long seed,String family,double u,double v,double c) {
        var rng=new java.util.Random(seed);
        double[][] x=new double[n][2];
        double[] y=new double[n];
        for(int i=0;i<n;i++) {
            double a=2*rng.nextDouble()-1,b=2*rng.nextDouble()-1;
            x[i][0]=a;
            x[i][1]=b;
            double phase=u*a+v*b+c;
            y[i]=switch(family) {
                case "sin" -> Math.sin(phase);
                case "cos" -> Math.cos(phase);
                case "square" -> phase*phase;
                case "nested" -> Math.sin(u*a+v*Math.sin(b)+c);
                case "exp" -> Math.exp(phase/32);
                case "nested-noise" -> Math.sin(u*a+v*Math.sin(b)+c)+(n==96?1e-4*rng.nextGaussian():0);
                case "cos-tanh" -> Math.cos(u*Math.tanh(a)+v*b+c);
                case "noisy-cos" -> Math.cos(phase)+(n==96?1e-4*rng.nextGaussian():0);
                case "noise" -> Math.sin(phase)+(n==96?1e-4*rng.nextGaussian():0);
                default -> throw new IllegalArgumentException();
            };
        }
        return new Data(x,y);
    }

    public static void main(String[] args) throws IOException {
        if (!CPU.isCurrentThreadCpuTimeSupported()) throw new IllegalStateException("CPU timer unavailable");
        if (!CPU.isThreadCpuTimeEnabled()) CPU.setThreadCpuTimeEnabled(true);
        boolean full=args[0].equals("portfolio");
        int i=0;
        for(int w=0;w<9;w++) fit(sample(96,w,"cos",4,3,.1),w%3,full);
        if (args.length==1) {
            var rng=new java.util.Random(2812202619L);
            for(String family:List.of("sin","cos","square","nested","exp","noise","nested-noise","cos-tanh","noisy-cos")) {
                for(int freq:new int[]{4,12,24,36,60}) for(int draw=0;draw<8;draw++) {
                    double theta=rng.nextDouble()*2*Math.PI;
                    double u=freq*Math.cos(theta),v=freq*Math.sin(theta),c=Math.PI*(2*rng.nextDouble()-1);
                    long seed=rng.nextLong();
                    pair(family+"-"+freq+"-"+draw,sample(96,seed,family,u,v,c),
                            ()->sample(256,~seed,family,u,v,c),full,i++);
                }
            }
        } else {
            for(String id:Files.readAllLines(Path.of(args[1]))) {
                pair(id,read("panel/train/"+id+".bin"),()->{
                    try { return read("panel/test/"+id+".bin"); }
                    catch(IOException e) { throw new java.io.UncheckedIOException(e); }
                },full,i++);
            }
            if(i!=444) throw new IllegalStateException("wrong panel");
        }
    }
}
