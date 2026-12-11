package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import de.regelsuche.discovery.program.ProgramPlan;
import de.regelsuche.discovery.program.ProgramPlanDiscoveryDomain;
import de.regelsuche.discovery.program.ProgramPlanJson;
import java.util.Collection;
import java.util.List;

/** Built-in provider using the ordinary catalog, runner and evidence path. */
public final class ProgramPlanDomainProvider implements DiscoveryDomainProvider {
    @Override public String id() { return "regelsuche-program-plans"; }
    @Override public String provenance() { return "regelsuche-discovery/program-plan/v1"; }
    @Override public Collection<DiscoveryDomain<?, ?, ?>> domains() { return List.of(new ProgramPlanDiscoveryDomain()); }

    public static DiscoveryInputCodec<ProgramPlan> inputCodec() {
        return DiscoveryInputCodec.of(ProgramPlanJson::encode, ProgramPlanJson::decode);
    }
}
