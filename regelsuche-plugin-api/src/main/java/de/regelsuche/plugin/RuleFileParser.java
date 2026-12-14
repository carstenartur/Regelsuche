package de.regelsuche.plugin;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@de.regelsuche.api.StableApi(since = "1")
public final class RuleFileParser {
    private static final Pattern PROPERTY = Pattern.compile("^([A-Za-z][A-Za-z0-9_-]*):\\s*(.*)$");
    private static final Pattern CONDITION = Pattern.compile("^([A-Za-z][A-Za-z0-9_.-]*)\\s*:\\s*(\\S.*)$");
    private static final Pattern IMPORT = Pattern.compile("^import\\s+\"([^\"\\r\\n]+)\"$");
    private static final int MAX_IMPORT_DEPTH = 32;
    private static final int MAX_PACKAGE_FILES = 256;
    private static final int MAX_FILE_BYTES = 1_048_576;
    private static final long MAX_PACKAGE_BYTES = 8_388_608;

    /**
     * Reads a UTF-8 rule package, expanding quoted relative file imports at
     * their declaration positions. Each canonical file is included once in
     * depth-first order; imported declarations retain their own namespaces.
     *
     * <p>Imports resolve from the importing file's directory. Both normalized
     * paths and real paths must stay within the entry file's real parent
     * directory, so parent-relative imports within that tree are supported,
     * while absolute paths and symlinked import paths are rejected. Paths use forward
     * slashes. Packages admit at most 32 source levels, 256 unique files,
     * 1 MiB per file and 8 MiB total source bytes.</p>
     *
     * <p>Import failures are reported at the importing path and line. Syntax
     * diagnostics retain the path and line of their originating file.</p>
     *
     * @throws IllegalArgumentException if the entry file cannot be read
     */
    public RulePackage parse(Path path) {
        Objects.requireNonNull(path, "path");
        try {
            return new PackageReader(path, path.toRealPath()).read();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Could not read rule file " + path + ": " + ex.getMessage(), ex);
        }
    }

    RulePackage parse(Path path, List<String> lines) {
        return parse(path, lines, null);
    }

    private RulePackage parse(Path path, List<String> lines, List<ImportDirective> imports) {
        SourceState source = new SourceState(path, lines, imports);
        while (source.index < lines.size()) {
            parseNext(source);
        }
        if (!source.namespaces.isEmpty()) {
            sourceError(source, Math.max(1, lines.size()), "Unclosed namespace '" + source.namespaces.getLast() + "'");
        }
        if (!source.attributes.isEmpty()) {
            sourceError(source, Math.max(1, lines.size()), "Attributes require a following rule");
        }
        return new RulePackage(path, source.entries, source.diagnostics);
    }

    private void parseNext(SourceState source) {
        String line = source.lines.get(source.index).trim();
        if (isCommentOrEmpty(line)) {
            source.index++;
            return;
        }
        if (RuleDeclarationSyntax.startsWithKeyword(line, "import")) {
            parseImportDeclaration(source, line);
        } else if (RuleDeclarationSyntax.startsWithKeyword(line, "namespace")) {
            openNamespace(source, line);
        } else if (RuleDeclarationSyntax.startsWithKeyword(line, "end")) {
            closeNamespace(source, line);
        } else if (line.startsWith("@[")) {
            parseAttributes(source, line);
        } else {
            parseEntry(source, line);
            return;
        }
        source.index++;
    }

    private void parseImportDeclaration(SourceState source, String line) {
        Matcher declaration = IMPORT.matcher(line);
        if (!declaration.matches()) {
            sourceError(source, source.index + 1, "Expected import \"relative/path.rules\"");
        } else if (source.imports == null) {
            sourceError(source, source.index + 1, "File imports require parse(Path) for resolution");
        } else {
            source.imports.add(new ImportDirective(source.index + 1, declaration.group(1)));
        }
    }

    private void openNamespace(SourceState source, String line) {
        String name = line.substring("namespace".length()).trim();
        if (!name.matches("[A-Za-z_][A-Za-z0-9_]*(?:\\.[A-Za-z_][A-Za-z0-9_]*)*")) {
            sourceError(source, source.index + 1, "Invalid namespace '" + name + "'");
        } else {
            source.namespaces.add(name);
        }
    }

