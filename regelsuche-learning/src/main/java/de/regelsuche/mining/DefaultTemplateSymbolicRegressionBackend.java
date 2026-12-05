package de.regelsuche.mining;

import de.regelsuche.math.algorithms.scientific.ScalarTemplateRegression;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;

/** Internal template backend used as the default symbolic-regression baseline. */
public final class DefaultTemplateSymbolicRegressionBackend implements SymbolicRegressionBackend {
    @Override
    public List<SymbolicRegressionSample> extractSamples(List<SuccessfulTransformationPath> paths, int minimumSupport) {
        if (paths == null || paths.size() < minimumSupport) {
            return List.of();
        }
        List<SymbolicRegressionSample> samples = paths.stream()
            .map(DefaultTemplateSymbolicRegressionBackend::sample)
            .flatMap(java.util.Optional::stream)
            .sorted(Comparator.comparing(SymbolicRegressionSample::pathId))
            .toList();
        return samples.size() < minimumSupport ? List.of() : samples;
    }

    @Override
    public List<SymbolicRegressionFittedResult> fit(List<SymbolicRegressionSample> samples, int minimumSupport) {
        if (samples == null || samples.size() < minimumSupport) {
            return List.of();
        }
        List<ScalarTemplateRegression.Sample> points = new ArrayList<>(samples.size());
        for (int i = 0; i < samples.size(); i++) {
            SymbolicRegressionSample sample = samples.get(i);
            points.add(new ScalarTemplateRegression.Sample(i, sample.x(), sample.y()));
        }
        return ScalarTemplateRegression.fit(points, minimumSupport).stream()
            .map(fit -> new SymbolicRegressionFittedResult(fit.templateName(), fit.expression(),
                fit.supportingSamples().stream().map(point -> samples.get(point.index())).toList(),
                fit.maxResidual(), fit.confidence()))
            .toList();
    }

    static String format(double value) {
        return ScalarTemplateRegression.format(value);
    }

    private static java.util.Optional<SymbolicRegressionSample> sample(SuccessfulTransformationPath path) {
        if (path == null) {
            return java.util.Optional.empty();
        }
        OptionalDouble x = parseNumber(path.originalExpression());
        OptionalDouble y = parseNumber(path.targetExpression());
        if (x.isEmpty() || y.isEmpty()) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(new SymbolicRegressionSample(path.id(), x.getAsDouble(), y.getAsDouble()));
    }

    private static OptionalDouble parseNumber(String expression) {
        if (expression == null || expression.isBlank()) {
            return OptionalDouble.empty();
        }
        try {
            return OptionalDouble.of(Double.parseDouble(expression.trim()));
        } catch (NumberFormatException ignored) {
            return OptionalDouble.empty();
        }
    }

}
