package example;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ConstrainedSamplingAndNetworksTest {
    @Test void packagedSdkReproducesTheDeclaredSamplingNullAndTopologyResults() {
        var lines = ConstrainedSamplingAndNetworks.run();
        assertEquals(7, lines.size());
        assertTrue(lines.get(0).contains("3 bounded integer tables; drawn rank=2; table=[[1, 1], [1, 1]]; random bits=2"));
        assertTrue(lines.get(2).contains("fair-bit, uncensored completion"));
        assertEquals("Exact null tail: selected maximum=7/16; fixed-rule control=1/4; complete configurations=16", lines.get(3));
        assertTrue(lines.get(5).contains("regular candidates=70; spectral candidates=60; rational minimum=-1"));
    }
}
