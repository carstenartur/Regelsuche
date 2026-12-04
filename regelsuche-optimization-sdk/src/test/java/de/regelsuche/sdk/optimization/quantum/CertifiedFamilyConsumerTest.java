package de.regelsuche.sdk.optimization.quantum;

import static de.regelsuche.scalar.ExactRational.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.algebra.OperatorResidualSearch;
import de.regelsuche.math.algorithms.algebra.StructuredOperatorSearch;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.ExactMatrixAlgebra;
import de.regelsuche.math.algorithms.materials.LatticeEnergySearch;
import de.regelsuche.math.algorithms.trees.RecursiveTreeCapacity;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.algebra.StructuredOperatorSdk;
import de.regelsuche.sdk.optimization.materials.LatticeEnergySdk;
import de.regelsuche.sdk.optimization.trees.RecursiveTreeSdk;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Runnable consumer: all reported work includes construction, unsuccessful proposals and internal checking. */
class CertifiedFamilyConsumerTest {
    @Test void reportSourceDrivenComparisons() {
        var budget = new OptimizationBudget(100_000_000,1_000_000,100,30_000);
        var limits = new IterationLimits(budget.maximumWork(),budget.maximumStates(),budget.timeoutMillis());
        var tree = RecursiveTreeSdk.search(new RecursiveTreeCapacity.Request(List.of(3,4),List.of(1,2,3),List.of(2,3),
            parse("1/2"),ONE,12),budget,() -> false);
        assertTrue(tree.complete());
        var treeCertificate = tree.certificate().orElseThrow();
        System.out.printf("TREE candidates=%d maxBranching=%d potential=%s acquisitionWork=%d%n",tree.candidatesChecked(),
            treeCertificate.source().maximumBranching(),treeCertificate.potentialUpperBound().canonicalText(),tree.work());
        var square = new LatticeEnergySearch.Lattice(ONE,ZERO,ONE,ONE);
        var rectangle = new LatticeEnergySearch.Lattice(parse("1/2"),ZERO,integer(2),parse("1/2"));
        var request = new LatticeEnergySearch.Request(square,List.of(rectangle),List.of(3),List.of(NEGATIVE_ONE,ZERO,ONE),4,parse("1/10"));
        var lattice = LatticeEnergySdk.search(request,budget,() -> false);
        assertTrue(lattice.complete());
        var design = lattice.design().orElseThrow();
        var margin = design.competitors().getFirst().lower().subtract(design.target().upper());
        assertTrue(margin.compareTo(integer(10)) > 0);
        System.out.printf("LATTICE candidates=%d certifiedMarginAbove10=true acquisitionWork=%d%n",lattice.candidatesChecked(),lattice.work());
        long[][] a = {{2,3},{5,7}};
        long[][] b = {{1,11,13,17},{19,23,29,31},{37,41,43,47},{53,59,61,67}};
        var algebra = new ExactMatrixAlgebra(new ExactMatrixAlgebra.Work(5_000_000));
        for (int repair : List.of(0,17)) {
            var source = algebra.matrix(8,8,(i,j) -> Polynomial.constant(Rational.of(a[i/4][j/4]*b[i%4][j%4]+(i==7&&j==7?repair:0))));
            var old = OperatorResidualSearch.discover(source,OperatorResidualSearch.Policy.defaults(),limits,() -> false);
            var found = StructuredOperatorSdk.discover(source,StructuredOperatorSearch.Policy.defaults(8,4),budget,() -> false);
            var operator = found.requireValue().operator();
            assertTrue(operator.cost().total() < operator.directCost().total());
            System.out.printf("OPERATOR repair=%d directCost=%d oldSelectedCost=%d newSelectedCost=%d oldAcquisitionWork=%d newAcquisitionWork=%d%n",
                repair,operator.directCost().total(),old.requireValue().operator().cost().total(),operator.cost().total(),old.work(),found.work());
        }
    }
}
