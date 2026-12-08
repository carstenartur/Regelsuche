package de.regelsuche.validation;

import de.regelsuche.equivalence.EquivalenceService;
import de.regelsuche.equivalence.AssumptionAwareEquivalenceService;
import de.regelsuche.transform.Transformation;
import de.regelsuche.transform.TransformationEngine;
import java.util.ArrayList;
import java.util.List;

public class RewriteRuleValidationService {
    private final TransformationEngine transformationEngine;
    private final OracleValidator unguardedOracle;
    private final AssumptionAwareEquivalenceService assumptionAwareEquivalenceService;

    public RewriteRuleValidationService(TransformationEngine transformationEngine, EquivalenceService equivalenceService) {
        this(transformationEngine, equivalenceService, null);
    }

    public RewriteRuleValidationService(TransformationEngine transformationEngine,
        EquivalenceService equivalenceService,
        AssumptionAwareEquivalenceService assumptionAwareEquivalenceService) {
        this.transformationEngine = transformationEngine;
        this.unguardedOracle = equivalenceService == null
            ? (source, target) -> OracleValidator.OracleValidation.unavailable("No equivalence checker configured")
            : new SymPyOracleValidator(equivalenceService);
        this.assumptionAwareEquivalenceService = assumptionAwareEquivalenceService;
    }

    public List<RewriteRuleValidationResult> validate(List<String> expressions) {
        List<RewriteRuleValidationResult> results = new ArrayList<>();
        for (String expression : expressions) {
            for (Transformation transformation : transformationEngine.transform(expression)) {
                if (!transformation.assumptions().isEmpty()) {
                    results.add(validateGuarded(expression, transformation));
                    continue;
                }
                var evaluation = unguardedOracle.validateEquivalence(expression, transformation.transformedExpression());
                var status = switch (evaluation.status()) {
                    case AGREE -> RewriteValidationStatus.VALIDATED;
                    case DISAGREE -> RewriteValidationStatus.REJECTED;
                    case SAMPLE_AGREEMENT -> RewriteValidationStatus.SAMPLE_AGREEMENT;
                    case SAMPLE_DISAGREEMENT -> RewriteValidationStatus.SAMPLE_DISAGREEMENT;
                    case UNAVAILABLE -> RewriteValidationStatus.UNKNOWN;
                };
                results.add(new RewriteRuleValidationResult(
                    expression,
                    transformation.transformedExpression(),
                    transformation.rule(),
                    status,
                    evaluation.evidence()
                ));
            }
        }
        return results;
    }

    private RewriteRuleValidationResult validateGuarded(String expression, Transformation transformation) {
        RewriteValidationStatus status = RewriteValidationStatus.UNKNOWN;
        String evidence = "Guarded rewrite requires assumption-aware equivalence validation";
        if (assumptionAwareEquivalenceService != null) {
            var evaluation = assumptionAwareEquivalenceService.evaluate(expression,
                transformation.transformedExpression(), transformation.assumptions());
            status = switch (evaluation.status()) {
                case CONFIRMED -> RewriteValidationStatus.VALIDATED;
                case REFUTED -> RewriteValidationStatus.REJECTED;
                case MISSING_ASSUMPTION, UNSUPPORTED -> RewriteValidationStatus.UNKNOWN;
            };
            evidence = evaluation.detail();
        }
        return new RewriteRuleValidationResult(expression, transformation.transformedExpression(),
            transformation.rule(), status, evidence, transformation.assumptions());
    }

    public boolean allValidated(List<String> expressions) {
        List<RewriteRuleValidationResult> results = validate(expressions);
        return !results.isEmpty() && results.stream().allMatch(result -> result.status() == RewriteValidationStatus.VALIDATED);
    }
}
