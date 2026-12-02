package example;

import static de.regelsuche.math.algorithms.information.FiniteInformation.Order.LEFT_GREATER;
import static de.regelsuche.math.algorithms.information.FiniteInformation.Order.RIGHT_GREATER;
import static de.regelsuche.scalar.ExactRational.NEGATIVE_ONE;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static de.regelsuche.scalar.ExactRational.fromCanonicalText;
import static de.regelsuche.scalar.ExactRational.integer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.information.FiniteInformation.Interval;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.AffineRate;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.Edge;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.Reaction;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class CrossDomainExamplesTest {
    @Test void reactionDiscoveryCombinesTheOpposingDisplacementsAtAb() {
        var outcome = ReactionRealization.run();
        var rates = outcome.evidence().realization().stream()
            .collect(Collectors.toMap(Reaction::edge, Reaction::rate));
        // The two source displacements from A+B are opposites, so the net rate toward 2A is a-b.
        assertEquals(Map.of(new Edge(0, 1), new AffineRate(ZERO, List.of(ONE, ZERO, ZERO)),
            new Edge(1, 0), new AffineRate(ZERO, List.of(ZERO, ONE, NEGATIVE_ONE))), rates);
        assertEquals(ONE, outcome.evidence().margin());
    }

    @Test void evenParityCouplingBeatsEveryDeterministicMap() {
        var outcome = StochasticTransport.run();
        var quarter = fromCanonicalText("1/4");
        // Only 000, 011, 101 and 110 are even. The fair marginals force equal mass on them.
        assertEquals(List.of(quarter, ZERO, ZERO, quarter, ZERO, quarter, quarter, ZERO),
            outcome.certificate().plan());
        assertEquals(ZERO, outcome.certificate().cost());
        assertTrue(outcome.deterministic().valid());
        assertEquals(16, outcome.deterministic().assignmentsChecked());
        // A feasible map assigns complementary triples to the two source atoms.
        assertEquals(fromCanonicalText("1/2"), outcome.deterministic().minimumCost().orElseThrow());
    }

    @Test void correlationsReverseTheStrictInformationOrder() {
        var iid = InformationComparison.uniformSource();
        var latent = InformationComparison.correlatedSource();
        assertEquals(iid.channel(), latent.channel());
        assertEquals(fromCanonicalText("73/200"), latent.probabilities().getFirst());
        assertEquals(fromCanonicalText("9/200"), latent.probabilities().get(1));
        assertEquals(fromCanonicalText("9/1000"), iid.channel().get(2).get(1));

        var uniform = InformationComparison.compare(iid);
        var correlated = InformationComparison.compare(latent);
        assertEquals(LEFT_GREATER, uniform.order());
        assertEquals(RIGHT_GREATER, correlated.order());

        // For Y=001, the fair source gives P(Y)=1/8 and P(X_0=1 | Y)=9/10.
        assertEquals(fromCanonicalText("9/80"), uniform.left().orElseThrow().joint().get(1).get(1));
        // Given Y=001, majority is true with probability (9/10)(19/100)+(1/10)(1/100).
        assertEquals(fromCanonicalText("43/2000"), uniform.right().orElseThrow().joint().get(1).get(1));
        var uniformCoordinate = uniform.left().orElseThrow().bits();
        var uniformMajority = uniform.right().orElseThrow().bits();
        var correlatedCoordinate = correlated.left().orElseThrow().bits();
        var correlatedMajority = correlated.right().orElseThrow().bits();
        assertTrue(uniformCoordinate.lower().compareTo(uniformMajority.upper()) > 0);
        assertTrue(correlatedMajority.lower().compareTo(correlatedCoordinate.upper()) > 0);
        assertEquals("[0.53100, 0.53101]", InformationComparison.decimalBounds(uniformCoordinate));
        assertEquals("[0.45724, 0.45725]", InformationComparison.decimalBounds(uniformMajority));
        assertEquals("[0.64704, 0.64705]", InformationComparison.decimalBounds(correlatedCoordinate));
        assertEquals("[0.70868, 0.70869]", InformationComparison.decimalBounds(correlatedMajority));
    }

    @Test void decimalBoundsRoundAwayFromTheInterior() {
        var interval = new Interval(fromCanonicalText("-1/300000"), fromCanonicalText("1/300000"));
        assertEquals("[-0.00001, 0.00001]", InformationComparison.decimalBounds(interval));
    }

    @Test void fourCycleLaplacianHasThreePositiveEigenvaluesAtLeastTwo() {
        var outcome = FiniteGap.run();
        // The four-cycle eigenvalues are 0, 2, 2, 4, so the candidate 3 must be rejected.
        assertEquals(3, outcome.search().candidatesChecked());
        assertEquals(integer(2), outcome.search().certificate().orElseThrow().source().gap());
        assertTrue(outcome.verification().valid());
        assertEquals(3, outcome.verification().positiveEigenvalues().orElseThrow());
        assertEquals(1, outcome.verification().zeroEigenvalues().orElseThrow());
    }
}
