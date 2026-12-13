package de.regelsuche.plugin;

import de.regelsuche.plugin.RuleFileParser.RuleDefinition;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Writes canonical rule declarations while preserving their represented
 * semantics and metadata, including typed parameters and named hypotheses.
 * Qualified namespace identities are emitted directly. Source line positions
 * and original whitespace are not preserved, and no proof authority is added.
 *
 * <p>Quoted property values retain the parser's literal quote/backslash
 * behavior. Multiline values and other definitions that the file syntax cannot
 * represent losslessly are rejected explicitly.</p>
 */
public final class RuleFileWriter {
    /**
     * Writes one typed equation or legacy rule block, with a final newline.
     *
     * @throws NullPointerException if the definition or a required value is null
     * @throws IllegalArgumentException if the definition cannot round-trip losslessly
     */
    public String write(RuleDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        if (!definition.typed() && (!definition.parameters().isEmpty() || !definition.hypotheses().isEmpty())) {
            throw new IllegalArgumentException("Legacy rules cannot carry typed binders: " + definition.id());
        }
        StringBuilder output = new StringBuilder("rule ").append(singleLine(definition.id(), "id"));
        for (var parameter : definition.parameters()) {
            output.append(" (").append(parameter.name()).append(" : ")
                .append(switch (parameter.type()) { case REAL -> "Real"; }).append(')');
        }
        for (var hypothesis : definition.hypotheses()) {
            output.append(" (").append(hypothesis.name()).append(" : ")
                .append(singleLine(hypothesis.predicate(), "hypothesis")).append(')');
        }
        if (definition.typed()) {
            output.append(" : ").append(singleLine(definition.pattern(), "pattern"))
                .append(" = ").append(singleLine(definition.replace(), "replace")).append('\n');
        } else {
            output.append(":\n");
            property(output, "pattern", definition.pattern());
            property(output, "replace", definition.replace());
        }
        output.append("  direction: ").append(Objects.requireNonNull(definition.direction(), "direction")
            .name().toLowerCase(Locale.ROOT)).append('\n');
        output.append("  priority: ").append(definition.priority()).append('\n');
        if (!definition.tags().isEmpty()) {
            output.append("  tags:\n");
            for (String tag : definition.tags()) item(output, tag);
        }
        if (!definition.conditions().isEmpty()) {
            output.append("  conditions:\n");
            for (var condition : definition.conditions()) {
                item(output, singleLine(condition.name(), "condition name") + ": "
                    + singleLine(condition.value(), "condition value"));
            }
        }
        property(output, "explanation", definition.explanation());
        property(output, "difficulty", definition.difficulty());
        String source = output.toString();
        verifyRoundTrip(definition, source);
        return source;
    }

    /**
     * Writes rules in list order, separating declarations with a blank line.
     * An empty list produces empty text. Duplicate identities are rejected.
     */
    public String writeRules(List<RuleDefinition> definitions) {
        Objects.requireNonNull(definitions, "definitions");
        var ids = new LinkedHashSet<String>();
        StringBuilder output = new StringBuilder();
        for (RuleDefinition definition : definitions) {
            Objects.requireNonNull(definition, "definition");
            if (!ids.add(definition.id())) {
                throw new IllegalArgumentException("Duplicate entry id '" + definition.id() + "'");
            }
            if (!output.isEmpty()) output.append('\n');
            output.append(write(definition));
        }
        return output.toString();
    }

    private static void property(StringBuilder output, String name, String value) {
        output.append("  ").append(name).append(": \"").append(singleLine(value, name)).append("\"\n");
    }

    private static void item(StringBuilder output, String value) {
        output.append("    - \"").append(singleLine(value, "list item")).append("\"\n");
    }

    private static String singleLine(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Multiline " + name + " cannot be represented in rule-file syntax");
        }
        return value;
    }

    private static void verifyRoundTrip(RuleDefinition expected, String source) {
        var parsed = new RuleFileParser().parse(Path.of("export.rules"), source.lines().toList());
        if (parsed.hasErrors() || parsed.entries().size() != 1
                || !(parsed.entries().getFirst() instanceof RuleDefinition actual)) {
            throw new IllegalArgumentException("Rule '" + expected.id()
                + "' cannot be represented in rule-file syntax: " + parsed.diagnostics());
        }
        var sameLine = new RuleDefinition(expected.id(), actual.line(), expected.pattern(), expected.replace(),
            expected.direction(), expected.priority(), expected.tags(), expected.conditions(), expected.explanation(),
            expected.difficulty(), expected.parameters(), expected.hypotheses(), expected.typed());
        if (!sameLine.equals(actual)) {
            throw new IllegalArgumentException("Rule '" + expected.id() + "' cannot round-trip losslessly in rule-file syntax");
        }
    }
}
