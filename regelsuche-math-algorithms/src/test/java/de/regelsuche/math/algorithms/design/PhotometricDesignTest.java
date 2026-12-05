package de.regelsuche.math.algorithms.design;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PhotometricDesignTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000_000, 100_000, 60_000);
    private static final ExactRational ZERO = ExactRational.ZERO;
    private static final int[][] DIRECTIONS = {
        {15,0,20},{0,15,20},{-15,0,20},{0,-15,20},{12,16,15},{-16,12,15},{-12,-16,15},{16,-12,15}};
    private static List<PhotometricDesign.Light> lights() {
        var source = new ArrayList<PhotometricDesign.Light>();
        for (var row : DIRECTIONS) source.add(new PhotometricDesign.Light("L"+source.size(), scale(row[0]), scale(row[1]), scale(row[2])));
        return source;
    }
    private static ExactRational scale(int x) { return ExactRational.parse(x+"/25"); }
    private static List<ExactRational> readings(List<PhotometricDesign.Light> selected) {
        return selected.stream().map(l -> ExactRational.integer(10).add(l.x()).add(l.y().multiply(ExactRational.integer(2)))
            .add(l.z().multiply(ExactRational.integer(3)))).toList();
    }
    @Test void completeCatalogueAndWorkStops() {
        var result = PhotometricDesign.search(lights(),28,LIMITS,()->false).value().orElseThrow();
        assertEquals(28, result.subsets());
        assertEquals(16, result.robust());
        assertEquals(ExactRational.parse("205/3"), result.best().orElseThrow().worstInverseInfinityNorm());
        assertEquals("CANDIDATE_LIMIT", PhotometricDesign.search(lights(),27,LIMITS,()->false).reason());
        assertTrue(PhotometricDesign.search(lights(),28,LIMITS,()->true).value().isEmpty());
        var plane = lights().stream().map(l -> new PhotometricDesign.Light(l.id(),l.x(),l.y(),ExactRational.ONE)).toList();
        assertEquals(0, PhotometricDesign.search(plane,28,LIMITS,()->false).value().orElseThrow().robust());
        assertThrows(IllegalArgumentException.class, () -> PhotometricDesign.reconstruct(plane.subList(0,6),
            readings(plane.subList(0,6)), ZERO,LIMITS,()->false));
    }
    @Test void anyOneOutlierWithUnknownAmbient() {
        var selected = PhotometricDesign.search(lights(),28,LIMITS,()->false).value().orElseThrow().best().orElseThrow().lights();
        var truth = List.of(ExactRational.integer(10),ExactRational.ONE,ExactRational.integer(2),ExactRational.integer(3));
        for (int outlier = 0; outlier < 6; outlier++) {
            var values = new ArrayList<>(readings(selected));
            values.set(outlier, ExactRational.integer(1000));
            var bounds = PhotometricDesign.reconstruct(selected,values,ZERO,LIMITS,()->false).value().orElseThrow().orElseThrow();
            assertEquals(truth, bounds.lower());
            assertEquals(truth, bounds.upper());
        }
        var perturbed = new ArrayList<>(readings(selected));
        perturbed.set(0, ExactRational.integer(1000));
        var epsilon = ExactRational.parse("1/100");
        perturbed.set(1, perturbed.get(1).add(epsilon));
        var enclosure = PhotometricDesign.reconstruct(selected,perturbed,epsilon,LIMITS,()->false).value().orElseThrow().orElseThrow();
        for (int i=0;i<4;i++) {
            assertTrue(enclosure.lower().get(i).compareTo(truth.get(i)) <= 0);
            assertTrue(enclosure.upper().get(i).compareTo(truth.get(i)) >= 0);
            assertTrue(enclosure.lower().get(i).compareTo(enclosure.upper().get(i)) < 0);
        }
        perturbed.set(1, ExactRational.integer(-1000));
        assertTrue(PhotometricDesign.reconstruct(selected,perturbed,ZERO,LIMITS,()->false).value().orElseThrow().isEmpty());
    }
}
