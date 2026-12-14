package de.regelsuche.cli;

import de.regelsuche.cli.core.CliCommandRegistry;
import de.regelsuche.cli.core.CliOptions;
import de.regelsuche.discovery.DiscoveredTransformation;
import de.regelsuche.equivalence.SymPyEquivalenceService;
import de.regelsuche.example.AlgebraicExampleGenerator;
import de.regelsuche.export.DefaultTransformationExportService;
import de.regelsuche.export.ExportFileService;
import de.regelsuche.export.TransformationExportService;
import de.regelsuche.graph.ExpressionGraphStore;
import de.regelsuche.graph.InMemoryExpressionGraphStore;
import de.regelsuche.input.InputRequest;
import de.regelsuche.input.InputType;
import de.regelsuche.inventory.InMemoryRuleInventoryRepository;
import de.regelsuche.inventory.ReusableRule;
import de.regelsuche.inventory.RuleInventoryRepository;
import de.regelsuche.mining.DiscoverySettings;
import de.regelsuche.mining.KnownRuleRepository;
import de.regelsuche.mining.RuleCandidate;
import de.regelsuche.mining.RuleCandidateListener;
import de.regelsuche.mining.RuleCandidateMiner;
import de.regelsuche.mining.RuleDiscoveryService;
import de.regelsuche.knowledge.CoreRulePack;
import de.regelsuche.knowledge.CoreRuleCatalog;
import de.regelsuche.knowledge.KnowledgePackSelection;
import de.regelsuche.knowledge.RuleInventoryManifest;
import de.regelsuche.knowledge.RuleProfile;
import de.regelsuche.notify.ConsoleNotifier;
import de.regelsuche.plugin.PluginRuntime;
import de.regelsuche.plugin.PluginRuntimeConfig;
import de.regelsuche.plugin.PluginCatalogEntry;
import de.regelsuche.plugin.PluginDirectoryWatcher;
import de.regelsuche.plugin.PluginExtensionRegistry;
import de.regelsuche.plugin.PluginReloadResult;
import de.regelsuche.plugin.RuleDebugReport;
import de.regelsuche.plugin.RuleFileCompiler;
import de.regelsuche.plugin.RuleFileParseException;
import de.regelsuche.plugin.RuleFileParser;
import de.regelsuche.plugin.RuleFileWriter;
import de.regelsuche.plugin.RuleRegistry;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.SearchHeuristic;
import de.regelsuche.search.TransformationSearchService;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.transform.CalcDerivationFormatter;
import de.regelsuche.app.transform.SymPyTransformationEngine;
import de.regelsuche.transform.Transformation;
import de.regelsuche.transform.TransformationEngine;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Dispatches CLI subcommands ({@code discover}, {@code transform},
 * {@code inventory list/export}, {@code path show}) used by the
 * {@link de.regelsuche.App} entry point.
 */
public class CliRouter {
    private final PrintStream out;
    private final ExportFileService exportFileService;
    private final TransformationExportService exportService;
    private final ExpressionGraphStore graphStore;
    private final RuleInventoryRepository inventoryRepository;
    private final boolean ownsResources;

    public CliRouter() {
        this(
            System.out,
            new InMemoryExpressionGraphStore(),
            new InMemoryRuleInventoryRepository(),
            new DefaultTransformationExportService(),
            true
        );
    }

    public CliRouter(
        PrintStream out,
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        TransformationExportService exportService,
        boolean ownsResources
    ) {
        this.out = out;
        this.graphStore = graphStore;
        this.inventoryRepository = inventoryRepository;
        this.exportService = exportService;
        this.exportFileService = new ExportFileService(exportService);
        this.ownsResources = ownsResources;
    }

    public static boolean isSubcommand(String token) {
        return CliCommandRegistry.defaults().contains(token);
    }

    private int runRepresentations(String[] args) {
        if (args.length != 2 || !java.util.Set.of("analyze", "replay", "solve", "verify-solution").contains(args[0])) {
            out.println("Usage: representations analyze|solve <request.json> | replay|verify-solution <artifact.json>");
            return 1;
        }
        try (var input = java.nio.file.Files.newInputStream(java.nio.file.Path.of(args[1]))) {
            var json = new de.regelsuche.http.StreamingJsonRequestBody(4 * 1024 * 1024).readObject(input);
            if (args[0].equals("solve")) {
                out.print(de.regelsuche.math.algorithms.linalg.LinearRepresentationJson.solve(json));
            } else if (args[0].equals("verify-solution")) {
                out.print(de.regelsuche.math.algorithms.linalg.LinearRepresentationJson.replay(json));
            } else if (args[0].equals("replay")) {
                out.print(de.regelsuche.math.algorithms.linalg.MatrixPreparationJson.replay(json));
            } else {
                var request = de.regelsuche.math.algorithms.linalg.MatrixPreparationJson.readRequest(json);
                var result = new de.regelsuche.math.algorithms.linalg.MatrixPreparation().analyze(request);
                out.print(de.regelsuche.math.algorithms.linalg.MatrixPreparationJson.toJson(result));
            }
            return 0;
        } catch (java.io.IOException | IllegalArgumentException | ArithmeticException exception) {
            out.println("Representation request failed: " + exception.getMessage());
            return 1;
        }
    }

    public int run(String[] args) {
        try {
            String command = args[0].toLowerCase(Locale.ROOT);
            String[] rest = Arrays.copyOfRange(args, 1, args.length);
            return switch (command) {
                case "discover" -> runDiscover(rest);
                case "domains" -> runDomains(rest);
                case "transform" -> runTransform(rest);
                case "inventory" -> runInventory(rest);
                case "path" -> runPath(rest);
                case "benchmark" -> runBenchmark(rest);
                case "serve" -> runServe(rest);
                case "explain" -> runExplain(rest);
                case "plugins" -> runPlugins(rest);
                case "rules" -> runRules(rest);
                case "representations" -> runRepresentations(rest);
                default -> {
                    out.println("Unknown command: " + command);
                    yield 1;
                }
            };
        } finally {
            if (ownsResources) {
                close(graphStore);
                close(inventoryRepository);
            }
        }
    }

    private int runDomains(String[] args) {
        if (args.length > 0) {
            if (args[0].equals("experiment")) return de.regelsuche.discovery.cli.ActiveExperimentCommand.run(
                Arrays.copyOfRange(args, 1, args.length), out);
            if (args[0].equals("monitor")) return ScientificMonitorCommand.run(
                Arrays.copyOfRange(args, 1, args.length), System.in, out);
            if (args[0].equals("installed")) return de.regelsuche.plugin.InstalledDiscoveryCommand.run(
                Arrays.copyOfRange(args, 1, args.length), out, System.getenv());
            if (args[0].equals("review-subject") || args[0].equals("verify-review")) {
                return de.regelsuche.literature.DomainSnapshotNoveltyReview.command(args, out);
            }
        }
        return de.regelsuche.sdk.discovery.cli.DiscoveryCli.execute(args, out, Thread.currentThread().getContextClassLoader());
    }

