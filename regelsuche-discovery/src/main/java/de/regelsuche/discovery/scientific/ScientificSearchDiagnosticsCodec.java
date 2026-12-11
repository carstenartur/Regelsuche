package de.regelsuche.discovery.scientific;

import static de.regelsuche.discovery.scientific.ScientificSearchReportCodec.bounded;
import static de.regelsuche.discovery.scientific.ScientificSearchReportCodec.readText;
import static de.regelsuche.discovery.scientific.ScientificSearchReportCodec.writeText;

import de.regelsuche.math.algorithms.scientific.EquationGenerationEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

/** Bounded canonical diagnostics transport; maps and reasons are written in lexical order. */
final class ScientificSearchDiagnosticsCodec {
    private ScientificSearchDiagnosticsCodec() {}

    static void write(DataOutputStream out, EquationSearchEvidence search,
                      EquationProviderConfiguration configuration) throws IOException {
        writeText(out, search.termination().name());
        out.writeLong(search.elapsedNanos());
        out.writeBoolean(search.configuration().isPresent());
        out.writeBoolean(search.optionalWork().isPresent());
        if (search.optionalWork().isPresent()) {
            var work = search.optionalWork().orElseThrow();
            writeText(out, new EquationProviderConfiguration(configuration.provider(), configuration.limits(), work.assigned()).canonical());
            out.writeInt(work.candidates());
            out.writeLong(work.fittingEvaluations());
            out.writeLong(work.generationEvaluations());
        }
        out.writeInt(bounded(search.stages().size(), 1024));
        for (var stageEvidence : search.stages()) {
            var stage = stageEvidence.diagnostics();
            writeText(out, stage.generator()); out.writeInt(stage.level());
            out.writeLong(stage.proposed()); out.writeLong(stage.refits()); out.writeLong(stage.accepted());
            out.writeLong(stage.elapsedNanos()); out.writeLong(stage.evaluations()); out.writeLong(stageEvidence.validationPredictions());
            var rejections = new TreeMap<String, Long>();
            stage.rejections().forEach((key, value) -> rejections.put(key.name(), value));
            writeMap(out, rejections);
        }
        out.writeInt(bounded(search.generations().size(), 16));
        for (var generation : search.generations()) {
            writeText(out, generation.provider()); writeText(out, generation.implementation());
            writeText(out, generation.status()); writeText(out, generation.unit());
            out.writeLong(generation.assignedUnits()); out.writeLong(generation.consumedUnits());
            writeMap(out, generation.limits()); writeMap(out, generation.counters());
            out.writeInt(generation.limitReasons().size());
            for (String reason : new TreeSet<>(generation.limitReasons())) writeText(out, reason);
        }
    }

    static EquationSearchEvidence read(DataInputStream in, EquationProviderConfiguration configuration) throws IOException {
        var termination = EquationSearchDiagnostics.Termination.valueOf(readText(in));
        long elapsed = in.readLong();
        var identity = in.readBoolean() ? Optional.of(configuration.canonical()) : Optional.<String>empty();
        Optional<EquationSearchEvidence.Work> work = Optional.empty();
        if (in.readBoolean()) {
            var assigned = EquationProviderConfiguration.parse(readText(in)).budget();
            work = Optional.of(new EquationSearchEvidence.Work(assigned, in.readInt(), in.readLong(), in.readLong()));
        }
        int count = bounded(in.readInt(), 1024);
        var stages = new ArrayList<EquationSearchEvidence.Stage>(count);
        for (int i = 0; i < count; i++) {
            String generator = readText(in);
            int level = in.readInt();
            long proposed = in.readLong(), refits = in.readLong(), accepted = in.readLong();
            long nanos = in.readLong(), evaluations = in.readLong(), predictions = in.readLong();
            var rejections = new EnumMap<EquationSearchDiagnostics.Rejection, Long>(EquationSearchDiagnostics.Rejection.class);
            readMap(in).forEach((key, value) -> rejections.put(EquationSearchDiagnostics.Rejection.valueOf(key), value));
            stages.add(new EquationSearchEvidence.Stage(new EquationSearchDiagnostics.Stage(generator, level, proposed, refits, accepted, rejections,
                    nanos, evaluations), predictions));
        }
        count = bounded(in.readInt(), 16);
        var generations = new ArrayList<EquationGenerationEvidence>(count);
        for (int i = 0; i < count; i++) {
            String provider = readText(in), implementation = readText(in), status = readText(in), unit = readText(in);
            long assigned = in.readLong(), consumed = in.readLong();
            var limits = readMap(in);
            var counters = readMap(in);
            int reasons = bounded(in.readInt(), 32);
            var limitReasons = new TreeSet<String>();
            for (int j = 0; j < reasons; j++) {
                if (!limitReasons.add(readText(in))) throw new IllegalArgumentException("duplicate generation limit reason");
            }
            generations.add(new EquationGenerationEvidence(provider, implementation, status, unit, assigned, consumed,
                    limits, counters, limitReasons));
        }
        return new EquationSearchEvidence(stages, termination, elapsed, generations, work, identity);
    }

    private static void writeMap(DataOutputStream out, Map<String, Long> values) throws IOException {
        out.writeInt(bounded(values.size(), 64));
        for (var entry : new TreeMap<>(values).entrySet()) { writeText(out, entry.getKey()); out.writeLong(entry.getValue()); }
    }

    private static Map<String, Long> readMap(DataInputStream in) throws IOException {
        int count = bounded(in.readInt(), 64);
        var values = new LinkedHashMap<String, Long>();
        for (int i = 0; i < count; i++) {
            if (values.putIfAbsent(readText(in), in.readLong()) != null) {
                throw new IllegalArgumentException("duplicate scientific report field");
            }
        }
        return values;
    }
}