    private void closeNamespace(SourceState source, String line) {
        String name = line.substring(3).trim();
        if (source.namespaces.isEmpty() || (!name.isEmpty() && !name.equals(source.namespaces.getLast()))) {
            sourceError(source, source.index + 1, "Mismatched namespace end");
        } else {
            source.namespaces.removeLast();
        }
    }

    private void parseAttributes(SourceState source, String line) {
        try {
            source.attributes.addAll(RuleDeclarationSyntax.attributes(line));
        } catch (IllegalArgumentException ex) {
            sourceError(source, source.index + 1, ex.getMessage());
        }
    }

    private void parseEntry(SourceState source, String line) {
        RuleDeclarationSyntax.Header header;
        try {
            header = RuleDeclarationSyntax.header(line);
        } catch (IllegalArgumentException ex) {
            sourceError(source, source.index + 1, ex.getMessage());
            source.index++;
            return;
        }
        String id = source.namespaces.isEmpty() ? header.id() : String.join(".", source.namespaces) + "." + header.id();
        int lineNumber = source.index + 1;
        if (!source.ids.add(id)) {
            sourceError(source, lineNumber, "Duplicate entry id '" + id + "'");
        }
        source.index++;
        Map<String, Object> properties = readProperties(source, header);
        Entry entry = switch (header.kind()) {
            case "rule" -> buildRule(source.path, lineNumber, id, properties, source.diagnostics, header, source.attributes);
            case "macro" -> buildMacro(source.path, lineNumber, id, properties, source.diagnostics);
            default -> buildProfile(source.path, lineNumber, id, properties, source.diagnostics);
        };
        if (entry != null) {
            source.entries.add(entry);
            if (entry instanceof RuleDefinition rule) warnRepeatedPattern(source, rule);
        }
        if (!header.kind().equals("rule") && !source.attributes.isEmpty()) {
            sourceError(source, lineNumber, "Attributes apply only to rules");
        }
        source.attributes.clear();
    }

    private Map<String, Object> readProperties(SourceState source, RuleDeclarationSyntax.Header header) {
        Map<String, Object> properties = new LinkedHashMap<>();
        if (!header.equation().isEmpty()) properties.put("equation", header.equation());
        while (source.index < source.lines.size()) {
            String line = source.lines.get(source.index).trim();
            if (isCommentOrEmpty(line)) {
                source.index++;
                continue;
            }
            if (RuleDeclarationSyntax.startsDeclaration(line)) break;
            readProperty(source, header.kind(), properties, line);
        }
        return properties;
    }

    private void readProperty(SourceState source, String kind, Map<String, Object> properties, String line) {
        Matcher property = PROPERTY.matcher(line);
        if (!property.matches()) {
            if (kind.equals("rule") && line.contains("=") && !properties.containsKey("equation")) {
                properties.put("equation", line);
            } else {
                sourceError(source, source.index + 1, "Expected property '<name>: <value>'");
            }
            source.index++;
            return;
        }
        String key = property.group(1);
        String value = property.group(2).trim();
        if (properties.containsKey(key)) {
            sourceError(source, source.index + 1, "Duplicate property '" + key + "'");
        }
        source.index++;
        if (value.isEmpty()) {
            properties.putIfAbsent(key, readListItems(source));
        } else {
            properties.putIfAbsent(key, stripQuotes(value));
        }
    }

    private List<LineItem> readListItems(SourceState source) {
        List<LineItem> items = new ArrayList<>();
        while (source.index < source.lines.size()) {
            String line = source.lines.get(source.index).trim();
            if (isCommentOrEmpty(line)) {
                source.index++;
                continue;
            }
            if (!line.startsWith("-")) break;
            items.add(new LineItem(source.index + 1, stripQuotes(line.substring(1).trim())));
            source.index++;
        }
        return List.copyOf(items);
    }

    private void warnRepeatedPattern(SourceState source, RuleDefinition rule) {
        String existing = source.signatures.putIfAbsent(rule.pattern(), rule.id());
        if (existing != null) {
            source.diagnostics.add(new RuleFileDiagnostic(source.path, rule.line(), Severity.WARNING,
                "Rule '" + rule.id() + "' has the same source pattern as '" + existing + "'"));
        }
    }

