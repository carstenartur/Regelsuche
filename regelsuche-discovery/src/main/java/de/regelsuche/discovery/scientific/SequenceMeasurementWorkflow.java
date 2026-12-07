package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.RationalRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import de.regelsuche.math.algorithms.sequence.SequenceMeasurementPlanner;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;

/** Fit an integer prefix, forecast it, and price observations against every fitted alternative. */
public final class SequenceMeasurementWorkflow {
    private SequenceMeasurementWorkflow() {}

    public record Result(SequenceDiscovery.Result portfolio, SequenceDiscovery.Forecast forecast,
                         SequenceMeasurementPlanner.Result measurement) {}

    public static Result plan(int firstIndex, List<BigInteger> prefix, int count,
                              PolynomialRecurrences.Limits recurrences, SequenceGenerators.Limits generators,
                              List<SequenceMeasurementPlanner.Query> queries, SequenceMeasurementPlanner.Limits limits) {
        var terms = List.copyOf(prefix);
        var fit = SequenceDiscovery.discover(firstIndex, terms, recurrences, generators);
        var forecast = fit.forecast(count);
        var site = new RationalRecurrences.Sample(BigInteger.ZERO, firstIndex,
                terms.stream().map(ExactRational::integer).toList());
        var alternatives = new SequenceMeasurementPlanner.Candidates(fit.recurrence().model().stream().toList(),
                fit.generators().attempts().stream().flatMap(a -> a.models().stream())
                        .map(m -> new SequenceMeasurementPlanner.SiteGenerator(0, m)).toList(), List.of());
        return new Result(fit, forecast, SequenceMeasurementPlanner.choose(List.of(site), alternatives, queries, limits));
    }
}
