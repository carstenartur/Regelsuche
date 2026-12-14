import de.regelsuche.discovery.scientific.ActiveEquationExperiments;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

class ActiveCancellationControl {
    public static void main(String[] args) {
        var x = new double[16][1];
        var y = new double[16];
        for (int i = 0; i < x.length; i++) { x[i][0] = i; y[i] = 2 * i + 3; }
        var offers = List.of(new ActiveEquationExperiments.Offer(new double[] {17}, 1, .01));
        var options = new ActiveEquationExperiments.Options(EquationSearchConfiguration.standard(), .05, 16, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 17);
        var calls = new AtomicInteger();
        try {
            Thread.currentThread().interrupt();
            var result = RegelsucheDiscovery.runEquationExperiment(x, y, offers, 1, options,
                    offer -> { calls.incrementAndGet(); return 37; });
            System.out.println("observation_calls=" + calls.get() + " spent=" + result.spent()
                    + " search_termination=" + result.searchHistory().getLast().termination());
            if (calls.get() != 0 || result.spent() != 0) {
                throw new AssertionError("cancelled active experiment purchased an observation");
            }
        } finally { Thread.interrupted(); }
    }
}
