package de.regelsuche.math.algorithms.design;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Effective-resistance readouts for finite connected passive networks of positive rational resistors. */
public record ResistorDiagnosisDesign(List<Scenario> scenarios, List<Terminals> measurements)
        implements MeasurementDesign.Source {
    public record Resistor(String name, int a, int b, ExactRational ohms) {
        public Resistor {
            if (name.isBlank() || a < 0 || b < 0 || a == b || ohms.signum() <= 0)
                throw new IllegalArgumentException("INVALID_RESISTOR");
        }
    }
    public record Network(int nodes, List<Resistor> resistors) {
        public Network {
            resistors = List.copyOf(resistors);
            if (nodes < 2) throw new IllegalArgumentException("INVALID_NODE_COUNT");
            var names = new HashSet<String>();
            for (var r : resistors)
                if (r.a() >= nodes || r.b() >= nodes || !names.add(r.name()))
                    throw new IllegalArgumentException("INVALID_NETWORK_EDGE");
        }
    }
    public record Scenario(String name, Network network) {
        public Scenario {
            if (name.isBlank()) throw new IllegalArgumentException("EMPTY_SCENARIO_NAME");
            Objects.requireNonNull(network);
        }
    }
    public record Terminals(int a, int b, int cost) {
        public Terminals {
            if (a < 0 || b <= a || cost < 1) throw new IllegalArgumentException("REQUIRE_ORDERED_TERMINALS_AND_POSITIVE_COST");
        }
    }

    public ResistorDiagnosisDesign {
        scenarios = List.copyOf(scenarios);
        measurements = List.copyOf(measurements);
        if (scenarios.isEmpty()) throw new IllegalArgumentException("EMPTY_SCENARIOS");
        var probes = new HashSet<String>();
        int minNodes = scenarios.stream().mapToInt(s -> s.network().nodes()).min().orElseThrow();
        for (var probe : measurements)
            if (probe.b() >= minNodes || !probes.add(probe.a() + "-" + probe.b()))
                throw new IllegalArgumentException("INVALID_TERMINAL_PAIR");
        var names = new HashSet<String>();
        for (var scenario : scenarios)
            if (!names.add(scenario.name())) throw new IllegalArgumentException("DUPLICATE_SCENARIO");
    }

    /** One nominal state and one scenario per component with its resistance multiplied by factor. */
    public static ResistorDiagnosisDesign singleFaults(Network nominal, ExactRational factor, List<Terminals> probes) {
        if (factor.signum() <= 0 || factor.isOne()) throw new IllegalArgumentException("INVALID_FAULT_FACTOR");
        var states = new ArrayList<Scenario>();
        states.add(new Scenario("nominal", nominal));
        for (int i = 0; i < nominal.resistors().size(); i++) {
            var edges = new ArrayList<>(nominal.resistors());
            var old = edges.get(i);
            edges.set(i, new Resistor(old.name(), old.a(), old.b(), old.ohms().multiply(factor)));
            states.add(new Scenario("fault:" + old.name(), new Network(nominal.nodes(), edges)));
        }
        return new ResistorDiagnosisDesign(states, probes);
    }

    @Override public MeasurementDesign.Table prepare(CertificateWork work) {
        long retained = scenarios.size() * (5L + measurements.size()) + measurements.size();
        work.cells(retained);
        var probes = measurements.stream().map(t -> new MeasurementDesign.Probe(t.a() + "-" + t.b(), t.cost())).toList();
        var states = new ArrayList<MeasurementDesign.State>();
        for (Scenario scenario : scenarios) {
            var network = scenario.network();
            int n = network.nodes() - 1;
            long square = (long) n * n;
            work.cells(square);
            work.cells(retained + 2 * square + 6L * n + network.resistors().size());
            var inverse = groundedInverse(network, work);
            checkCurrents(network, inverse, work);
            var values = new ArrayList<ExactRational>(measurements.size());
            for (var t : measurements) {
                var first = work.sub(entry(inverse, t.a(), t.a()), entry(inverse, t.a(), t.b()));
                var second = work.sub(entry(inverse, t.b(), t.b()), entry(inverse, t.b(), t.a()));
                values.add(work.add(first, second));
            }
            states.add(new MeasurementDesign.State(scenario.name(), scenario.name(), "", values));
        }
        return new MeasurementDesign.Table(probes, states);
    }

    /** [L | I] reduces to [I | G] after grounding the final node. L is positive definite on a connected graph. */
    private static ExactRational[][] groundedInverse(Network network, CertificateWork work) {
        int n = network.nodes() - 1;
        var matrix = new ExactRational[n][2 * n];
        work.charge(2L * n * n);
        for (int i = 0; i < n; i++) {
            Arrays.fill(matrix[i], ExactRational.ZERO);
            matrix[i][n + i] = ExactRational.ONE;
        }
        for (var edge : network.resistors()) {
            var g = work.div(ExactRational.ONE, edge.ohms());
            stamp(matrix, edge.a(), edge.b(), g, work);
            stamp(matrix, edge.b(), edge.a(), g, work);
        }
        for (int k = 0; k < n; k++) {
            var pivot = matrix[k][k];
            if (pivot.isZero()) throw new IllegalArgumentException("DISCONNECTED_NETWORK");
            for (int j = k; j < 2 * n; j++) matrix[k][j] = work.div(matrix[k][j], pivot);
            for (int i = 0; i < n; i++) {
                var factor = matrix[i][k];
                if (i == k || factor.isZero()) continue;
                for (int j = k; j < 2 * n; j++)
                    matrix[i][j] = work.sub(matrix[i][j], work.mul(factor, matrix[k][j]));
            }
        }
        return matrix;
    }

    private static void stamp(ExactRational[][] m, int a, int b, ExactRational conductance, CertificateWork work) {
        if (a == m.length) return;
        m[a][a] = work.add(m[a][a], conductance);
        if (b < m.length) m[a][b] = work.sub(m[a][b], conductance);
    }

    private static ExactRational entry(ExactRational[][] m, int row, int column) {
        return row == m.length || column == m.length ? ExactRational.ZERO : m[row][m.length + column];
    }

    /** Replay Ohm's law edge by edge, including the grounded terminal, for every unit injection. */
    private static void checkCurrents(Network net, ExactRational[][] matrix, CertificateWork work) {
        int ground = matrix.length;
        for (int drive = 0; drive < ground; drive++) {
            var balance = new ExactRational[net.nodes()];
            Arrays.fill(balance, ExactRational.ZERO);
            for (var r : net.resistors()) {
                var drop = work.sub(entry(matrix, r.a(), drive), entry(matrix, r.b(), drive));
                var current = work.div(drop, r.ohms());
                balance[r.a()] = work.add(balance[r.a()], current);
                balance[r.b()] = work.sub(balance[r.b()], current);
            }
            for (int node = 0; node < net.nodes(); node++) {
                work.charge(1);
                int expected = node == drive ? 1 : node == ground ? -1 : 0;
                if (!balance[node].equalsInteger(expected)) throw new IllegalStateException("CURRENT_BALANCE_MISMATCH");
            }
        }
    }
}
