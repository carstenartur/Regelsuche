package de.regelsuche.sdk.discovery.reference;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Limits;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Sample;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/** Optional local reference checks around the unchanged, source-blind polynomial recurrence search. */
public final class RecurrenceReferences {
    private RecurrenceReferences() {}

    /** All OEIS matches stream to the supplied callback, labelled with their zero-based sample position. */
    public record Sources(boolean dlmf, Optional<Path> oeisCatalog, Consumer<OeisCandidate> oeisSink) {
        public Sources {
            Objects.requireNonNull(oeisCatalog);
            Objects.requireNonNull(oeisSink);
        }

        public static Sources dlmfOnly() {
            return new Sources(true, Optional.empty(), candidate -> {});
        }
    }

    public enum Status { CONSISTENT, CONTRADICTED, NO_OBSERVATIONS, OUTSIDE_DOMAIN, LIMIT_REACHED }

    /** A forecast conditioned on a cited family and its published initial values. */
    public record Forecast(int samplePosition, long index, BigInteger value) {}

    public record DlmfCheck(DlmfRecurrenceReference reference, Status status, long compared, List<Forecast> forecasts) {
        public DlmfCheck { forecasts = List.copyOf(forecasts); }
    }

    public record OeisCandidate(int samplePosition, OeisSequenceIndex.Match match) {}
    public record OeisScan(int samplePosition, OeisSequenceIndex.Scan scan) {}

    /** Reference checks and blind inference are independent. An operator match need not identify its solution. */
    public record Report(PolynomialRecurrences.Result blind, List<DlmfCheck> priorDlmfChecks,
                         List<DlmfRecurrenceReference> matchingOperators, List<OeisScan> oeisScans) {
        public Report {
            priorDlmfChecks = List.copyOf(priorDlmfChecks);
            matchingOperators = List.copyOf(matchingOperators);
            oeisScans = List.copyOf(oeisScans);
        }
    }

    public static Report discover(List<Sample> samples, Limits limits, Sources sources) throws IOException {
        var series = List.copyOf(samples);
        Objects.requireNonNull(limits);
        Objects.requireNonNull(sources);
        var families = sources.dlmf() ? Arrays.asList(DlmfRecurrenceReference.values())
                : List.<DlmfRecurrenceReference>of();
        var checks = families.stream().map(family -> check(family, series, limits)).toList();
        var blind = PolynomialRecurrences.discover(series, limits);
        var operators = blind.model().stream().flatMap(model -> families.stream().filter(family -> family.matches(model)))
                .toList();
        var scans = new ArrayList<OeisScan>();
        if (sources.oeisCatalog().isPresent()) {
            for (int i = 0; i < series.size(); i++) {
                var sample = series.get(i);
                if (sample.terms().isEmpty()) continue;
                int position = i;
                var scan = OeisSequenceIndex.find(sources.oeisCatalog().get(), sample.terms(),
                        Optional.of(BigInteger.valueOf(sample.firstIndex())),
                        match -> sources.oeisSink().accept(new OeisCandidate(position, match)));
                scans.add(new OeisScan(i, scan));
            }
        }
        return new Report(blind, checks, operators, scans);
    }

    /** Each reference starts at its own published initial values. No data from the blind fit enter this check. */
    private static DlmfCheck check(DlmfRecurrenceReference family, List<Sample> series, Limits limits) {
        var predictions = new ArrayList<Forecast>();
        long compared = 0;
        long remaining = limits.maximumWork();
        for (int s = 0; s < series.size(); s++) {
            var sample = series.get(s);
            if (sample.terms().isEmpty()) continue;
            if (sample.firstIndex() < 0) return new DlmfCheck(family, Status.OUTSIDE_DOMAIN, compared, List.of());
            long next = (long) sample.firstIndex() + sample.terms().size();
            // One generated value per step including the next forecast, with a separate allowance per source.
            if (next + 1 > remaining || sample.parameter().abs().bitLength() > limits.maximumBits()) {
                return new DlmfCheck(family, Status.LIMIT_REACHED, compared, List.of());
            }
            remaining -= next + 1;
            BigInteger older = BigInteger.ZERO;
            BigInteger previous = BigInteger.ZERO;
            for (long n = 0; n <= next; n++) {
                BigInteger value;
                if (n == 0) value = BigInteger.ONE;
                else if (n == 1) value = family.secondValue(sample.parameter());
                else value = family.nextValue(n - 2, sample.parameter(), older, previous);
                if (value.abs().bitLength() > limits.maximumBits()) {
                    return new DlmfCheck(family, Status.LIMIT_REACHED, compared, List.of());
                }
                if (n == next) predictions.add(new Forecast(s, n, value));
                else if (n >= sample.firstIndex()) {
                    compared++;
                    if (!value.equals(sample.terms().get((int) (n - sample.firstIndex())))) {
                        return new DlmfCheck(family, Status.CONTRADICTED, compared, List.of());
                    }
                }
                older = previous;
                previous = value;
            }
        }
        return new DlmfCheck(family, compared == 0 ? Status.NO_OBSERVATIONS : Status.CONSISTENT, compared, predictions);
    }
}
