package de.regelsuche.didactic;

import de.regelsuche.equivalence.EquivalenceService;
import de.regelsuche.input.InputRequest;
import de.regelsuche.input.InputType;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.validation.OracleValidator.OracleValidation;
import de.regelsuche.validation.OracleValidator.OracleValidationStatus;
import java.util.Objects;
import java.util.Optional;

/**
 * Validates a single student-provided intermediate step (spec item 7).
 *
 * <p>Given the {@code currentExpression} (what the student saw) and the
 * {@code studentStep} (what the student wrote), the validator reports
 * whether the step is:</p>
 *
 * <ul>
 *   <li><b>mathematically correct</b> — i.e. equivalent to the current
 *       expression — using the existing {@link EquivalenceService};</li>
 *   <li><b>didactically appropriate</b> for the configured
 *       {@link DifficultyLevel} — a deep or otherwise complex expression
 *       on a beginner level is correct but not a good step;</li>
 *   <li>or matches a known {@link MisconceptionRule} via the
 *       {@link MisconceptionDetector}.</li>
 * </ul>
 *
 * <p>The result is a small immutable {@link Result} record that callers
 * (REST endpoint, future UI, tests) can pattern-match on.</p>
 */
public final class StudentStepValidator {

    /** Outcome of a single validation. */
    public record Result(
        OracleValidation evidence,
        boolean didacticallyAppropriate,
        String message,
        Optional<MisconceptionRule> misconception
    ) {
        public Result {
            Objects.requireNonNull(evidence, "evidence");
            Objects.requireNonNull(message, "message");
            Objects.requireNonNull(misconception, "misconception");
        }
        public boolean correct() { return evidence.status() == OracleValidationStatus.AGREE; }
        public boolean decided() { return correct() || evidence.status() == OracleValidationStatus.DISAGREE; }
    }

    private final EquivalenceService equivalence;
    private final MisconceptionDetector misconceptions;
    private final DidacticCostModel costModel;
    private final ExpressionScorer scorer = new ExpressionScorer();

    public StudentStepValidator(EquivalenceService equivalence) {
        this(equivalence,
            new MisconceptionDetector(equivalence),
            new DidacticCostModel());
    }

    public StudentStepValidator(EquivalenceService equivalence,
                                MisconceptionDetector misconceptions,
                                DidacticCostModel costModel) {
        this.equivalence    = Objects.requireNonNull(equivalence, "equivalence");
        this.misconceptions = Objects.requireNonNull(misconceptions, "misconceptions");
        this.costModel      = Objects.requireNonNull(costModel, "costModel");
    }

    /** Convenience overload using the constructor's {@link DidacticCostModel#level()}. */
    public Result validate(String currentExpression, String studentStep) {
        return validate(currentExpression, studentStep, costModel.level());
    }

    public Result validate(String currentExpression, String studentStep, DifficultyLevel level) {
        Objects.requireNonNull(currentExpression, "currentExpression");
        Objects.requireNonNull(studentStep, "studentStep");
        Objects.requireNonNull(level, "level");

        if (studentStep.isBlank()) {
            return new Result(OracleValidation.unavailable("empty step"), false, "Der Schritt ist leer.", Optional.empty());
        }
        OracleValidation evidence = StudentStepEvidence.assess(equivalence, currentExpression, studentStep);
        if (evidence.status() == OracleValidationStatus.DISAGREE) {
            Optional<MisconceptionRule> misconception = misconceptions.matchTermShape(currentExpression, studentStep);
            String message = misconception.map(rule -> "Typischer Fehler erkannt: " + rule.typicalCause()
                + " " + rule.correctionSuggestion()).orElse("Der Schritt ist mathematisch nicht äquivalent zur Ausgangsform.");
            return new Result(evidence, false, message, misconception);
        }
        if (evidence.status() != OracleValidationStatus.AGREE) {
            String message = switch (evidence.status()) {
                case SAMPLE_AGREEMENT -> "Die numerischen Stichproben stimmen überein. Die Gleichwertigkeit bleibt offen.";
                case SAMPLE_DISAGREEMENT -> "Die numerischen Stichproben unterscheiden sich. Ein exakter Gegenbeleg fehlt.";
                default -> "Für diesen Schritt liegt kein entscheidender Gleichwertigkeitsnachweis vor.";
            };
            return new Result(evidence, false, message, Optional.empty());
        }

        boolean appropriate = isWithinDifficulty(studentStep, level);
        if (!appropriate) {
            return new Result(evidence, false,
                "Der Schritt ist mathematisch korrekt, aber für die gewählte "
                    + "Schwierigkeitsstufe (" + level + ") zu komplex.",
                Optional.empty());
        }
        return new Result(evidence, true,
            "Schritt akzeptiert.", Optional.empty());
    }

    private boolean isWithinDifficulty(String expression, DifficultyLevel level) {
        DidacticCostModel scoped = level == costModel.level()
            ? costModel
            : new DidacticCostModel(level, costModel.profile());
        int cost;
        try {
            var ast = new ExpressionParser()
                .parse(new InputRequest(InputType.TERM, expression))
                .terms()
                .getFirst();
            cost = scoped.cost(expression, ast, scorer.score(expression));
        } catch (RuntimeException ex) {
            cost = Integer.MAX_VALUE;
        }
        return cost < complexityBudget(level);
    }

    private static int complexityBudget(DifficultyLevel level) {
        return switch (level) {
            case GRUNDSCHULE  -> 30;
            case MITTELSTUFE  -> 80;
            case OBERSTUFE    -> 200;
            case UNIVERSITAET -> 600;
            case EXPERTE      -> Integer.MAX_VALUE;
        };
    }
}
