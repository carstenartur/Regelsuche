package de.regelsuche.math.algorithms.sensors;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign.Certificate;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign.Edge;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign.Plan;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign.Problem;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign.Triangle;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SensorCheckDesignTest {
    private static final IterationLimits LIMITS = new IterationLimits(10_000_000, 20_000, 20_000);

    @Test void verifiesAllDistributionsOnFiveSensorsAndDetectsThePriceOfEliminatingHubs() {
        var full = result(clique(5, 10, 10));
        var six = result(clique(5, 6, 6));
        var five = result(clique(5, 5, 5));
        assertEquals(Map.of(q("5/3"), 1L), full.histogram());
        assertEquals(Map.of(q("5/3"), 5L, q("5/6"), 60L, q("5/9"), 60L, q("0"), 85L), six.histogram());
        assertEquals(full.optimum().soundness(), six.optimum().soundness());
        assertEquals(Map.of(q("0"), 252L), five.histogram());
        var noHub = result(clique(5, 6, 5));
        assertEquals(q("5/6"), noHub.optimum().soundness());
        assertEquals(Map.of(q("5/6"), 60L, q("5/9"), 60L, q("0"), 85L), noHub.histogram());
    }

    @Test void checksDisconnectedComponentsIsolatesAndAnExcludedSensor() {
        var left = new Triangle(0, 1, 2);
        var right = new Triangle(4, 5, 6);
        var edges = List.of(new Edge(0, 1), new Edge(0, 2), new Edge(1, 2),
            new Edge(4, 5), new Edge(4, 6), new Edge(5, 6));
        var both = new Problem(8, edges, List.of(left, right), 2, Collections.nCopies(8, 2));
        assertEquals(q("3"), result(both).optimum().soundness());
        var excludeFirst = new Problem(8, edges, both.allowed(), 1, List.of(0, 1, 1, 1, 1, 1, 1, 1));
        var sole = result(excludeFirst);
        assertEquals(List.of(right), sole.optimum().checks());
        assertEquals(Map.of(q("0"), 1L), sole.histogram());
        var impossible = new Problem(8, edges, both.allowed(), 2, excludeFirst.incidenceCaps());
        assertEquals("NO_FEASIBLE_DESIGN", SensorCheckDesign.search(impossible, LIMITS, () -> false).reason());
        var noChecks = new Problem(8, edges, List.of(), 0, excludeFirst.incidenceCaps());
        assertEquals(Map.of(q("0"), 1L), result(noChecks).histogram());
    }

    @Test void boundsTheDomainAndDistinguishesVacuousFromBlindChecks() {
        var forest = new Problem(3, List.of(new Edge(0, 1), new Edge(1, 2)), List.of(), 0, List.of(0, 0, 0));
        var vacuous = SensorCheckDesign.search(forest, LIMITS, () -> false);
        assertTrue(vacuous.complete());
        assertEquals("NO_INCONSISTENT_ASSIGNMENT", vacuous.reason());
        assertTrue(vacuous.certificate().isEmpty());
        var square = new Problem(4, List.of(new Edge(0, 1), new Edge(1, 2), new Edge(2, 3),
            new Edge(0, 3)), List.of(), 0, List.of(0, 0, 0, 0));
        assertEquals(q("0"), result(square).optimum().soundness());
        assertThrows(IllegalArgumentException.class, () -> new Problem(4, square.edges(),
            List.of(new Triangle(0, 1, 2)), 1, square.incidenceCaps()));
        var source = clique(4, 3, 2);
        assertEquals("CANCELLED", SensorCheckDesign.search(source, LIMITS, () -> true).reason());
        assertEquals("WORK_LIMIT", SensorCheckDesign.search(source, LIMITS.withMaximumWork(1), () -> false).reason());
        assertEquals("TERM_LIMIT", SensorCheckDesign.search(source, new IterationLimits(10_000, 5, 10_000),
            () -> false).reason());
    }

    @Test void rejectsWrongWorstAssignmentWrongProfileAndAnInferiorFeasibleDesign() {
        var problem = clique(5, 6, 6);
        var cert = result(problem);
        var optimum = cert.optimum();
        var wrongWitness = new Plan(optimum.checks(), optimum.soundness(), 0);
        assertFalse(valid(problem, new Certificate(problem, wrongWitness, cert.histogram())));
        assertFalse(valid(problem, new Certificate(problem, optimum, Map.of(q("5/3"), 210L))));
        var baseline = result(clique(5, 6, 5));
        assertFalse(valid(problem, new Certificate(problem, baseline.optimum(), cert.histogram())));
        assertFalse(valid(clique(5, 6, 5), cert));
        var interrupted = SensorCheckVerifier.verify(problem, cert, LIMITS, () -> true);
        assertFalse(interrupted.valid());
        assertEquals("CANCELLED", interrupted.reason());
    }

    private static boolean valid(Problem p, Certificate c) {
        return SensorCheckVerifier.verify(p, c, LIMITS, () -> false).valid();
    }
    private static Certificate result(Problem p) {
        var computed = SensorCheckDesign.search(p, LIMITS, () -> false);
        assertTrue(computed.complete(), computed.reason());
        return computed.certificate().orElseThrow();
    }
    private static ExactRational q(String text) { return ExactRational.parse(text); }
    private static Problem clique(int vertices, int checks, int cap) {
        var edges = new ArrayList<Edge>();
        var allowed = new ArrayList<Triangle>();
        for (int a = 0; a < vertices; a++) for (int b = a + 1; b < vertices; b++) {
            edges.add(new Edge(a, b));
            for (int c = b + 1; c < vertices; c++) allowed.add(new Triangle(a, b, c));
        }
        return new Problem(vertices, edges, allowed, checks, Collections.nCopies(vertices, cap));
    }
}
