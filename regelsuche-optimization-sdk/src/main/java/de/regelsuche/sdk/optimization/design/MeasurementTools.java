package de.regelsuche.sdk.optimization.design;

import de.regelsuche.math.algorithms.deletion.CoupledMarkerDesign;
import de.regelsuche.math.algorithms.design.MeasurementDesign;
import de.regelsuche.math.algorithms.design.MeasurementDesignVerifier;
import de.regelsuche.math.algorithms.design.PhotometricDesign;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Executable cross-project measurement design and event-block decoding. */
public final class MeasurementTools {
    private MeasurementTools() {}
    private static final long CANDIDATES = 200_000;
    private static final IterationLimits LIMITS = new IterationLimits(3_000_000_000L, 1_000_000, 120_000);
    private static final String USAGE = """
        table FILE MAX_COST ERROR [margin]
        av-design SIZE AUDIO_LOSS LIGHT_LOSS WORD...
        av-balanced LENGTH SIZE AUDIO_LOSS LIGHT_LOSS
        av-decode AUDIO_LOSS LIGHT_LOSS AUDIO_TRACE LIGHT_TRACE AUDIOWORD:LIGHTWORD...
        light-design FILE
        light-decode FILE ERROR ID=INTENSITY... (six distinct IDs)
        """;

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        try {
            if (args.length == 0) throw new IllegalArgumentException("COMMAND_REQUIRED");
            switch (args[0]) {
                case "--help", "help" -> out.print(USAGE);
                case "table" -> table(args, out);
                case "av-design", "av-balanced" -> designMarkers(args, out);
                case "av-decode" -> decodeMarkers(args, out);
                case "light-design" -> lightDesign(args, out);
                case "light-decode" -> lightDecode(args, out);
                default -> throw new IllegalArgumentException("UNKNOWN_COMMAND");
            }
            return 0;
        } catch (Incomplete e) {
            err.println("UNAVAILABLE\t" + e.getMessage());
            return 3;
        } catch (IllegalArgumentException | IOException | ArithmeticException e) {
            err.println("INVALID_INPUT\t" + e.getMessage());
            err.print(USAGE);
            return 2;
        }
    }

    private static void table(String[] args, PrintStream out) throws IOException {
        require(args.length == 4 || (args.length == 5 && args[4].equals("margin")));
        var table = MeasurementInput.table(args[1]);
        var goal = args.length == 5 ? MeasurementDesign.Goal.LARGEST_MARGIN : MeasurementDesign.Goal.CHEAPEST_ROBUST;
        var request = new MeasurementDesign.Request(goal, Integer.parseInt(args[2]), ExactRational.parse(args[3]));
        var report = MeasurementDesign.search(table, request, CANDIDATES, LIMITS, () -> false);
        var plan = completed(report.plan(), report.reason());
        var replay = MeasurementDesignVerifier.verify(table, request, report, CANDIDATES, LIMITS, () -> false);
        if (!replay.valid()) throw new Incomplete(replay.reason());
        out.println("status\t" + report.status());
        out.println("verification\t" + replay.reason());
        out.println("subsets\t" + report.candidates());
        out.println("cost\t" + plan.cost());
        for (int index : plan.probes()) out.println("probe\t" + table.probes().get(index).name());
        out.println("gap\t" + plan.gap().map(ExactRational::canonicalText).orElse("BASELINE_SUFFICIENT"));
        plan.worstPair().ifPresent(pair -> out.println("worstPair\t" + pair.first() + "\t" + pair.second()));
        report.fullCatalogueAlias().ifPresent(pair -> out.println("alias\t" + pair.first() + "\t" + pair.second()));
    }

    private static void designMarkers(String[] args, PrintStream out) {
        List<String> words;
        int index;
        if (args[0].equals("av-balanced")) {
            require(args.length == 5);
            words = balanced(Integer.parseInt(args[1]));
            index = 2;
        } else {
            require(args.length >= 6);
            words = Arrays.asList(args).subList(4, args.length);
            words.forEach(MeasurementTools::word);
            index = 1;
        }
        var result = CoupledMarkerDesign.search(words, Integer.parseInt(args[index]),
            ExactRational.parse(args[index + 1]), ExactRational.parse(args[index + 2]), CANDIDATES, LIMITS, () -> false);
        var plans = completed(result.optimum(), result.reason());
        out.println("codebooks\t" + plans.codebooks());
        out.println("pairings\t" + plans.pairings());
        printPlan(out, "best", plans.best());
        printPlan(out, "identical", plans.identical());
    }

    private static List<String> balanced(int length) {
        if (length < 2 || length > 16 || length % 2 != 0) throw new IllegalArgumentException("EVEN_LENGTH_2_TO_16_REQUIRED");
        var words = new ArrayList<String>();
        for (int i = 0; i < 1 << length; i++) if (Integer.bitCount(i) == length / 2)
            words.add(Integer.toBinaryString((1 << length) | i).substring(1));
        return words;
    }

    private static void printPlan(PrintStream out, String label, CoupledMarkerDesign.Plan plan) {
        out.println(label + "Success\t" + plan.success());
        for (int i = 0; i < plan.events().size(); i++) {
            var event = plan.events().get(i);
            out.println(label + "Event\t" + i + "\t" + event.audio() + ":" + event.light());
        }
    }

    private static void decodeMarkers(String[] args, PrintStream out) {
        require(args.length >= 7);
        var events = new ArrayList<CoupledMarkerDesign.Assignment>();
        for (int i = 5; i < args.length; i++) {
            var sides = args[i].split(":", -1);
            require(sides.length == 2);
            word(sides[0]); word(sides[1]);
            events.add(new CoupledMarkerDesign.Assignment(sides[0], sides[1]));
        }
        if (!args[3].matches("[01]*") || !args[4].matches("[01]*")) throw new IllegalArgumentException("NONBINARY_TRACE");
        var result = CoupledMarkerDesign.decode(events, args[3], args[4], ExactRational.parse(args[1]),
            ExactRational.parse(args[2]), LIMITS, () -> false);
        var decoding = completed(result.optimum(), result.reason());
        out.println("status\t" + (decoding.mostLikely().isEmpty() ? "IMPOSSIBLE_OBSERVATION" : "DECODED"));
        for (int event : decoding.mostLikely()) out.println("winner\t" + event);
        decoding.posteriorPerWinner().ifPresent(p -> out.println("posteriorPerWinner\t" + p));
    }

    private static void lightDesign(String[] args, PrintStream out) throws IOException {
        require(args.length == 2);
        var result = PhotometricDesign.search(MeasurementInput.lights(args[1]), CANDIDATES, LIMITS, () -> false);
        var search = completed(result.value(), result.reason());
        out.println("subsets\t" + search.subsets());
        out.println("robust\t" + search.robust());
        out.println("status\t" + (search.best().isEmpty() ? "NO_ROBUST_PLAN" : "OPTIMUM"));
        search.best().ifPresent(plan -> {
            out.println("worstInverseInfinityNorm\t" + plan.worstInverseInfinityNorm());
            for (var light : plan.lights()) out.println("light\t" + light.id());
        });
    }

    private static void lightDecode(String[] args, PrintStream out) throws IOException {
        require(args.length == 9);
        var source = MeasurementInput.lights(args[1]);
        var selected = new ArrayList<PhotometricDesign.Light>();
        var values = new ArrayList<ExactRational>();
        for (int i = 3; i < args.length; i++) {
            var pair = args[i].split("=", -1);
            require(pair.length == 2);
            selected.add(source.stream().filter(l -> l.id().equals(pair[0])).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("UNKNOWN_LIGHT " + pair[0])));
            values.add(ExactRational.parse(pair[1]));
        }
        var result = PhotometricDesign.reconstruct(selected, values, ExactRational.parse(args[2]), LIMITS, () -> false);
        var bounds = completed(result.value(), result.reason());
        out.println("status\t" + (bounds.isEmpty() ? "INCONSISTENT" : "COMPATIBLE"));
        bounds.ifPresent(b -> {
            var labels = List.of("ambient", "gx", "gy", "gz");
            for (int i = 0; i < labels.size(); i++)
                out.println(labels.get(i) + "\t" + b.lower().get(i) + "\t" + b.upper().get(i));
        });
    }

    private static void word(String value) {
        if (!value.matches("[01]+")) throw new IllegalArgumentException("ACTIVE_BINARY_WORD_REQUIRED");
    }
    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("INVALID_ARGUMENTS");
    }
    private static <T> T completed(Optional<T> value, String reason) {
        return value.orElseThrow(() -> new Incomplete(reason));
    }
    private static final class Incomplete extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Incomplete(String reason) { super(reason); }
    }
}
