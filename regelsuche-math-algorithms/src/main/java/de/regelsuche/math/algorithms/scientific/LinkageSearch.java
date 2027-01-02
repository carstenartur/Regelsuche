package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Reusable distribution over binary compositions of univariate transforms. */
public final class LinkageSearch {
    public record Proposal(ScientificFormula formula,String stage,double probability) {}
    private record Rule(int left,int join,int right) {
        int gene(int i) { return i==0 ? left : i==1 ? join : right; }
        Rule mix(Rule donor,int mask) {
            return new Rule((mask&1)==0?left:donor.left,(mask&2)==0?join:donor.join,
                    (mask&4)==0?right:donor.right);
        }
    }
    private static final Op[] JOIN={Op.ADD,Op.SUBTRACT,Op.MULTIPLY,Op.DIVIDE};
    private final HashMap<Rule,Integer> counts=new HashMap<>();
    private final List<Rule> grammar;
    private final int samples;
    private final int block;

    /** Train on supplied solved examples or a reproducible synthetic corpus. */
    public LinkageSearch(int examples,long seed) {
        this(generate(examples,seed));
    }

    private static List<ScientificFormula> generate(int examples,long seed) {
        if (examples<1 || examples>100000) throw new IllegalArgumentException("examples");
        var random=new java.util.SplittableRandom(seed);
        var corpus=new ArrayList<ScientificFormula>();
        for (int i=0;i<examples;i++) {
            int l=random.nextInt(12)%9,j=random.nextInt(4);
            int r=random.nextInt(4)==0 ? l : random.nextInt(12)%9;
            var rule=new Rule(l,j,r);
            var f=build(rule,0,1).multiply(literal(random.nextInt(1,10))).add(literal(random.nextDouble()));
            if (Double.isFinite(f.applyAsDouble(new double[]{1.2,2.1}))) corpus.add(f);
        }
        return corpus;
    }

    public LinkageSearch(List<ScientificFormula> corpus) {
        var genes=new ArrayList<Rule>();
        for (var f:corpus) mine(f.tree(),genes);
        if (genes.isEmpty()) throw new IllegalArgumentException("no supported productions");
        samples=genes.size();
        for (var gene:genes) counts.merge(gene,1,Integer::sum);
        block=link(genes);
        grammar=counts.keySet().stream().sorted(Comparator.<Rule>comparingInt(counts::get).reversed()
                .thenComparingInt(Rule::left).thenComparingInt(Rule::join).thenComparingInt(Rule::right)).toList();
    }

    private static int classify(de.regelsuche.ast.Expr tree) {
        if (tree instanceof de.regelsuche.ast.VariableExpr) return 0;
        if (!(tree instanceof de.regelsuche.ast.FunctionExpr f) || isLiteral(f)) return -1;
        if (operation(f)==Op.DIVIDE && f.argument() instanceof de.regelsuche.ast.FunctionExpr n
                && isLiteral(n) && literalValue(n)==1
                && f.arguments().get(1) instanceof de.regelsuche.ast.VariableExpr) return 7;
        if (operation(f)==Op.SIN && f.argument() instanceof de.regelsuche.ast.FunctionExpr g &&
                !isLiteral(g) && operation(g)==Op.LOG && g.argument() instanceof de.regelsuche.ast.VariableExpr) return 8;
        if (!(f.argument() instanceof de.regelsuche.ast.VariableExpr)) return -1;
        return switch(operation(f)) {
            case MULTIPLY -> f.argument().equals(f.arguments().get(1)) ? 1 : -1;
            case SQRT -> 2; case LOG -> 3; case SIN -> 4; case COS -> 5; case EXP -> 6;
            default -> -1;
        };
    }

    private static void mine(de.regelsuche.ast.Expr tree,List<Rule> genes) {
        if (!(tree instanceof de.regelsuche.ast.FunctionExpr f) || isLiteral(f)) return;
        if (f.arguments().size()==2) {
            int l=classify(f.argument()),r=classify(f.arguments().get(1));
            if (l>=0 && r>=0) for (int j=0;j<JOIN.length;j++) if (operation(f)==JOIN[j]) {
                genes.add(new Rule(l,j,r));
                return;
            }
        }
        for (var child:f.arguments()) mine(child,genes);
    }

