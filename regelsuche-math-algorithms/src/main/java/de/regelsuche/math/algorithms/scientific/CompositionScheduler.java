package de.regelsuche.math.algorithms.scientific;

/**
 * Per-invocation budget routing. Every live branch receives a first block.
 * Thereafter a bounded reward from fitting error competes with an exploration
 * bonus. Finished branches immediately release their remaining share.
 */
final class CompositionScheduler {
    private final boolean adaptive;
    private final int[] pulls;
    private final double[] reward;
    private int total;

    CompositionScheduler(boolean adaptive, int count) {
        this.adaptive = adaptive;
        this.pulls = new int[count];
        this.reward = new double[count];
    }

    int next() {
        int best = -1;
        double high = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < pulls.length; i++) {
            if (pulls[i] < 0) continue;
            if (pulls[i] == 0) return i;
            double score = adaptive ? reward[i] + Math.sqrt(Math.log1p(total) / pulls[i]) : -pulls[i];
            if (score > high) {
                best = i;
                high = score;
            }
        }
        return best;
    }

    void observe(int branch, double loss, boolean finished) {
        if (finished) {
            pulls[branch] = -1;
            return;
        }
        total++;
        pulls[branch]++;
        double quality = Double.isFinite(loss) ? 1 / (1 + Math.sqrt(Math.max(0, loss))) : 0;
        reward[branch] += (quality - reward[branch]) / pulls[branch];
    }
}
