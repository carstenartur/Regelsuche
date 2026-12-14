package de.regelsuche.plugin;

import de.regelsuche.knowledge.KnowledgePackRegistry;
import de.regelsuche.knowledge.KnowledgePackSelection;
import de.regelsuche.knowledge.RuleInventoryBuilder;
import de.regelsuche.knowledge.RuleInventoryManifest;
import de.regelsuche.transform.RewriteRule;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.logging.Logger;

public final class PluginRuntime implements AutoCloseable {
    private static final Logger LOGGER = Logger.getLogger(PluginRuntime.class.getName());

    private final PluginRuntimeConfig config;
    private final RuleFileLoader ruleFileLoader = new RuleFileLoader();
    private RuleRegistry ruleRegistry = new RuleRegistry();
    private TransformationRegistry transformationRegistry = new TransformationRegistry();
    private AstVisitorRegistry astVisitorRegistry = new AstVisitorRegistry();
    private MacroRegistry macroRegistry = new MacroRegistry();
    private SearchStrategyRegistry searchStrategyRegistry = new SearchStrategyRegistry();
    private HeuristicRegistry heuristicRegistry = new HeuristicRegistry();
    private CostFunctionRegistry costFunctionRegistry = new CostFunctionRegistry();
    private RendererRegistry rendererRegistry = new RendererRegistry();
    private ExplanationRegistry explanationRegistry = new ExplanationRegistry();
    private ParserExtensionRegistry parserExtensionRegistry = new ParserExtensionRegistry();
    private ExampleRegistry exampleRegistry = new ExampleRegistry();
    private List<LoadedPlugin> loadedPlugins = List.of();
    private List<RuntimeDiagnostic> diagnostics = List.of();
    private List<RewriteRule> macroTransformations = List.of();
    private List<RuleConflictDetector.RuleConflict> conflicts = List.of();
    private List<RuleConflictDetector.CyclicConflict> cyclicConflicts = List.of();
    private List<RuleProfile> profiles = List.of();
    private List<LoadedRuleFile> loadedRuleFiles = List.of();
    private List<RuleDebugMetadata> debugMetadata = List.of();
    private URLClassLoader externalPluginClassLoader;

    public PluginRuntime() {
        this(PluginRuntimeConfig.defaults());
    }

    public PluginRuntime(PluginRuntimeConfig config) {
        this.config = config;
        reload();
    }

    public void reload() {
        closeQuietly();
        this.ruleRegistry = new RuleRegistry();
        this.transformationRegistry = new TransformationRegistry();
        this.astVisitorRegistry = new AstVisitorRegistry();
        this.macroRegistry = new MacroRegistry();
        this.searchStrategyRegistry = new SearchStrategyRegistry();
        this.heuristicRegistry = new HeuristicRegistry();
        this.costFunctionRegistry = new CostFunctionRegistry();
        this.rendererRegistry = new RendererRegistry();
        this.explanationRegistry = new ExplanationRegistry();
        this.parserExtensionRegistry = new ParserExtensionRegistry();
        this.exampleRegistry = new ExampleRegistry();
        List<LoadedPlugin> discoveredPlugins = new ArrayList<>();
        List<RuntimeDiagnostic> discoveredDiagnostics = new ArrayList<>();
        if (config.loadClasspathPlugins()) {
            loadPlugins(ServiceLoader.load(RegelsuchePlugin.class), "classpath", discoveredPlugins, discoveredDiagnostics);
        }
        loadExternalPlugins(discoveredPlugins, discoveredDiagnostics);
        this.profiles = List.of();
        List<LoadedRuleFile> discoveredRuleFiles = new ArrayList<>();
        loadRuleFiles(discoveredDiagnostics, discoveredRuleFiles);
        List<RuleDebugMetadata> discoveredDebugMetadata = new ArrayList<>();
        disableConfiguredRules(discoveredDebugMetadata);
        applyActiveProfile(discoveredDiagnostics, discoveredDebugMetadata);
        this.macroTransformations = buildMacroTransformations(discoveredDiagnostics);
        List<RuleConflictDetector.ConflictCandidate> conflictCandidates = buildConflictCandidates();
        this.conflicts = RuleConflictDetector.detect(conflictCandidates);
        for (RuleConflictDetector.RuleConflict conflict : conflicts) {
            discoveredDiagnostics.add(new RuntimeDiagnostic(
                "rule-conflict",
                "Competing rules share the same source pattern: " + String.join(", ", conflict.ruleIds())
            ));
        }
        this.cyclicConflicts = RuleConflictDetector.detectCycles(conflictCandidates);
        for (RuleConflictDetector.CyclicConflict cycle : cyclicConflicts) {
            discoveredDiagnostics.add(new RuntimeDiagnostic(
                "rule-cycle",
                "Inverse rules can loop indefinitely: " + String.join(", ", cycle.ruleIds())
            ));
            int cycleRiskIndex = cyclicConflicts.indexOf(cycle) + 1;
            for (String ruleId : cycle.ruleIds()) {
                discoveredDebugMetadata.add(new RuleDebugMetadata(
                    ruleId,
                    RuleRejectionReason.CYCLE_RISK,
                    "cycle-risk-index=" + cycleRiskIndex,
                    "inverse cycle with " + String.join(", ", cycle.ruleIds())
                ));
            }
        }
        loadedPlugins = List.copyOf(enrichCatalogMetadata(discoveredPlugins));
        loadedRuleFiles = List.copyOf(discoveredRuleFiles);
        debugMetadata = List.copyOf(discoveredDebugMetadata);
        diagnostics = List.copyOf(discoveredDiagnostics);
    }

