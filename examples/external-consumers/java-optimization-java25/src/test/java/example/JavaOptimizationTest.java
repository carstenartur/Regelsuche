package example;

import org.junit.jupiter.api.Test;

class JavaOptimizationTest {
    @Test
    void replaysOriginalOptimizationExamples() {
        // The original consumer independently checks its plans, replay and overflow behavior.
        JavaOptimization.main(new String[0]);
    }
}
