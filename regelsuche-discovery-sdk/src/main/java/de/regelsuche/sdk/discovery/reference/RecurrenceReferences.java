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

    private static DlmfCheck check(DlmfRecurrenceReference family, List<Sample> series, Limits limits) {
        var replay = family.operator().check(series, limits);
        return new DlmfCheck(family, Status.valueOf(replay.status().name()), replay.compared(),
                replay.forecasts().stream().map(f -> new Forecast(f.samplePosition(), f.index(), f.value())).toList());
    }
}
