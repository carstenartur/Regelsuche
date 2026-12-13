package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.json.JsonWriter;
import de.regelsuche.plugin.PluginCatalogEntry;
import de.regelsuche.plugin.PluginRuntime;
import de.regelsuche.plugin.PluginRuntimeConfig;
import java.io.IOException;
import static de.regelsuche.web.WorkbenchHttpTransport.queryParam;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Read-only inspection of the legacy rewrite-plugin runtime. */
final class PluginRoutes {
    private final PluginRuntimeConfig pluginRuntimeConfig;

    PluginRoutes(PluginRuntimeConfig pluginRuntimeConfig) {
        this.pluginRuntimeConfig = pluginRuntimeConfig;
    }

    void handlePlugins(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }
        String suffix = exchange.getRequestURI().getPath().substring("/api/plugins".length()).replaceFirst("^/", "");
        String activeProfile = queryParam(exchange, "profile",
            pluginRuntimeConfig.activeProfile() == null ? "" : pluginRuntimeConfig.activeProfile());
        try (PluginRuntime runtime = new PluginRuntime(new PluginRuntimeConfig(
            pluginRuntimeConfig.pluginsDirectory(),
            pluginRuntimeConfig.rulesDirectory(),
            pluginRuntimeConfig.loadClasspathPlugins(),
            pluginRuntimeConfig.disabledPluginIds(),
            pluginRuntimeConfig.disabledRuleIds(),
            activeProfile
        ))) {
            if (suffix.isEmpty()) {
                sendJson(exchange, 200, renderPluginRuntimeJson(runtime));
                return;
            }
            switch (suffix) {
                case "rules" -> sendJson(exchange, 200, renderPluginRulesJson(runtime));
                case "profiles" -> sendJson(exchange, 200, renderPluginProfilesJson(runtime));
                default -> sendStatus(exchange, 404, "unknown plugin endpoint: " + suffix);
            }
        }
    }

    private String renderPluginRuntimeJson(PluginRuntime runtime) {
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("activeProfile", runtime.activeProfile() == null ? "" : runtime.activeProfile());
        writer.array("plugins", array -> runtime.loadedPlugins().forEach(plugin -> {
            PluginCatalogEntry entry = PluginCatalogEntry.from(plugin);
            array.objectValue(inner -> {
                inner.property("id", entry.id());
                inner.property("name", entry.name());
                inner.property("version", entry.version());
                inner.property("source", entry.source());
                inner.property("enabled", entry.enabled());
                inner.property("apiVersion", entry.apiVersion());
                inner.property("minimumCoreVersion", entry.minimumCoreVersion());
                inner.property("compatibility", entry.compatibility());
                inner.stringArray("compatibilityIssues", entry.compatibilityIssues());
                inner.stringArray("capabilities", entry.capabilities());
                inner.array("dependencies", dependencies -> entry.dependencies().forEach(dependency ->
                dependencies.objectValue(value -> {
                    value.property("pluginId", dependency.pluginId());
                    value.property("versionConstraint", dependency.versionConstraint());
                    value.property("optional", dependency.optional());
                    value.property("status", dependency.status());
                })
                ));
                inner.property("provenance", entry.provenance());
                inner.property("signaturePresent", entry.signaturePresent());
                inner.property("signatureVerified", entry.signatureVerified());
                inner.property("trustedSource", entry.trustedSource());
                inner.stringArray("trustWarnings", entry.trustWarnings());
            });
        }));
        writer.array("rules", array -> writePluginRules(runtime, array));
        writer.array("profiles", array -> writePluginProfiles(runtime, array));
        writer.array("diagnostics", array -> runtime.diagnostics().forEach(diagnostic -> array.objectValue(inner -> {
            inner.property("source", diagnostic.source());
            inner.property("message", diagnostic.message());
        })));
        writer.endObject();
        return writer.toString();
    }

    private String renderPluginRulesJson(PluginRuntime runtime) {
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("activeProfile", runtime.activeProfile() == null ? "" : runtime.activeProfile());
        writer.array("rules", array -> writePluginRules(runtime, array));
        writer.endObject();
        return writer.toString();
    }

    private String renderPluginProfilesJson(PluginRuntime runtime) {
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("activeProfile", runtime.activeProfile() == null ? "" : runtime.activeProfile());
        writer.array("profiles", array -> writePluginProfiles(runtime, array));
        writer.endObject();
        return writer.toString();
    }

    private void writePluginRules(PluginRuntime runtime, JsonWriter array) {
        runtime.registeredRules().forEach(rule -> array.objectValue(inner -> {
            inner.property("id", rule.id());
            inner.property("type", rule.type());
            inner.property("source", rule.source());
            inner.property("enabled", rule.enabled());
            inner.property("explanation", rule.explanation());
            inner.stringArray("tags", rule.tags());
        }));
        runtime.macroRegistry().registrations().forEach(macro -> array.objectValue(inner -> {
            inner.property("id", macro.id());
            inner.property("type", "macro");
            inner.property("source", macro.source());
            inner.property("enabled", macro.enabled());
            inner.property("explanation", macro.macro().explanation());
            inner.stringArray("tags", macro.macro().tags());
        }));
    }

    private void writePluginProfiles(PluginRuntime runtime, JsonWriter array) {
        runtime.profiles().forEach(profile -> array.objectValue(inner -> {
            inner.property("id", profile.id());
            inner.property("source", profile.source());
            inner.property("active", profile.id().equals(runtime.activeProfile()));
            inner.stringArray("enableTags", profile.enableTags());
            inner.stringArray("disableTags", profile.disableTags());
            inner.stringArray("whitelist", profile.whitelist());
            inner.stringArray("blacklist", profile.blacklist());
        }));
    }
}
