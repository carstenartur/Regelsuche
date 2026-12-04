package de.regelsuche.sdk.optimization.materials;

import static de.regelsuche.scalar.ExactRational.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.materials.LatticeEnergySearch;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;

class LatticeEnergySdkTest {
    @Test void sdkSynthesizesAnInfiniteEnergySeparation() {
        var square = new LatticeEnergySearch.Lattice(ONE,ZERO,ONE,ONE);
        var rectangle = new LatticeEnergySearch.Lattice(parse("1/2"),ZERO,integer(2),parse("1/2"));
        var request = new LatticeEnergySearch.Request(square,List.of(rectangle),List.of(3),List.of(ZERO,ONE),4,parse("1/10"));
        var budget = new OptimizationBudget(10_000_000,20_000,100,10_000);
        var result = LatticeEnergySdk.search(request,budget,() -> false);
        var certificate = result.design().orElseThrow();
        assertTrue(result.complete());
        assertTrue(LatticeEnergySdk.verifyDesign(request,certificate,budget,() -> false).valid());
        var obstruction = LatticeEnergySdk.triangularObstruction(certificate.potential(),budget,() -> false).obstruction().orElseThrow();
        assertTrue(obstruction.requiresExternalTheorem());
        assertTrue(LatticeEnergySdk.verifyObstruction(certificate.potential(),obstruction,budget,() -> false).valid());
    }
}
