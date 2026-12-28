package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class IncumbentGuardTest {
    private final double[] y = {1,2,3};
    private final double[] wrong = {1,2,4};
    @Test void exactIsStable() {
        assertFalse(IncumbentGuard.replace(y,y,y,()->0,1));
        assertFalse(IncumbentGuard.replace(y,new double[]{1,2,3.000000001},y,()->0,1));
    }
    @Test void improvement() {
        assertTrue(IncumbentGuard.replace(y,wrong,y,()->0,1));
        assertFalse(IncumbentGuard.replace(y,wrong,new double[]{1,2,3.6},()->0,1));
    }
    @Test void expiredOrInvalid() {
        assertFalse(IncumbentGuard.replace(y,wrong,y,()->1,1));
        assertFalse(IncumbentGuard.replace(y,wrong,new double[]{1,2,Double.NaN},()->0,1));
        assertThrows(IllegalArgumentException.class,()->IncumbentGuard.replace(y,wrong,new double[0],()->0,1));
    }
}
