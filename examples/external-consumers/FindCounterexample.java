import de.regelsuche.validation.CounterexampleSearchService.CounterexampleBudget;
import de.regelsuche.validation.CounterexampleSearchService.HypothesisInput;
import de.regelsuche.validation.DeterministicCounterexampleSearchService;
import java.util.List;

class FindCounterexample {
    public static void main(String[] args) {
        if (args.length != 0 && args.length != 2) {
            throw new IllegalArgumentException("Pass no arguments or two quoted expressions: 'left' 'right'");
        }

        String left = args.length == 0 ? "(x + 1)^2" : args[0];
        String right = args.length == 0 ? "x^2 + 1" : args[1];
        var hypothesis = new HypothesisInput("candidate-rewrite", left, right, List.of());
        var budget = new CounterexampleBudget(0, true, false, 1L, false, true, 0, 0L);
        var result = new DeterministicCounterexampleSearchService().search(hypothesis, budget);
        System.out.println("rule=" + left + " -> " + right);
        System.out.println("status=" + result.status());
        result.counterexample().ifPresentOrElse(witness -> {
            System.out.println("assignment=" + String.join(", ", witness.assignments()));
            System.out.println("left=" + witness.leftValue());
            System.out.println("right=" + witness.rightValue());
        }, () -> System.out.println("explanation=" + result.explanation()));
    }
}
