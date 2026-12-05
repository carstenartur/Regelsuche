package example;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.design.MeasurementDesign;
import de.regelsuche.math.algorithms.design.OpticalMaskDesign;
import de.regelsuche.math.algorithms.design.ResistorDiagnosisDesign;
import de.regelsuche.math.algorithms.design.ResistorDiagnosisDesign.Network;
import de.regelsuche.math.algorithms.design.ResistorDiagnosisDesign.Resistor;
import de.regelsuche.math.algorithms.design.ResistorDiagnosisDesign.Terminals;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.design.ExactDesignSdk;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Five complete designs using public APIs resolved by the standalone Maven consumer. */
public final class FiniteDiscoveryDesigns {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(100_000_000, 500_000, 1_024, 45_000);

    private FiniteDiscoveryDesigns() {}

    public static void main(String[] args) {
        var optical = OpticalMaskDesign.allWords(9, OpticalMaskDesign.singleFlips(9));
        System.out.println("Optical masks for length nine: " + measurements(optical, 1, ZERO).cost());
        var circuit = measurements(bridge(), 3, fraction(3, 100));
        System.out.println("Resistance probes at error 3/100 ohm: " + circuit.cost() + ", gap "
            + circuit.gap().orElseThrow() + " ohm");
        System.out.println(codebooks());
        System.out.println(editCatalog());
        System.out.println(sensorChecks());
    }

    private static MeasurementDesign.Plan measurements(MeasurementDesign.Source source, int cost, ExactRational error) {
        var request = new MeasurementDesign.Request(MeasurementDesign.Goal.CHEAPEST_ROBUST, cost, error);
        var report = ExactDesignSdk.measurements(source, request, BUDGET, CancellationToken.NONE);
        var verification = ExactDesignSdk.verifyMeasurements(source, request, report, BUDGET, CancellationToken.NONE);
        if (!verification.valid() || report.status() != MeasurementDesign.Status.OPTIMUM) {
            throw new IllegalStateException("Measurement plan: " + verification.reason() + ", " + report.reason());
        }
        return report.plan().orElseThrow();
    }

    private static ResistorDiagnosisDesign bridge() {
        var network = new Network(4, List.of(new Resistor("AC", 0, 2, ONE), new Resistor("BC", 1, 2, ONE),
            new Resistor("AD", 0, 3, ONE), new Resistor("BD", 1, 3, ONE), new Resistor("CD", 2, 3, ONE)));
        var probes = new ArrayList<Terminals>();
        for (int i = 0; i < network.nodes(); i++) {
            for (int j = i + 1; j < network.nodes(); j++) probes.add(new Terminals(i, j, 1));
        }
        return ResistorDiagnosisDesign.singleFaults(network, ExactRational.integer(2), probes);
    }

    private static String codebooks() {
        var words = new ArrayList<String>();
        for (int value = 0; value < 64; value++) {
            if (Integer.bitCount(value) != 3) continue;
            var word = Integer.toBinaryString(64 | value).substring(1);
            // This consumer can emit one preselected orientation per reversal pair: ten source words.
            if (word.compareTo(new StringBuilder(word).reverse().toString()) < 0) words.add(word);
        }
        var half = fraction(1, 2);
        var search = ExactDesignSdk.codebooks(words, 4, half, BUDGET, CancellationToken.NONE);
        var comparison = search.optimum().orElseThrow(() -> new IllegalStateException(search.reason()));
        var best = comparison.best();
        var replay = ExactDesignSdk.replay(best.words(), half, BUDGET, CancellationToken.NONE);
        var checked = replay.optimum().orElseThrow(() -> new IllegalStateException(replay.reason()));
        if (!checked.mapSuccess().equals(best.success())) throw new IllegalStateException("Deletion score mismatch");
        return "Deletion channel on " + comparison.codebooksChecked() + " codebooks: " + checked.mapSuccess() + ", strongest indel baseline "
            + comparison.insertionDeletion().strongest().success();
    }

    private static String editCatalog() {
        var words = List.of("0", "11", "010", "01", "10", "abc");
        var search = ExactDesignSdk.smallestObstruction(words, ONE, BUDGET, CancellationToken.NONE);
        var evidence = search.evidence().orElseThrow(() -> new IllegalStateException(search.reason()));
        var minimality = ExactDesignSdk.verifyObstruction(words, ONE, evidence, BUDGET, CancellationToken.NONE);
        if (minimality.status() != Status.VERIFIED) throw new IllegalStateException(minimality.reason());
        var proof = evidence.obstruction().orElseThrow();
        var verification = ExactDesignSdk.verifyEmbedding(proof.words(), proof, BUDGET, CancellationToken.NONE);
        var index = verification.index().orElseThrow(() -> new IllegalStateException(verification.reason()));
        var hits = ExactDesignSdk.within(index, "0", 1, BUDGET, CancellationToken.NONE).matches().orElseThrow();
        return "Edit catalog: smallest obstruction " + proof.words().size() + "/" + words.size()
            + " words, distortion " + proof.distortion() + ", radius-one neighbors of 0 " + hits.words();
    }

    private static String sensorChecks() {
        var edges = new ArrayList<SensorCheckDesign.Edge>();
        var triangles = new ArrayList<SensorCheckDesign.Triangle>();
        int vertices = 5;
        for (int i = 0; i < vertices; i++) {
            for (int j = i + 1; j < vertices; j++) {
                edges.add(new SensorCheckDesign.Edge(i, j));
                for (int k = j + 1; k < vertices; k++) triangles.add(new SensorCheckDesign.Triangle(i, j, k));
            }
        }
        var source = new SensorCheckDesign.Problem(vertices, edges, triangles, 6, Collections.nCopies(vertices, 6));
        var search = ExactDesignSdk.sensorChecks(source, BUDGET, CancellationToken.NONE);
        var proof = search.certificate().orElseThrow(() -> new IllegalStateException(search.reason()));
        var checked = ExactDesignSdk.verifySensorChecks(source, proof, BUDGET, CancellationToken.NONE);
        if (!checked.valid()) throw new IllegalStateException(checked.reason());
        return "Sensor network: " + proof.optimum().checks().size() + " checks, soundness "
            + proof.optimum().soundness() + ", " + proof.histogram().get(ZERO) + " blind designs";
    }

    private static ExactRational fraction(int numerator, int denominator) {
        return ExactRational.integer(numerator).divide(ExactRational.integer(denominator));
    }
}