    public PluginReloadResult reloadWithResult() {
        Map<String, PluginSnapshot> previousPlugins = pluginSnapshots();
        Map<String, RuleFileSnapshot> previousRuleFiles = ruleFileSnapshots();
        reload();
        List<PluginReloadChange> pluginChanges = diffSnapshots(previousPlugins, pluginSnapshots());
        List<PluginReloadChange> ruleFileChanges = diffSnapshots(previousRuleFiles, ruleFileSnapshots());
        return new PluginReloadResult(pluginChanges, ruleFileChanges, diagnostics, conflicts, cyclicConflicts);
    }

    private Map<String, PluginSnapshot> pluginSnapshots() {
        Map<String, PluginSnapshot> snapshots = new LinkedHashMap<>();
        for (LoadedPlugin plugin : loadedPlugins) {
            snapshots.put(plugin.id(), PluginSnapshot.from(plugin));
        }
        return snapshots;
    }

    private Map<String, RuleFileSnapshot> ruleFileSnapshots() {
        Map<String, RuleFileSnapshot> snapshots = new LinkedHashMap<>();
        for (LoadedRuleFile ruleFile : loadedRuleFiles) {
            snapshots.put(ruleFile.path(), RuleFileSnapshot.from(ruleFile));
        }
        return snapshots;
    }

    private <T> List<PluginReloadChange> diffSnapshots(Map<String, T> before, Map<String, T> after) {
        List<PluginReloadChange> changes = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        ids.addAll(before.keySet());
        ids.addAll(after.keySet());
        ids.stream().sorted().forEach(id -> {
            T previous = before.get(id);
            T current = after.get(id);
            if (previous == null) {
                changes.add(new PluginReloadChange(id, PluginReloadChange.ChangeType.ADDED));
            } else if (current == null) {
                changes.add(new PluginReloadChange(id, PluginReloadChange.ChangeType.REMOVED));
            } else if (!previous.equals(current)) {
                changes.add(new PluginReloadChange(id, PluginReloadChange.ChangeType.CHANGED));
            }
        });
        return List.copyOf(changes);
    }

    public PluginRuntimeConfig config() {
        return config;
    }

    public RuleRegistry ruleRegistry() {
        return ruleRegistry;
    }

    public TransformationRegistry transformationRegistry() {
        return transformationRegistry;
    }

    public AstVisitorRegistry astVisitorRegistry() {
        return astVisitorRegistry;
    }

    public MacroRegistry macroRegistry() {
        return macroRegistry;
    }

    public SearchStrategyRegistry searchStrategyRegistry() {
        return searchStrategyRegistry;
    }

    public HeuristicRegistry heuristicRegistry() {
        return heuristicRegistry;
    }

    public CostFunctionRegistry costFunctionRegistry() {
        return costFunctionRegistry;
    }

    public RendererRegistry rendererRegistry() {
        return rendererRegistry;
    }

    public ExplanationRegistry explanationRegistry() {
        return explanationRegistry;
    }

    public ParserExtensionRegistry parserExtensionRegistry() {
        return parserExtensionRegistry;
    }

    public ExampleRegistry exampleRegistry() {
        return exampleRegistry;
    }

    public List<LoadedPlugin> loadedPlugins() {
        return loadedPlugins;
    }

    public List<RuntimeDiagnostic> diagnostics() {
        return diagnostics;
    }

    public PluginAwareAstRewriteTransformationEngine createTransformationEngine() {
        KnowledgePackSelection selection = config.knowledgePackSelection();
        List<RewriteRule> combined = new ArrayList<>(
            de.regelsuche.transform.AstRewriteTransformationEngine.defaultRules(selection));
        combined.addAll(new KnowledgePackRegistry().enabledRules(selection));
        combined.addAll(ruleRegistry.enabledRules());
        combined.addAll(transformationRegistry.enabledTransformations());
        combined.addAll(macroTransformations);
        return new PluginAwareAstRewriteTransformationEngine(
            combined,
            astVisitorRegistry,
            12,
            80,
            debugMetadata
        );
    }

    public KnowledgePackSelection knowledgePackSelection() {
        return config.knowledgePackSelection();
    }

