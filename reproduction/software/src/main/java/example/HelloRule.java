package example;

import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.plugin.RegelsuchePlugin;
import de.regelsuche.plugin.RuleRegistry;
import de.regelsuche.transform.PatternExpr;
import de.regelsuche.transform.PatternRewriteRule;
import java.util.ServiceLoader;

/** Load an author-supplied identity through the published plugin API. */
public final class HelloRule implements RegelsuchePlugin {
    @Override public String id() { return "hello-rule"; }
    @Override public String name() { return "Add zero"; }
    @Override public String version() { return "1.0.0"; }

    @Override
    public void registerRules(RuleRegistry rules) {
        var a = PatternExpr.var("a");
        rules.register(new PatternRewriteRule("hello-add-zero",
                PatternExpr.op(BinaryOperator.ADD, a, PatternExpr.num(0)), a));
    }

    public static void main(String[] args) {
        var rules = new RuleRegistry();
        ServiceLoader.load(RegelsuchePlugin.class).forEach(plugin -> plugin.registerRules(rules));
        var rule = rules.enabledRules().stream()
                .filter(candidate -> candidate.id().equals("hello-add-zero"))
                .findFirst().orElseThrow(() -> new AssertionError("plugin service was not loaded"));
        var parser = new ExpressionParser();
        Expr before = parser.parseTerm("x + 0");
        if (!rule.matches(before)) throw new AssertionError("expected an exact match");
        Expr after = rule.apply(before);
        if (!after.equals(parser.parseTerm("x"))) throw new AssertionError("expected x");
        if (rule.matches(parser.parseTerm("x + 1")))
            throw new AssertionError("a different right operand must be rejected");
        if (!after.equals(rule.apply(before))) throw new AssertionError("retained step did not replay");
        System.out.println("rule=" + rule.id());
        System.out.println("before=" + ExpressionFormatter.format(before));
        System.out.println("after=" + ExpressionFormatter.format(after));
        System.out.println("replay=VERIFIED");
        System.out.println("negative=REJECTED");
        System.out.println("proof=AUTHOR_SUPPLIED_IDENTITY");
    }
}
