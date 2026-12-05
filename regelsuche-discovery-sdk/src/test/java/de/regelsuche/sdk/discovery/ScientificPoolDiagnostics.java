package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Matrix;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Task;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Post-fit benchmark diagnostic: minimum over candidates of the maximum external relative error. */
final class ScientificPoolDiagnostics {
    private ScientificPoolDiagnostics() {}

    static void header(BufferedWriter output) throws IOException {
        line(output, "draw", "task", "subset", "width", "outer", "features", "candidates",
                "standard_id", "standard_ood", "relative_id", "relative_ood", "pool_id", "pool_ood",
                "pool_joint", "joint_rank", "joint_family");
    }

    static void write(BufferedWriter output, Path draw, Task task, int width, int outer,
                      List<EquationModel> models, int relative, Matrix id, Matrix ood) throws IOException {
        var standard = models.isEmpty() ? null : models.getFirst();
        var selected = relative < 0 ? null : models.get(relative);
        double standardId = worst(standard, id, Double.POSITIVE_INFINITY);
        double standardOod = worst(standard, ood, Double.POSITIVE_INFINITY);
        double relativeId = worst(selected, id, Double.POSITIVE_INFINITY);
        double relativeOod = worst(selected, ood, Double.POSITIVE_INFINITY);
        double poolId = Math.min(standardId, relativeId);
        double poolOod = Math.min(standardOod, relativeOod);
        double standardJoint = Math.max(standardId, standardOod);
        double relativeJoint = Math.max(relativeId, relativeOod);
        double poolJoint = Math.min(standardJoint, relativeJoint);
        int winner = models.isEmpty() ? -1 : (standardJoint <= relativeJoint ? 0 : relative);
        for (int i = 1; i < models.size(); i++) {
            if (i == relative) continue;
            var model = models.get(i);
            // Beyond both bounds, remaining rows cannot improve either minimum.
            double in = worst(model, id, Math.max(poolId, poolJoint));
            double out = worst(model, ood, in >= poolJoint ? poolOod : Math.max(poolOod, poolJoint));
            poolId = Math.min(poolId, in);
            poolOod = Math.min(poolOod, out);
            if (Math.max(in, out) < poolJoint) {
                poolJoint = Math.max(in, out);
                winner = i;
            }
        }
        line(output, draw.getFileName(), task.id(), task.subset(), width, outer, id.x()[0].length,
                models.size(), standardId, ood == null ? "NA" : standardOod, relativeId,
                ood == null ? "NA" : relativeOod, poolId, ood == null ? "NA" : poolOod, poolJoint,
                winner + 1, winner < 0 ? "NA" : models.get(winner).family());
    }

    static double worst(EquationModel model, Matrix data, double bound) {
        if (data == null) return 0;
        if (model == null) return Double.POSITIVE_INFINITY;
        double maximum = 0;
        for (int row = 0; row < data.y().length; row++) {
            double prediction = model.predict(data.x()[row]);
            if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
            double target = data.y()[row];
            double error = Math.abs(prediction - target);
            if (target == 0 && error > 0) return Double.POSITIVE_INFINITY;
            if (target != 0) maximum = Math.max(maximum, error / Math.abs(target));
            if (maximum > bound) break;
        }
        return maximum;
    }
}
