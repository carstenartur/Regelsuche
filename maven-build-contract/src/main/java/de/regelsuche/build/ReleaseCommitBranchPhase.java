package de.regelsuche.build;

import java.io.File;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;
import org.apache.maven.project.MavenProject;
import org.apache.maven.shared.release.config.ReleaseDescriptor;
import org.apache.maven.shared.release.phase.ScmCommitBranchPhase;
import org.apache.maven.shared.release.scm.ScmRepositoryConfigurator;

/** Extends Apache's SCM file set without replacing its commit or release lifecycle. */
@Named("regelsuche-scm-commit-branch")
@Singleton
public final class ReleaseCommitBranchPhase extends ScmCommitBranchPhase {
    @Inject public ReleaseCommitBranchPhase(ScmRepositoryConfigurator configurator) { super(configurator); }
    @Override protected List<File> createPomFiles(ReleaseDescriptor descriptor, List<MavenProject> reactor) {
        return ReleaseCommitFiles.include(descriptor, super.createPomFiles(descriptor, reactor));
    }
}
