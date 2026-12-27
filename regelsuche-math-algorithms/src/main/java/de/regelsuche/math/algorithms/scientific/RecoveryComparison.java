package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.math.BigDecimal;
import java.util.List;
import java.util.HashSet;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Offline, task-paired evaluation only. Never expose outcomes to candidate generation. */
public final class RecoveryComparison {
    private RecoveryComparison() {}
    public record Outcome(boolean symbolic, boolean numeric) {}
    public record Delta(Set<String> gained, Set<String> lost, Set<String> numericOnly,
                        Set<String> symbolicOnly, int both, int neither) {
        public Delta {
            gained=Set.copyOf(gained);
            lost=Set.copyOf(lost);
            numericOnly=Set.copyOf(numericOnly);
            symbolicOnly=Set.copyOf(symbolicOnly);
        }
    }

    /** Partition the new results and compare symbolic recovery on the same identifiers. */
    public static Delta compare(Map<String,Outcome> control, Map<String,Outcome> candidate) {
        if (!control.keySet().equals(candidate.keySet()))
            throw new IllegalArgumentException("Expected identical task identifiers");
        var gained=new TreeSet<String>();
        var lost=new TreeSet<String>();
        var numericOnly=new TreeSet<String>();
        var symbolicOnly=new TreeSet<String>();
        int both=0,neither=0;
        for(var e:candidate.entrySet()) {
            var id=e.getKey();
            var old=control.get(id);
            var now=e.getValue();
            if (old.symbolic!=now.symbolic) (now.symbolic?gained:lost).add(id);
            if (now.symbolic!=now.numeric) (now.numeric?numericOnly:symbolicOnly).add(id);
            else if(now.symbolic) both++;
            else neither++;
        }
        return new Delta(gained,lost,numericOnly,symbolicOnly,both,neither);
    }

    /** Post-evaluation only. Classifies evidence, not a causal proof of search failure. */
    public static final class RecoveryDiagnosis {
        private RecoveryDiagnosis() {}
        public enum Category {
            SYMBOLIC_IDENTITY, CONDITIONAL_IDENTITY, OFFSET_OR_SCALE, COUNTEREXAMPLE,
            NUMERIC_ONLY, SPARSE_SUPPORT, NOISY_RESIDUAL, TRAIN_ONLY, MISSING_AXIS, MISSING_OPERATOR, CONSTANT_MODEL, RESIDUAL
        }
        public record Evidence(Category category,int distinctRows,int constantAxes) {}
        private static java.util.Set<String> tokens(String text,String pattern) {
            var result=new HashSet<String>();
            var matcher=java.util.regex.Pattern.compile(pattern).matcher(text);
            while(matcher.find())result.add(matcher.group());
            return result;
        }
        private static Category structural(String reference,String model) {
            var axes=tokens(model,"x_[0-9]+");
            if(axes.isEmpty())return Category.CONSTANT_MODEL;
            if(!axes.containsAll(tokens(reference,"x_[0-9]+")))return Category.MISSING_AXIS;
            String functions="[a-zA-Z]+(?=\\()";
            if(!tokens(model,functions).containsAll(tokens(reference,functions)))return Category.MISSING_OPERATOR;
            return Category.RESIDUAL;
        }
        public static Evidence classify(double[][] x,boolean noisy,boolean numeric,boolean fitted,String audit,String reference,String model) {
            var unique=new HashSet<List<Double>>();
            for(var row:x)unique.add(Arrays.stream(row).boxed().toList());
            int constant=0;
            for(int j=0;j<x[0].length;j++) {
                int k=j;
                if(Arrays.stream(x).allMatch(row->row[k]==x[0][k]))constant++;
            }
            Category category=switch(audit) {
                case "real-identical" -> Category.SYMBOLIC_IDENTITY;
                case "conditional-identical" -> Category.CONDITIONAL_IDENTITY;
                case "real-offset","conditional-offset","real-scale","conditional-scale" -> Category.OFFSET_OR_SCALE;
                case "counterexample" -> Category.COUNTEREXAMPLE;
                case "-" -> numeric?Category.NUMERIC_ONLY:
                    unique.size()<=x[0].length+2 || constant>0?Category.SPARSE_SUPPORT:
                    fitted?Category.TRAIN_ONLY:noisy?Category.NOISY_RESIDUAL:structural(reference,model);
                default -> throw new IllegalArgumentException(audit);
            };
            return new Evidence(category,unique.size(),constant);
        }
    }

    /**
     * Independent, offline falsification of constant difference or non-zero scale.
     * The caller supplies enclosing bounds for each observation, never rounded point
     * estimates. A nonempty intersection does not establish symbolic equivalence.
     */
    public static final class RecoveryIntervalAudit {
        public record Bounds(BigDecimal low,BigDecimal high) {
            public Bounds {
                Objects.requireNonNull(low);
                Objects.requireNonNull(high);
                if(low.compareTo(high)>0)throw new IllegalArgumentException("Reversed bounds");
            }
        }

        private static final class Intersection {
            BigDecimal low,high;
            void add(Bounds b) {
                low=low==null?b.low:low.max(b.low);
                high=high==null?b.high:high.min(b.high);
            }
            boolean empty(){return low!=null && low.compareTo(high)>0;}
            boolean onlyZero(){return low!=null && low.signum()==0 && high.signum()==0;}
        }

        private final Intersection difference=new Intersection();
        private final Intersection scale=new Intersection();
        private boolean impossibleRatio;
        private int count;

        public void observe(Bounds offset,Bounds ratio) {
            observeDifference(offset);
            scale.add(Objects.requireNonNull(ratio));
        }

        /** The denominator interval crosses zero, leaving the ratio undetermined. */
        public void observeDifference(Bounds offset) {
            difference.add(Objects.requireNonNull(offset));
            count++;
        }

        /** Use only if exactly one value is certified zero and the other excludes zero. */
        public void observeZeroMismatch(Bounds offset) {
            observeDifference(offset);
            impossibleRatio=true;
        }

        public int count(){return count;}
        public boolean excludesOffset(){return difference.empty();}
        public boolean excludesScale(){return impossibleRatio || scale.empty() || scale.onlyZero();}
        public boolean disproved(){return excludesOffset() && excludesScale();}
    }
}