    /**
     * Content-addressed inventory of every rule tier that is active in this runtime.
     *
     * <p>Core packs, knowledge packs and plugin contributions are recorded through a single path so
     * that an ablation run can be declared by profile id plus manifest hash.
     */
    public RuleInventoryManifest ruleInventoryManifest() {
        KnowledgePackSelection selection = config.knowledgePackSelection();
        RuleInventoryBuilder builder = new RuleInventoryBuilder(selection)
            .withCorePacks()
            .withKnowledgePacks(new KnowledgePackRegistry());
        Map<String, List<String>> enabledRuleIdsByPlugin = new LinkedHashMap<>();
        Map<String, List<String>> disabledRuleIdsByPlugin = new LinkedHashMap<>();
        for (RegisteredRuleView rule : registeredRules()) {
            Map<String, List<String>> target = rule.enabled() ? enabledRuleIdsByPlugin : disabledRuleIdsByPlugin;
            target.computeIfAbsent(rule.source(), key -> new ArrayList<>()).add(rule.id());
        }
        Set<String> sources = new LinkedHashSet<>(enabledRuleIdsByPlugin.keySet());
        sources.addAll(disabledRuleIdsByPlugin.keySet());
        for (String source : sources) {
            List<String> enabled = enabledRuleIdsByPlugin.getOrDefault(source, List.of());
            if (!enabled.isEmpty()) {
                builder.addPluginPack(source, enabled, true);
            }
            List<String> disabled = disabledRuleIdsByPlugin.getOrDefault(source, List.of());
            if (!disabled.isEmpty()) {
                builder.addPluginPack(source + " (disabled)", disabled, false);
            }
        }
        return builder.build();
    }

    public List<RewriteRule> macroTransformations() {
        return macroTransformations;
    }

    public List<RuleConflictDetector.RuleConflict> conflicts() {
        return conflicts;
    }

    public List<RuleConflictDetector.CyclicConflict> cyclicConflicts() {
        return cyclicConflicts;
    }

    public List<RuleProfile> profiles() {
        return profiles;
    }

    public String activeProfile() {
        return config.activeProfile();
    }

    public List<LoadedRuleFile> loadedRuleFiles() {
        return loadedRuleFiles;
    }

    public List<RegisteredRuleView> registeredRules() {
        Map<String, RegisteredRuleView> all = new LinkedHashMap<>();
        for (RuleRegistry.RuleRegistration registration : ruleRegistry.registrations()) {
            all.put(registration.id(), new RegisteredRuleView(
                registration.id(),
                registration.source(),
                registration.explanation(),
                registration.tags(),
                registration.conditions(),
                registration.enabled(),
                "rule"
            ));
        }
        for (TransformationRegistry.TransformationRegistration registration : transformationRegistry.registrations()) {
            all.put(registration.id(), new RegisteredRuleView(
                registration.id(),
                registration.source(),
                registration.explanation(),
                registration.tags(),
                List.of(),
                registration.enabled(),
                "transformation"
            ));
        }
        return List.copyOf(all.values());
    }

    @Override
    public void close() {
        closeQuietly();
    }

    private void loadExternalPlugins(List<LoadedPlugin> discoveredPlugins, List<RuntimeDiagnostic> discoveredDiagnostics) {
        try {
            if (!Files.isDirectory(config.pluginsDirectory())) {
                return;
            }
            List<URL> urls;
            try (var stream = Files.list(config.pluginsDirectory())) {
                urls = stream
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .sorted(Comparator.comparing(Path::toString))
                    .map(this::toUrl)
                    .toList();
            }
            if (urls.isEmpty()) {
                return;
            }
            externalPluginClassLoader = new URLClassLoader(urls.toArray(URL[]::new),
                Thread.currentThread().getContextClassLoader());
            loadPlugins(ServiceLoader.load(RegelsuchePlugin.class, externalPluginClassLoader),
                config.pluginsDirectory().toString(), discoveredPlugins, discoveredDiagnostics);
        } catch (IOException ex) {
            discoveredDiagnostics.add(new RuntimeDiagnostic(
                "plugin-runtime",
                "Could not scan plugin directory " + config.pluginsDirectory() + ": " + ex.getMessage()
            ));
        }
    }

    private void loadPlugins(
        ServiceLoader<RegelsuchePlugin> loader,
        String source,
        List<LoadedPlugin> discoveredPlugins,
        List<RuntimeDiagnostic> discoveredDiagnostics
    ) {
        try {
            for (RegelsuchePlugin plugin : loader) {
                boolean enabled = !config.disabledPluginIds().contains(plugin.id());
                if (!enabled) {
                    discoveredPlugins.add(buildLoadedPlugin(plugin, source, false, "not-checked", List.of()));
                    discoveredDiagnostics.add(new RuntimeDiagnostic(plugin.id(), "Plugin disabled by configuration"));
                    continue;
                }
                List<PluginRuntime.RuntimeDiagnostic> compatibilityIssues = PluginCompatibilityChecker.check(plugin);
                if (!compatibilityIssues.isEmpty()) {
                    discoveredDiagnostics.addAll(compatibilityIssues);
                    discoveredPlugins.add(buildLoadedPlugin(plugin, source, false, "incompatible", compatibilityIssues));
                    continue;
                }
                discoveredPlugins.add(buildLoadedPlugin(plugin, source, true, "compatible", List.of()));
                registerPlugin(plugin, source, discoveredDiagnostics);
            }
        } catch (ServiceConfigurationError error) {
            discoveredDiagnostics.add(new RuntimeDiagnostic(
                "plugin-runtime",
                "Failed to instantiate plugin from " + source + ": " + error.getMessage()
            ));
        }
    }

