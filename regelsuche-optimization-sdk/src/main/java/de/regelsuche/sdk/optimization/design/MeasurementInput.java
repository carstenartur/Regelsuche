package de.regelsuche.sdk.optimization.design;

import de.regelsuche.math.algorithms.design.MeasurementDesign;
import de.regelsuche.math.algorithms.design.PhotometricDesign;
import de.regelsuche.scalar.ExactRational;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** UTF-8 tabular interchange for measurement producers. Empty baseline is a valid common group. */
final class MeasurementInput {
    private MeasurementInput() {}
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private static List<String[]> read(String file, String... required) throws IOException {
        byte[] bytes;
        try (var input = Files.newInputStream(Path.of(file))) { bytes = input.readNBytes(MAX_BYTES + 1); }
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("INPUT_EXCEEDS_4_MIB");
        var data = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        var rows = new ArrayList<String[]>();
        int width = 0;
        long cells = 0;
        for (var line : (Iterable<String>) data.lines()::iterator) {
            if (line.isEmpty()) throw new IllegalArgumentException("EMPTY_TABLE_ROW");
            var values = line.split("\t", -1);
            if (rows.isEmpty()) {
                width = values.length;
                if (width < required.length || !Arrays.equals(required, Arrays.copyOf(values, required.length)))
                    throw new IllegalArgumentException("EXPECTED_HEADER " + String.join(" ", required));
            }
            cells += width;
            if (values.length != width || cells > 1_000_000) throw new IllegalArgumentException("INVALID_TABLE_SIZE");
            rows.add(values);
        }
        if (rows.size() < 2) throw new IllegalArgumentException("NO_DATA_ROWS");
        return rows;
    }

    static MeasurementDesign.Table table(String path) throws IOException {
        var rows = read(path, "id", "class", "baseline");
        var probes = Arrays.stream(rows.getFirst()).skip(3).map(v -> new MeasurementDesign.Probe(v, 1)).toList();
        var states = new ArrayList<MeasurementDesign.State>();
        for (var r : rows.subList(1, rows.size())) states.add(new MeasurementDesign.State(r[0], r[1], r[2],
            Arrays.stream(r).skip(3).map(ExactRational::parse).toList()));
        return new MeasurementDesign.Table(probes, states);
    }

    static List<PhotometricDesign.Light> lights(String path) throws IOException {
        var rows = read(path, "id", "x", "y", "z");
        if (rows.getFirst().length != 4) throw new IllegalArgumentException("EXPECTED_FOUR_LIGHT_COLUMNS");
        var lights = new ArrayList<PhotometricDesign.Light>();
        var ids = new java.util.HashSet<String>();
        for (var r : rows.subList(1, rows.size())) {
            if (r[0].contains("=") || !ids.add(r[0])) throw new IllegalArgumentException("INVALID_LIGHT_ID");
            lights.add(new PhotometricDesign.Light(r[0], ExactRational.parse(r[1]), ExactRational.parse(r[2]), ExactRational.parse(r[3])));
        }
        return List.copyOf(lights);
    }
}
