package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import de.regelsuche.discovery.dynamics.InverseControlDiscovery;
import de.regelsuche.discovery.dynamics.InverseControlDomain;
import de.regelsuche.discovery.dynamics.InverseControlJson;
import java.util.Collection;
import java.util.List;

/** Opt-in inverse-control workflow through the ordinary host-selected domain catalog. */
public final class InverseControlDomainProvider implements DiscoveryDomainProvider {
    @Override public String id() { return "regelsuche-inverse-control"; }
    @Override public String provenance() { return "regelsuche-discovery/inverse-control/v1"; }
    @Override public Collection<DiscoveryDomain<?, ?, ?>> domains() { return List.of(new InverseControlDomain()); }
    public static DiscoveryInputCodec<InverseControlDiscovery.Request> inputCodec() {
        return DiscoveryInputCodec.of(InverseControlJson::encodeRequest, InverseControlJson::decodeRequest);
    }
}