    private LoadedPlugin buildLoadedPlugin(
        RegelsuchePlugin plugin,
        String source,
        boolean enabled,
        String compatibility,
        List<RuntimeDiagnostic> compatibilityIssues
    ) {
        List<String> capabilities = plugin.capabilities() == null
            ? List.of()
            : plugin.capabilities().stream()
                .filter(java.util.Objects::nonNull)
                .map(String::trim)
                .filter(capability -> !capability.isBlank())
                .map(capability -> capability.toLowerCase(Locale.ROOT))
                .distinct()
                .sorted()
                .toList();
        List<PluginCatalogDependency> dependencies = plugin.dependencies() == null
            ? List.of()
            : plugin.dependencies().stream()
                .filter(java.util.Objects::nonNull)
                .map(dependency -> new PluginCatalogDependency(
                    dependency.pluginId(),
                    dependency.versionConstraint(),
                    dependency.optional(),
                    "unknown"
                ))
                .sorted(Comparator
                    .comparing(PluginCatalogDependency::pluginId)
                    .thenComparing(PluginCatalogDependency::versionConstraint)
                    .thenComparing(PluginCatalogDependency::optional))
                .toList();
        String provenance = plugin.provenance() == null ? "" : plugin.provenance().trim();
        boolean signaturePresent = plugin.signature() != null && !plugin.signature().isBlank();
        boolean signatureVerified = false;
        boolean trustedSource = isTrustedSource(source, signatureVerified);
        List<String> trustWarnings = buildTrustWarnings(
            source,
            signaturePresent,
            signatureVerified,
            provenance,
            trustedSource
        );
        List<String> compatibilityMessages = compatibilityIssues.stream()
            .map(RuntimeDiagnostic::message)
            .sorted()
            .toList();
        return new LoadedPlugin(
            plugin.id(),
            plugin.name(),
            plugin.version(),
            source,
            enabled,
            plugin.apiVersion(),
            plugin.minimumCoreVersion(),
            capabilities,
            dependencies,
            compatibility,
            compatibilityMessages,
            provenance,
            signaturePresent,
            signatureVerified,
            trustedSource,
            trustWarnings
        );
    }

    private List<LoadedPlugin> enrichCatalogMetadata(List<LoadedPlugin> plugins) {
        Map<String, LoadedPlugin> pluginsById = new LinkedHashMap<>();
        for (LoadedPlugin plugin : plugins) {
            pluginsById.put(plugin.id(), plugin);
        }
        List<LoadedPlugin> enriched = new ArrayList<>();
        for (LoadedPlugin plugin : plugins) {
            List<PluginCatalogDependency> classifiedDependencies = new ArrayList<>();
            List<String> compatibilityIssues = new ArrayList<>(plugin.compatibilityIssues());
            String compatibility = plugin.compatibility();
            for (PluginCatalogDependency dependency : plugin.dependencies()) {
                LoadedPlugin dependencyPlugin = pluginsById.get(dependency.pluginId());
                boolean dependencyPresent = dependencyPlugin != null && dependencyPlugin.enabled();
                String status;
                if (!dependencyPresent) {
                    status = dependency.optional() ? "missing-optional" : "missing-required";
                    if (!dependency.optional()) {
                        compatibilityIssues.add("Missing required dependency: " + dependency.pluginId()
                            + " (" + dependency.versionConstraint() + ")");
                        compatibility = "incompatible";
                    }
                } else if (!"any".equals(dependency.versionConstraint())) {
                    status = "version-not-checked";
                    if ("compatible".equals(compatibility)) {
                        compatibility = "not-checked";
                    }
                    compatibilityIssues.add("Dependency version not checked: " + dependency.pluginId()
                        + " (" + dependency.versionConstraint() + ")");
                } else {
                    status = "present";
                }
                classifiedDependencies.add(new PluginCatalogDependency(
                    dependency.pluginId(),
                    dependency.versionConstraint(),
                    dependency.optional(),
                    status
                ));
            }
            classifiedDependencies.sort(Comparator
                .comparing(PluginCatalogDependency::pluginId)
                .thenComparing(PluginCatalogDependency::versionConstraint)
                .thenComparing(PluginCatalogDependency::optional));
            List<String> normalizedCompatibilityIssues = compatibilityIssues.stream()
                .distinct()
                .sorted()
                .toList();
            List<String> normalizedTrustWarnings = plugin.trustWarnings().stream()
                .distinct()
                .sorted()
                .toList();
            enriched.add(new LoadedPlugin(
                plugin.id(),
                plugin.name(),
                plugin.version(),
                plugin.source(),
                plugin.enabled(),
                plugin.apiVersion(),
                plugin.minimumCoreVersion(),
                plugin.capabilities(),
                classifiedDependencies,
                compatibility,
                normalizedCompatibilityIssues,
                plugin.provenance(),
                plugin.signaturePresent(),
                plugin.signatureVerified(),
                plugin.trustedSource(),
                normalizedTrustWarnings
            ));
        }
        return List.copyOf(enriched);
    }

