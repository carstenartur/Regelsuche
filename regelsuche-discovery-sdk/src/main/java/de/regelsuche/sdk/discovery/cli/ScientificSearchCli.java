package de.regelsuche.sdk.discovery.cli;

import de.regelsuche.sdk.discovery.EquationSearchRequest;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class ScientificSearchCli {
    private static final Set<String> OPTIONS = Set.of("--profile", "--enable", "--disable", "--auto",
            "--cpu-ms", "--wall-ms", "--positive-real-reciprocals");
    private static final int MAX_BYTES = 8 * 1024 * 1024;

    private ScientificSearchCli() {}

    static int execute(String[] args, PrintStream out) throws IOException {
        if (args.length == 2 && "list".equals(args[1])) {
            out.println(EquationSearchRequest.catalogJson());
            return 0;
        }
        if (args.length < 3 || !"fit".equals(args[1]) || args.length % 2 == 0) {
            throw new IllegalArgumentException("scientific list | scientific fit rows.csv [--profile NAME] "
                + "[--enable A,B] [--auto C] [--disable D] [--cpu-ms N] [--wall-ms N] "
                + "[--positive-real-reciprocals true|false]");
        }
        var flags = new LinkedHashMap<String, String>();
        for (int i = 3; i < args.length; i += 2) {
            if (!OPTIONS.contains(args[i]) || flags.putIfAbsent(args[i], args[i + 1]) != null) {
                throw new IllegalArgumentException("Unknown or duplicate option " + args[i]);
            }
        }
        var request = request(flags);
        try (var stream = Files.newInputStream(Path.of(args[2]))) {
            var bytes = stream.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Dataset exceeds 8 MiB");
            var run = request.fit(new String(bytes, StandardCharsets.UTF_8), 100_000, 64);
            out.println(request.reportJson(run));
            return 0;
        }
    }

    private static EquationSearchRequest request(Map<String, String> flags) {
        var modes = new LinkedHashMap<String, String>();
        add(modes, flags.get("--enable"), "ENABLED");
        add(modes, flags.get("--disable"), "DISABLED");
        add(modes, flags.get("--auto"), "AUTO");
        var positive = flags.getOrDefault("--positive-real-reciprocals", "false");
        if (!Set.of("true", "false").contains(positive)) throw new IllegalArgumentException("Expected true or false");
        return EquationSearchRequest.parse(flags.getOrDefault("--profile", "STANDARD"), modes,
            Long.parseLong(flags.getOrDefault("--cpu-ms", "2000")),
            Long.parseLong(flags.getOrDefault("--wall-ms", "10000")), Boolean.parseBoolean(positive));
    }

    private static void add(Map<String, String> modes, String names, String mode) {
        if (names == null) return;
        for (String name : names.split(",", -1)) {
            if (modes.putIfAbsent(name, mode) != null) throw new IllegalArgumentException("Duplicate capability " + name);
        }
    }
}
