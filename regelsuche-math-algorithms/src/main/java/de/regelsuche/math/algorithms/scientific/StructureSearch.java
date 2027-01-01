package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.FunctionExpr;
import java.util.Optional;
import java.util.regex.Pattern;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Refine an incumbent by exact replay of low-complexity hypotheses. */
public final class StructureSearch {
    record Proposal(ScientificFormula formula,String stage) {}
    private final double[][] x;
    private final double[] y,lo,hi;
    private final EquationSearchDeadline deadline;

    private StructureSearch(double[][] x,double[] y,EquationSearchDeadline deadline) {
        this.x=x;
        this.y=y;
        this.deadline=deadline;
        lo=x[0].clone();
        hi=lo.clone();
        for (var row:x) for (int j=0;j<lo.length;j++) {
            lo[j]=Math.min(lo[j],row[j]);
            hi[j]=Math.max(hi[j],row[j]);
        }
    }

    /** The hint uses the SDK arithmetic syntax. Unknown constructs are skipped. */
    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] prior,String text,
                                                     EquationSearchDeadline deadline) {
        var old=ResidualSearch.propose(x,y,prior,text,deadline);
        if (old.isPresent()) return old;
        var result=find(x,y,prior,text,deadline);
        return result==null ? Optional.empty() : Optional.of(result.formula);
    }

    static Proposal find(double[][] x,double[] y,double[] prior,String text,EquationSearchDeadline deadline) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (y.length<10 || y.length>512 || deadline.stopRequested()) return null;
        int d=x[0].length;
        if (d==0 || d>MAX_INPUTS) return null;
        boolean close=true,integral=true,varies=false;
        for (int i=0;i<y.length;i++) {
            if (x[i].length!=d) throw new IllegalArgumentException("column count");
            if (!Double.isFinite(y[i]) || !Double.isFinite(prior[i])) return null;
            varies |= y[i]!=y[0];
            integral &= y[i]==Math.rint(y[i]);
            close &= Math.abs(prior[i]-y[i])<=1e-5*(1+Math.abs(y[i]));
        }
        if (!varies || !(close || integral)) return null;
        var s=new StructureSearch(x,y,deadline);
        return s.recover(text,d,close,integral);
    }

    // Undo an outer function, then fit a rational affine relation to
    // an inner transformation. Always validate on the original scale.
    private ScientificFormula composition() {
        for (int j=0;j<lo.length;j++) {
            int b=1;
            while (b<y.length && x[b][j]==x[0][j]) b++;
            if (b==y.length) continue;
            int c=b+1;
            while (c<y.length && (x[c][j]==x[b][j] || x[c][j]==x[0][j])) c++;
            if (c==y.length) continue;
            for (int outer=0;outer<3;outer++) for (int inner=0;inner<4;inner++) {
                if (deadline.stopRequested()) return null;
                var f=compose(j,b,c,outer,inner);
                if (f!=null) return f;
            }
        }
        return null;
    }

    private static double transform(int kind,double v) {
        return switch(kind) {case 0 -> Math.log(v); case 1 -> Math.exp(v); case 2 -> v*v; default -> Math.sqrt(v);};
    }

    private boolean valid(ScientificFormula f) {
        if (deadline.stopRequested()) return false;
        for (int i=0;i<y.length;i++) {
            double v=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v) || Math.abs(v-y[i])>1e-11*Math.abs(y[i])+1e-280) return false;
        }
        return FormulaDomain.finiteOn(f,lo,hi) && !deadline.stopRequested();
    }

    static ScientificFormula rational(double value) {
        var r=SmallRatio.near(value,1e-9);
        if (r!=null) return r.denominator()==1 ? literal(r.numerator())
                : literal(r.numerator()).divide(literal(r.denominator()));
        if (!Double.isFinite(value) || Math.abs(value)>1e8) return null;
        for (int k=1;k<=120;k++) {
            double n=Math.rint(value*k);
            if (n!=0 && Math.abs(n/k-value)<=1e-9*Math.abs(value))
                return k==1 ? literal(n) : literal(n).divide(literal(k));
        }
        return null;
    }

    // Constant divided differences of log |y| identify a shared factor
    // times a power of a coordinate, its square or a product of axes.
    private ScientificFormula slopes() {
        if (y[0]==0) return null;
        for (int j=0;j<lo.length;j++) for (int k=-2;k<lo.length;k++) {
            if (deadline.stopRequested()) return null;
            if (k>=0 && k<j || k==-2 && lo[j]<=0) continue;
            double slope=commonSlope(j,k);
            if (!Double.isFinite(slope)) continue;
            var f=fromSlope(j,k,slope);
            if (f!=null) return f;
        }
        return null;
    }

    private static double coordinate(double[] row,int j,int k) {
        return k==-2 ? Math.log(row[j]) : k==-1 ? row[j] : row[j]*row[k];
    }

    // All fitted literals are changed together. The caller verifies the
    // resulting expression against every measurement on its original scale.
    static ScientificFormula jointHint(double[][] x,double[] y,String text,EquationSearchDeadline deadline) {
        var search=new StructureSearch(x,y,deadline);
        for (int places=0;places<=6 && !deadline.stopRequested();places++) {
            var parser=search.new Hint(text,true,places);
            var f=parser.parse();
            if (f==null) return null;
            if (parser.adjusted>=2 && search.valid(f)) return f;
        }
        return null;
    }

    static ScientificFormula signedHint(double[][] x,double[] y,String text,EquationSearchDeadline deadline) {
        return new StructureSearch(x,y,deadline).new Hint(text,true,-1).parse();
    }

    // Only the SDK's columns, named functions and decimal literals are operands.
    private static final Pattern OPERAND=Pattern.compile("x\\p{javaDigit}+|\\p{javaLetter}+|[0-9.]+(?:[Ee][+-]?[0-9]+)?");

    private final class Hint {
        private final String text;
        private final boolean signed;
        private final int places;
        private int pos,adjusted;
        private boolean changed,composed,tiny;

        Hint(String text,boolean signed,int places) {
            this.text=text.replace(" ","").replace("**","^");
            this.signed=signed;
            this.places=places;
        }

        ScientificFormula parse() {
            try {
                var f=expression();
                return pos==text.length() && (places>=0 || !tiny) ? f : null;
            } catch (IllegalArgumentException | ArithmeticException ignored) {
                return null;
            }
        }

        private boolean take(String token) {
            if (!text.startsWith(token,pos)) return false;
            pos+=token.length();
            return true;
        }

        private ScientificFormula expression() {
            var left=product();
            while (true) {
                if (take("+")) left=left.add(product());
                else if (take("-")) left=left.subtract(product());
                else return left;
            }
        }

        private ScientificFormula product() {
            var left=power();
            while (true) {
                if (take("*")) left=left.multiply(power());
                else if (take("/")) left=left.divide(power());
                else return left;
            }
        }

        // Powers associate to the right and bind more tightly than a leading minus.
        private ScientificFormula power() {
            if (take("-")) return literal(-1).multiply(power());
            var base=operand();
            return take("^") ? base.pow(power()) : base;
        }

        private ScientificFormula group() {
            var value=expression();
            if (!take(")")) throw new IllegalArgumentException();
            return value;
        }

        private ScientificFormula operand() {
            if (take("(")) return group();
            var token=OPERAND.matcher(text).region(pos,text.length());
            if (!token.lookingAt()) throw new IllegalArgumentException();
            String name=token.group();
            pos=token.end();
            if (name.startsWith("x")) {
                int j=Integer.parseInt(name.substring(1));
                if (j>=lo.length) throw new IllegalArgumentException();
                return input(j);
            }
            if (!Character.isLetter(name.charAt(0))) return number(Double.parseDouble(name));
            if (!take("(")) throw new IllegalArgumentException();
            var arg=group();
            return switch(name) {
                case "exp" -> arg.exp();
                case "sin" -> arg.sin();
                case "cos" -> arg.cos();
                case "log" -> simplifyAbs(arg).log();
                case "sqrt" -> simplifyAbs(arg).sqrt();
                case "abs","Abs" -> arg.abs();
                default -> throw new IllegalArgumentException();
            };
        }

        private ScientificFormula simplifyAbs(ScientificFormula arg) {
            if (!(arg.tree() instanceof FunctionExpr f) || isLiteral(f) || operation(f)!=Op.ABS) return arg;
            var inner=fromPortableTree(f.argument(),lo.length);
            if (FormulaDomain.finiteOn(inner,lo,hi,0,Double.MAX_VALUE)) arg=inner;
            else if (signed && FormulaDomain.finiteOn(inner,lo,hi,-Double.MAX_VALUE,0))
                arg=literal(-1).multiply(inner);
            else return arg;
            changed=composed=true;
            return arg;
        }

        private ScientificFormula number(double v) {
            if (places>=0 && Math.abs(v)<1e7 && v!=Math.rint(v)) {
                double factor=Math.pow(10,places);
                double round=Math.rint(v*factor)/factor;
                if (round!=v && Math.abs(v-round)<1e-5*Math.max(1,Math.abs(v))) {
                    adjusted++;
                    v=round;
                }
            }
            tiny |= v!=0 && Math.abs(v)<1e-10;
            // Keep short decimal parameters, except dyadic exponents such as one half.
            boolean decimal=Math.abs(v*100000-Math.rint(v*100000))<1e-6
                    && Math.abs(v*16-Math.rint(v*16))>1e-8;
            var simple=v==Math.rint(v) || decimal ? null : rational(v);
            if (simple==null) return literal(v);
            changed=true;
            return simple;
        }
    }

    private double commonSlope(int j,int k) {
        double first=coordinate(x[0],j,k);
        double slope=Double.NaN;
        int samples=0;
        for (int i=1;i<y.length;i++) {
            double dx=coordinate(x[i],j,k)-first;
            if (dx==0) continue;
            if (y[i]==0 || Math.signum(y[i])!=Math.signum(y[0])) break;
            double v=(Math.log(Math.abs(y[i]))-Math.log(Math.abs(y[0])))/dx;
            if (!Double.isFinite(v) || v==0) break;
            if (samples==0) slope=v;
            else if (Math.abs(slope-v)>1e-7*Math.abs(slope)) break;
            if (++samples==3) break;
        }
        return samples<3 ? Double.NaN : slope;
    }

    private Proposal recover(String text,int d,boolean close,boolean integral) {
        if (close && text.length()<=320 && (text.contains("bs(") || text.indexOf('.')>=0)) {
            var parser=new Hint(text,false,-1);
            var f=parser.parse();
            if (f!=null && parser.changed && valid(f))
                return new Proposal(f,parser.composed ? "composition" : "constants");
        }
        if (d<=5 && (integral || text.contains("exp") || text.contains("**"))) {
            var f=slopes();
            if (f!=null) return new Proposal(f,"derivative");
        }
        if (d<=4 && close && (text.contains("log") || text.contains("exp") || text.contains("sqrt"))) {
            var f=composition();
            if (f!=null) return new Proposal(f,"composition");
        }
        return null;
    }

    private ScientificFormula compose(int j,int b,int c,int outer,int inner) {
        double u=transform(inner,x[0][j]),v=transform(inner,x[b][j]);
        double a=transform(outer,y[0]),slope=(transform(outer,y[b])-a)/(v-u);
        double offset=a-slope*u;
        double test=transform(outer,y[c]);
        if (!Double.isFinite(slope+offset+test) || slope==0 ||
                Math.abs(offset+slope*transform(inner,x[c][j])-test)>1e-9*(1+Math.abs(test))) return null;
        var m=rational(slope);
        var n=Math.abs(offset)<1e-10 ? literal(0) : rational(offset);
        if (m==null || n==null) return null;
        var z=input(j);
        var t=switch(inner) {
            case 0 -> z.log();
            case 1 -> z.exp();
            case 2 -> z.multiply(z);
            default -> z.sqrt();
        };
        var f=m.multiply(t).add(n);
        f=switch(outer) {case 0 -> f.exp(); case 1 -> f.log(); default -> f.sqrt();};
        return valid(f) ? f : null;
    }

    private ScientificFormula fromSlope(int j,int k,double slope) {
        ScientificFormula term;
        if (k==-2) {
            var power=rational(slope);
            if (power==null) return null;
            term=input(j).pow(power);
        } else {
            var base=rational(Math.exp(slope));
            if (base==null) return null;
            term=base.pow(k<0 ? input(j) : input(j).multiply(input(k)));
        }
        double factor=y[0]/term.applyAsDouble(x[0]);
        var c=rational(factor);
        if (c==null) return null;
        var f=Math.abs(factor-1)<1e-12 ? term : c.multiply(term);
        return valid(f) ? f : null;
    }
}