    private void sourceError(SourceState source, int line, String message) {
        source.diagnostics.add(new RuleFileDiagnostic(source.path, line, Severity.ERROR, message));
    }

    /** Mutable cursor and per-file scope, owned by a single parse invocation. */
    private static final class SourceState {
        private final Path path;
        private final List<String> lines;
        private final List<ImportDirective> imports;
        private final List<Entry> entries = new ArrayList<>();
        private final List<RuleFileDiagnostic> diagnostics = new ArrayList<>();
        private final Set<String> ids = new LinkedHashSet<>();
        private final Map<String, String> signatures = new LinkedHashMap<>();
        private final List<String> namespaces = new ArrayList<>();
        private final List<String> attributes = new ArrayList<>();
        private int index;

        private SourceState(Path path, List<String> lines, List<ImportDirective> imports) {
            this.path = path;
            this.lines = lines;
            this.imports = imports;
        }
    }

    private record ImportDirective(int line, String path) { }

    private record EntryLocation(Path path, int line) { }

    private final class PackageReader {
        private final Path requestedPath;
        private final Path entryPath;
        private final Path rootDirectory;
        private final List<Entry> entries = new ArrayList<>();
        private final List<RuleFileDiagnostic> diagnostics = new ArrayList<>();
        private final Map<Entry, Path> sources = new IdentityHashMap<>();
        private final Map<String, EntryLocation> ids = new LinkedHashMap<>();
        private final Set<Path> seen = new LinkedHashSet<>();
        private final Set<Path> active = new LinkedHashSet<>();
        private final List<Path> files = new ArrayList<>();
        private long sourceBytes;

        private PackageReader(Path requestedPath, Path entryPath) {
            this.requestedPath = requestedPath;
            this.entryPath = entryPath;
            this.rootDirectory = entryPath.getParent();
        }

        private RulePackage read() throws IOException {
            expand(entryPath, entryPath, 1, 1);
            return new RulePackage(requestedPath, entries, diagnostics, sources, files);
        }

