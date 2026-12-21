package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

/** A bounded view of a complete ranking. No refits or additional validation observations. */
public record FamilyShortlist(List<RankedEquation> entries, RankedEquation selected, int eligibleFamilies) {
    public FamilyShortlist {
        entries=List.copyOf(entries);
        if (!entries.contains(selected) || eligibleFamilies<1) throw new IllegalArgumentException("selection");
    }

    private static double loss(RankedEquation r) {
        double value=Math.sqrt(Math.max(r.edgeNmse(),r.interiorNmse()));
        return Double.isFinite(value) ? value : Double.POSITIVE_INFINITY;
    }

    public static FamilyShortlist from(EquationSearchResult result) {
        return select(result.parsimonious().or(result::best).orElseThrow(),result.ranked());
    }

    static FamilyShortlist select(RankedEquation incumbent,List<RankedEquation> ranked) {
        double bound=Math.max(1e-10,4*loss(incumbent));
        var groups=new LinkedHashMap<String,List<RankedEquation>>();
        var seen=new HashSet<String>();
        var candidates=new ArrayList<RankedEquation>();
        candidates.add(incumbent);
        for (var r:ranked) if (Double.isFinite(loss(r)) && loss(r)<=bound) candidates.add(r);
        candidates.sort(Comparator.comparingDouble(FamilyShortlist::loss));
        for (var r:candidates) if (seen.add(r.model().expression())) {
            groups.computeIfAbsent(r.model().family(),key->new ArrayList<>()).add(r);
        }
        // Protect the incumbent and the validation minimum before assigning family quotas.
        var out=new ArrayList<RankedEquation>();
        out.add(incumbent);
        int limit=Math.min(32,Math.max(12,2*groups.size()+1));
        for (int pass=0;out.size()<limit;pass++) {
            boolean found=false;
            for (var family:groups.values()) {
                if (pass>=family.size()) continue;
                found=true;
                var r=family.get(pass);
                if (r!=incumbent) out.add(r);
                if (out.size()==limit) break;
            }
            if (!found) break;
        }
        var best=loss(incumbent)<=1e-12 ? incumbent : candidates.getFirst();
        return new FamilyShortlist(out,best,groups.size());
    }
}
