package de.regelsuche.math.algorithms.scientific;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Independent, offline falsification of constant difference or non-zero scale.
 * The caller supplies enclosing bounds for each observation, never rounded point
 * estimates. A nonempty intersection does not establish symbolic equivalence.
 */
public final class RecoveryIntervalAudit {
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
