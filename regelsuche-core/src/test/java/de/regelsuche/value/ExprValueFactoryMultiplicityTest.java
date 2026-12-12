package de.regelsuche.value;

import de.regelsuche.value.ExprValueFactory.AssociativeCommutativeValue;
import de.regelsuche.value.ExprValueFactory.ExprValue;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExprValueFactoryMultiplicityTest {

    @Test void sumRejectsOverflowBeforeSingletonElision() {
        try (var factory = new ExprValueFactory(256)) {
            verifyOverflow(factory, factory::sum);
        }
    }

    @Test void productRejectsOverflowBeforeSingletonElision() {
        try (var factory = new ExprValueFactory(256)) {
            verifyOverflow(factory, factory::product);
        }
    }

    private static void verifyOverflow(ExprValueFactory factory,
            Function<List<? extends ExprValue>, ExprValue> combine) {
        List<ExprValue> operands = new ArrayList<>();
        for (String name : List.of("a", "b", "c", "d")) {
            ExprValue value = factory.variable(name);
            for (int i = 0; i < 30; i++) {
                value = combine.apply(List.of(value, value));
            }
            assertEquals(1 << 30, ((AssociativeCommutativeValue) value).operandCount());
            operands.add(value);
        }
        ExprValue leaf = factory.variable("e");
        operands.add(leaf);
        int size = factory.size();
        // 4 * 2^30 + 1 wraps to 1 with an unchecked int sum.
        assertThrows(ArithmeticException.class, () -> combine.apply(operands));
        assertEquals(size, factory.size());
        assertSame(leaf, combine.apply(List.of(leaf)));
    }

    @Test void maximumSupportedArityRemainsValid() {
        try (var factory = new ExprValueFactory(128)) {
            ExprValue atom = factory.variable("x");
            ExprValue value = atom;
            for (int i = 0; i < 30; i++) {
                value = factory.sum(List.of(value, value, atom));
            }
            assertEquals(Integer.MAX_VALUE, ((AssociativeCommutativeValue) value).operandCount());
            ExprValue maximum = value;
            assertThrows(ArithmeticException.class,
                () -> factory.sum(List.of(maximum, factory.variable("y"))));
        }
    }
}