    private boolean isTrustedSource(String source, boolean signatureVerified) {
        return "classpath".equals(source) || signatureVerified;
    }

    private List<String> buildTrustWarnings(
        String source,
        boolean signaturePresent,
        boolean signatureVerified,
        String provenance,
        boolean trustedSource
    ) {
        if ("classpath".equals(source)) {
            return List.of();
        }
        List<String> warnings = new ArrayList<>();
        if (provenance.isBlank()) {
            warnings.add("MISSING_PROVENANCE");
        }
        if (!signaturePresent) {
            warnings.add("MISSING_SIGNATURE_METADATA");
        } else if (!signatureVerified) {
            warnings.add("SIGNATURE_NOT_VERIFIED");
        }
        warnings.add("UNKNOWN_SOURCE");
        if (!trustedSource) {
            warnings.add("UNTRUSTED_EXTERNAL_SOURCE");
        }
        return warnings.stream().distinct().sorted().toList();
    }

    private void registerPlugin(RegelsuchePlugin plugin, String source, List<RuntimeDiagnostic> discoveredDiagnostics) {
        try {
            plugin.registerRules(ruleRegistry);
            plugin.registerTransformations(transformationRegistry);
            plugin.registerVisitors(astVisitorRegistry);
            plugin.registerMacros(macroRegistry);
            plugin.registerSearchStrategies(searchStrategyRegistry);
            plugin.registerHeuristics(heuristicRegistry);
            plugin.registerCostFunctions(costFunctionRegistry);
            plugin.registerRenderers(rendererRegistry);
            plugin.registerExplanations(explanationRegistry);
            plugin.registerParserExtensions(parserExtensionRegistry);
            plugin.registerExamples(exampleRegistry);
        } catch (RuntimeException ex) {
            LOGGER.warning(() -> "Plugin " + plugin.id() + " failed: " + ex.getMessage());
            discoveredDiagnostics.add(new RuntimeDiagnostic(plugin.id(),
                "Failed to register plugin contributions from " + source + ": " + ex.getMessage()));
        }
    }

    private void loadRuleFiles(List<RuntimeDiagnostic> discoveredDiagnostics, List<LoadedRuleFile> discoveredRuleFiles) {
        if (!Files.isDirectory(config.rulesDirectory())) {
            return;
        }
        List<Path> files;
        try (var stream = Files.list(config.rulesDirectory())) {
            files = stream
                .filter(Files::isRegularFile)
                .filter(this::isRuleFile)
                .sorted(Comparator.comparing(Path::toString))
                .toList();
        } catch (IOException ex) {
            discoveredDiagnostics.add(new RuntimeDiagnostic(
                "rule-runtime",
                "Could not scan rule directory " + config.rulesDirectory() + ": " + ex.getMessage()
            ));
            return;
        }
        Set<Path> loadedSources = new HashSet<>();
        Set<String> profileIds = new HashSet<>();
        for (Path file : files) {
            try {
                RuleFileLoadResult result = ruleFileLoader.load(file, ruleRegistry, macroRegistry, loadedSources, profileIds);
                List<String> fileDiagnostics = result.diagnostics().stream()
                    .map(RuleFileParser.RuleFileDiagnostic::format)
                    .toList();
                discoveredRuleFiles.add(new LoadedRuleFile(file.toString(), result.loadedEntries(), true, fileDiagnostics,
                    result.contentHash()));
                if (!result.profiles().isEmpty()) {
                    List<RuleProfile> merged = new ArrayList<>(this.profiles);
                    merged.addAll(result.profiles());
                    this.profiles = List.copyOf(merged);
                }
                for (RuleFileParser.RuleFileDiagnostic diagnostic : result.diagnostics()) {
                    discoveredDiagnostics.add(new RuntimeDiagnostic(file.toString(), diagnostic.format()));
                }
            } catch (RuleFileParseException ex) {
                List<String> fileDiagnostics = ex.diagnostics().stream()
                    .map(RuleFileParser.RuleFileDiagnostic::format)
                    .toList();
                discoveredRuleFiles.add(new LoadedRuleFile(file.toString(), 0, false, fileDiagnostics, rulePackageContentHash(file)));
                for (RuleFileParser.RuleFileDiagnostic diagnostic : ex.diagnostics()) {
                    discoveredDiagnostics.add(new RuntimeDiagnostic(file.toString(), diagnostic.format()));
                }
            } catch (RuntimeException ex) {
                discoveredRuleFiles.add(new LoadedRuleFile(file.toString(), 0, false,
                    List.of("ERROR " + file.getFileName() + ":0 - " + ex.getMessage()), rulePackageContentHash(file)));
                discoveredDiagnostics.add(new RuntimeDiagnostic(
                    file.toString(),
                    "Failed to load rule file: " + ex.getMessage()
                ));
            }
        }
    }