    private int runDiscover(String[] args) {
        CliOptions options = CliOptions.parse(args);
        int min = Integer.parseInt(options.getOrDefault("min", "1"));
        int max = Integer.parseInt(options.getOrDefault("max", "3"));
        List<String> formats = options.csv("export");
        String directory = options.getOrDefault("dir", ExportFileService.DEFAULT_DIRECTORY);

        RuleDiscoveryService discovery = new RuleDiscoveryService(
            new AlgebraicExampleGenerator(),
            new AstRewriteTransformationEngine(),
            new SymPyEquivalenceService(),
            new ExpressionScorer(),
            graphStore,
            new RuleCandidateMiner(new KnownRuleRepository()),
            RuleCandidateListener.NOOP,
            new de.regelsuche.search.strategy.BestFirstSearchStrategy(),
            DiscoverySettings.collectingEquivalentPaths()
        );

        try {
            List<RuleCandidate> candidates = discovery.discover(min, max);
            out.println("Found " + candidates.size() + " rule candidate(s).");
            List<DiscoveredTransformation> transformations = graphStore.discoveredTransformations();
            transformations.stream()
                .max((a, b) -> Integer.compare(a.totalImprovement(), b.totalImprovement()))
                .ifPresent(best -> out.println("Best improvement: "
                    + best.originalExpression() + " -> " + best.improvedExpression()
                    + " (Δ=" + best.totalImprovement() + ")"));
            if (candidates.isEmpty() && transformations.isEmpty()) {
                out.println("Hinweis: Keine Regel und keine Verbesserung gefunden. "
                    + "Bereich (--min/--max) oder Suchtiefe erhöhen.");
            }

            if (!formats.isEmpty()) {
                try {
                    List<Path> written = exportFileService.writeAll(
                        Paths.get(directory),
                        formats,
                        transformations,
                        candidates,
                        inventoryRepository.findAll()
                    );
                    for (Path path : written) {
                        out.println("Exported " + transformations.size()
                            + " transformations to " + path.toAbsolutePath());
                    }
                } catch (Exception ex) {
                    out.println("Export failed: " + ex.getMessage());
                    return 2;
                }
            }
            return 0;
        } finally {
            discovery.shutdown();
        }
    }

    private int runTransform(String[] args) {
        if (args.length > 0 && (args[0].equals("--runtime-request") || args[0].equals("--runtime-replay"))) {
            if (args.length != 2) {
                out.println("Usage: transform --runtime-request <request.json> | --runtime-replay <artifact.json>");
                return 1;
            }
            try (var input = java.nio.file.Files.newInputStream(java.nio.file.Path.of(args[1]));
                    var runtime = de.regelsuche.runtime.SafeRuntimeAdapter.open(PluginRuntimeConfig.defaults())) {
                var json = new de.regelsuche.http.StreamingJsonRequestBody(
                    de.regelsuche.runtime.RuntimeArtifactLimits.MAX_ARTIFACT_BYTES).readObject(input);
                out.print(args[0].equals("--runtime-replay") ? runtime.replay(json) : runtime.analyze(json));
                return 0;
            } catch (java.io.IOException | IllegalArgumentException exception) {
                out.println("Runtime request failed: " + exception.getMessage());
                return 1;
            }
        }
        if (args.length == 0) {
            out.println("Usage: transform <expression>");
            return 1;
        }
        String expression = String.join(" ", args);
        try (PluginRuntime runtime = new PluginRuntime(PluginRuntimeConfig.defaults())) {
            TransformationEngine pluginEngine = runtime.createTransformationEngine();
            TransformationEngine symPyEngine = new SymPyTransformationEngine();
            TransformationEngine engine = expr -> {
                LinkedHashSet<Transformation> combined = new LinkedHashSet<>(symPyEngine.transform(expr));
                combined.addAll(pluginEngine.transform(expr));
                return new ArrayList<>(combined);
            };
            TransformationSearchService service = new TransformationSearchService(
                engine,
                graphStore,
                new SearchHeuristic(5, 500, 2),
                new ConsoleNotifier()
            );
            service.submit(new InputRequest(InputType.TERM, expression)).join();
            service.getBestSolution().ifPresentOrElse(
                best -> out.println("Best simplification: " + best.simplifiedExpression()),
                () -> out.println("No simplification found yet")
            );
            service.shutdown();
            return 0;
        }
    }

    private int runPlugins(String[] args) {
        String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("package")) {
            return de.regelsuche.plugin.PluginPackageCommand.run(Arrays.copyOfRange(args, 1, args.length), out, System.getenv());
        }
        CliOptions options = CliOptions.parse(Arrays.copyOfRange(args, Math.min(1, args.length), args.length));
        Path pluginsDir = Paths.get(options.getOrDefault("dir", "plugins"));
        Path rulesDir = Paths.get(options.getOrDefault("rules", "rules"));

