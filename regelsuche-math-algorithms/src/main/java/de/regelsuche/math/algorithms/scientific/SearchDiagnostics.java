package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

/** Mutable instrumentation belongs to one search invocation and never affects candidate decisions. */
final class SearchDiagnostics {
    private final boolean enabled;
    private final long started;
    private final List<Recorder> stages = new ArrayList<>();

    SearchDiagnostics(boolean enabled) {
        this.enabled = enabled;
        started = enabled ? System.nanoTime() : 0;
    }

    Recorder stage(String generator, int level) {
        var stage = new Recorder(generator, level, enabled);
        if (enabled) stages.add(stage);
        return stage;
    }

    EquationSearchDiagnostics snapshot(EquationSearchDiagnostics.Termination termination) {
        return enabled ? new EquationSearchDiagnostics(stages.stream().map(Recorder::snapshot).toList(),
                termination, Math.max(0, System.nanoTime() - started)) : EquationSearchDiagnostics.empty();
    }

    static final class Recorder {
        private final String generator;
        private final int level;
        private final boolean enabled;
        private final long started;
        private final EnumMap<EquationSearchDiagnostics.Rejection, Long> rejections =
                new EnumMap<>(EquationSearchDiagnostics.Rejection.class);
        private long proposed;
        private long refits;
        private long accepted;
        private long evaluations;
        private long elapsed = -1;

        private Recorder(String generator, int level, boolean enabled) {
            this.generator = generator;
            this.level = level;
            this.enabled = enabled;
            started = enabled ? System.nanoTime() : 0;
        }

        void proposed() { if (enabled) proposed++; }
        void refit() { if (enabled) refits++; }
        void accepted() { if (enabled) accepted++; }
        void screenRejected() { reject(EquationSearchDiagnostics.Rejection.SCREEN); }
        void nonfiniteRejected() { reject(EquationSearchDiagnostics.Rejection.NONFINITE_SCREEN); }
        void fitFailed() { reject(EquationSearchDiagnostics.Rejection.PARAMETER_FIT); }
        void fitRejected() { reject(EquationSearchDiagnostics.Rejection.FIT_VALIDATION); }
        void validationRejected() { reject(EquationSearchDiagnostics.Rejection.VALIDATION); }
        void duplicate() { reject(EquationSearchDiagnostics.Rejection.DUPLICATE); }
        void invalidFormula() { reject(EquationSearchDiagnostics.Rejection.INVALID_FORMULA); }
        void providerFailed() { reject(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE); }
        void evaluations(long count) { if (enabled) evaluations += count; }

        private void reject(EquationSearchDiagnostics.Rejection reason) {
            if (enabled) rejections.merge(reason, 1L, Long::sum);
        }

        void finish() {
            if (enabled && elapsed < 0) elapsed = Math.max(0, System.nanoTime() - started);
        }

        private EquationSearchDiagnostics.Stage snapshot() {
            return new EquationSearchDiagnostics.Stage(generator, level, proposed, refits, accepted, rejections,
                    elapsed < 0 ? Math.max(0, System.nanoTime() - started) : elapsed, evaluations);
        }
    }
}
