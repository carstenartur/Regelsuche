package de.regelsuche.math.algorithms.scientific;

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
}