        switch (sub) {
            case "list" -> {
                try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
                    pluginsDir,
                    rulesDir,
                    true,
                    java.util.Set.of(),
                    java.util.Set.of()
                ))) {
                    if (runtime.loadedPlugins().isEmpty()) {
                        out.println("No plugins loaded.");
                    } else {
                        runtime.loadedPlugins().forEach(plugin -> {
                            PluginCatalogEntry entry = PluginCatalogEntry.from(plugin);
                            String capabilities = plugin.capabilities().isEmpty()
                                ? "-"
                                : String.join(", ", plugin.capabilities());
                            String dependencies = entry.dependencies().isEmpty()
                                ? "-"
                                : entry.dependencies().stream()
                                    .map(dependency -> dependency.pluginId() + " " + dependency.versionConstraint()
                                        + (dependency.optional() ? " (optional)" : "")
                                        + " [" + dependency.status() + "]")
                                    .collect(java.util.stream.Collectors.joining(", "));
                            String compatibilityIssues = entry.compatibilityIssues().isEmpty()
                                ? "-"
                                : String.join(", ", entry.compatibilityIssues());
                            String provenance = entry.provenance().isBlank() ? "-" : entry.provenance();
                            String trustWarnings = entry.trustWarnings().isEmpty()
                                ? "-"
                                : String.join(", ", entry.trustWarnings());
                            out.println(
                                entry.id() + " " + entry.version()
                                    + " (" + entry.source() + ", " + (entry.enabled() ? "enabled" : "disabled") + ")"
                                    + " name=\"" + entry.name() + "\""
                                    + " api=" + entry.apiVersion()
                                    + " minCore=" + entry.minimumCoreVersion()
                                    + " capabilities=[" + capabilities + "]"
                                    + " compatibility=" + entry.compatibility()
                                    + " compatibilityIssues=[" + compatibilityIssues + "]"
                                    + " dependencies=[" + dependencies + "]"
                                    + " provenance=" + provenance
                                    + " signaturePresent=" + entry.signaturePresent()
                                    + " signatureVerified=" + entry.signatureVerified()
                                    + " trustedSource=" + entry.trustedSource()
                                    + " warnings=[" + trustWarnings + "]"
                            );
                        });
                    }
                    runtime.diagnostics().forEach(diagnostic -> out.println("WARN " + diagnostic.message()));
                    return 0;
                }
            }
            case "reload" -> {
                try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
                    pluginsDir,
                    rulesDir,
                    true,
                    java.util.Set.of(),
                    java.util.Set.of()
                ))) {
                    PluginReloadResult result = runtime.reloadWithResult();
                    out.println("Reload complete.");
                    result.pluginChanges().forEach(change -> out.println("  plugin " + change.type() + " " + change.id()));
                    result.ruleFileChanges().forEach(change -> out.println("  rulefile " + change.type() + " " + change.id()));
                    result.diagnostics().forEach(diagnostic -> out.println("  WARN " + diagnostic.message()));
                    result.conflicts().forEach(conflict ->
                        out.println("  CONFLICT " + String.join(", ", conflict.ruleIds())));
                    result.cyclicConflicts().forEach(conflict ->
                        out.println("  CYCLE " + String.join(", ", conflict.ruleIds())));
                    return 0;
                }
            }
            case "status" -> {
                try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
                    pluginsDir,
                    rulesDir,
                    true,
                    java.util.Set.of(),
                    java.util.Set.of()
                ))) {
                    out.println("Plugins directory: " + pluginsDir.toAbsolutePath());
                    out.println("Rules directory: " + rulesDir.toAbsolutePath());
                    out.println("Plugins loaded: " + runtime.loadedPlugins().size());
                    out.println("Rules loaded: " + runtime.registeredRules().size());
                    out.println("Rule files: " + runtime.loadedRuleFiles().size());
                    out.println("Conflicts: " + runtime.conflicts().size());
                    out.println("Cyclic conflicts: " + runtime.cyclicConflicts().size());
                    runtime.diagnostics().forEach(diagnostic -> out.println("WARN " + diagnostic.message()));
                    return 0;
                }
            }
            case "watch" -> {
                try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
                    pluginsDir,
                    rulesDir,
                    true,
                    java.util.Set.of(),
                    java.util.Set.of()
                ))) {
                    out.println("Watching " + pluginsDir + " and " + rulesDir + " for changes. Press Ctrl+C to stop.");
                    try (PluginDirectoryWatcher watcher = new PluginDirectoryWatcher(
                        runtime,
                        java.time.Duration.ofMillis(500),
                        result -> {
                            out.println("[reload] Reload triggered.");
                            result.pluginChanges().forEach(change ->
                                out.println("  plugin " + change.type() + " " + change.id()));
                            result.ruleFileChanges().forEach(change ->
                                out.println("  rulefile " + change.type() + " " + change.id()));
                            result.diagnostics().stream()
                                .filter(diagnostic -> !diagnostic.message().contains("Activation profile"))
                                .forEach(diagnostic -> out.println("  WARN " + diagnostic.message()));
                        }
                    )) {
                        watcher.start();
                        Thread.currentThread().join();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return 0;
                } catch (IOException ex) {
                    out.println("Watch failed: " + ex.getMessage());
                    return 2;
                }
            }
            default -> {
                out.println("Usage: plugins list|reload|watch|status [--dir PATH] [--rules PATH]");
                return 1;
            }
        }
    }

    /**
     * Builds a knowledge pack selection from {@code --rule-profile},
     * {@code --enable-pack} and {@code --disable-pack} options.
     */
    private static KnowledgePackSelection parsePackSelection(CliOptions options) {
        String profileId = options.getOrDefault("rule-profile", "");
        KnowledgePackSelection selection = profileId.isBlank()
            ? KnowledgePackSelection.CORE
            : KnowledgePackSelection.profile(RuleProfile.fromId(profileId));
        for (String packId : options.csv("enable-pack")) {
            selection = selection.enablePack(packId);
        }
        for (String packId : options.csv("disable-pack")) {
            selection = selection.disablePack(packId);
        }
        CoreRuleCatalog.enabledPackIds(selection);
        return selection;
    }

    private void printCorePacks(KnowledgePackSelection selection) {
        java.util.Set<String> enabled = CoreRuleCatalog.enabledPackIds(selection);
        for (CoreRulePack pack : CoreRuleCatalog.packs()) {
            boolean packEnabled = enabled.contains(pack.packId());
            out.println("core-pack " + pack.packId() + " (tier=" + pack.tier().id() + ", "
                + (packEnabled ? "enabled" : "disabled") + ", rules=" + pack.ruleIds().size() + ")");
            for (String ruleId : pack.ruleIds()) {
                out.println("  rule " + ruleId + " (pack=" + pack.packId()
                    + ", tier=" + pack.tier().id() + ", "
                    + (packEnabled ? "enabled" : "disabled") + ")");
            }
        }
    }

    private int runRules(String[] args) {
        if (args.length == 0) {
            out.println("Usage: rules list|packs|validate|conflicts|profiles|debug|calc|import|export|lean-export");
            return 1;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        return switch (sub) {
            case "list" -> runRulesList(rest);
            case "packs" -> runRulesPacks(rest);
            case "validate" -> runRulesValidate(rest);
            case "conflicts" -> runRulesConflicts(rest);
            case "profiles" -> runRulesProfiles(rest);
            case "import" -> runRulesImportCommand(rest);
            case "export" -> runRulesExportCommand(rest);
            case "debug" -> runRulesDebugCommand(rest);
            case "calc" -> runRulesCalc(rest);
            case "lean-export" -> runRulesLeanExport(rest);
            default -> {
                out.println("Unknown rules command: " + sub);
                yield 1;
            }
        };
    }

    private int runRulesList(String[] args) {
        CliOptions options = CliOptions.parse(args);
        Path rulesDir = Paths.get(options.getOrDefault("dir", "rules"));
        String profile = options.getOrDefault("profile", "");
        KnowledgePackSelection selection = parsePackSelectionOrReport(options);
        if (selection == null) {
            return 1;
        }
        try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
            Paths.get("plugins"),
            rulesDir,
            true,
            java.util.Set.of(),
            java.util.Set.of(),
            profile,
            selection
        ))) {
            printCorePacks(selection);
            printRuntimeRules(runtime);
            printRuntimeExtensions(runtime);
            RuleInventoryManifest manifest = runtime.ruleInventoryManifest();
            out.println("rule-inventory profile=" + manifest.profileId()
                + " rules=" + manifest.ruleIds().size()
                + " hash=" + manifest.contentHash());
            runtime.diagnostics().forEach(diagnostic -> out.println("WARN " + diagnostic.message()));
            return 0;
        }
    }

    private KnowledgePackSelection parsePackSelectionOrReport(CliOptions options) {
        try {
            return parsePackSelection(options);
        } catch (IllegalArgumentException ex) {
            out.println("ERROR " + ex.getMessage());
            return null;
        }
    }

    private void printRuntimeRules(PluginRuntime runtime) {
        if (runtime.registeredRules().isEmpty()) {
            out.println("No plugin or rule-file rules loaded.");
        } else {
            runtime.registeredRules().forEach(rule -> out.println(rule.type() + " "
                + rule.id() + " (" + rule.source() + ", tier=plugin, "
                + (rule.enabled() ? "enabled" : "disabled") + ")"));
        }
        runtime.macroRegistry().registrations()
            .forEach(macro -> out.println("macro " + macro.id() + " (" + macro.source() + ", "
                + (macro.enabled() ? "enabled" : "disabled") + ")"));
    }

    private void printRuntimeExtensions(PluginRuntime runtime) {
        printExtensions("search-strategy", runtime.searchStrategyRegistry().registrations());
        printExtensions("heuristic", runtime.heuristicRegistry().registrations());
        printExtensions("cost-function", runtime.costFunctionRegistry().registrations());
        printExtensions("renderer", runtime.rendererRegistry().registrations());
        printExtensions("explanation", runtime.explanationRegistry().registrations());
        printExtensions("parser-extension", runtime.parserExtensionRegistry().registrations());
        printExtensions("example", runtime.exampleRegistry().registrations());
    }

    private int runRulesPacks(String[] args) {
        KnowledgePackSelection selection = parsePackSelectionOrReport(CliOptions.parse(args));
        if (selection == null) {
            return 1;
        }
        printCorePacks(selection);
        return 0;
    }

    private int runRulesValidate(String[] args) {
        if (args.length == 0) {
            out.println("Usage: rules validate <file.regelsuche>");
            return 1;
        }
        Path file = Paths.get(args[0]);
        try {
            new PluginRuntime.RuleFileLoader().load(file, new de.regelsuche.plugin.RuleRegistry(),
                new de.regelsuche.plugin.MacroRegistry());
            out.println("Rule file is valid: " + file.toAbsolutePath());
            return 0;
        } catch (RuleFileParseException ex) {
            ex.diagnostics().forEach(diagnostic -> out.println(diagnostic.format()));
            return 2;
        }
    }

    private int runRulesConflicts(String[] args) {
        CliOptions options = CliOptions.parse(args);
        Path rulesDir = Paths.get(options.getOrDefault("dir", "rules"));
        try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
            Paths.get("plugins"),
            rulesDir,
            true,
            java.util.Set.of(),
            java.util.Set.of()
        ))) {
            if (runtime.conflicts().isEmpty() && runtime.cyclicConflicts().isEmpty()) {
                out.println("No rule conflicts detected.");
            } else {
                runtime.conflicts().forEach(conflict -> out.println(
                    "CONFLICT competing rules share source pattern: "
                        + String.join(", ", conflict.ruleIds())));
                runtime.cyclicConflicts().forEach(cycle -> out.println(
                    "CYCLE inverse rules can loop indefinitely: "
                        + String.join(", ", cycle.ruleIds())));
            }
            return 0;
        }
    }

    private int runRulesProfiles(String[] args) {
        CliOptions options = CliOptions.parse(args);
        Path rulesDir = Paths.get(options.getOrDefault("dir", "rules"));
        String activeProfile = options.getOrDefault("profile", "");
        try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
            Paths.get("plugins"),
            rulesDir,
            true,
            java.util.Set.of(),
            java.util.Set.of(),
            activeProfile
        ))) {
            if (runtime.profiles().isEmpty()) {
                out.println("No activation profiles loaded.");
            } else {
                runtime.profiles().forEach(profile -> out.println(
                    "profile " + profile.id()
                        + (profile.id().equals(runtime.activeProfile()) ? " [active]" : "")
                        + " (enable: " + String.join(", ", profile.enableTags())
                        + "; disable: " + String.join(", ", profile.disableTags())
                        + "; whitelist: " + String.join(", ", profile.whitelist())
                        + "; blacklist: " + String.join(", ", profile.blacklist()) + ")"));
            }
            runtime.diagnostics().forEach(diagnostic -> out.println("WARN " + diagnostic.message()));
            return 0;
        }
    }

    private int runRulesImportCommand(String[] args) {
        if (args.length == 0) {
            out.println("Usage: rules import <file-or-dir> [--into rules/]");
            return 1;
        }
        CliOptions options = CliOptions.parse(args);
        Path source = Paths.get(args[0]);
        Path targetDir = Paths.get(options.getOrDefault("into", "rules"));
        return runRulesImport(source, targetDir);
    }

    private int runRulesExportCommand(String[] args) {
        CliOptions options = CliOptions.parse(args);
        Path rulesDir = Paths.get(options.getOrDefault("dir", "rules"));
        Path outputDir = Paths.get(options.getOrDefault("out", "exports"));
        String profile = options.getOrDefault("profile", "");
        return runRulesExport(rulesDir, outputDir, profile);
    }

    private int runRulesDebugCommand(String[] args) {
        if (args.length == 0) {
            out.println("Usage: rules debug <expression> [--dir rules/]");
            return 1;
        }
        CliOptions options = CliOptions.parse(args);
        Path rulesDir = Paths.get(options.getOrDefault("dir", "rules"));
        return runRulesDebug(args[0], rulesDir);
    }

    private int runRulesCalc(String[] args) {
        CliOptions options = CliOptions.parse(args);
        String stepsOption = options.get("steps");
        String fileOption = options.get("file");
        if (args.length == 0 || args[0].startsWith("--")
                || fileOption == null || fileOption.isBlank()
                || stepsOption == null || stepsOption.isBlank()) {
            out.println("Usage: rules calc <expression> --file <file.regelsuche> --steps <rule-id,...>");
            return 1;
        }
        List<String> ruleIds = Arrays.stream(stepsOption.split(",", -1)).map(String::trim).toList();
        if (ruleIds.stream().anyMatch(String::isEmpty)) {
            out.println("Usage: rules calc <expression> --file <file.regelsuche> --steps <rule-id,...>");
            return 1;
        }
        try {
            String initial = args[0];
            new de.regelsuche.parse.ExpressionParser().parseTerm(initial);
            RuleRegistry registry = loadRuleFile(Paths.get(fileOption));
            List<CalcDerivationFormatter.Step> steps = new ArrayList<>();
            String current = initial;
            for (String id : ruleIds) {
                var rule = registry.requireRule(id);
                // Explicit rule selection needs no growth heuristic; two results
                // already establish that a step requires an occurrence choice.
                List<Transformation> candidates = new AstRewriteTransformationEngine(
                    List.of(rule), Integer.MAX_VALUE, 2).transform(current);
                if (candidates.isEmpty()) {
                    throw new IllegalArgumentException("Step " + (steps.size() + 1)
                        + " rule " + id + ": no applicable transformation");
                }
                if (candidates.size() != 1) {
                    throw new IllegalArgumentException("Step " + (steps.size() + 1)
                        + " rule " + id + ": ambiguous application; multiple transformations match");
                }
                Transformation transformation = candidates.getFirst();
                steps.add(new CalcDerivationFormatter.Step(current, transformation));
                current = transformation.transformedExpression();
            }
            out.print(new CalcDerivationFormatter().format(initial, steps));
            return 0;
        } catch (IllegalArgumentException exception) {
            out.println("Calculation failed: " + exception.getMessage());
            return 2;
        }
    }

    private int runRulesLeanExport(String[] args) {
        CliOptions options = CliOptions.parse(args);
        String ruleId = options.get("rule");
        String destination = options.get("out");
        if (args.length == 0 || args[0].startsWith("--")
                || ruleId == null || ruleId.isBlank() || destination == null || destination.isBlank()) {
            out.println("Usage: rules lean-export <file.regelsuche> --rule <registered-rule-id> --out <path>");
            return 1;
        }
        try {
            RuleRegistry registry = loadRuleFile(Paths.get(args[0]));
            String artifact = new RuleLeanExporter().export(registry.requireRule(ruleId));
            Path file = Paths.get(destination).toAbsolutePath().normalize();
            Files.createDirectories(file.getParent());
            Files.writeString(file, artifact, StandardCharsets.UTF_8);
            out.println("Lean artifact generated/unverified: " + file);
            return 0;
        } catch (IOException | IllegalArgumentException exception) {
            out.println("Lean export failed: " + exception.getMessage());
            return 2;
        }
    }

    private static RuleRegistry loadRuleFile(Path file) {
        RuleRegistry registry = new RuleRegistry();
        new PluginRuntime.RuleFileLoader().load(file, registry, new de.regelsuche.plugin.MacroRegistry());
        return registry;
    }

    private int runInventory(String[] args) {
        if (args.length == 0) {
            out.println("Usage: inventory list|export|enable|disable|import|tag");
            return 1;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        switch (sub) {
            case "list" -> {
                List<ReusableRule> rules = inventoryRepository.findAll();
                if (rules.isEmpty()) {
                    out.println("Inventory is empty.");
                } else {
                    rules.forEach(rule -> {
                        String enabled = inventoryRepository.isEnabled(rule.id()) ? "enabled" : "disabled";
                        String tags = inventoryRepository.tagsOf(rule.id()).isEmpty()
                            ? ""
                            : " tags=" + inventoryRepository.tagsOf(rule.id());
                        out.println(rule.id() + ": "
                            + rule.leftPattern() + " -> " + rule.rightPattern()
                            + " (" + rule.proofStatus() + ", usage=" + rule.usageCount()
                            + ", " + enabled + ")" + tags);
                    });
                }
                return 0;
            }
            case "enable" -> {
                if (rest.length == 0) {
                    out.println("Usage: inventory enable <ruleId>");
                    return 1;
                }
                inventoryRepository.setEnabled(rest[0], true);
                out.println("Enabled " + rest[0]);
                return 0;
            }
            case "disable" -> {
                if (rest.length == 0) {
                    out.println("Usage: inventory disable <ruleId>");
                    return 1;
                }
                inventoryRepository.setEnabled(rest[0], false);
                out.println("Disabled " + rest[0]);
                return 0;
            }
            case "tag" -> {
                if (rest.length < 2) {
                    out.println("Usage: inventory tag <ruleId> <tag>");
                    return 1;
                }
                inventoryRepository.addTag(rest[0], rest[1]);
                out.println("Tagged " + rest[0] + " with " + rest[1]);
                return 0;
            }
            case "import" -> {
                if (rest.length == 0) {
                    out.println("Usage: inventory import <file.json>");
                    return 1;
                }
                Path source = Paths.get(rest[0]);
                try {
                    String json = java.nio.file.Files.readString(source);
                    de.regelsuche.export.model.ExportBundle bundle =
                        new de.regelsuche.export.DefaultTransformationImportService().importJson(json);
                    inventoryRepository.importBundle(bundle);
                    out.println("Imported " + bundle.reusableRules().size()
                        + " reusable rule(s) from " + source.toAbsolutePath());
                    return 0;
                } catch (Exception ex) {
                    out.println("Inventory import failed: " + ex.getMessage());
                    return 2;
                }
            }
            case "export" -> {
                CliOptions options = CliOptions.parse(rest);
                String format = options.getOrDefault("format", "json");
                if (!"json".equalsIgnoreCase(format)) {
                    out.println("Only json format is supported for inventory export");
                    return 1;
                }
                String directory = options.getOrDefault("dir", ExportFileService.DEFAULT_DIRECTORY);
                try {
                    List<Path> paths = exportFileService.writeAll(
                        Paths.get(directory),
                        List.of("inventory"),
                        List.of(),
                        List.of(),
                        inventoryRepository.findAll()
                    );
                    paths.forEach(path -> out.println("Exported inventory to " + path.toAbsolutePath()));
                    return 0;
                } catch (Exception ex) {
                    out.println("Inventory export failed: " + ex.getMessage());
                    return 2;
                }
            }
            default -> {
                out.println("Unknown inventory command: " + sub);
                return 1;
            }
        }
    }

    private int runRulesImport(Path source, Path targetDir) {
        try {
            List<Path> entrypoints;
            if (Files.isDirectory(source)) {
                try (var stream = Files.list(source)) {
                    entrypoints = stream
                        .filter(Files::isRegularFile)
                        .filter(this::isImportableRuleFile)
                        .sorted().toList();
                }
                if (entrypoints.isEmpty()) {
                    out.println("No rule files found in: " + source);
                    return 1;
                }
            } else if (Files.isRegularFile(source)) {
                if (!isImportableRuleFile(source)) {
                    out.println("Unsupported rule file: " + source.getFileName()
                        + " (expected .regelsuche or .rules)");
                    return 1;
                }
                entrypoints = List.of(source);
            } else {
                out.println("Not found: " + source);
                return 1;
            }

            Path sourceRoot = (Files.isDirectory(source) ? source : source.toAbsolutePath().getParent()).toRealPath();
            List<Path> files = validatedRuleImportFiles(entrypoints, sourceRoot);
            Files.createDirectories(targetDir);
            Path targetRoot = targetDir.toRealPath();
            // Validate every destination before copying any file. Dependencies
            // retain the same relative paths as their import declarations.
            for (Path file : files) {
                requireImportDestination(targetRoot, targetRoot.resolve(sourceRoot.relativize(file)));
            }
            for (Path file : files) {
                Path relative = sourceRoot.relativize(file);
                Path target = targetRoot.resolve(relative);
                Files.createDirectories(target.getParent());
                Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
                out.println("Imported " + relative + " -> " + target);
            }
            return 0;
        } catch (IOException | IllegalArgumentException ex) {
            out.println("Import failed: " + ex.getMessage());
            return 2;
        }
    }

    private static List<Path> validatedRuleImportFiles(List<Path> entrypoints, Path sourceRoot) throws IOException {
        LinkedHashSet<Path> files = new LinkedHashSet<>();
        LinkedHashSet<ImportEntryOrigin> entries = new LinkedHashSet<>();
        Map<String, ImportEntryOrigin> identities = new LinkedHashMap<>();
        RuleFileParser parser = new RuleFileParser();
        RuleFileCompiler compiler = new RuleFileCompiler();
        for (Path entrypoint : entrypoints) {
            if (Files.isSymbolicLink(entrypoint)) {
                throw new IllegalArgumentException("Symbolic-link rule entrypoints are not supported: " + entrypoint);
            }
            RuleFileParser.RulePackage rulePackage = parser.parse(entrypoint);
            if (rulePackage.hasErrors()) {
                throw new RuleFileParseException(rulePackage.diagnostics());
            }
            loadRuleFile(entrypoint);
            for (RuleFileParser.Entry entry : rulePackage.entries()) {
                var origin = new ImportEntryOrigin(rulePackage.sourceOf(entry).toRealPath(), entry.line(), entry.id());
                if (!entries.add(origin)) continue;
                requireUniqueImportIdentity(identities, entry.id(), origin);
                if (entry instanceof RuleFileParser.RuleDefinition declaration) {
                    for (var rule : compiler.compile(declaration)) {
                        requireUniqueImportIdentity(identities, rule.id(), origin);
                    }
                } else if (entry instanceof RuleFileParser.MacroDefinition macro) {
                    requireUniqueImportIdentity(identities, "macro." + macro.id(), origin);
                }
            }
            for (Path dependency : rulePackage.files()) {
                Path file = dependency.toRealPath();
                if (!file.startsWith(sourceRoot)) {
                    throw new IllegalArgumentException("Imported rule file is outside the source directory: " + dependency);
                }
                files.add(file);
            }
        }
        return List.copyOf(files);
    }

    private static void requireUniqueImportIdentity(Map<String, ImportEntryOrigin> identities,
            String id, ImportEntryOrigin origin) {
        ImportEntryOrigin previous = identities.putIfAbsent(id, origin);
        if (previous != null && !previous.equals(origin)) {
            throw new IllegalArgumentException("Duplicate imported identity '" + id + "' at "
                + origin.file() + ":" + origin.line() + "; first declared at "
                + previous.file() + ":" + previous.line());
        }
    }

    private record ImportEntryOrigin(Path file, int line, String declaredId) { }

    private static void requireImportDestination(Path root, Path destination) throws IOException {
        if (!destination.normalize().startsWith(root)) {
            throw new IllegalArgumentException("Imported rule destination is outside the target directory");
        }
        if (Files.isDirectory(destination, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Rule destination is a directory: " + destination);
        }
        for (Path path = destination; !path.equals(root); path = path.getParent()) {
            if (Files.isSymbolicLink(path)) {
                throw new IOException("Rule destination contains a symbolic link: " + path);
            }
            if (!path.equals(destination) && Files.exists(path) && !Files.isDirectory(path)) {
                throw new IOException("Rule destination parent is not a directory: " + path);
            }
        }
    }

    private boolean isImportableRuleFile(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".regelsuche") || name.endsWith(".rules");
    }

    private int runRulesExport(Path rulesDir, Path outputDir, String profile) {
        try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
            Paths.get("plugins"),
            rulesDir,
            true,
            java.util.Set.of(),
            java.util.Set.of(),
            profile.isBlank() ? null : profile
        ))) {
            Files.createDirectories(outputDir);
            StringBuilder sb = new StringBuilder();
            sb.append("# Exported rules").append(System.lineSeparator());
            if (!profile.isBlank()) {
                sb.append("# profile: ").append(profile).append(System.lineSeparator());
            }
            sb.append(System.lineSeparator());
            int exported = 0;
            for (de.regelsuche.plugin.RuleRegistry.RuleRegistration registration : runtime.ruleRegistry().registrations()) {
                if (!registration.enabled()) {
                    continue;
                }
                if (registration.declaration() != null) {
                    sb.append(new RuleFileWriter().write(registration.declaration())).append(System.lineSeparator());
                    exported++;
                } else if (registration.rule() instanceof de.regelsuche.transform.ConditionalPatternRewriteRule) {
                    sb.append(RuleDeclarationExporter.write(registration)).append(System.lineSeparator());
                    exported++;
                } else if (registration.rule() instanceof de.regelsuche.transform.PatternRewriteRule rule) {
                    appendExportedRule(
                        sb,
                        registration.id(),
                        rule.source(),
                        rule.target(),
                        registration.source(),
                        registration.explanation(),
                        registration.tags(),
                        registration.conditions(),
                        -rule.estimatedCostDelta()
                    );
                    exported++;
                }
            }
            for (de.regelsuche.plugin.TransformationRegistry.TransformationRegistration registration
                : runtime.transformationRegistry().registrations()) {
                if (!registration.enabled()) {
                    continue;
                }
                if (registration.transformation() instanceof de.regelsuche.plugin.PatternBasedTransformation transformation) {
                    appendExportedRule(
                        sb,
                        registration.id(),
                        transformation.source(),
                        transformation.target(),
                        registration.source(),
                        registration.explanation(),
                        registration.tags(),
                        List.of(),
                        -transformation.estimatedCostDelta()
                    );
                    exported++;
                }
            }
            String filename = profile.isBlank()
                ? "exported-rules.regelsuche"
                : "exported-rules-" + profile + ".regelsuche";
            Path outFile = outputDir.resolve(filename);
            Files.writeString(outFile, sb.toString(), StandardCharsets.UTF_8);
            out.println("Exported " + exported + " rules to " + outFile.toAbsolutePath());
            runtime.diagnostics().forEach(diagnostic -> out.println("WARN " + diagnostic.message()));
            return 0;
        } catch (IOException | IllegalArgumentException ex) {
            out.println("Export failed: " + ex.getMessage());
            return 2;
        }
    }

    private int runRulesDebug(String expression, Path rulesDir) {
        try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
            Paths.get("plugins"),
            rulesDir,
            true,
            java.util.Set.of(),
            java.util.Set.of()
        ))) {
            de.regelsuche.plugin.PluginAwareAstRewriteTransformationEngine engine = runtime.createTransformationEngine();
            engine.enableDebugMode();
            engine.transform(expression);
            RuleDebugReport report = engine.lastDebugReport();
            if (report == null) {
                out.println("No debug report generated for: " + expression);
                return 1;
            }
            out.println("Debug report for: " + report.expression());
            out.println("Total rule attempts: " + report.totalAttempts());
            out.println("Successful applications: " + report.successfulApplications());
            out.println("Growth limit rejections: " + report.growthLimitRejections());
            out.println("Candidate limit rejections: " + report.candidateLimitRejections());
            out.println("Disabled by config: " + report.disabledByConfigRejections());
            out.println("Disabled by profile: " + report.disabledByProfileRejections());
            out.println("Condition failed: " + report.conditionFailedRejections());
            out.println("Cycle risk: " + report.cycleRiskRejections());
            if (!report.diagnostics().isEmpty()) {
                out.println();
                out.println("Diagnostics:");
                report.diagnostics().forEach(diagnostic -> out.println("  " + diagnostic));
            }
            out.println();
            out.println("Rule attempts (first 50):");
            report.attempts().stream().limit(50).forEach(attempt -> {
                String context = "RUNTIME".equals(attempt.phase()) && attempt.subtree() != null && !attempt.subtree().isBlank()
                    ? " [" + attempt.subtree() + "]" : "";
                out.printf("  %-40s %-8s %-25s %s%s%n",
                    attempt.ruleId(),
                    attempt.matched() ? "APPLIED" : "SKIP",
                    attempt.reason(),
                    attempt.detail(),
                    context);
            });
            return 0;
        }
    }

    private void appendExportedRule(
        StringBuilder sb,
        String id,
        de.regelsuche.transform.PatternExpr source,
        de.regelsuche.transform.PatternExpr target,
        String sourceInfo,
        String explanation,
        List<String> tags,
        List<de.regelsuche.plugin.RuleFileParser.RuleCondition> conditions,
        int priority
    ) {
        sb.append("rule ").append(id).append(":").append(System.lineSeparator());
        sb.append("  pattern: ").append(formatPatternExpr(source)).append(System.lineSeparator());
        sb.append("  replace: ").append(formatPatternExpr(target)).append(System.lineSeparator());
        sb.append("  direction: forward").append(System.lineSeparator());
        sb.append("  # source: ").append(sourceInfo).append(System.lineSeparator());
        if (!explanation.isBlank()) {
            sb.append("  explanation: \"")
                .append(explanation.replace("\"", "\\\""))
                .append("\"")
                .append(System.lineSeparator());
        }
        if (priority != 0) {
            sb.append("  priority: ").append(priority).append(System.lineSeparator());
        }
        if (!tags.isEmpty()) {
            sb.append("  tags:").append(System.lineSeparator());
            for (String tag : tags) {
                sb.append("    - ").append(tag).append(System.lineSeparator());
            }
        }
        if (!conditions.isEmpty()) {
            sb.append("  conditions:").append(System.lineSeparator());
            for (de.regelsuche.plugin.RuleFileParser.RuleCondition condition : conditions) {
                sb.append("    - ").append(condition.name()).append(": ").append(condition.value())
                    .append(System.lineSeparator());
            }
        }
        sb.append(System.lineSeparator());
    }

    private String formatPatternExpr(de.regelsuche.transform.PatternExpr expr) {
        if (expr instanceof de.regelsuche.transform.PatternExpr.Placeholder placeholder) {
            return placeholder.name();
        }
        if (expr instanceof de.regelsuche.transform.PatternExpr.LiteralNumber number) {
            return de.regelsuche.parse.ExpressionFormatter.format(
                new de.regelsuche.ast.NumberExpr(number.value()));
        }
        if (expr instanceof de.regelsuche.transform.PatternExpr.LiteralVariable variable) {
            return variable.name();
        }
        if (expr instanceof de.regelsuche.transform.PatternExpr.Operation operation) {
            return formatOperation(operation);
        }
        if (expr instanceof de.regelsuche.transform.PatternExpr.Function function) {
            return function.name() + "(" + function.arguments().stream().map(this::formatPatternExpr)
                .collect(java.util.stream.Collectors.joining(", ")) + ")";
        }
        throw new IllegalArgumentException("Unsupported pattern expression: " + expr);
    }

    private String formatOperation(de.regelsuche.transform.PatternExpr.Operation operation) {
        String left = formatPatternOperand(operation.left(), operation.operator().precedence(), false);
        String right = formatPatternOperand(operation.right(), operation.operator().precedence(), true);
        return left + " " + operation.operator().symbol() + " " + right;
    }

    private String formatPatternOperand(de.regelsuche.transform.PatternExpr operand, int parentPrecedence, boolean rightSide) {
        String rendered = formatPatternExpr(operand);
        if (operand instanceof de.regelsuche.transform.PatternExpr.Operation nested) {
            boolean needsParentheses = nested.operator().precedence() < parentPrecedence
                || (rightSide && nested.operator().precedence() == parentPrecedence);
            if (needsParentheses) {
                return "(" + rendered + ")";
            }
        }
        return rendered;
    }

    private void printExtensions(
        String type,
        java.util.List<? extends PluginExtensionRegistry.ExtensionRegistration<?>> registrations
    ) {
        registrations.forEach(registration -> out.println(type + " " + registration.id() + " ("
            + registration.source() + ", " + (registration.enabled() ? "enabled" : "disabled") + ")"));
    }

    private int runBenchmark(String[] args) {
        CliOptions options = CliOptions.parse(args);
        de.regelsuche.benchmark.BenchmarkSuite suite = new de.regelsuche.benchmark.BenchmarkSuite();
        java.util.List<de.regelsuche.benchmark.BenchmarkScenarioResult> results = suite.runAll();
        for (de.regelsuche.benchmark.BenchmarkScenarioResult result : results) {
            out.println("# " + result.name());
            result.results().forEach(row -> out.println("  " + row));
            if (!options.containsKey("quiet")) {
                out.println();
            }
        }
        if (options.containsKey("report") || options.containsKey("summary")) {
            de.regelsuche.benchmark.BenchmarkReportRenderer renderer =
                new de.regelsuche.benchmark.BenchmarkReportRenderer();
            try {
                if (options.containsKey("report")) {
                    Path reportPath = Paths.get(options.get("report"));
                    Files.createDirectories(reportPath.toAbsolutePath().getParent());
                    Files.writeString(reportPath, renderer.renderMarkdown(results));
                    out.println("Wrote benchmark report: " + reportPath);
                }
                if (options.containsKey("summary")) {
                    Path summaryPath = Paths.get(options.get("summary"));
                    Files.createDirectories(summaryPath.toAbsolutePath().getParent());
                    Files.writeString(summaryPath, renderer.renderJsonSummary(results));
                    out.println("Wrote benchmark summary: " + summaryPath);
                }
            } catch (java.io.IOException ex) {
                out.println("Failed to write benchmark artefact: " + ex.getMessage());
                return 2;
            }
        }
        return 0;
    }

    private int runServe(String[] args) {
        CliOptions options = CliOptions.parse(args);
        int port = Integer.parseInt(options.getOrDefault("port", "8080"));
        String host = options.getOrDefault("host", "127.0.0.1");
        de.regelsuche.web.WebSecurityConfig.Builder configBuilder = de.regelsuche.web.WebSecurityConfig.builder();
        boolean securityEnabled = false;
        if (options.containsKey("user") && options.containsKey("password")) {
            configBuilder.basicAuth(options.get("user"), options.get("password"));
            if (options.containsKey("realm")) {
                configBuilder.realm(options.get("realm"));
            }
            securityEnabled = true;
        }
        if (options.containsKey("keystore")) {
            String storePass = options.getOrDefault("keystore-password", "");
            String type = options.getOrDefault("keystore-type", "PKCS12");
            configBuilder.tls(Paths.get(options.get("keystore")), storePass.toCharArray(), type);
            securityEnabled = true;
        }
        if (options.containsKey("max-request-bytes")) {
            try {
                configBuilder.maxRequestBytes(Integer.parseInt(options.get("max-request-bytes")));
            } catch (NumberFormatException ex) {
                out.println("Invalid --max-request-bytes: " + options.get("max-request-bytes"));
                return 2;
            }
        }
        de.regelsuche.web.WebSecurityConfig securityConfig = configBuilder.build();

        de.regelsuche.persistence.PersistenceConfig persistenceConfig =
            de.regelsuche.persistence.PersistenceConfig.fromEnvironment();
        ExpressionGraphStore activeGraphStore = graphStore;
        RuleInventoryRepository activeInventory = inventoryRepository;
        de.regelsuche.search.memory.SearchMemory activeSearchMemory =
            new de.regelsuche.search.memory.SearchMemory();
        de.regelsuche.persistence.PersistenceContext persistenceContext = null;
        if (persistenceConfig.mode() != de.regelsuche.persistence.GraphPersistenceMode.IN_MEMORY) {
            persistenceContext = de.regelsuche.persistence.PersistenceContext.from(persistenceConfig, out);
            activeGraphStore = persistenceContext.graphStore();
            activeInventory = persistenceContext.inventoryRepository();
            activeSearchMemory = new de.regelsuche.search.memory.SearchMemory(
                persistenceContext.transpositionTable());
        }

        de.regelsuche.proof.ProofConfig proofConfig =
            de.regelsuche.proof.ProofConfig.fromEnvironment(persistenceConfig.storagePath());
        de.regelsuche.proof.ProofWorkbenchService proofWorkbench = null;
        de.regelsuche.proof.ProofJobScheduler proofScheduler = null;
        if (proofConfig.enabled()) {
            try {
                de.regelsuche.proof.JsonFileProofJobRepository jobs =
                    new de.regelsuche.proof.JsonFileProofJobRepository(proofConfig.jobStorePath());
                de.regelsuche.proof.JsonFileProofCache cache =
                    new de.regelsuche.proof.JsonFileProofCache(proofConfig.cachePath());
                de.regelsuche.proof.JsonFileProofArtifactRepository artifacts =
                    new de.regelsuche.proof.JsonFileProofArtifactRepository(proofConfig.artifactPath());
                de.regelsuche.proof.ProofWorker worker = new de.regelsuche.proof.CompositeProofWorker(
                    java.util.List.of(
                        new de.regelsuche.proof.LeanProofWorker(proofConfig.artifactPath()),
                        new de.regelsuche.proof.SmtProofWorker(proofConfig.artifactPath())
                    )
                );
                proofScheduler = new de.regelsuche.proof.ProofJobScheduler(
                    worker, jobs, cache, activeInventory, artifacts,
                    java.time.Duration.ofSeconds(60)
                );
                proofScheduler.start();
                proofWorkbench = new de.regelsuche.proof.ProofWorkbenchService(
                    proofScheduler, jobs, artifacts);
                out.println("Proof workbench enabled: jobs=" + proofConfig.jobStorePath()
                    + ", cache=" + proofConfig.cachePath()
                    + ", artifacts=" + proofConfig.artifactPath());
            } catch (java.io.IOException ex) {
                out.println("Proof workbench initialisation failed (" + ex.getMessage()
                    + "); REST endpoints will report 503.");
            }
        }

        try {
            de.regelsuche.web.WebWorkbenchServer server = new de.regelsuche.web.WebWorkbenchServer(
                host, port, activeGraphStore, activeInventory, exportService, securityConfig, activeSearchMemory,
                null, null, proofWorkbench
            );
            server.start();
            String scheme = securityConfig.isTlsEnabled() ? "https" : "http";
            out.println("Web workbench listening on " + scheme + "://" + host + ":" + port
                + (securityEnabled ? " (secured)" : ""));
            out.println("Press Ctrl+C to stop.");
            try {
                Thread.currentThread().join();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally {
                server.stop();
            }
            return 0;
        } catch (Exception ex) {
            out.println("serve failed: " + ex.getMessage());
            return 2;
        } finally {
            if (proofScheduler != null) {
                proofScheduler.close();
            }
            if (persistenceContext != null) {
                persistenceContext.close();
            }
        }
    }

    private int runExplain(String[] args) {
        if (args.length < 1) {
            out.println("Usage: explain <pathId> [--form short|school|expert|latex|json]");
            return 1;
        }
        String pathId = args[0];
        CliOptions options = CliOptions.parse(Arrays.copyOfRange(args, 1, args.length));
        String formName = options.getOrDefault("form", "school").toUpperCase(Locale.ROOT);
        de.regelsuche.explain.ExplanationService.Form form;
        try {
            form = de.regelsuche.explain.ExplanationService.Form.valueOf(formName);
        } catch (IllegalArgumentException ex) {
            out.println("Unsupported form: " + options.get("form"));
            return 1;
        }
        Optional<DiscoveredTransformation> match = graphStore.discoveredTransformations().stream()
            .filter(transformation -> transformation.id().equals(pathId))
            .findFirst();
        if (match.isEmpty()) {
            out.println("Path " + pathId + " not found");
            return 1;
        }
        out.println(new de.regelsuche.explain.ExplanationService().renderPath(match.get(), form));
        return 0;
    }

    private int runPath(String[] args) {
        if (args.length < 2 || !"show".equalsIgnoreCase(args[0])) {
            out.println("Usage: path show <pathId> [--format markdown|latex|mermaid|json]");
            return 1;
        }
        String pathId = args[1];
        CliOptions options = CliOptions.parse(Arrays.copyOfRange(args, 2, args.length));
        String format = options.getOrDefault("format", "markdown");
        Optional<DiscoveredTransformation> match = graphStore.discoveredTransformations().stream()
            .filter(transformation -> transformation.id().equals(pathId))
            .findFirst();
        if (match.isEmpty()) {
            out.println("Path " + pathId + " not found");
            return 1;
        }
        List<DiscoveredTransformation> wrapper = List.of(match.get());
        switch (format.toLowerCase(Locale.ROOT)) {
            case "markdown", "md" -> out.println(exportService.exportMarkdown(wrapper));
            case "latex", "tex" -> out.println(exportService.exportLatex(wrapper));
            case "mermaid", "mmd" -> out.println(exportService.exportMermaid(wrapper));
            case "json" -> out.println(exportService.exportJson(wrapper, List.of(), List.of()));
            default -> {
                out.println("Unsupported format: " + format);
                return 1;
            }
        }
        return 0;
    }

    private void close(AutoCloseable resource) {
        try {
            resource.close();
        } catch (Exception ignored) {
        }
    }
}
