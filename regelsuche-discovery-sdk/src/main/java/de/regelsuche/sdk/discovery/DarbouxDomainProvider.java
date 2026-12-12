package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.darboux.DarbouxDiscoveryDomain;
import de.regelsuche.discovery.darboux.DarbouxAnalysisDomain;
import de.regelsuche.discovery.darboux.DarbouxAnalysisJson;
import de.regelsuche.discovery.darboux.DarbouxAnalysisRequest;
import de.regelsuche.discovery.darboux.DarbouxJson;
import de.regelsuche.discovery.darboux.DarbouxRequest;
import de.regelsuche.discovery.domain.DiscoveryDomain;
import java.util.Collection;
import java.util.List;

/** Host-gated, opt-in access through the existing catalog, CLI and workbench. */
public final class DarbouxDomainProvider implements DiscoveryDomainProvider {
    @Override public String id() { return "regelsuche-darboux-planar"; }
    @Override public String provenance() { return "regelsuche-discovery/darboux-planar/v1"; }
    @Override public Collection<DiscoveryDomain<?, ?, ?>> domains() { return List.of(new DarbouxDiscoveryDomain(), new DarbouxAnalysisDomain()); }

    public static DiscoveryInputCodec<DarbouxRequest> inputCodec() {
        return DiscoveryInputCodec.of(DarbouxJson::encodeRequest, DarbouxJson::decodeRequest);
    }
    public static DiscoveryInputCodec<DarbouxAnalysisRequest> analysisInputCodec() {
        return DiscoveryInputCodec.of(DarbouxAnalysisJson::encodeRequest, DarbouxAnalysisJson::decodeRequest);
    }
}