    // First agglomerative merge of a three-locus linkage tree. The root
    // transfers the full production, singleton moves mutate one branch.
    private static int link(List<Rule> population) {
        double largest=-1;
        int mask=0;
        for (int i=0;i<3;i++) for (int j=i+1;j<3;j++) {
            int[] a=new int[9],b=new int[9],pair=new int[81];
            for (var r:population) {
                a[r.gene(i)]++;
                b[r.gene(j)]++;
                pair[9*r.gene(i)+r.gene(j)]++;
            }
            double mi=0;
            for (int k=0;k<pair.length;k++) if (pair[k]>0)
                mi+=pair[k]*Math.log((double)pair[k]*population.size()/a[k/9]/b[k%9]);
            if (mi>largest) { largest=mi; mask=(1<<i)|(1<<j); }
        }
        return mask;
    }

    int productionCount() { return grammar.size(); }
    int linkedMask() { return block; }

    private static ScientificFormula branch(int k,int j) {
        var t=input(j);
        return switch(k) {
            case 0 -> t;
            case 1 -> t.multiply(t);
            case 2 -> t.sqrt();
            case 3 -> t.log();
            case 4 -> t.sin();
            case 5 -> t.cos();
            case 6 -> t.exp();
            case 7 -> literal(1).divide(t);
            default -> t.log().sin();
        };
    }

    private static ScientificFormula build(Rule rule,int j,int k) {
        return branch(rule.left,j).binary(JOIN[rule.join],branch(rule.right,k));
    }

