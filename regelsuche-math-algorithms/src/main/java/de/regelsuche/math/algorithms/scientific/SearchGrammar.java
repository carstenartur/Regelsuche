package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/** Synchronous search scope. Nested requests shadow their caller, including unconfigured requests. */
final class SearchGrammar {
    private static final ScopedValue<FormulaLanguage> ACTIVE = ScopedValue.newInstance();

    private SearchGrammar() {}

    static <T> T within(FormulaLanguage language, Supplier<T> action) {
        return ScopedValue.where(ACTIVE, language).call(action::get);
    }

    static FormulaLanguage current() { return ACTIVE.orElse(FormulaLanguage.unrestricted()); }

    static boolean accepts(EquationModel model) {
        var language = current();
        if (!language.restricted()) return true;
        var formula = model.archiveFormula();
        if (formula.filter(language::allows).isPresent()) return true;
        SearchTrace.record("grammar", formula.isPresent() ? "GRAMMAR" : "NO_ARCHIVE_FORMULA",
                formula.orElse(null), Double.NaN);
        return false;
    }

    static void filter(List<EquationModel> models) {
        if (current().restricted()) models.removeIf(model -> !accepts(model));
    }

    static ScientificFormula.Op[] ordered(ScientificFormula.Op[] source, boolean unary) {
        var language = current();
        if (language.equals(FormulaLanguage.unrestricted())) return source;
        var ops = new ArrayList<>(List.of(source));
        if (unary && (language.prefers(FormulaOperator.TAN) || language.restricted())) ops.add(ScientificFormula.Op.TAN);
        ops.removeIf(op -> !language.allows(FormulaOperator.valueOf(op.name())));
        ops.sort(Comparator.comparing(op -> !language.prefers(FormulaOperator.valueOf(op.name()))));
        return ops.toArray(ScientificFormula.Op[]::new);
    }
}
