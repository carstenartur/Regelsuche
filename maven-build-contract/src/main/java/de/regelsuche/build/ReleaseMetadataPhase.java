package de.regelsuche.build;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.maven.project.MavenProject;
import org.apache.maven.shared.release.ReleaseExecutionException;
import org.apache.maven.shared.release.ReleaseFailureException;
import org.apache.maven.shared.release.ReleaseResult;
import org.apache.maven.shared.release.config.ReleaseDescriptor;
import org.apache.maven.shared.release.env.ReleaseEnvironment;
import org.apache.maven.shared.release.phase.AbstractReleasePhase;

/** The POM rewrite remains Apache's phase; this phase owns only its metadata projections. */
public abstract class ReleaseMetadataPhase extends AbstractReleasePhase {
    @Override public ReleaseResult execute(ReleaseDescriptor descriptor, ReleaseEnvironment environment,
            List<MavenProject> reactor) throws ReleaseExecutionException, ReleaseFailureException {
        try {
            if (descriptor.isCommitByProject())
                throw new IllegalArgumentException("Release metadata requires one atomic reactor commit; commitByProject must be false");
            Path root = Path.of(descriptor.getWorkingDirectory()).toAbsolutePath().normalize();
            String version = ReleaseMetadata.version(root);
            Set<Path> all = ReleaseMetadata.verifyPoms(root, version);
            Set<Path> active = reactor.stream().map(p -> p.getFile().toPath().toAbsolutePath().normalize())
                .collect(Collectors.toSet());
            if (!all.equals(active))
                throw new IllegalArgumentException("Release preparation requires the complete reactor: activate -Pfull without -pl");
            LocalDate date = version.endsWith("-SNAPSHOT") ? null
                : LocalDate.parse(System.getProperty("regelsuche.releaseDate", LocalDate.now(ZoneOffset.UTC).toString()));
            ReleaseMetadataTransition.write(root, version, date);
            ReleaseMetadata.verify(root, version);
            return new ReleaseResult();
        } catch (Exception failure) {
            throw new ReleaseExecutionException("Cannot synchronize release publication metadata", failure);
        }
    }

    @Override public ReleaseResult simulate(ReleaseDescriptor descriptor, ReleaseEnvironment environment,
            List<MavenProject> reactor) throws ReleaseFailureException {
        throw new ReleaseFailureException("Use an isolated checkout with pushChanges=false to rehearse the complete release, including metadata and local tags");
    }
}
