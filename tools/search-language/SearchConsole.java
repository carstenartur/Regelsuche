import de.regelsuche.math.algorithms.scientific.FormulaLeaders;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.SearchScript;
import de.regelsuche.math.algorithms.scientific.SearchSession;
import de.regelsuche.math.algorithms.scientific.SearchTrace;
import de.regelsuche.math.algorithms.scientific.TransferLibrary;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

/** Java 25 source launcher for local search and debugging. */
public final class SearchConsole {
    private final Set<Integer> lines = new TreeSet<>();
    private final SearchTrace trace = new SearchTrace();
    private final SearchSession session;

    private SearchConsole(SearchSession session) { this.session = session; }

    public static void main(String[] args) throws IOException {
        if (args.length < 2 || args.length > 3) {
            System.err.println("SearchConsole.java plan.rsearch data.csv [library.tsv] | plan.rsearch --resume state.rsc");
            System.exit(2);
        }
        var plan = SearchScript.parse(Files.readString(Path.of(args[0])));
        SearchSession session;
        if (args[1].equals("--resume")) {
            if (args.length != 3) throw new IllegalArgumentException("Expected checkpoint file");
            var file = Path.of(args[2]);
            if (Files.size(file) > 32L * 1024 * 1024) throw new IOException("Checkpoint too large");
            session = SearchSession.restore(plan, Files.readAllBytes(file));
        } else {
            var library = args.length == 3 ? TransferLibrary.parse(Files.readString(Path.of(args[2]))) : TransferLibrary.empty();
            var rows = Files.readAllLines(Path.of(args[1]));
            double[][] x = new double[rows.size()][];
            double[] y = new double[rows.size()];
            for (int i = 0; i < rows.size(); i++) {
                double[] row = Arrays.stream(rows.get(i).split(",", -1)).mapToDouble(Double::parseDouble).toArray();
                x[i] = Arrays.copyOf(row, row.length - 1);
                y[i] = row[row.length - 1];
            }
            session = plan.debug(x, y, library);
        }
        new SearchConsole(session).prompt();
    }

    private void prompt() throws IOException {
        var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        System.out.println("step | continue | break N | vars | print NAME | trace | save PATH | finish | quit");
        while (session.next().isPresent()) {
            var i = session.next().orElseThrow();
            System.out.printf("%d %s %s [%d ms] > ", i.line(), i.target(), i.command(), session.remainingNanos()/1_000_000L);
            System.out.flush();
            String command = input.readLine();
            if (command == null || command.strip().equals("quit")) return;
            try {
                dispatch(command.strip().split("\\s+", 2));
            } catch (IllegalArgumentException | IOException e) {
                System.err.println(e.getMessage());
            }
        }
        System.out.println("return " + session.result().orElseThrow().expression());
    }

    private void dispatch(String[] words) throws IOException {
        String arg = words.length > 1 ? words[1] : "";
        switch (words[0]) {
            case "step", "" -> advance();
            case "continue" -> {
                do {
                    if (advance().equals("breakpoint")) break;
                } while (session.next().isPresent() && !lines.contains(session.next().orElseThrow().line()));
            }
            case "break" -> {
                int n = Integer.parseInt(arg);
                if (!lines.add(n)) lines.remove(n);
                System.out.println(lines);
            }
            case "print" -> show(arg);
            case "vars" -> session.names().forEach(this::show);
            case "trace" -> trace.events().forEach(System.out::println);
            case "save" -> {
                Files.write(Path.of(arg), session.save(), StandardOpenOption.CREATE_NEW);
                System.out.println("Saved " + arg);
            }
            case "finish" -> { while (session.next().isPresent()) advance(); }
            default -> System.out.println("Unknown command");
        }
    }

    private String advance() {
        var i = trace.run(session::step);
        if (i.command().equals("watch")) show(i.inputs().getFirst());
        return i.command();
    }

    private void show(String name) {
        var value = switch (session.inspect(name)) {
            case double[] v -> Arrays.toString(v);
            case ScientificFormula f -> f.expression();
            case FormulaLeaders a -> a.entries().size() + " candidates, best RMSE " + a.bestKnown().orElseThrow().knownRmse();
            default -> session.inspect(name).toString();
        };
        System.out.println(name + " = " + value);
    }
}
