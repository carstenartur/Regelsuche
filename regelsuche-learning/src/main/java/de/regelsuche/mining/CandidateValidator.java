package de.regelsuche.mining;

import de.regelsuche.assumption.ExpressionDefinedness;
import de.regelsuche.ast.Expr;
import de.regelsuche.equivalence.EquivalenceService;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.validation.CandidateProofStatus;
import de.regelsuche.validation.OracleValidator;
import de.regelsuche.validation.SymPyOracleValidator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CandidateValidator {
    private final EquivalenceService equivalenceService;
    private final OracleValidator oracle;
    private final RulePatternParser patternParser;
    private final RulePatternInstantiator patternInstantiator;
    private final FreshBindingGenerator freshBindingGenerator;
    private final ParameterRelationEvaluator parameterRelationEvaluator;
    private final ExpressionParser expressionParser = new ExpressionParser();

    public CandidateValidator(EquivalenceService equivalenceService) {
        this(
            equivalenceService,
            new RulePatternParser(),
            new RulePatternInstantiator(),
            new FreshBindingGenerator(),
            new ParameterRelationEvaluator()
        );
    }

    CandidateValidator(
        EquivalenceService equivalenceService,
        RulePatternParser patternParser,
        RulePatternInstantiator patternInstantiator,
        FreshBindingGenerator freshBindingGenerator,
        ParameterRelationEvaluator parameterRelationEvaluator
    ) {
        this.equivalenceService = equivalenceService;
        this.oracle = new SymPyOracleValidator(equivalenceService);
        this.patternParser = patternParser;
        this.patternInstantiator = patternInstantiator;
        this.freshBindingGenerator = freshBindingGenerator;
        this.parameterRelationEvaluator = parameterRelationEvaluator;
    }

    public boolean validate(GeneralizedPattern pattern) {
        return proofStatus(pattern).atLeast(CandidateProofStatus.VALIDATED_BY_EXAMPLES);
    }

    public CandidateProofStatus proofStatus(GeneralizedPattern pattern) {
        RulePatternNode left = patternParser.parse(pattern.leftPattern());
        RulePatternNode right = patternParser.parse(pattern.rightPattern());
        Set<String> leftPlaceholders = new LinkedHashSet<>();
        Set<String> rightPlaceholders = new LinkedHashSet<>();
        collectPlaceholders(left, leftPlaceholders);
        collectPlaceholders(right, rightPlaceholders);
        Set<String> placeholders = new LinkedHashSet<>(leftPlaceholders);
        placeholders.addAll(rightPlaceholders);
        if (!validateFreshExamples(left, right, placeholders, pattern.parameterRelations())) {
            return CandidateProofStatus.OBSERVED;
        }

        // The oracle accepts bare expressions. It cannot carry mining premises or
        // prove that removing a potentially partial expression binding preserves its domain.
        if (pattern.hasUnresolvedPremises()
                || !ExpressionDefinedness.isTotal(expressionParser.parseTerm(pattern.leftPattern()))
                || !ExpressionDefinedness.isTotal(expressionParser.parseTerm(pattern.rightPattern()))) {
            return CandidateProofStatus.VALIDATED_BY_EXAMPLES;
        }
        var observation = oracle.validateEquivalence(pattern.leftPattern(), pattern.rightPattern());
        return switch (observation.status()) {
            case AGREE -> pattern.parameterRelations().isEmpty() && leftPlaceholders.equals(rightPlaceholders)
                ? CandidateProofStatus.SYMBOLICALLY_VERIFIED : CandidateProofStatus.VALIDATED_BY_EXAMPLES;
            case DISAGREE -> CandidateProofStatus.REJECTED;
            case SAMPLE_AGREEMENT, SAMPLE_DISAGREEMENT, UNAVAILABLE -> CandidateProofStatus.VALIDATED_BY_EXAMPLES;
        };
    }

    public boolean validateGeneratedExpressionInstantiations(GeneralizedPattern pattern) {
        RulePatternNode leftPattern = patternParser.parse(pattern.leftPattern());
        RulePatternNode rightPattern = patternParser.parse(pattern.rightPattern());
        Set<String> placeholders = new LinkedHashSet<>();
        collectPlaceholders(leftPattern, placeholders);
        collectPlaceholders(rightPattern, placeholders);
        Set<String> expressionPlaceholders = new LinkedHashSet<>();
        for (String placeholder : placeholders) {
            if (placeholder.matches("[A-Z]")) {
                expressionPlaceholders.add(placeholder);
            }
        }
        if (expressionPlaceholders.isEmpty()) {
            return false;
        }
        for (String sample : List.of("x", "y", "x + 1", "2*x", "x^2", "n + 2")) {
            Map<String, Expr> bindings = new LinkedHashMap<>();
            Expr sampleExpression = expressionParser.parseTerm(sample);
            for (String placeholder : expressionPlaceholders) {
                bindings.put(placeholder, sampleExpression);
            }
            String left = ExpressionFormatter.format(patternInstantiator.instantiate(leftPattern, bindings));
            String right = ExpressionFormatter.format(patternInstantiator.instantiate(rightPattern, bindings));
            if (!equivalenceService.areEquivalent(left, right)) {
                return false;
            }
        }
        return true;
    }

    private boolean validateFreshExamples(RulePatternNode leftPattern, RulePatternNode rightPattern,
                                          Set<String> placeholders, List<String> relations) {
        Set<String> independentPlaceholders = independentPlaceholders(placeholders, relations);
        for (Map<String, Integer> baseBindings : freshBindingGenerator.generate(independentPlaceholders)) {
            Map<String, Expr> bindings = parameterRelationEvaluator.completeBindings(
                placeholders,
                baseBindings,
                relations
            );
            String left = ExpressionFormatter.format(patternInstantiator.instantiate(leftPattern, bindings));
            String right = ExpressionFormatter.format(patternInstantiator.instantiate(rightPattern, bindings));
            if (!equivalenceService.areEquivalent(left, right)) {
                return false;
            }
        }
        return true;
    }

    private Set<String> independentPlaceholders(Set<String> placeholders, java.util.List<String> parameterRelations) {
        Set<String> independent = new LinkedHashSet<>(placeholders);
        independent.removeAll(parameterRelationEvaluator.relationTargets(parameterRelations));
        return independent;
    }

    private void collectPlaceholders(RulePatternNode node, Set<String> placeholders) {
        if (node instanceof PatternVariable variable && isPlaceholder(variable.name())) {
            placeholders.add(variable.name());
        } else if (node instanceof PatternBinary binary) {
            collectPlaceholders(binary.left(), placeholders);
            collectPlaceholders(binary.right(), placeholders);
        } else if (node instanceof PatternFunction function) {
            for (RulePatternNode argument : function.arguments()) {
                collectPlaceholders(argument, placeholders);
            }
        }
    }

    private boolean isPlaceholder(String name) {
        return name.matches("[A-Z]") || name.matches("N\\d+");
    }
}
