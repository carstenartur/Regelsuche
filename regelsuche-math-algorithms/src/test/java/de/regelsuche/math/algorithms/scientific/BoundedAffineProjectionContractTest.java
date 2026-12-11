package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoundedAffineProjectionContractTest {
    @Test void neutralRequestOwnsItsBoundsAndKeepsTheCompatibilitySolution() {
        double[] lower = {-2, -2}, upper = {2, 2};
        var bounds = new BoxBounds(lower, upper);
        lower[0] = 100;
        bounds.upper()[1] = -100;
        var request = new BoundedAffineProjection.Request(new double[]{1, 2}, 3, new double[2], new double[]{1, 1}, bounds);
        var result = BoundedAffineProjection.project(request, BoundedAffineProjection.Options.defaults());
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.status());
        assertArrayEquals(new double[]{.6, 1.2}, result.control().orElseThrow().values(), 1e-10);
        var compatible = new BoundedAffineProjection.Problem(request.coefficients(), request.target(), request.reference(),
                request.scales(), MultipleShooting.Bounds.fromBoxBounds(bounds));
        assertArrayEquals(result.control().orElseThrow().values(), BoundedAffineProjection.project(compatible,
                BoundedAffineProjection.Options.defaults()).control().orElseThrow().values());
    }

    @Test void projectionChargesTheExistingLedgerInsteadOfRenewingItsWork() {
        var work = new CertificateWork(new IterationLimits(1, 100, 30_000), () -> false);
        var request = new BoundedAffineProjection.Request(new double[]{1}, 0, new double[]{0}, new double[]{1}, BoxBounds.uniform(1, -1, 1));
        assertEquals(BoundedAffineProjection.Status.FEASIBLE,
                BoundedAffineProjection.project(request, BoundedAffineProjection.Options.defaults(), work).status());
        assertEquals(1, work.used());
        var stop = assertThrows(CertificateWork.Stop.class,
                () -> BoundedAffineProjection.project(request, BoundedAffineProjection.Options.defaults(), work));
        assertEquals("WORK_LIMIT", stop.getMessage());
        assertEquals(1, work.used());
    }
}
