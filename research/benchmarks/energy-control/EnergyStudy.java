import de.regelsuche.math.algorithms.dynamics.FeedbackSearch;
import java.io.IOException;
import java.io.PrintWriter;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;

/** Paired closed-loop experiment. No supervisory method receives the realized hour. */
final class EnergyStudy {
    private static final ThreadMXBean CLOCK = ManagementFactory.getThreadMXBean();
    private static final String[] WINTER = {"01-08", "01-15", "01-22", "01-29", "02-05", "02-12",
            "11-12", "11-19", "11-26", "12-03", "12-10", "12-17"};
    private static final String KEY = "area,history,unit,start,method,";
    private static final int WEEK = 168;
    private static final double START = .5;
    private EnergyStudy() {}

    enum Method {
        BASIC, SMART, EXACT, GRID, CEM, RULE, SELF;

        int work() {
            return switch (this) {
                case GRID, CEM, RULE -> 5904;
                default -> 0;
            };
        }

        double plan(Plant.Forecast model, double state, int index) {
            var bounds = model.limits(state, 0);
            double result = switch (this) {
                case BASIC -> model.hours[0].basic(state);
                case SMART -> Math.clamp(model.smart[0], bounds.low(), bounds.high());
                case EXACT -> model.exact(state, false);
                case SELF -> model.exact(state, model.hours[0].balance > 0);
                case GRID -> Optimizers.grid(model, state);
                case CEM -> Optimizers.cem(model, state, 20270101L + index);
                case RULE -> FeedbackSearch.search(model, state, 24, 246).action();
            };
            if (!(result >= bounds.low() && result <= bounds.high()) || model.calls != work()) {
                throw new AssertionError(this + " action " + result + ", work " + model.calls);
            }
            return result;
        }
    }

    private static Plant.Observation[] read() throws IOException {
        var lines = Files.readAllLines(Path.of("data/konstanz.csv"), StandardCharsets.UTF_8);
        var data = new Plant.Observation[8760];
        Instant first = Instant.parse("2017-01-01T00:00:00Z");
        if (lines.size() != data.length + 1) throw new IOException("Incomplete time series");
        for (int i = 0; i < data.length; i++) {
            String[] row = lines.get(i + 1).split(",");
            if (!first.plusSeconds(3600L * i).equals(Instant.parse(row[0]))) throw new IOException("Timestamp");
            data[i] = new Plant.Observation(Double.parseDouble(row[1]),
                    Double.parseDouble(row[2]), Double.parseDouble(row[3]));
        }
        return data;
    }

    record Result(double cost, double bill, double grid, double export, double spill, double throughput,
                  double mean, double end, int calls, long cpu) {}

    static Result simulate(Plant plant, Plant.Observation[] data, int index, int history, Method method, int n) {
        long start = CLOCK.getCurrentThreadCpuTime();
        double state = START;
        double bill = 0, grid = 0, export = 0, spill = 0, throughput = 0, levels = 0;
        int work = 0;
        for (int i = index; i < index + n; i++) {
            Plant.Forecast model = plant.forecast(data, i, history);
            double target = method.plan(model, state, i);
            work += model.calls;
            Plant.Hour actual = plant.hour(i % 24, data[i]);
            double next = model.hours[0].execute(state, target, actual);
            var range = actual.limits(state);
            if (!(next >= range.low() && next <= range.high())) throw new AssertionError("Infeasible transition");
            var flow = actual.flow(state, next);
            bill += flow.bill();
            grid += flow.grid();
            export += flow.export();
            spill += flow.spill();
            throughput += flow.throughput();
            levels += next;
            state = next;
            long elapsed = CLOCK.getCurrentThreadCpuTime() - start;
            if (elapsed < 0 || elapsed > 6_000_000_000L) throw new AssertionError("CPU budget " + method);
        }
        double cost = bill + Plant.WEAR * throughput + plant.terminalSlope() * (state - START);
        long cpu = CLOCK.getCurrentThreadCpuTime() - start;
        if (cpu > 6_000_000_000L || !Double.isFinite(cost)) throw new AssertionError("Invalid run");
        return new Result(cost, bill, grid, export, spill, throughput, 20 + 2 * levels / n, state, work, cpu);
    }

