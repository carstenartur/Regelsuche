package example;

import static de.regelsuche.scalar.ExactRational.*;
import static de.regelsuche.sdk.optimization.CancellationToken.NONE;

import de.regelsuche.math.algorithms.algebra.StructuredOperatorSearch;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.linalg.ExactMatrixAlgebra;
import de.regelsuche.math.algorithms.materials.LatticeEnergySearch;
import de.regelsuche.math.algorithms.quantum.LocalProjectorChains;
import de.regelsuche.math.algorithms.quantum.MatrixProductStates;
import de.regelsuche.math.algorithms.trees.RecursiveTreeCapacity;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.algebra.StructuredOperatorSdk;
import de.regelsuche.sdk.optimization.materials.LatticeEnergySdk;
import de.regelsuche.sdk.optimization.quantum.QuantumChainSdk;
import de.regelsuche.sdk.optimization.trees.RecursiveTreeSdk;
import java.util.List;

/** Ordinary Java consumer of all-depth, infinite-tail, all-length and executable structure certificates. */
public final class FamilyCertificates {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(100_000_000,1_000_000,100,30_000);
    private FamilyCertificates() {}
    public static void main(String[] args) { run().forEach(System.out::println); }
    static List<String> run() { return List.of(tree(), lattice(), quantum(), operator()); }

    private static String tree() {
        var request = new RecursiveTreeCapacity.Request(List.of(3,4),List.of(1,2,3),List.of(2,3),parse("1/2"),ONE,12);
        var found = RecursiveTreeSdk.search(request,BUDGET,NONE);
        var certificate = found.certificate().orElseThrow(() -> new IllegalStateException(found.reason()));
        require(found.complete() && RecursiveTreeSdk.verify(certificate.source(),certificate,BUDGET,NONE).valid());
        return "recursive tree: max branching="+certificate.source().maximumBranching()+"; all-depth potential<="+certificate.potentialUpperBound();
    }

    private static String lattice() {
        var square = new LatticeEnergySearch.Lattice(ONE,ZERO,ONE,ONE);
        var rectangle = new LatticeEnergySearch.Lattice(parse("1/2"),ZERO,integer(2),parse("1/2"));
        var request = new LatticeEnergySearch.Request(square,List.of(rectangle),List.of(3),List.of(NEGATIVE_ONE,ZERO,ONE),4,parse("1/10"));
        var found = LatticeEnergySdk.search(request,BUDGET,NONE);
        var design = found.design().orElseThrow(() -> new IllegalStateException(found.reason()));
        require(found.complete() && LatticeEnergySdk.verifyDesign(request,design,BUDGET,NONE).valid());
        var margin = design.competitors().getFirst().lower().subtract(design.target().upper());
        return "infinite lattice comparison: certified margin>10="+(margin.compareTo(integer(10))>0);
    }

    private static String quantum() {
        var h = List.of(List.of(ZERO,ZERO,ZERO,ZERO),List.of(ZERO,ONE,ZERO,ZERO),
            List.of(ZERO,ZERO,ONE,ZERO),List.of(ZERO,ZERO,ZERO,ZERO));
        var source = new LocalProjectorChains.Source(2,h,ONE,ONE);
        var found = QuantumChainSdk.searchGap(source,List.of(3),List.of(ONE),BUDGET,NONE);
        var gap = found.certificate().orElseThrow(() -> new IllegalStateException(found.reason()));
        require(QuantumChainSdk.verifyGap(source,gap,BUDGET,NONE).valid());
        var state = new MatrixProductStates.State(List.of(List.of(List.of(ONE,ZERO),List.of(ZERO,ZERO)),
            List.of(List.of(ZERO,ZERO),List.of(ZERO,ONE))));
        var problem = new MatrixProductStates.Problem(source,gap,state,1_000_000);
        var analysis = QuantumChainSdk.analyze(problem,BUDGET,NONE);
        var certificate = analysis.certificate().orElseThrow(() -> new IllegalStateException(analysis.reason()));
        require(QuantumChainSdk.verifyState(problem,certificate,BUDGET,NONE).valid());
        var family = QuantumChainSdk.findGroundFamily(source,state,2,BUDGET,NONE).certificate().orElseThrow();
        require(QuantumChainSdk.verifyGroundFamily(source,state,family,BUDGET,NONE).valid());
        return "million-spin MPS: norm2="+certificate.normSquared()+"; energy="+certificate.unweightedEnergy()
            +"; ground weight>="+certificate.groundWeightLower()+"; all-length witness=true";
    }

    private static String operator() {
        long[][] a = {{2,3},{5,7}};
        long[][] b = {{1,11,13,17},{19,23,29,31},{37,41,43,47},{53,59,61,67}};
        var source = new ExactMatrixAlgebra(new ExactMatrixAlgebra.Work(5_000_000)).matrix(8,8,
            (i,j) -> Polynomial.constant(Rational.of(a[i/4][j/4]*b[i%4][j%4])));
        var found = StructuredOperatorSdk.discover(source,StructuredOperatorSearch.Policy.defaults(8,4),BUDGET,NONE);
        var prepared = found.requireValue().operator();
        require(prepared.cost().total()<prepared.directCost().total());
        return "source-derived tensor plan: direct="+prepared.directCost().total()+"; selected="+prepared.cost().total();
    }
    private static void require(boolean valid) { if (!valid) throw new IllegalStateException("CONSUMER_VERIFICATION_FAILED"); }
}