    private void disableConfiguredRules(List<RuleDebugMetadata> discoveredDebugMetadata) {
        for (String disabledRuleId : config.disabledRuleIds()) {
            ruleRegistry.disable(disabledRuleId);
            // Also disable .forward/.backward variants generated for `direction: both` rules
            ruleRegistry.disable(disabledRuleId + ".forward");
            ruleRegistry.disable(disabledRuleId + ".backward");
            transformationRegistry.disable(disabledRuleId);
            // Macro edges are named "macro.<id>" but the registry stores them as "<id>"
            String macroId = disabledRuleId.startsWith("macro.")
                ? disabledRuleId.substring("macro.".length())
                : disabledRuleId;
            macroRegistry.disable(macroId);
            searchStrategyRegistry.disable(disabledRuleId);
            heuristicRegistry.disable(disabledRuleId);
            costFunctionRegistry.disable(disabledRuleId);
            rendererRegistry.disable(disabledRuleId);
            explanationRegistry.disable(disabledRuleId);
            parserExtensionRegistry.disable(disabledRuleId);
            exampleRegistry.disable(disabledRuleId);
            discoveredDebugMetadata.add(new RuleDebugMetadata(
                disabledRuleId,
                RuleRejectionReason.DISABLED_BY_CONFIG,
                "config.disabledRuleIds",
                "disabled by runtime configuration"
            ));
        }
    }

    private void applyActiveProfile(
        List<RuntimeDiagnostic> discoveredDiagnostics,
        List<RuleDebugMetadata> discoveredDebugMetadata
    ) {
        String activeProfile = config.activeProfile();
        if (activeProfile == null) {
            return;
        }
        RuleProfile profile = profiles.stream()
            .filter(candidate -> candidate.id().equals(activeProfile))
            .findFirst()
            .orElse(null);
        if (profile == null) {
            discoveredDiagnostics.add(new RuntimeDiagnostic(
                "profile:" + activeProfile,
                "Unknown activation profile '" + activeProfile + "'"
            ));
            return;
        }
        for (RuleRegistry.RuleRegistration registration : ruleRegistry.registrations()) {
            if (registration.enabled() && !profile.includes(registration.id(), registration.tags())) {
                ruleRegistry.disable(registration.id());
                discoveredDebugMetadata.add(new RuleDebugMetadata(
                    registration.id(),
                    RuleRejectionReason.DISABLED_BY_PROFILE,
                    "profile:" + activeProfile,
                    "not included by activation profile"
                ));
            }
        }
        for (TransformationRegistry.TransformationRegistration registration : transformationRegistry.registrations()) {
            if (registration.enabled() && !profile.includes(registration.id(), registration.tags())) {
                transformationRegistry.disable(registration.id());
                discoveredDebugMetadata.add(new RuleDebugMetadata(
                    registration.id(),
                    RuleRejectionReason.DISABLED_BY_PROFILE,
                    "profile:" + activeProfile,
                    "not included by activation profile"
                ));
            }
        }
        for (MacroRegistry.MacroRegistration registration : macroRegistry.registrations()) {
            if (registration.enabled() && !profile.includes(registration.id(), registration.macro().tags())) {
                macroRegistry.disable(registration.id());
                discoveredDebugMetadata.add(new RuleDebugMetadata(
                    "macro." + registration.id(),
                    RuleRejectionReason.DISABLED_BY_PROFILE,
                    "profile:" + activeProfile,
                    "not included by activation profile"
                ));
            }
        }
        applyProfileToExtensions(profile, searchStrategyRegistry);
        applyProfileToExtensions(profile, heuristicRegistry);
        applyProfileToExtensions(profile, costFunctionRegistry);
        applyProfileToExtensions(profile, rendererRegistry);
        applyProfileToExtensions(profile, explanationRegistry);
        applyProfileToExtensions(profile, parserExtensionRegistry);
        applyProfileToExtensions(profile, exampleRegistry);
        applyProfileToVisitors(profile, astVisitorRegistry);
        for (String conflict : profile.conflictingIds()) {
            discoveredDiagnostics.add(new RuntimeDiagnostic(
                "profile:" + activeProfile,
                "Rule id '" + conflict + "' is both whitelisted and blacklisted; blacklist wins"
            ));
        }

        discoveredDiagnostics.add(new RuntimeDiagnostic(
            "profile:" + activeProfile,
            "Activation profile '" + activeProfile + "' applied"
        ));
    }

    private <T extends PluginExtension> void applyProfileToExtensions(
        RuleProfile profile,
        PluginExtensionRegistry<T> registry
    ) {
        for (PluginExtensionRegistry.ExtensionRegistration<T> registration : registry.registrations()) {
            if (registration.enabled() && !profile.includes(registration.id(), registration.extension().tags())) {
                registry.disable(registration.id());
            }
        }
    }

    private void applyProfileToVisitors(RuleProfile profile, AstVisitorRegistry registry) {
        for (AstVisitorRegistry.VisitorRegistration registration : registry.registrations()) {
            if (registration.enabled() && !profile.includes(registration.id(), List.of())) {
                registry.disable(registration.id());
            }
        }
    }

