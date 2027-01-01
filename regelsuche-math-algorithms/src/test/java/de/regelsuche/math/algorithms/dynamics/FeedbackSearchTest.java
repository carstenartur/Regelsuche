package de.regelsuche.math.algorithms.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Limits;
import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Model;
import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Rule;
import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Step;
import org.junit.jupiter.api.Test;

class FeedbackSearchTest {
    private static class Tank implements Model<Double> {
        int calls;

        @Override public int features() { return 2; }
        @Override public double feature(Double x, int t, int index) { return index == 0 ? x : t - .5; }
        @Override public Limits limits(Double x, int t) { return new Limits(0, 1 - x); }
        @Override public Step<Double> advance(Double x, int t, double action) {
            calls++;
            assertTrue(action >= 0 && action <= 1 - x);
            return new Step<>(x + action, action * (t == 1 ? 1 : 4));
        }
        @Override public double terminal(Double x) { return 8 * (1 - x); }
    }

    @Test
    void discoversDelayedFillAndSpendsExactlyTheDeclaredWork() {
        Tank tank = new Tank();
        var result = FeedbackSearch.search(tank, .25, 4, 246);
        assertEquals(984, tank.calls);
        assertEquals(tank.calls, result.transitions());
        assertEquals(0, result.action());
        assertEquals(.75, result.cost());
        assertEquals(.6, result.rule().action(tank, .4, 1));
        assertEquals(0, result.rule().action(tank, 1.0, 1));
        assertEquals(result, FeedbackSearch.search(tank, .25, 4, 246));
    }

    @Test
    void thresholdIsInclusiveAndTerminalStateIsChargedOnce() {
        var rule = new Rule(-.25, 0, 1, 1, .5, .5);
        var plan = FeedbackSearch.evaluate(new Tank(), .25, 2, rule);
        assertEquals(0, plan.action());
        assertEquals(.5 + 8 * .25, plan.cost());
        assertEquals(2, plan.transitions());
    }

    @Test
    void firstTiedRuleWinsAndMoreWorkCannotWorsenTheForecast() {
        var tank = new Tank();
        assertEquals(new Rule(0, 0, 0, 0, 0, 0), FeedbackSearch.search(tank, 1.0, 2, 20).rule());
        double cost = Double.POSITIVE_INFINITY;
        for (int budget : new int[]{1, 2, 4, 16, 64, 256}) {
            double next = FeedbackSearch.search(tank, .125, 3, budget).cost();
            assertTrue(next <= cost);
            cost = next;
        }
    }

    @Test
    void localSearchRefinesAnInteriorOptimum() {
        var model = new Tank() {
            @Override public Step<Double> advance(Double x, int t, double action) {
                return new Step<>(x, Math.abs(action - .375));
            }
        };
        assertEquals(.375, FeedbackSearch.search(model, 0.0, 2, 100).action());
    }

    @Test
    void checksReusedFeaturesAndCanonicalizesSignedZero() {
        var tank = new Tank();
        assertEquals(new Limits(0, 0), new Limits(0, -0.0));
        var wrong = new Rule(0, 2, 1, 0, 0, 0);
        var wrongGate = new Rule(0, 0, 0, 2, 0, 1);
        assertThrows(IllegalArgumentException.class, () -> wrong.action(tank, .1, 0));
        assertThrows(IllegalArgumentException.class, () -> wrongGate.action(tank, .1, 0));
    }

    @Test
    void rejectsInvalidModelsAndOverflowBeforeReturningAPlan() {
        var tank = new Tank();
        assertThrows(IllegalArgumentException.class, () -> new Limits(.4, .1));
        assertThrows(IllegalArgumentException.class, () -> new Limits(0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new Limits(-.1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Rule(0, -1, 1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Step<>(0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> FeedbackSearch.search(tank, 0., 0, 10));
        assertThrows(IllegalArgumentException.class, () -> FeedbackSearch.search(tank, 0., 2, 0));
        var overflow = new Tank() {
            @Override public Step<Double> advance(Double x, int t, double action) {
                return new Step<>(x, Double.MAX_VALUE);
            }
        };
        assertThrows(IllegalArgumentException.class, () -> FeedbackSearch.search(overflow, 0., 2, 1));
        var empty = new Tank() {
            @Override public int features() { return 0; }
        };
        assertThrows(IllegalArgumentException.class, () -> FeedbackSearch.search(empty, 0., 2, 1));
        var broken = new Tank() {
            @Override public double terminal(Double x) { return Double.NEGATIVE_INFINITY; }
        };
        assertThrows(IllegalArgumentException.class, () -> FeedbackSearch.search(broken, 0., 2, 3));
        var badInput = new Tank() {
            @Override public double feature(Double x, int t, int index) { return Double.NaN; }
        };
        assertThrows(IllegalArgumentException.class, () -> FeedbackSearch.search(badInput, 0., 2, 4));
    }
}
