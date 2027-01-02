package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificFragmentArchive;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import de.regelsuche.math.algorithms.scientific.ScientificSearchMemory;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScientificLearningCodecTest {
    @Test void roundTripPreservesParameterizedFragmentsProvenanceUnitsAndActionCosts() {
        var snapshot = snapshot();
        byte[] bytes = ScientificLearningCodec.encode(snapshot);
        var restored = ScientificLearningCodec.decode(bytes);
        assertArrayEquals(bytes, ScientificLearningCodec.encode(restored));
        assertEquals(snapshot.memory(), restored.memory());
        for (int i = 0; i < snapshot.fragments().fragments().size(); i++) {
            var expected = snapshot.fragments().fragments().get(i);
            var actual = restored.fragments().fragments().get(i);
            assertEquals(expected.key(), actual.key());
            assertEquals(expected.sourceIds(), actual.sourceIds());
            assertEquals(expected.formula().applyAsDouble(new double[] {.73}), actual.formula().applyAsDouble(new double[] {.73}), 0);
        }
    }

    @Test void versionTruncationTrailingContentAndOversizeFailClosed() {
        byte[] bytes = ScientificLearningCodec.encode(snapshot());
        assertThrows(IllegalArgumentException.class, () -> ScientificLearningCodec.decode(Arrays.copyOf(bytes, bytes.length - 1)));
        assertThrows(IllegalArgumentException.class, () -> ScientificLearningCodec.decode(Arrays.copyOf(bytes, bytes.length + 1)));
        bytes[0] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> ScientificLearningCodec.decode(bytes));
        assertThrows(IllegalArgumentException.class, () -> ScientificLearningCodec.decode(new byte[4_194_305]));
    }

    @Test void forgedFragmentMetadataIsRejectedAtTheCoreBoundary() {
        var original = snapshot().fragments().fragments().getFirst();
        assertThrows(IllegalArgumentException.class, () -> new ScientificFragmentArchive.Fragment("forged", original.formula(),
                original.units(), original.sourceIds(), original.nodes()));
        assertThrows(IllegalArgumentException.class, () -> new ScientificFragmentArchive.Fragment(original.key(), original.formula(),
                original.units(), original.sourceIds(), original.nodes() + 1));
    }

    private static ScientificLearningCodec.Snapshot snapshot() {
        var x = ScientificFormula.input(0);
        var shape = x.multiply(ScientificFormula.literal(.7)).exp().sin();
        var archive = ScientificFragmentArchive.learn(new ScientificLawArchive(List.of(
                entry("source-α", shape.add(x)), entry("source-β", shape.multiply(x)))),
                ScientificFragmentArchive.Limits.standard()).archive();
        return new ScientificLearningCodec.Snapshot(archive, new ScientificSearchMemory(List.of(
                new ScientificSearchMemory.Statistic(ScientificSearchMemory.Action.ADD, 17, 11.5, 127_000))));
    }

    private static ScientificLawArchive.Entry entry(String id, ScientificFormula formula) {
        int complexity = Math.incrementExact(formula.exactOperationCount().intValueExact());
        return new ScientificLawArchive.Entry(id, List.of(ScientificLawArchive.Unit.ANONYMOUS),
                new EquationModel("test", formula.expression(), complexity, 0, formula));
    }
}
