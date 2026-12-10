package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import de.regelsuche.sdk.discovery.computation.JavaComputationDiscoveryDomain;
import de.regelsuche.sdk.discovery.computation.JavaComputationInput;
import de.regelsuche.sdk.discovery.computation.JavaComputationJson;
import java.util.Collection;
import java.util.List;

/** Explicitly selected provider for ordinary typed computation search, independent of source adapters. */
public final class JavaComputationDomainProvider implements DiscoveryDomainProvider {
    @Override public String id() { return "regelsuche-java-computation"; }
    @Override public String provenance() { return "regelsuche-discovery-sdk/java-computation/v1"; }
    @Override public Collection<DiscoveryDomain<?, ?, ?>> domains() { return List.of(new JavaComputationDiscoveryDomain()); }
    public static DiscoveryInputCodec<JavaComputationInput> inputCodec() {
        return DiscoveryInputCodec.of(JavaComputationJson::encode, JavaComputationJson::decode);
    }
    public static TypedDiscoveryDomain<JavaComputationInput, JavaComputationDiscoveryDomain.State,
            JavaComputationDiscoveryDomain.Candidate, JavaComputationDiscoveryDomain.Certificate> typed() {
        return TypedDiscoveryDomain.of(new JavaComputationDiscoveryDomain(), inputCodec());
    }
}
