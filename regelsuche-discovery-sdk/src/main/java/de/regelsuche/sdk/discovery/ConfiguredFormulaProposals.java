package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.scientific.ConfiguredFormulaProvider;
import java.net.URI;
import java.util.function.Supplier;

/** Explicit endpoint configuration for fitting-only proposals through the existing discovery provider API. */
public final class ConfiguredFormulaProposals {
    private ConfiguredFormulaProposals() {}

    public static ConfiguredFormulaProvider create(URI endpoint, String model, Supplier<String> authorization,
                                                   ConfiguredFormulaProvider.Limits limits) {
        return new ConfiguredFormulaProvider(endpoint, model, authorization, limits);
    }

    public static ConfiguredFormulaProvider create(String id, URI endpoint, String model, Supplier<String> authorization,
                                                   ConfiguredFormulaProvider.Limits limits) {
        return new ConfiguredFormulaProvider(id, endpoint, model, authorization, limits);
    }
}
