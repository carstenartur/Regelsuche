package de.regelsuche.build;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.maven.shared.release.config.ReleaseDescriptor;

final class ReleaseCommitFiles {
    static final List<String> METADATA = List.of("product-version.properties", "CITATION.cff", "CITATION.md",
        ".zenodo.json", "codemeta.json", "app/src/main/resources/web/openapi/openapi.json");

    static List<File> include(ReleaseDescriptor descriptor, List<File> poms) {
        if (descriptor.isCommitByProject())
            throw new IllegalArgumentException("Release metadata requires one atomic reactor commit; commitByProject must be false");
        var files = new ArrayList<>(poms);
        Path root = Path.of(descriptor.getWorkingDirectory());
        for (String relative : METADATA) {
            Path file = root.resolve(relative);
            ReleaseMetadata.checkNoSymbolicPath(file);
            files.add(file.toFile());
        }
        return files;
    }
}