        private void expand(Path source, Path importer, int importLine, int depth) throws IOException {
            if (active.contains(source)) {
                error(importer, importLine, "Import cycle: " + active + " -> " + source);
                return;
            }
            if (seen.contains(source)) return;
            if (depth > MAX_IMPORT_DEPTH) {
                error(importer, importLine, "Import depth exceeds " + MAX_IMPORT_DEPTH);
                return;
            }
            if (seen.size() >= MAX_PACKAGE_FILES) {
                error(importer, importLine, "Package file count exceeds " + MAX_PACKAGE_FILES);
                return;
            }
            seen.add(source);
            List<String> lines;
            try {
                if (!Files.isRegularFile(source)) throw new IOException("Not a regular file: " + source);
                long size = Files.size(source);
                if (size > MAX_FILE_BYTES) {
                    error(importer, importLine, "Rule file byte limit exceeds " + MAX_FILE_BYTES + ": " + source);
                    return;
                }
                long remaining = MAX_PACKAGE_BYTES - sourceBytes;
                if (size > remaining) {
                    error(importer, importLine, "Rule package byte limit exceeds " + MAX_PACKAGE_BYTES);
                    sourceBytes = MAX_PACKAGE_BYTES;
                    return;
                }
                byte[] bytes;
                try (var input = Files.newInputStream(source)) {
                    bytes = input.readNBytes((int) Math.min(MAX_FILE_BYTES, remaining) + 1);
                }
                if (bytes.length > MAX_FILE_BYTES) {
                    error(importer, importLine, "Rule file byte limit exceeds " + MAX_FILE_BYTES + ": " + source);
                    return;
                }
                if (bytes.length > remaining) {
                    error(importer, importLine, "Rule package byte limit exceeds " + MAX_PACKAGE_BYTES);
                    sourceBytes = MAX_PACKAGE_BYTES;
                    return;
                }
                sourceBytes += bytes.length;
                lines = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes))
                    .toString().lines().toList();
            } catch (IOException ex) {
                if (depth == 1) throw ex;
                error(importer, importLine, "Could not read imported rule file " + source + ": " + ex.getMessage());
                return;
            }
            files.add(source);
            active.add(source);
            try {
                List<ImportDirective> imports = new ArrayList<>();
                RulePackage local = parse(source, lines, imports);
                diagnostics.addAll(local.diagnostics());
                int nextImport = 0;
                for (Entry entry : local.entries()) {
                    while (nextImport < imports.size() && imports.get(nextImport).line() < entry.line()) {
                        expandImport(source, imports.get(nextImport++), depth);
                    }
                    EntryLocation previous = ids.putIfAbsent(entry.id(), new EntryLocation(source, entry.line()));
                    if (previous != null && !previous.path().equals(source)) {
                        error(source, entry.line(), "Duplicate entry id '" + entry.id()
                            + "'; first declared at " + previous.path() + ":" + previous.line());
                    }
                    entries.add(entry);
                    sources.put(entry, source);
                }
                while (nextImport < imports.size()) expandImport(source, imports.get(nextImport++), depth);
            } finally {
                active.remove(source);
            }
        }

        private void expandImport(Path importer, ImportDirective declaration, int depth) throws IOException {
            Path relative;
            try {
                relative = Path.of(declaration.path());
            } catch (InvalidPathException ex) {
                error(importer, declaration.line(), "Invalid import path: " + ex.getMessage());
                return;
            }
            if (relative.isAbsolute() || declaration.path().matches("^[A-Za-z]:.*")
                    || declaration.path().contains("\\")) {
                error(importer, declaration.line(), "Imports require relative paths with '/' separators");
                return;
            }
            Path candidate = importer.getParent().resolve(relative).normalize();
            if (!candidate.startsWith(rootDirectory)) {
                error(importer, declaration.line(), "Import must stay within the entry file directory: " + declaration.path());
                return;
            }
            Path component = rootDirectory;
            for (Path name : rootDirectory.relativize(candidate)) {
                component = component.resolve(name);
                if (Files.isSymbolicLink(component)) {
                    error(importer, declaration.line(), "Symlinked import paths are not supported: " + declaration.path());
                    return;
                }
            }
            Path real;
            try {
                real = candidate.toRealPath();
            } catch (IOException ex) {
                error(importer, declaration.line(), "Could not read imported rule file " + candidate + ": " + ex.getMessage());
                return;
            }
            if (!real.startsWith(rootDirectory)) {
                error(importer, declaration.line(), "Import must stay within the entry file directory: " + declaration.path());
                return;
            }
            expand(real, importer, declaration.line(), depth + 1);
        }

        private void error(Path path, int line, String message) {
            diagnostics.add(new RuleFileDiagnostic(path, line, Severity.ERROR, message));
        }
    }

    private static boolean isCommentOrEmpty(String line) {
        return line.isEmpty() || line.startsWith("#") || line.startsWith("--");
    }

    private RuleDefinition buildRule(
        Path path,
        int lineNumber,
        String id,
        Map<String, Object> properties,
        List<RuleFileDiagnostic> diagnostics,
        RuleDeclarationSyntax.Header header,
        List<String> attributes
    ) {
        boolean typed = header.typed() || properties.containsKey("equation");
        if (properties.get("equation") instanceof String equation) {
            int separator = equation.indexOf('=');
            if (separator <= 0 || separator == equation.length() - 1
                    || equation.indexOf('=', separator + 1) >= 0
                    || properties.containsKey("pattern") || properties.containsKey("replace")) {
                diagnostics.add(new RuleFileDiagnostic(path, lineNumber, Severity.ERROR,
                    "Use exactly one equality, without additional pattern/replace fields"));
                return null;
            }
            properties.put("pattern", equation.substring(0, separator).trim());
            properties.put("replace", equation.substring(separator + 1).trim());
        }
        String pattern = stringProperty("pattern", properties, path, lineNumber, diagnostics);
        String replace = stringProperty("replace", properties, path, lineNumber, diagnostics);
        if (pattern == null || replace == null) {
            return null;
        }
        Set<String> mergedTags = new LinkedHashSet<>(attributes);
        mergedTags.addAll(listProperty("tags", properties));
        List<String> tags = List.copyOf(mergedTags);
        List<RuleCondition> conditions = conditionProperty("conditions", properties, path, lineNumber, diagnostics);
        String explanation = stringOrDefault("explanation", properties, "");
        String difficulty = stringOrDefault("difficulty", properties, "unspecified");
        RuleDirection direction = parseDirection(path, lineNumber, stringOrDefault("direction", properties, "forward"), diagnostics);
        int priority = intOrDefault(path, lineNumber, "priority", properties, 0, diagnostics);
        validateKnownProperties(path, lineNumber, properties,
            Set.of("pattern", "replace", "equation", "tags", "conditions", "explanation", "difficulty", "direction", "priority"), diagnostics);
        for (String forbidden : List.of("proof", "proof_status", "verified", "equivalence_preserving")) {
            if (properties.containsKey(forbidden)) diagnostics.add(new RuleFileDiagnostic(path, lineNumber,
                Severity.ERROR, "A declaration cannot assign proof authority through '" + forbidden + "'"));
        }
        return new RuleDefinition(id, lineNumber, pattern, replace, direction, priority, tags, conditions,
            explanation, difficulty, header.parameters(), header.hypotheses(), typed);
    }

    private MacroDefinition buildMacro(
        Path path,
        int lineNumber,
        String id,
        Map<String, Object> properties,
        List<RuleFileDiagnostic> diagnostics
    ) {
        String input = stringProperty("input", properties, path, lineNumber, diagnostics);
        String output = stringProperty("output", properties, path, lineNumber, diagnostics);
        if (input == null || output == null) {
            return null;
        }
        List<String> tags = listProperty("tags", properties);
        String explanation = stringOrDefault("explanation", properties, "");
        int priority = intOrDefault(path, lineNumber, "priority", properties, 0, diagnostics);
        String difficulty = stringOrDefault("difficulty", properties, "unspecified");
        validateKnownProperties(path, lineNumber, properties,
            Set.of("input", "output", "tags", "explanation", "priority", "difficulty"), diagnostics);
        return new MacroDefinition(id, lineNumber, input, output, explanation, tags, priority, difficulty);
    }

    private ProfileDefinition buildProfile(
        Path path,
        int lineNumber,
        String id,
        Map<String, Object> properties,
        List<RuleFileDiagnostic> diagnostics
    ) {
        List<String> enableTags = listProperty("enable_tags", properties);
        List<String> disableTags = listProperty("disable_tags", properties);
        List<String> whitelist = combinedListProperty(properties, "whitelist", "enable_rules");
        List<String> blacklist = combinedListProperty(properties, "blacklist", "disable_rules");
        validateKnownProperties(path, lineNumber, properties,
            Set.of("enable_tags", "disable_tags", "whitelist", "blacklist", "enable_rules", "disable_rules"),
            diagnostics);
        for (String ruleId : whitelist) {
            if (blacklist.contains(ruleId)) {
                diagnostics.add(new RuleFileDiagnostic(path, lineNumber, Severity.WARNING,
                    "Profile '" + id + "' lists '" + ruleId + "' in both whitelist and blacklist; blacklist wins"));
            }
        }
        if (enableTags.isEmpty() && disableTags.isEmpty() && whitelist.isEmpty() && blacklist.isEmpty()) {
            diagnostics.add(new RuleFileDiagnostic(path, lineNumber, Severity.WARNING,
                "Profile '" + id + "' has no tag or rule-id filters and has no effect"));
        }
        return new ProfileDefinition(id, lineNumber, enableTags, disableTags, whitelist, blacklist);
    }

    private void validateKnownProperties(
        Path path,
        int lineNumber,
        Map<String, Object> properties,
        Set<String> known,
        List<RuleFileDiagnostic> diagnostics
    ) {
        for (String key : properties.keySet()) {
            if (!known.contains(key)) {
                diagnostics.add(new RuleFileDiagnostic(path, lineNumber, Severity.WARNING,
                    "Unknown property '" + key + "'"));
            }
        }
    }

    private String stringProperty(
        String key,
        Map<String, Object> properties,
        Path path,
        int lineNumber,
        List<RuleFileDiagnostic> diagnostics
    ) {
        Object value = properties.get(key);
        if (value instanceof String string && !string.isBlank()) {
            return string;
        }
        diagnostics.add(new RuleFileDiagnostic(path, lineNumber, Severity.ERROR,
            "Missing required property '" + key + "'"));
        return null;
    }

    private String stringOrDefault(String key, Map<String, Object> properties, String defaultValue) {
        Object value = properties.get(key);
        return value instanceof String string ? string : defaultValue;
    }

    private int intOrDefault(
        Path path,
        int lineNumber,
        String key,
        Map<String, Object> properties,
        int defaultValue,
        List<RuleFileDiagnostic> diagnostics
    ) {
        Object value = properties.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof String string) {
            try {
                return Integer.parseInt(string);
            } catch (NumberFormatException ex) {
                diagnostics.add(new RuleFileDiagnostic(path, lineNumber, Severity.ERROR,
                    "Property '" + key + "' must be an integer"));
                return defaultValue;
            }
        }
        diagnostics.add(new RuleFileDiagnostic(path, lineNumber, Severity.ERROR,
            "Property '" + key + "' must be an integer"));
        return defaultValue;
    }

    @SuppressWarnings("unchecked")
    private List<String> listProperty(String key, Map<String, Object> properties) {
        Object value = properties.get(key);
        if (value instanceof List<?> list) {
            return list.stream()
                .map(item -> item instanceof LineItem li ? li.value() : (String) item)
                .toList();
        }
        if (value instanceof String string && !string.isBlank()) {
            return List.of(stripQuotes(string));
        }
        return List.of();
    }

    private List<String> combinedListProperty(Map<String, Object> properties, String... keys) {
        List<String> values = new ArrayList<>();
        for (String key : keys) {
            values.addAll(listProperty(key, properties));
        }
        return List.copyOf(values);
    }

    @SuppressWarnings("unchecked")
    private List<LineItem> lineItemsProperty(String key, Map<String, Object> properties, int defaultLine) {
        Object value = properties.get(key);
        if (value instanceof List<?> list) {
            return list.stream()
                .map(item -> item instanceof LineItem li ? li : new LineItem(defaultLine, (String) item))
                .toList();
        }
        if (value instanceof String string && !string.isBlank()) {
            return List.of(new LineItem(defaultLine, stripQuotes(string)));
        }
        return List.of();
    }

    private List<RuleCondition> conditionProperty(
        String key,
        Map<String, Object> properties,
        Path path,
        int lineNumber,
        List<RuleFileDiagnostic> diagnostics
    ) {
        List<LineItem> items = lineItemsProperty(key, properties, lineNumber);
        List<RuleCondition> conditions = new ArrayList<>();
        for (LineItem item : items) {
            Matcher matcher = CONDITION.matcher(item.value());
            if (!matcher.matches()) {
                diagnostics.add(new RuleFileDiagnostic(path, item.line(), Severity.ERROR,
                    "Condition '" + item.value() + "' must use '<name>: <value>'"));
                continue;
            }
            conditions.add(new RuleCondition(matcher.group(1), matcher.group(2)));
        }
        return List.copyOf(conditions);
    }

    private RuleDirection parseDirection(
        Path path,
        int lineNumber,
        String direction,
        List<RuleFileDiagnostic> diagnostics
    ) {
        try {
            return RuleDirection.valueOf(direction.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            diagnostics.add(new RuleFileDiagnostic(path, lineNumber, Severity.ERROR,
                "Unknown direction '" + direction + "' (expected forward, backward or both)"));
            return RuleDirection.FORWARD;
        }
    }

    private String stripQuotes(String value) {
        if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
            || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    /** Pairs a source-file line number with a parsed string value. */
    private record LineItem(int line, String value) {}

    public sealed interface Entry permits RuleDefinition, MacroDefinition, ProfileDefinition {
        String id();

        int line();
    }

    public enum RuleDirection {
        FORWARD,
        BACKWARD,
        BOTH
    }

    public enum Severity {
        WARNING,
        ERROR
    }

    public record RuleDefinition(
        String id,
        int line,
        String pattern,
        String replace,
        RuleDirection direction,
        int priority,
        List<String> tags,
        List<RuleCondition> conditions,
        String explanation,
        String difficulty,
        List<RuleParameter> parameters,
        List<RuleHypothesis> hypotheses,
        boolean typed
    ) implements Entry {
        public RuleDefinition(String id, int line, String pattern, String replace, RuleDirection direction,
                int priority, List<String> tags, List<RuleCondition> conditions, String explanation, String difficulty) {
            this(id, line, pattern, replace, direction, priority, tags, conditions, explanation, difficulty,
                List.of(), List.of(), false);
        }

        public RuleDefinition {
            tags = List.copyOf(tags);
            conditions = List.copyOf(conditions);
            parameters = List.copyOf(parameters);
            hypotheses = List.copyOf(hypotheses);
        }
    }

    public enum RuleValueType { REAL }

    public record RuleParameter(String name, RuleValueType type) {
        public RuleParameter {
            if (name == null || !name.matches("[A-Za-z_][A-Za-z0-9_]*"))
                throw new IllegalArgumentException("Invalid parameter name");
            Objects.requireNonNull(type, "type");
        }
    }

    public record RuleHypothesis(String name, String predicate) {
        public RuleHypothesis {
            if (name == null || !name.matches("[A-Za-z_][A-Za-z0-9_]*"))
                throw new IllegalArgumentException("Invalid hypothesis name");
            if (predicate == null || predicate.isBlank()) throw new IllegalArgumentException("Empty hypothesis");
        }
    }

    public record RuleCondition(String name, String value) {
    }

    public record MacroDefinition(
        String id,
        int line,
        String input,
        String output,
        String explanation,
        List<String> tags,
        int priority,
        String difficulty
    ) implements Entry {
        public MacroDefinition {
            tags = List.copyOf(tags);
        }
    }

    public record ProfileDefinition(
        String id,
        int line,
        List<String> enableTags,
        List<String> disableTags,
        List<String> whitelist,
        List<String> blacklist
    ) implements Entry {
        public ProfileDefinition {
            enableTags = List.copyOf(enableTags);
            disableTags = List.copyOf(disableTags);
            whitelist = List.copyOf(whitelist);
            blacklist = List.copyOf(blacklist);
        }
    }

    /**
     * Expanded entries, diagnostics and the complete local source closure.
     * Origin lookup uses entry identity so even conflicting equal declarations
     * keep their separate locations. Files are immutable and listed once in
     * depth-first first-visit order, including import-only source files.
     */
    public record RulePackage(Path path, List<Entry> entries, List<RuleFileDiagnostic> diagnostics,
            Map<Entry, Path> sources, List<Path> files) {
        /** Constructs a single-source package for compatibility with existing callers. */
        public RulePackage(Path path, List<Entry> entries, List<RuleFileDiagnostic> diagnostics) {
            this(path, entries, diagnostics, localSources(path, entries), List.of(path));
        }

        public RulePackage {
            Objects.requireNonNull(path, "path");
            entries = List.copyOf(entries);
            diagnostics = List.copyOf(diagnostics);
            var origins = new IdentityHashMap<Entry, Path>();
            for (Entry entry : entries) {
                origins.put(entry, Objects.requireNonNull(sources.get(entry), "entry source"));
            }
            sources = Collections.unmodifiableMap(origins);
            files = List.copyOf(new LinkedHashSet<>(files));
        }

        /** Returns the originating source file of an entry belonging to this package. */
        public Path sourceOf(Entry entry) {
            Path source = sources.get(Objects.requireNonNull(entry, "entry"));
            if (source == null) throw new IllegalArgumentException("Entry does not belong to this package: " + entry.id());
            return source;
        }

        /** Compares package values and ordered origins, independently of entry object identity. */
        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof RulePackage rulePackage
                && path.equals(rulePackage.path) && entries.equals(rulePackage.entries)
                && diagnostics.equals(rulePackage.diagnostics) && files.equals(rulePackage.files)
                && sourcePaths().equals(rulePackage.sourcePaths());
        }

        /** Returns the hash for package values and ordered entry origins. */
        @Override
        public int hashCode() {
            return Objects.hash(path, entries, diagnostics, files, sourcePaths());
        }

        private List<Path> sourcePaths() {
            return entries.stream().map(this::sourceOf).toList();
        }

        private static Map<Entry, Path> localSources(Path path, List<Entry> entries) {
            var sources = new IdentityHashMap<Entry, Path>();
            for (Entry entry : entries) sources.put(entry, path);
            return sources;
        }

        public boolean hasErrors() {
            return diagnostics.stream().anyMatch(diagnostic -> diagnostic.severity() == Severity.ERROR);
        }
    }

    public record RuleFileDiagnostic(Path path, int line, Severity severity, String message) {
        public String format() {
            return severity + " " + path.getFileName() + ":" + line + " - " + message;
        }
    }
}