    private List<RewriteRule> buildMacroTransformations(List<RuntimeDiagnostic> discoveredDiagnostics) {
        RuleFileCompiler compiler = new RuleFileCompiler();
        List<RewriteRule> built = new ArrayList<>();
        for (RuleMacro macro : macroRegistry.enabledMacros()) {
            try {
                built.addAll(compiler.compile(new RuleFileParser.RuleDefinition("macro." + macro.id(), 1,
                    macro.input(), macro.output(), RuleFileParser.RuleDirection.FORWARD,
                    macro.priority(), macro.tags(), List.of(), macro.explanation(), macro.difficulty())));
            } catch (RuntimeException ex) {
                discoveredDiagnostics.add(new RuntimeDiagnostic(
                    "macro:" + macro.id(),
                    "Could not compile macro into a transformation: " + ex.getMessage()
                ));
            }
        }
        return List.copyOf(built);
    }

    private List<RuleConflictDetector.ConflictCandidate> buildConflictCandidates() {
        List<RuleConflictDetector.ConflictCandidate> candidates = new ArrayList<>();
        for (RewriteRule rule : ruleRegistry.enabledRules()) {
            candidates.add(new RuleConflictDetector.ConflictCandidate(rule.id(), rule));
        }
        for (PatternTransformation transformation : transformationRegistry.enabledTransformations()) {
            candidates.add(new RuleConflictDetector.ConflictCandidate(transformation.id(), transformation));
        }
        for (RewriteRule macroTransformation : macroTransformations) {
            candidates.add(new RuleConflictDetector.ConflictCandidate(macroTransformation.id(), macroTransformation));
        }
        return candidates;
    }

