package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;

/** Bounded, data-only action utility learned exclusively from common fitting outcomes. */
public record ScientificSearchMemory(List<Statistic> statistics) {
    public enum Action { REUSE, ADD, MULTIPLY, COMPOSE }

    public record Statistic(Action action, long attempts, double qualitySum, long evaluations) {
        public Statistic {
            Objects.requireNonNull(action, "action");
            if (attempts < 1 || attempts > 1_000_000_000L || !Double.isFinite(qualitySum)
                    || qualitySum < 0 || qualitySum > attempts || evaluations < 0
                    || evaluations > 1_000_000_000_000_000L) {
                throw new IllegalArgumentException("invalid search action statistic");
            }
        }
    }

    public ScientificSearchMemory {
        statistics = List.copyOf(statistics);
        if (statistics.size() > Action.values().length
                || statistics.stream().map(Statistic::action).distinct().count() != statistics.size()) {
            throw new IllegalArgumentException("duplicate search actions");
        }
        statistics = statistics.stream().sorted(Comparator.comparing(Statistic::action)).toList();
    }

    public static ScientificSearchMemory empty() { return new ScientificSearchMemory(List.of()); }

    /** Untried actions are explored first; historical fitting quality is discounted by counted fitting work. */
    public List<Action> priorities() {
        var known = new EnumMap<Action, Statistic>(Action.class);
        statistics.forEach(statistic -> known.put(statistic.action(), statistic));
        long total = statistics.stream().mapToLong(Statistic::attempts).sum();
        var actions = new ArrayList<>(List.of(Action.values()));
        actions.sort(Comparator.<Action>comparingDouble(action -> priority(known.get(action), total)).reversed()
                .thenComparing(Comparator.naturalOrder()));
        return List.copyOf(actions);
    }

    private static double priority(Statistic statistic, long total) {
        if (statistic == null) return Double.POSITIVE_INFINITY;
        double cost = (double) statistic.evaluations() / statistic.attempts();
        double quality = statistic.qualitySum() / statistic.attempts();
        return quality / (1 + Math.log1p(cost) / 20)
                + 0.25 * Math.sqrt(Math.log1p(total) / statistic.attempts());
    }

    /** Finite fitting NMSE is quality evidence, not proof of generalization. The archive never records labels. */
    public ScientificSearchMemory observe(Action action, ScientificFormulaFit.Result fit) {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(fit, "fit");
        var values = new EnumMap<Action, Statistic>(Action.class);
        statistics.forEach(statistic -> values.put(statistic.action(), statistic));
        var old = values.get(action);
        long attempts = old == null ? 0 : old.attempts();
        long evaluations = old == null ? 0 : old.evaluations();
        if (attempts == 1_000_000_000L || fit.evaluations() > 1_000_000_000_000_000L - evaluations) return this;
        double quality = fit.model().isPresent() && Double.isFinite(fit.fittingNmse())
                ? 1 / (1 + Math.sqrt(fit.fittingNmse())) : 0;
        values.put(action, new Statistic(action, attempts + 1,
                (old == null ? 0 : old.qualitySum()) + quality, evaluations + fit.evaluations()));
        return new ScientificSearchMemory(List.copyOf(values.values()));
    }
}
