package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;

public final class Train {
    static double[][] read(Path path) throws java.io.IOException {
        return Files.readAllLines(path).stream().map(line -> Arrays.stream(line.split(","))
                .mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
    }

    public static void main(String[] args) throws java.io.IOException {
        var examples = new ArrayList<TransferLibrary.Example>();
        try (var files = Files.list(Path.of(args[0]))) {
            for (var f : files.sorted().toList()) {
                String name = f.getFileName().toString().replace(".csv","");
                var rows = read(f);
                int p = rows[0].length - 1;
                double[][] x = Arrays.stream(rows).map(r -> Arrays.copyOf(r, p)).toArray(double[][]::new);
                double[] y = Arrays.stream(rows).mapToDouble(r -> r[p]).toArray();
                var program = Files.readString(Path.of(args[1],name+".search"));
                examples.add(new TransferLibrary.Example(name,program,x,y));
            }
        }
        if (examples.size()!=59) throw new AssertionError();
        var library = TransferLibrary.learn(examples);
        String text = library.serialize();
        if (!TransferLibrary.parse(text).serialize().equals(text)) throw new AssertionError();
        Files.writeString(Path.of("library.tsv"),text);
    }
}
