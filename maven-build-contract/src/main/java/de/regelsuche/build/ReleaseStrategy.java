package de.regelsuche.build;

import java.util.ArrayList;
import java.util.List;
import javax.inject.Named;
import javax.inject.Singleton;
import org.apache.maven.shared.release.strategies.DefaultStrategy;
import org.apache.maven.shared.release.strategy.Strategy;

/** Apache owns version selection, rewriting, checks, tags, resume and perform. */
@Named("regelsuche")
@Singleton
public final class ReleaseStrategy implements Strategy {
    private final Strategy standard = new DefaultStrategy();
    private static List<String> withMetadata(List<String> phases) {
        var result = new ArrayList<String>();
        for (String phase : phases) {
            result.add(phase.startsWith("scm-commit-") ? "regelsuche-" + phase : phase);
            String metadata = switch (phase) {
                case "rewrite-poms-for-release" -> "release";
                case "rewrite-poms-for-development" -> "development";
                case "rewrite-poms-for-branch" -> "branch";
                case "rewrite-pom-versions" -> "update";
                case "restore-backup-poms" -> "rollback";
                default -> null;
            };
            if (metadata != null) result.add("regelsuche-sync-" + metadata + "-metadata");
        }
        // Apache asks indexOf(null) when no phase has completed yet.
        return java.util.Collections.unmodifiableList(result);
    }
    @Override public List<String> getPreparePhases() { return withMetadata(standard.getPreparePhases()); }
    @Override public List<String> getPerformPhases() { return standard.getPerformPhases(); }
    @Override public List<String> getRollbackPhases() { return withMetadata(standard.getRollbackPhases()); }
    @Override public List<String> getBranchPhases() { return withMetadata(standard.getBranchPhases()); }
    @Override public List<String> getUpdateVersionsPhases() { return withMetadata(standard.getUpdateVersionsPhases()); }
}