    private boolean isRuleFile(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".regelsuche") || name.endsWith(".rules");
    }

    private URL toUrl(Path path) {
        try {
            return path.toUri().toURL();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid plugin path: " + path, ex);
        }
    }

    private static String contentHash(Path path) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return bytesToHex(digest.digest(Files.readAllBytes(path)));
        } catch (IOException | NoSuchAlgorithmException ex) {
            return "unreadable:" + ex.getMessage();
        }
    }

    private static String rulePackageContentHash(Path path) {
        try {
            return packageContentHash(new RuleFileParser().parse(path).files());
        } catch (IllegalArgumentException unreadable) {
            return contentHash(path);
        }
    }

    private static String packageContentHash(List<Path> files) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (Path file : files) {
                digest.update(file.toString().getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
                digest.update(contentHash(file).getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
            }
            return bytesToHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required", impossible);
        }
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private void closeQuietly() {
        if (externalPluginClassLoader != null) {
            try {
                externalPluginClassLoader.close();
            } catch (IOException ignored) {
                // ignore close noise during reload
            }
            externalPluginClassLoader = null;
        }
    }

    public record LoadedPlugin(
        String id,
        String name,
        String version,
        String source,
        boolean enabled,
        String apiVersion,
        String minimumCoreVersion,
        List<String> capabilities,
        List<PluginCatalogDependency> dependencies,
        String compatibility,
        List<String> compatibilityIssues,
        String provenance,
        boolean signaturePresent,
        boolean signatureVerified,
        boolean trustedSource,
        List<String> trustWarnings
    ) {
        public LoadedPlugin {
            capabilities = List.copyOf(capabilities);
            dependencies = List.copyOf(dependencies);
            compatibilityIssues = List.copyOf(compatibilityIssues);
            trustWarnings = List.copyOf(trustWarnings);
        }
    }

    public record RuntimeDiagnostic(String source, String message) {
    }

    public record LoadedRuleFile(String path, int loadedEntries, boolean loaded, List<String> diagnostics, String contentHash) {
        public LoadedRuleFile {
            diagnostics = List.copyOf(diagnostics);
        }
    }

    public record RegisteredRuleView(
        String id,
        String source,
        String explanation,
        List<String> tags,
        List<RuleFileParser.RuleCondition> conditions,
        boolean enabled,
        String type
    ) {
        public RegisteredRuleView {
            tags = List.copyOf(tags);
            conditions = List.copyOf(conditions);
        }
    }

    public static final class RuleFileLoader {
        private final RuleFileParser parser = new RuleFileParser();
        private final RuleFileCompiler compiler = new RuleFileCompiler();

        public RuleFileLoadResult load(Path file, RuleRegistry ruleRegistry, MacroRegistry macroRegistry) {
            return load(file, ruleRegistry, macroRegistry, new HashSet<>(), new HashSet<>());
        }

        private RuleFileLoadResult load(Path file, RuleRegistry ruleRegistry,
                MacroRegistry macroRegistry, Set<Path> loadedSources, Set<String> profileIds) {
            RuleFileParser.RulePackage rulePackage = parser.parse(file);
            if (rulePackage.hasErrors()) {
                throw new RuleFileParseException(rulePackage.diagnostics());
            }
            List<RuleFileParser.RuleFileDiagnostic> diagnostics = new ArrayList<>(rulePackage.diagnostics());
            List<RuleProfile> profiles = new ArrayList<>();
            List<PendingRule> rules = new ArrayList<>();
            List<PendingMacro> macros = new ArrayList<>();
            Set<String> executionIds = new HashSet<>();
            ruleRegistry.registrations().forEach(registration -> executionIds.add(registration.id()));
            Set<String> macroIds = new HashSet<>();
            macroRegistry.registrations().forEach(registration -> {
                macroIds.add(registration.id());
                executionIds.add("macro." + registration.id());
            });
            Set<String> retainedProfileIds = new HashSet<>(profileIds);
            int loadedEntries = 0;
            for (RuleFileParser.Entry entry : rulePackage.entries()) {
                Path origin = rulePackage.sourceOf(entry);
                if (loadedSources.contains(origin)) continue;
                loadedEntries++;
                try {
                    if (entry instanceof RuleFileParser.RuleDefinition definition) {
                        for (RewriteRule rule : compiler.compile(definition)) {
                            if (!executionIds.add(rule.id())) {
                                throw new IllegalArgumentException("Duplicate rule id: " + rule.id());
                            }
                            rules.add(new PendingRule(rule, origin, normalize(definition, rule.id())));
                        }
                    } else if (entry instanceof RuleFileParser.MacroDefinition macro) {
                        if (!macroIds.add(macro.id())) {
                            throw new IllegalArgumentException("Duplicate macro id: " + macro.id());
                        }
                        if (!executionIds.add("macro." + macro.id())) {
                            throw new IllegalArgumentException("Duplicate executable rule id: macro." + macro.id());
                        }
                        // Validate with the same compiler used by macro execution,
                        // before mutating either registry.
                        compiler.compile(new RuleFileParser.RuleDefinition(macro.id(), macro.line(),
                            macro.input(), macro.output(), RuleFileParser.RuleDirection.FORWARD,
                            macro.priority(), macro.tags(), List.of(), macro.explanation(), macro.difficulty()));
                        macros.add(new PendingMacro(new RuleMacro(macro.id(), macro.input(), macro.output(),
                            macro.explanation(), macro.tags(), macro.priority(), macro.difficulty()), origin));
                    } else if (entry instanceof RuleFileParser.ProfileDefinition profile) {
                        if (!retainedProfileIds.add(profile.id())) {
                            throw new IllegalArgumentException("Duplicate profile id: " + profile.id());
                        }
                        profiles.add(new RuleProfile(profile.id(), profile.enableTags(), profile.disableTags(),
                            profile.whitelist(), profile.blacklist(), origin.toString()));
                    }
                } catch (IllegalArgumentException ex) {
                    diagnostics.add(new RuleFileParser.RuleFileDiagnostic(origin, entry.line(),
                        RuleFileParser.Severity.ERROR, "Entry '" + entry.id() + "': " + ex.getMessage()));
                }
            }
            if (diagnostics.stream().anyMatch(d -> d.severity() == RuleFileParser.Severity.ERROR)) {
                throw new RuleFileParseException(diagnostics);
            }
            for (PendingRule pending : rules) {
                var definition = pending.definition();
                ruleRegistry.register(pending.rule(), pending.origin().toString(), definition.explanation(),
                    definition.tags(), definition.conditions(), definition);
            }
            for (PendingMacro pending : macros) macroRegistry.register(pending.macro(), pending.origin().toString());
            loadedSources.addAll(rulePackage.files());
            profileIds.addAll(retainedProfileIds);
            return new RuleFileLoadResult(loadedEntries, diagnostics, profiles, packageContentHash(rulePackage.files()));
        }

        private static RuleFileParser.RuleDefinition normalize(RuleFileParser.RuleDefinition definition, String id) {
            boolean backward = definition.direction() == RuleFileParser.RuleDirection.BACKWARD
                || definition.direction() == RuleFileParser.RuleDirection.BOTH && id.endsWith(".backward");
            return new RuleFileParser.RuleDefinition(id, definition.line(),
                backward ? definition.replace() : definition.pattern(),
                backward ? definition.pattern() : definition.replace(), RuleFileParser.RuleDirection.FORWARD,
                definition.priority(), definition.tags(), definition.conditions(), definition.explanation(),
                definition.difficulty(), definition.parameters(), definition.hypotheses(), definition.typed());
        }

        private record PendingRule(RewriteRule rule, Path origin, RuleFileParser.RuleDefinition definition) { }
        private record PendingMacro(RuleMacro macro, Path origin) { }
    }

    /** Loaded metadata and a fingerprint of every source in the parsed import closure. */
    public record RuleFileLoadResult(
        int loadedEntries,
        List<RuleFileParser.RuleFileDiagnostic> diagnostics,
        List<RuleProfile> profiles,
        String contentHash
    ) {
        public RuleFileLoadResult(int loadedEntries, List<RuleFileParser.RuleFileDiagnostic> diagnostics,
                List<RuleProfile> profiles) {
            this(loadedEntries, diagnostics, profiles, "");
        }

        public RuleFileLoadResult {
            diagnostics = List.copyOf(diagnostics);
            profiles = List.copyOf(profiles);
            java.util.Objects.requireNonNull(contentHash, "contentHash");
        }
    }
}
