package de.regelsuche.evolution;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Independent prospective case stream. Case metadata stays outside the solving interface. */
final class MethodTransferCases {
    private MethodTransferCases() {}

    static List<PairedTacticCases.Input> panel(String seed) {
        if (!seed.matches("[0-9a-f]{40}")) throw new IllegalArgumentException("expected full public freeze SHA");
        var strata = new ArrayList<PairedTacticCases.Stratum>();
        for (int active : List.of(1, 3)) {
            for (int variant : List.of(0, 1)) {
                for (int cap : List.of(256, 512, 1024, 4096)) {
                    strata.add(new PairedTacticCases.Stratum(active, variant, cap));
                }
            }
        }
        var panel = new ArrayList<PairedTacticCases.Input>();
        for (int block = 0; block < 32; block++) {
            String prefix = seed + "/order/F/" + block + "/";
            Comparator<PairedTacticCases.Stratum> order = Comparator.comparing(s -> SchematicProofPlan.hash(
                    prefix + s.m() + "/" + s.orientation() + "/" + s.cap()));
            for (var stratum : strata.stream().sorted(order.thenComparingInt(PairedTacticCases.Stratum::m)
                    .thenComparingInt(PairedTacticCases.Stratum::orientation)
                    .thenComparingInt(PairedTacticCases.Stratum::cap)).toList()) {
                int index = panel.size();
                var active = HornerTransferCases.order(seed + "/sites/F/" + index + "/", 3).subList(0, stratum.m());
                panel.add(new PairedTacticCases.Input(PairedTacticCases.Family.A, index, stratum,
                        expression(index, stratum.orientation(), active), 31));
            }
        }
        return List.copyOf(panel);
    }

    static String expression(int index, int variant, List<Integer> active) {
        var sites = new ArrayList<String>();
        for (int j = 0; j < 3; j++) {
            String gain = j == 0 ? "(a+" + (140_001 + index) + ")" : Character.toString("abc".charAt(j));
            char reading = "efg".charAt(j), increment = "jkl".charAt(j);
            String load = "(" + reading + "+" + increment + ")";
            String term = load + "*" + gain;
            if (active.contains(j)) {
                if (variant == 0) {
                    term = reading + "*" + gain + "+" + increment + "*" + gain;
                } else {
                    char d = "stu".charAt(j), z = "vwx".charAt(j);
                    term = "(" + load + "*((" + gain + "-" + d + ")-" + z + ")+" + load + "*" + z + ")+" + load + "*" + d;
                }
            }
            sites.add("(" + term + ")");
        }
        return sites.get(2) + "*(" + sites.get(1) + "*" + sites.get(0) + "-p)-q*" + sites.get(0);
    }
}