    private static void write(Plant.Area area, int history, int unit, LocalDate start, Method method,
                              Result r, PrintWriter results, PrintWriter timing) {
        String key = area + "," + history + "," + unit + "," + start + "," + method + ",";
        String temp = area == Plant.Area.HEAT ? String.format(Locale.ROOT, "%.9f", r.mean) : "";
        // A violation aborts the run before this row can be produced.
        results.printf(Locale.ROOT, "%s%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%s,0,%.9f,%d%n",
                key, r.cost, r.bill, r.grid, r.export, r.spill, r.throughput, temp, r.end, r.calls);
        timing.printf(Locale.ROOT, "%s%.6f%n", key, r.cpu / 1e6);
    }

    private static void headers(PrintWriter results, PrintWriter timing) {
        results.println(KEY + "costEur,billEur,gridKwh,exportKwh,curtailedKwh,throughputKwh,"
                + "meanC,violations,endState,transitions");
        timing.println(KEY + "cpuMs");
    }

    private static void ties(Plant.Observation[] data) throws IOException {
        var area = Plant.Area.PV;
        Method[] methods = {Method.EXACT, Method.SELF, Method.GRID, Method.RULE};
        for (Method method : methods) simulate(Plant.of(area, 1), data, 72, 1, method, 48);
        try (var results = new PrintWriter("ties.csv", StandardCharsets.UTF_8);
             var timing = new PrintWriter("ties-timing.csv", StandardCharsets.UTF_8)) {
            headers(results, timing);
            for (int history : new int[]{1, 3}) {
                for (int unit = 1; unit <= 3; unit++) {
                    var plant = Plant.of(area, unit);
                    for (int month = 1; month <= 12; month++) {
                        for (int day : new int[]{8, 22}) {
                            LocalDate start = LocalDate.of(2017, month, day);
                            int index = (start.getDayOfYear() - 1) * 24;
                            for (int j = 0; j < methods.length; j++) {
                                Method method = methods[(j + month) % methods.length];
                                if (day == 8 && method != Method.SELF) continue;
                                Result row = simulate(plant, data, index, history, method, WEEK);
                                write(area, history, unit, start, method, row, results, timing);
                            }
                        }
                    }
                }
            }
            if (results.checkError() || timing.checkError()) throw new IOException("Cannot write tie results");
        }
    }

    public static void main(String[] args) throws IOException {
        if (!CLOCK.isCurrentThreadCpuTimeSupported()) throw new UnsupportedOperationException("No CPU clock");
        if (!CLOCK.isThreadCpuTimeEnabled()) CLOCK.setThreadCpuTimeEnabled(true);
        var data = read();
        if (args.length > 0 && args[0].equals("--ties")) {
            ties(data);
            return;
        }
        Method[] methods = {Method.BASIC, Method.SMART, Method.EXACT, Method.GRID, Method.CEM, Method.RULE};
        for (var area : Plant.Area.values()) {
            for (Method method : methods) simulate(Plant.of(area, 1), data, 72, 1, method, 48);
        }
        try (var results = new PrintWriter("results.csv", StandardCharsets.UTF_8);
             var timing = new PrintWriter("timing.csv", StandardCharsets.UTF_8)) {
            headers(results, timing);
            for (var area : Plant.Area.values()) {
                for (int history : new int[]{1, 3}) {
                    for (int unit = 1; unit <= 3; unit++) {
                        Plant plant = Plant.of(area, unit);
                        for (int block = 0; block < 12; block++) {
                            LocalDate start = area == Plant.Area.HEAT ? LocalDate.parse("2017-" + WINTER[block])
                                    : LocalDate.of(2017, block + 1, 8);
                            int index = (start.getDayOfYear() - 1) * 24;
                            for (int j = 0; j < methods.length; j++) {
                                Method method = methods[(j + block) % methods.length];
                                Result row = simulate(plant, data, index, history, method, WEEK);
                                write(area, history, unit, start, method, row, results, timing);
                            }
                        }
                    }
                    if (results.checkError() || timing.checkError()) throw new IOException("Cannot write results");
                }
            }
        }
    }
}