    public Proposal propose(double[][] x,double[] y,double[] prior,EquationSearchDeadline limit) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (x.length<10 || x.length>256 || limit.stopRequested()) return null;
        EquationCandidateContext.checkObservations(x,y);
        double max=0,min=Double.POSITIVE_INFINITY,peak=Double.NEGATIVE_INFINITY,error=0;
        for (int i=0;i<y.length;i++) {
            if (!Double.isFinite(prior[i])) return null;
            min=Math.min(min,y[i]);
            peak=Math.max(peak,y[i]);
            max=Math.max(max,Math.abs(y[i]));
            error=Math.max(error,Math.abs(prior[i]-y[i]));
        }
        if (!(peak>min) || error<=1e-10*max || !Double.isFinite(peak-min)) return null;
        var run=new Run(x,y,prior,limit,peak-min);
        return run.search();
    }

    private record Fit(ScientificFormula f,String stage,double score,double loss) {}
    private final class Run {
        final double[][] x;
        final double[] y,prior,lo,hi;
        final EquationSearchDeadline limit;
        final double range;
        final ArrayList<Fit> fits=new ArrayList<>();
        double variance,oldLoss;
        Run(double[][] x,double[] y,double[] prior,EquationSearchDeadline limit,double range) {
            this.x=x;this.y=y;this.prior=prior;this.limit=limit;this.range=range;
            lo=x[0].clone();hi=lo.clone();
            for (int i=0;i<x.length;i++) {
                double e=(prior[i]-y[i])/range;
                oldLoss+=Math.min(1,e*e);
                for (int j=0;j<lo.length;j++) {
                    lo[j]=Math.min(lo[j],x[i][j]);
                    hi[j]=Math.max(hi[j],x[i][j]);
                }
            }
        }

        // Replicated measurements estimate the observation noise independently
        // of the competing fits. Unknown variance falls back to relative loss.
        Proposal search() {
            var groups=new java.util.TreeMap<double[],double[]>(Arrays::compare);
            for (int i=0;i<x.length;i++) {
                var g=groups.computeIfAbsent(x[i],key -> new double[2]);
                double v=y[i]/range,delta=v-g[0];
                g[0]+=delta/++g[1];
                variance+=delta*(v-g[0]);
            }
            int df=x.length-groups.size();
            if (df>0) variance/=df;
            boolean repeated=df>=2 && variance>1e-22 && variance<.015;
            if (repeated) {
                for (int j=0;j<lo.length;j++) if (hi[j]>lo[j] && !limit.stopRequested()) discrete(j);
            } else if (df==0 && x.length>=18 && lo.length<=4 && oldLoss/y.length<.02
                    && oldLoss/y.length>1e-14) {
                continuous();
            }
            if (fits.isEmpty()) return null;
            fits.sort(Comparator.comparingDouble(Fit::score));
            var best=fits.getFirst();
            double mass=0;
            for (var f:fits) mass+=Math.exp(best.score-f.score);
            if (mass>2.5 || !FormulaDomain.finiteOn(best.f,lo,hi)
                    || !ResolvedTerms.visible(best.f.tree(),x,n -> !limit.stopRequested())) return null;
            if (repeated) {
                if (best.loss>variance*y.length*2.7 || best.loss>Math.max(variance*y.length*1.8,oldLoss*2)) return null;
            } else if (!(best.loss<oldLoss*.9 && best.loss<1e-5*y.length)) return null;
            return new Proposal(best.f,best.stage,1/mass);
        }

        void offer(ScientificFormula f,String stage,double penalty) {
            double loss=0;
            for (int i=0;i<x.length;i++) {
                double e=(f.applyAsDouble(x[i])-y[i])/range;
                if (!Double.isFinite(e)) return;
                loss+=e*e;
                if (loss>Math.max(variance*3,1e-5)*y.length) return;
            }
            double score=(variance>0 ? .5*loss/variance : .5*y.length*Math.log(loss/y.length+1e-26))
                    +penalty+.24*f.boundedOperationCount();
            for (int i=0;i<fits.size();i++) if (fits.get(i).loss==loss) {
                if (fits.get(i).score>score) fits.set(i,new Fit(f,stage,score,loss));
                return;
            }
            fits.add(new Fit(f,stage,score,loss));
        }

        void discrete(int j) {
            if (lo[j]<0 || hi[j]>128) return;
            int levels=0;
            double[] means=new double[129];
            int[] n=new int[129];
            for (int i=0;i<x.length;i++) {
                double z=x[i][j];
                if (z!=Math.rint(z)) return;
                int k=(int)z;
                if (n[k]++==0) levels++;
                means[k]+=y[i];
            }
            if (levels<3) return;
            int top=(int)hi[j],next=top-1;
            while (n[next]==0) next--;
            double u=means[top]/n[top],v=means[next]/n[next];
            var t=input(j);
            for (int power=2;power<=16;power++) {
                if (u<=0 || v<0) break;
                double root=Math.pow(u,1.0/power);
                double a=(root-Math.pow(v,1.0/power))/(top-next);
                for (int step=-1;step<=1;step++) {
                    double m=Math.rint(a)+step,b=Math.rint(root-m*top);
                    if (m<1 || m>1000 || Math.abs(b)>1000) continue;
                    var inner=m==1?t:literal(m).multiply(t);
                    if (b!=0) inner=inner.add(literal(b));
                    offer(inner.pow(literal(power)),"power",Math.log1p(m+Math.abs(b)));
                }
            }
            // Profile independent scale and intercept for each exponential.
            for (int base=2;base<=64;base++) {
                double[] z=new double[x.length];
                double avg=0,mean=0;
                for (int i=0;i<x.length;i++) {
                    z[i]=Math.pow(base,x[i][j]-top);
                    avg+=z[i];mean+=y[i]/range;
                }
                avg/=x.length;mean/=x.length;
                double cov=0,var=0;
                for (int i=0;i<x.length;i++) {
                    cov+=(z[i]-avg)*(y[i]/range-mean);
                    var+=(z[i]-avg)*(z[i]-avg);
                }
                double m=cov/var,b=(mean-m*avg)*range;
                if (!Double.isFinite(m+b) || m==0) continue;
                double loss=0;
                for (int i=0;i<x.length;i++) {
                    double e=m*z[i]+b/range-y[i]/range;
                    loss+=e*e;
                }
                if (loss>variance*2.7*x.length) continue;
                // With a short interval, a polynomial can mimic exponential
                // growth. Reject the faster extrapolation if the simpler
                // alternative explains the data within the noise floor.
                boolean competing=false;
                for (double degree=2;degree<=16 && !competing;degree+=.125) {
                    double dot=0,norm=0;
                    for (int i=0;i<x.length;i++) {
                        z[i]=Math.pow(x[i][j]/top,degree);
                        dot+=z[i]*(y[i]/range);
                        norm+=z[i]*z[i];
                    }
                    double residual=0;
                    for (int i=0;i<x.length;i++) {
                        double e=z[i]*(dot/norm)-y[i]/range;
                        residual+=e*e;
                    }
                    competing=degree==Math.rint(degree) ? residual<loss+2*variance
                            : levels>=4 && residual+2*variance<loss;
                }
                if (competing) continue;
                double scale=m*range/Math.pow(base,top);
                if (!Double.isFinite(scale) || scale==0) continue;
                // Large scale factors need sub-unit resolution before rounding.
                if (Math.abs(scale)>32 && Math.sqrt(variance)*range/Math.pow(base,top)>.5) continue;
                var exp=literal(base).pow(t);
                var simple=approximate(scale,Math.sqrt(variance)*range/Math.pow(base,top));
                if (simple==null) continue;
                var f=simple.multiply(exp);
                double offset=0;
                for (int i=0;i<x.length;i++) offset+=y[i]-f.applyAsDouble(x[i]);
                offset/=x.length;
                if (!Double.isFinite(offset)) continue;
                double se=Math.sqrt(variance/x.length)*range;
                offer(f,"geometric",Math.log(base)+1);
                if (Math.abs(offset)>2*se && Math.abs(offset)<1e8) {
                    var c=approximate(offset,se);
                    if (c!=null) offer(f.add(c),"geometric",Math.log(base)+2);
                }
            }
        }

        ScientificFormula approximate(double value,double sigma) {
            for (int d=1;d<=32;d++) {
                double n=Math.rint(d*value);
                if (n!=0 && Math.abs(n)<1e7 && Math.abs(n/d-value)<=Math.max(2.5*sigma,1e-11*Math.abs(value)))
                    return d==1?literal(n):literal(n).divide(literal(d));
            }
            return null;
        }

        void continuous() {
            // Search a small learned population on six probes, then replay
            // complete terms. Infer a linkage block from the local elites.
            for (int j=0;j<lo.length;j++) for (int k=0;k<lo.length;k++) {
                if (limit.stopRequested()) return;
                var elite=new ArrayList<Rule>();
                var losses=new ArrayList<Double>();
                for (int n=0;n<Math.min(48,grammar.size());n++) {
                    Rule r=grammar.get(n);
                    double loss=probe(r,j,k);
                    if (!Double.isFinite(loss)) continue;
                    int at=0;
                    while (at<losses.size() && losses.get(at)<=loss) at++;
                    if (at>=8) continue;
                    elite.add(at,r);losses.add(at,loss);
                    if (elite.size()>8) {elite.removeLast();losses.removeLast();}
                    if (loss<.001) submit(r,j,k,"grammar");
                }
                if (elite.size()<2) continue;
                int local=link(elite);
                for (int i=0;i<elite.size();i++) {
                    Rule parent=elite.get(i);
                    double loss=losses.get(i);
                    for (int mask:new int[]{block,local,1,2,4}) {
                        Rule child=parent.mix(elite.get((i+1)%elite.size()),mask);
                        double test=probe(child,j,k);
                        if (test<loss) {
                            parent=child;loss=test;
                            if (test<.001) submit(child,j,k,"linked");
                        }
                    }
                }
            }
        }

        void submit(Rule rule,int j,int k,String stage) {
            var term=build(rule,j,k);
            double penalty=Math.log((samples+324.0)/(1+counts.getOrDefault(rule,0)));
            offer(term,stage,penalty);
            double uv=0,uu=0;
            for (int i=0;i<x.length;i++) {
                double z=term.applyAsDouble(x[i]);
                uv+=z*y[i];uu+=z*z;
            }
            double a=uv/uu;
            if (!Double.isFinite(a) || a==0) return;
            var coefficient=approximate(a,Math.abs(a)*.0001);
            if (coefficient==null) coefficient=literal(a);
            offer(coefficient.multiply(term),stage,penalty+2);
        }

        double probe(Rule rule,int j,int k) {
            double dot=0,norm=0,yy=0;
            for (int n=0;n<6;n++) {
                int i=n*(x.length-1)/5;
                double v=JOIN[rule.join].evaluate(value(rule.left,x[i][j]),value(rule.right,x[i][k]));
                double u=y[i]/range;
                dot+=v*u;
                norm+=v*v;
                yy+=u*u;
            }
            return Math.max(0,yy-dot*dot/norm);
        }

        double value(int op,double z) {
            return switch(op) {
                case 0 -> z; case 1 -> z*z; case 2 -> Math.sqrt(z); case 3 -> Math.log(z);
                case 4 -> Math.sin(z); case 5 -> Math.cos(z); case 6 -> Math.exp(z);
                case 7 -> 1/z; default -> Math.sin(Math.log(z));
            };
        }
    }
}
